"""Open Mac apps for the tablet's app switcher: names, bundle ids, icons and which one is in front.

The list comes from lsappinfo (the apps shown in the Dock), so no permission is needed. Bringing an app forward
uses `open -b` with a bundle id from that same list. Icons are converted once from each app's .icns to a small PNG
with sips and kept in a cache folder.
"""
import hashlib
import platform
import plistlib
import re
import subprocess
import threading
import time
from pathlib import Path

TTL, ICON_SIZE, LIMIT = 3.0, 128, 24


def _run(args, timeout=4):
    try:
        result = subprocess.run(args, capture_output=True, text=True, timeout=timeout, stdin=subprocess.DEVNULL)
    except (OSError, subprocess.SubprocessError):
        return ""
    return result.stdout


def icon_png(bundle, target):
    """Writes the app's own icon (from its .icns) as a small PNG; False when the app has none."""
    try:
        info = plistlib.loads((Path(bundle) / "Contents" / "Info.plist").read_bytes())
    except (OSError, ValueError, plistlib.InvalidFileException):
        return False
    names = [str(info.get(key) or "") for key in ("CFBundleIconFile", "CFBundleIconName")]
    resources = Path(bundle) / "Contents" / "Resources"
    for name in filter(None, names):
        source = resources / (name if name.endswith(".icns") else name + ".icns")
        if source.exists():
            _run(["/usr/bin/sips", "-s", "format", "png", "-Z", str(ICON_SIZE), str(source), "--out", str(target)], timeout=10)
            return target.exists() and target.stat().st_size > 0
    return False


def _field(text, name):
    match = re.search(rf'{name}="([^"]*)"', text)
    return match.group(1) if match else ""


class Apps:
    def __init__(self, state_dir):
        self.available = platform.system() == "Darwin"
        self.icon_dir = Path(state_dir) / "app-icons"
        self.lock = threading.Lock()
        self.cached, self.at = None, 0.0
        self.icons = {}  # icon id -> Path
        self.pending = set()

    def snapshot(self):
        if not self.available:
            return None
        with self.lock:
            if self.cached is not None and time.monotonic() - self.at < TTL:
                return self.cached
        front = _run(["/usr/bin/lsappinfo", "front"]).strip()
        apps = []
        for asn in re.findall(r"ASN:0x[0-9a-f]+-0x[0-9a-f]+", _run(["/usr/bin/lsappinfo", "visibleProcessList"]))[:LIMIT]:
            info = _run(["/usr/bin/lsappinfo", "info", "-only", "bundleid", "-only", "name", "-only", "bundlepath", asn])
            name = re.match(r'\s*"([^"]*)"', info)
            bundle, path = _field(info, "bundleID"), _field(info, "bundle path")
            if not bundle or not name:
                continue
            icon = hashlib.sha256(bundle.encode()).hexdigest()[:16]
            self._icon(icon, path)
            apps.append({"name": name.group(1).replace("_", " "), "bundle": bundle, "front": asn + ":" == front or front.startswith(asn),
                         "icon": icon if icon in self.icons else None})
        data = {"apps": apps}
        with self.lock:
            self.cached, self.at = data, time.monotonic()
        return data

    def _icon(self, icon, path):
        if icon in self.icons or icon in self.pending or not path.endswith(".app"):
            return
        self.pending.add(icon)
        threading.Thread(target=self._make_icon, args=(icon, Path(path)), daemon=True).start()

    def _make_icon(self, icon, bundle):
        try:
            self.icon_dir.mkdir(parents=True, exist_ok=True)
            target = self.icon_dir / f"{icon}.png"
            if icon_png(bundle, target):
                with self.lock:
                    self.icons[icon] = target
                    self.cached = None
        except (OSError, ValueError, plistlib.InvalidFileException):
            pass
        finally:
            self.pending.discard(icon)

    def icon(self, icon):
        with self.lock:
            path = self.icons.get(icon)
        try:
            return path.read_bytes() if path else None
        except OSError:
            return None

    def activate(self, bundle):
        """Brings an app from the current list forward."""
        current = self.snapshot() or {}
        if bundle not in {app["bundle"] for app in current.get("apps", [])}:
            return False
        done = subprocess.run(["/usr/bin/open", "-b", bundle], capture_output=True, timeout=5).returncode == 0
        with self.lock:
            self.cached = None
        return done
