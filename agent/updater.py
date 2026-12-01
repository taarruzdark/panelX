"""Follows PanelX releases on GitHub and installs them.

Every release carries ``kumanda-update.json`` and its Ed25519 signature ``kumanda-update.json.sig``. Nothing is
trusted until that signature checks out against the public key below, whose private half only the project's
release workflow holds. The manifest names the Mac disk image and the tablet APK with their SHA256 digests;
files are fetched by name from the same release and checked against those digests before use.

Only GitHub is contacted (the releases API and its download host), with a generic user agent and no data about
this computer. Checking and installing can both be switched off on the management page.
"""
import base64
import hashlib
import json
import os
import plistlib
import shutil
import subprocess
import sys
import threading
import time
import urllib.error
import urllib.request
from pathlib import Path

REPOSITORY = os.environ.get("KUMANDA_UPDATE_REPOSITORY", "taarruzdark/panelX")
PUBLIC_KEY = "WgUUzte8fOcDdNIl/zyPidynpl9PB+MghWrP1fqAgNY="
MANIFEST, SIGNATURE = "kumanda-update.json", "kumanda-update.json.sig"
FIRST_CHECK, INTERVAL = 60, 6 * 3600
USER_AGENT = "PanelX-Updater"
AGENT = Path(__file__).resolve().parent


def parse_version(text):
    try:
        return tuple(int(part) for part in str(text).split("+")[0].strip().lstrip("v").split("."))
    except ValueError:
        return ()


def installed_version():
    """The app writes VERSION next to the agent folder; in the repository it is the project VERSION file."""
    for path in (AGENT.parent / "VERSION",):
        try:
            return path.read_text(encoding="utf-8").split("+")[0].strip()
        except OSError:
            continue
    return "0"


def verify(manifest_bytes, signature_text, public_key=PUBLIC_KEY):
    from cryptography.exceptions import InvalidSignature
    from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PublicKey
    try:
        key = Ed25519PublicKey.from_public_bytes(base64.b64decode(public_key))
        key.verify(base64.b64decode(signature_text.strip()), manifest_bytes)
        return True
    except (InvalidSignature, ValueError):
        return False


def fetch(url, limit, timeout=60):
    # The releases API answers JSON only; release files are plain downloads.
    accept = "application/vnd.github+json" if url.startswith("https://api.github.com/") else "application/octet-stream"
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT, "Accept": accept})
    with urllib.request.urlopen(request, timeout=timeout) as response:
        data = response.read(limit + 1)
    if len(data) > limit:
        raise ValueError("Dosya beklenenden büyük.")
    return data


def download(url, target, sha256, size_limit):
    """Streams to a .part file, checks the digest, then moves it into place."""
    part = target.with_name(target.name + ".part")
    digest = hashlib.sha256()
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT, "Accept": "application/octet-stream"})
    written = 0
    with urllib.request.urlopen(request, timeout=120) as response, open(part, "wb") as stream:
        while True:
            chunk = response.read(1 << 20)
            if not chunk:
                break
            written += len(chunk)
            if written > size_limit:
                raise ValueError("Dosya beklenenden büyük.")
            digest.update(chunk)
            stream.write(chunk)
    if digest.hexdigest() != sha256:
        part.unlink(missing_ok=True)
        raise ValueError("İndirilen dosyanın özeti uyuşmuyor.")
    part.replace(target)
    return target


class Updater:
    def __init__(self, state_dir):
        self.folder = Path(state_dir) / "updates"
        self.settings_path = Path(state_dir) / "update.json"
        # Re-entrant: public() is also called from code that already holds the lock.
        self.lock = threading.RLock()
        self.state = {"current": installed_version(), "latest": None, "status": "idle", "message": "",
                      "checked": 0, "repository": REPOSITORY}
        self.manifest = None
        self.mac_file = self.apk_file = None
        self.thread = None

    # ---- settings --------------------------------------------------------------------------

    def settings(self):
        try:
            data = json.loads(self.settings_path.read_text(encoding="utf-8"))
        except (OSError, ValueError):
            data = {}
        return {"check": data.get("check", True) is not False, "install": data.get("install", True) is not False}

    def configure(self, check=None, install=None):
        data = self.settings()
        if isinstance(check, bool):
            data["check"] = check
        if isinstance(install, bool):
            data["install"] = install
        self.settings_path.parent.mkdir(parents=True, exist_ok=True)
        self.settings_path.write_text(json.dumps(data), encoding="utf-8")
        return data

    def public(self):
        with self.lock:
            state = dict(self.state)
        state.update(self.settings())
        state["installable"] = self.app_bundle() is not None
        return state

    def tablet_update(self):
        """What paired tablets may fetch: only a verified APK."""
        with self.lock:
            if not self.apk_file or not self.manifest:
                return None
            android = self.manifest.get("android") or {}
            return {"version": self.manifest.get("version"), "versionCode": android.get("versionCode"),
                    "size": android.get("size"), "sha256": android.get("sha256")}

    def _set(self, **values):
        with self.lock:
            self.state.update(values)

    # ---- checking --------------------------------------------------------------------------

    def start(self):
        if self.thread is None:
            self.thread = threading.Thread(target=self._loop, name="panelx-updater", daemon=True)
            self.thread.start()

    def _loop(self):
        time.sleep(FIRST_CHECK)
        while True:
            if self.settings()["check"]:
                self.check()
                if self.settings()["install"] and self.state["status"] == "ready" and self._mac_newer():
                    self.install()
            time.sleep(INTERVAL)

    def _mac_newer(self):
        return bool(self.mac_file) and parse_version(self.state.get("latest")) > parse_version(self.state["current"])

    def check(self):
        with self.lock:
            busy = self.state["status"] in ("checking", "downloading", "installing")
            if not busy:
                self.state.update(status="checking", message="")
        if busy:
            return self.public()
        try:
            release = json.loads(fetch(f"https://api.github.com/repos/{REPOSITORY}/releases/latest", 2_000_000))
            tag = str(release.get("tag_name", ""))
            names = {asset.get("name"): asset for asset in release.get("assets", []) if isinstance(asset, dict)}
            if MANIFEST not in names or SIGNATURE not in names:
                raise ValueError("Bu sürümde imzalı sürüm bilgisi yok.")
            base = f"https://github.com/{REPOSITORY}/releases/download/{tag}/"
            manifest_bytes = fetch(base + MANIFEST, 100_000)
            if not verify(manifest_bytes, fetch(base + SIGNATURE, 10_000).decode("ascii", "replace")):
                raise ValueError("Sürüm bilgisinin imzası doğrulanamadı.")
            manifest = json.loads(manifest_bytes)
            version = str(manifest.get("version", ""))
            if parse_version(version) != parse_version(tag):
                raise ValueError("Sürüm bilgisi sürüm etiketiyle uyuşmuyor.")
            self._set(latest=version, checked=int(time.time()))
            if parse_version(version) <= parse_version(self.state["current"]) and not self._tablet_needs(manifest):
                self._set(status="current", message="")
                return self.public()
            self._set(status="downloading")
            self.folder.mkdir(parents=True, exist_ok=True)
            files = {}
            newer = parse_version(version) > parse_version(self.state["current"])
            for key, limit in (("mac", 400_000_000), ("android", 100_000_000)):
                entry = manifest.get(key)
                if not isinstance(entry, dict) or (key == "mac" and not newer):
                    continue  # the disk image is only fetched when this Mac can use it
                name = os.path.basename(str(entry.get("name", "")))
                if not name or name not in names:
                    raise ValueError("Sürümde gerekli bir dosya eksik.")
                target = self.folder / name
                if not (target.exists() and hashlib.sha256(target.read_bytes()).hexdigest() == entry.get("sha256")):
                    download(base + name, target, str(entry.get("sha256")), limit)
                files[key] = target
            with self.lock:
                self.manifest = manifest
                self.mac_file, self.apk_file = files.get("mac") if newer else None, files.get("android")
                # "ready": this Mac can update; "current": only the tablet APK may be newer than what tablets run.
                self.state.update(status="ready" if newer and files.get("mac") else "current", message="")
            self._prune(files.values())
        except urllib.error.HTTPError as error:
            message = "Henüz yayımlanmış sürüm yok." if error.code == 404 else "GitHub isteği reddetti."
            self._set(status="error", message=message, checked=int(time.time()))
        except (urllib.error.URLError, TimeoutError, ConnectionError):
            self._set(status="error", message="GitHub’a ulaşılamadı.", checked=int(time.time()))
        except (OSError, ValueError) as error:
            self._set(status="error", message=str(error)[:200], checked=int(time.time()))
        return self.public()

    def _tablet_needs(self, manifest):
        return isinstance(manifest.get("android"), dict)

    def _prune(self, keep):
        keep = {Path(path).name for path in keep}
        for path in self.folder.glob("*"):
            if path.name not in keep:
                path.unlink(missing_ok=True)

    # ---- installing on this Mac ------------------------------------------------------------

    def app_bundle(self):
        """Where PanelX.app lives; the launcher records it. None in a development checkout."""
        try:
            path = Path((AGENT.parents[1] / "app-bundle").read_text(encoding="utf-8").strip())
        except (OSError, IndexError):
            return None
        return path if path.name.endswith(".app") and path.is_dir() else None

    def install(self):
        bundle = self.app_bundle()
        with self.lock:
            dmg = self.mac_file
            ready = self.state["status"] == "ready"
            if self.state["status"] == "installing":
                return True  # already under way (the scheduled check may have started it)
        if not bundle or not dmg or not ready:
            self._set(message="Kurulacak bir güncelleme yok.")
            return False
        if parse_version(self.state.get("latest")) <= parse_version(self.state["current"]):
            self._set(message="Bu Mac zaten güncel.")
            return False
        self._set(status="installing", message="")
        script = self.folder / "install_update.py"
        script.write_text(INSTALLER, encoding="utf-8")
        log = open(self.folder / "install.log", "ab")
        # Its own session: the agent is restarted by the new app while this keeps going.
        subprocess.Popen([sys.executable, "-I", str(script), str(dmg), str(bundle)], stdin=subprocess.DEVNULL,
                         stdout=log, stderr=log, start_new_session=True, close_fds=True)
        return True


INSTALLER = r'''
import plistlib, shutil, subprocess, sys, time
from pathlib import Path
dmg, bundle = Path(sys.argv[1]), Path(sys.argv[2])
print(time.strftime("%Y-%m-%d %H:%M:%S"), "güncelleme", dmg.name, "->", bundle, flush=True)
info = plistlib.loads(subprocess.run(["/usr/bin/hdiutil", "attach", "-nobrowse", "-readonly", "-plist", str(dmg)],
                                     check=True, capture_output=True).stdout)
mount = next(e["mount-point"] for e in info["system-entities"] if e.get("mount-point"))
try:
    # The app in the image may have a new name (Kumanda became PanelX); it takes that name in the same folder.
    source = next(p for p in sorted(Path(mount).iterdir()) if p.suffix == ".app")
    target = bundle.with_name(source.name)
    staged = target.with_name(target.name + ".update")
    shutil.rmtree(staged, ignore_errors=True)
    subprocess.run(["/usr/bin/ditto", str(source), str(staged)], check=True)
    old = bundle.with_name(bundle.name + ".old")
    shutil.rmtree(old, ignore_errors=True)
    bundle.rename(old)
    if target.exists():
        shutil.rmtree(target)
    staged.rename(target)
    shutil.rmtree(old, ignore_errors=True)
finally:
    subprocess.run(["/usr/bin/hdiutil", "detach", "-quiet", mount])
# The new app installs its code and restarts the background service; -g keeps it in the background.
subprocess.run(["/usr/bin/open", "-g", str(target), "--args", "--no-page"], check=True)
print("tamam", flush=True)
'''
