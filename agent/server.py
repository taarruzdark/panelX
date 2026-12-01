"""Local HTTP agent and loopback-only management service."""
import argparse
from contextlib import ExitStack
import hashlib
import hmac
import ipaddress
import json
import os
import platform
import secrets
import socket
import ssl
import subprocess
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, quote, unquote, urlsplit

from ai_bridge import Bridge
from ai_sessions import AiSessions
import audio
import demo
import desktop_actions
import pairing_qr
import webhooks
from home_assistant import HomeAssistant
from metrics import Metrics
from touchbar import TouchBar
from extras import Extras
from permissions import Permissions
from updater import Updater
from nowplaying import NowPlaying
from weather import Weather
from power import Power
from toggles import Toggles
from usage import Usage
from apps import Apps
from repos import Repos, valid as valid_repo
from tls_identity import first_certificate, persistent_identity
from videos import VIDEO_TYPES, VideoLibrary, send_video, valid_link

GUI = Path(__file__).resolve().parents[1] / "gui"
ICONS = frozenset(path.name for path in (GUI / "icons").glob("*.svg"))
TRANSLATIONS = {f"/i18n/{path.name}": path for path in (GUI / "i18n").glob("*.json")}
PAIR_SECONDS = 120
PAIR_ATTEMPTS = 8


def computer_name():
    if platform.system() == "Darwin":
        try:
            value = subprocess.check_output(["/usr/sbin/scutil", "--get", "ComputerName"],
                                            text=True, timeout=2, stderr=subprocess.DEVNULL).strip()
            if value:
                return value
        except (OSError, subprocess.SubprocessError):
            pass
    name = socket.gethostname()
    try:
        ipaddress.ip_address(name)
    except ValueError:
        return name or platform.system()
    return platform.system()


class Agent:
    def __init__(self, path, name=None):
        self.name = name or computer_name()
        self.shortcuts = desktop_actions.commands()
        self.ai = AiSessions()
        self.touchbar = TouchBar()
        self.extras = Extras()
        self.bridge = None
        self.permissions = Permissions()
        self.updater = None
        self.path = path
        self.lock = threading.Lock()
        self.code = ""
        self.wifi_code = ""
        self.expires = 0
        self.attempts = 0
        self.wifi_pin = None
        self.wifi_port = None
        self.last_webhook_post = {}
        if path.exists():
            self.data = json.loads(path.read_text(encoding="utf-8"))
        else:
            self.data = {"id": secrets.token_hex(16), "devices": {}}
            self.save(self.data)

    def save(self, data):
        self.path.parent.mkdir(parents=True, exist_ok=True)
        temporary = self.path.with_name(self.path.name + "." + secrets.token_hex(6))
        try:
            with os.fdopen(os.open(temporary, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600), "w") as file:
                json.dump(data, file)
            temporary.replace(self.path)
        finally:
            temporary.unlink(missing_ok=True)

    def links(self):
        with self.lock:
            return self.data.get("links", [])

    def save_link(self, title, url, kind):
        if not isinstance(title, str) or not 1 <= len(title.strip()) <= 100:
            return False
        if not valid_link(url, kind):
            return False
        with self.lock:
            links = self.data.get("links", [])
            if len(links) >= 30:
                return False
            data = {**self.data, "links": [*links, {"id": secrets.token_hex(12),
                    "title": title.strip(), "url": url, "kind": kind}]}
            self.save(data)
            self.data = data
            return True

    # ---- sending a video to the tablets ---------------------------------------------------------

    def cast(self, body):
        """Builds a play-now request from a pasted address, a saved link or a file in the video folder.

        Tablets see it in their status for two minutes and play it once. Returns the source, or None."""
        source = None
        if isinstance(body.get("url"), str):
            url = body["url"].strip()
            path = urlsplit(url).path.lower() if url else ""
            kind = "stream" if path.endswith((".mp4", ".m4v", ".mov", ".webm", ".mkv", ".m3u8", ".mpd")) else "web"
            if valid_link(url, kind):
                title = str(body.get("title") or "").strip()[:100] or url
                source = {"url": url, "kind": kind, "title": title}
        elif isinstance(body.get("link"), str):
            source = next(({"url": link["url"], "kind": link["kind"], "title": link["title"]}
                           for link in self.links() if link["id"] == body["link"]), None)
        elif isinstance(body.get("file"), str):
            found = self.library.find(body["file"])
            if found:
                source = {"path": "/v1/video/" + quote(found.name, safe=""), "title": found.name}
        if source:
            with self.lock:
                self.casting = {"id": secrets.token_hex(8), "source": source, "at": time.time()}
        return source

    def current_cast(self):
        with self.lock:
            cast = getattr(self, "casting", None)
        if not cast or time.time() - cast["at"] > 120:
            return None
        return {"id": cast["id"], "source": cast["source"], "age": int(time.time() - cast["at"])}

    def delete_link(self, key):
        with self.lock:
            links = self.data.get("links", [])
            updated = [link for link in links if link["id"] != key]
            if len(updated) == len(links):
                return False
            data = {**self.data, "links": updated}
            self.save(data)
            self.data = data
            return True

    def list_shortcuts(self, enabled_only=False):
        with self.lock:
            enabled = self.data.get("shortcuts", [])
            return [{"id": key, "title": desktop_actions.LABELS[key], "enabled": key in enabled}
                    for key in self.shortcuts if not enabled_only or key in enabled]

    def set_shortcut(self, key, enabled):
        if not isinstance(key, str) or key not in self.shortcuts or type(enabled) is not bool:
            return False
        with self.lock:
            selected = set(self.data.get("shortcuts", []))
            if enabled:
                selected.add(key)
            else:
                selected.discard(key)
            data = {**self.data, "shortcuts": sorted(selected)}
            self.save(data)
            self.data = data
        return True

    def repo_folders(self):
        with self.lock:
            return list(self.data.get("repos", []))

    def set_repo(self, path, add):
        """Adds or removes a Git repository folder for the tablet's repositories widget."""
        folder = valid_repo(path) if add else None
        if add and not folder:
            return False
        with self.lock:
            folders = [p for p in self.data.get("repos", []) if p != (str(folder) if add else path)]
            if add:
                folders = (folders + [str(folder)])[:12]
            data = {**self.data, "repos": folders}
            self.save(data)
            self.data = data
        return True

    def run_shortcut(self, key):
        with self.lock:
            if not isinstance(key, str) or key not in self.data.get("shortcuts", []):
                return None
            command = self.shortcuts.get(key)
        return desktop_actions.launch(command) if command else None

    def webhook_cards(self):
        with self.lock:
            return webhooks.public_cards(self.data.get("webhooks", {}))

    def create_webhook(self, title, unit):
        title = webhooks.text(title, 64, required=True)
        unit = webhooks.text(unit, 16)
        if title is None or unit is None:
            return None
        with self.lock:
            cards = self.data.get("webhooks", {})
            if len(cards) >= webhooks.MAX_SOURCES:
                return None
            ident = secrets.token_hex(12)
            secret = secrets.token_urlsafe(32)
            item = {"title": title, "unit": unit, "value": None, "updatedAt": None,
                    "hash": hashlib.sha256(secret.encode()).hexdigest()}
            data = {**self.data, "webhooks": {**cards, ident: item}}
            self.save(data)
            self.data = data
            return {"id": ident, "path": f"/v1/webhook/{ident}", "key": secret}

    def delete_webhook(self, ident):
        with self.lock:
            cards = self.data.get("webhooks", {})
            if ident not in cards:
                return False
            data = {**self.data, "webhooks": {key: item for key, item in cards.items() if key != ident}}
            self.save(data)
            self.data = data
            self.last_webhook_post.pop(ident, None)
            return True

    def receive_webhook(self, ident, authorization, payload):
        with self.lock:
            cards = self.data.get("webhooks", {})
            entry = cards.get(ident)
            if entry is None or not authorization.startswith("Bearer "):
                return 401
            digest = hashlib.sha256(authorization[7:].encode()).hexdigest()
            if not hmac.compare_digest(digest, entry["hash"]):
                return 401
            value = webhooks.card_value(payload.get("value"))
            if value is None:
                return 400
            now = time.monotonic()
            previous = self.last_webhook_post.get(ident)
            if previous is not None and now - previous < webhooks.MIN_POST_INTERVAL:
                return 429
            updated = {**entry, "value": value, "updatedAt": round(time.time() * 1000)}
            data = {**self.data, "webhooks": {**cards, ident: updated}}
            self.save(data)
            self.data = data
            self.last_webhook_post[ident] = now
            return 200

    def home_status(self):
        return self.home.snapshot if self.home is not None else []

    def identify(self):
        return {"id": self.data["id"], "name": self.name,
                "platform": platform.system(), "version": 1}

    def list_devices(self):
        with self.lock:
            return [{"id": key, "name": value["name"]}
                    for key, value in self.data["devices"].items()]

    def create_code(self):
        with self.lock:
            self.code = f"{secrets.randbelow(100_000_000):08d}"
            self.expires = time.monotonic() + PAIR_SECONDS
            self.attempts = PAIR_ATTEMPTS
            result = {"code": self.code, "seconds": PAIR_SECONDS}
            self.wifi_code = ""
            if self.wifi_pin and self.wifi_port:
                self.wifi_code = secrets.token_urlsafe(18)
                result["wifiKey"] = self.wifi_key()
                if pairing_qr.qrcode is not None:
                    result["qrId"] = self.qr_id()
            return result

    def wifi_key(self):
        return f"yp1.{self.data['id']}.{self.wifi_port}.{self.wifi_pin}.{self.wifi_code}"

    def qr_id(self):
        return hashlib.sha256(self.wifi_code.encode()).hexdigest()[:24]

    def pairing_image(self, identifier):
        if pairing_qr.qrcode is None or not identifier.isascii():
            return None
        with self.lock:
            if (not self.wifi_code or self.attempts == 0 or time.monotonic() >= self.expires
                    or not hmac.compare_digest(identifier, self.qr_id())):
                return None
            payload = self.wifi_key()
        return pairing_qr.render(payload)

    def pair(self, body, wireless=False):
        code, name = body.get("code"), body.get("name")
        if not isinstance(code, str) or not code.isascii() or len(code) != (24 if wireless else 8):
            return None
        if not isinstance(name, str) or not 1 <= len(name.strip()) <= 64:
            return None
        with self.lock:
            if self.attempts == 0 or time.monotonic() >= self.expires:
                return None
            self.attempts -= 1
            expected = self.wifi_code if wireless else self.code
            if not hmac.compare_digest(code, expected):
                return None
            token, key = secrets.token_urlsafe(32), secrets.token_hex(16)
            entry = {"name": name.strip(), "hash": hashlib.sha256(token.encode()).hexdigest()}
            data = {**self.data, "devices": {**self.data["devices"], key: entry}}
            self.save(data)
            self.data = data
            self.attempts = 0
            return {"agent": self.identify(), "deviceId": key, "token": token,
                    "wifiPin": self.wifi_pin, "wifiPort": self.wifi_port}

    def revoke(self, key):
        with self.lock:
            devices = {ident: entry for ident, entry in self.data["devices"].items() if ident != key}
            if len(devices) == len(self.data["devices"]):
                return False
            data = {**self.data, "devices": devices}
            self.save(data)
            self.data = data
            return True

    def authorized(self, authorization):
        prefix = "Bearer "
        if not authorization.startswith(prefix):
            return False
        digest = hashlib.sha256(authorization[len(prefix):].encode()).hexdigest()
        with self.lock:
            return any(hmac.compare_digest(digest, item["hash"])
                       for item in self.data["devices"].values())


class Handler(BaseHTTPRequestHandler):
    def setup(self):
        self.request.settimeout(8)
        super().setup()

    def log_message(self, *_):
        pass

    @property
    def agent(self):
        return self.server.agent

    def send_bytes(self, content, kind, status=200):
        self.send_response(status)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(len(content)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Referrer-Policy", "no-referrer")
        self.send_header("Content-Security-Policy",
                         "default-src 'none'; style-src 'self'; script-src 'self'; "
                         "img-src 'self'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'")
        self.end_headers()
        self.wfile.write(content)

    def respond(self, body, status=200):
        self.send_bytes(json.dumps(body).encode(), "application/json; charset=utf-8", status)

    def admin_host(self):
        return self.headers.get("Host") == f"127.0.0.1:{self.server.server_port}"

    def do_GET(self):
        if self.server.admin:
            if not self.admin_host():
                return self.respond({"error": "Geçersiz yönetim adresi."}, 403)
            if self.path.startswith("/api/pair-qr/"):
                image = self.agent.pairing_image(self.path.removeprefix("/api/pair-qr/"))
                if image:
                    return self.send_bytes(image, "image/svg+xml")
                return self.respond({"error": "QR kodunun süresi doldu."}, 404)
            if self.path == "/api/permissions":
                return self.respond({"permissions": self.agent.permissions.status()})
            if self.path == "/api/update":
                return self.respond(self.agent.updater.public())
            if self.path == "/api/repos":
                return self.respond({"folders": self.agent.repo_folders(), **(self.agent.repos.refresh() or {})})
            if self.path == "/api/admin":
                return self.respond({"agent": self.agent.identify(), "devices": self.agent.list_devices(),
                                     "transport": self.server.transport, "links": self.agent.links(),
                                     "videos": self.agent.library.items(), "metrics": self.agent.metrics.snapshot,
                                     "shortcuts": self.agent.list_shortcuts(), "desktopAudio": bool(audio.backend()[0]),
                                     "webhooks": self.agent.webhook_cards(), "home": self.agent.home_status(),
                                     "claudeHook": {"installed": self.agent.bridge.installed(),
                                                    "current": self.agent.bridge.current()}})
            assets = {"/": ("index.html", "text/html"), "/app.css": ("app.css", "text/css"),
                      "/app.js": ("app.js", "text/javascript")}
            if self.path in TRANSLATIONS:
                return self.send_bytes(TRANSLATIONS[self.path].read_bytes(), "application/json; charset=utf-8")
            if self.path.startswith("/icons/") and self.path[7:] in ICONS:
                return self.send_bytes((GUI / "icons" / self.path[7:]).read_bytes(), "image/svg+xml")
            if self.path in assets:
                filename, kind = assets[self.path]
                return self.send_bytes((GUI / filename).read_bytes(), kind + "; charset=utf-8")
        else:
            if self.client_address[0] not in ("127.0.0.1", "::1"):
                self.agent.permissions.note_wifi_client()  # proves macOS lets the agent use the local network
            if self.path == "/v1/identify":
                return self.respond(self.agent.identify())
            if self.path == "/v1/update/apk":
                if not self.agent.authorized(self.headers.get("Authorization", "")):
                    return self.respond({"error": "Eşleşme gerekli."}, 401)
                apk = self.agent.updater.apk_file if self.agent.updater.tablet_update() else None
                if not apk:
                    return self.respond({"error": "Bulunamadı."}, 404)
                return self.send_bytes(apk.read_bytes(), "application/vnd.android.package-archive")
            if self.path.startswith("/v1/weather"):
                if not self.agent.authorized(self.headers.get("Authorization", "")):
                    return self.respond({"error": "Eşleşme gerekli."}, 401)
                url = urlsplit(self.path)
                query = {key: values[0] for key, values in parse_qs(url.query).items()}
                if url.path == "/v1/weather/search":
                    places = self.agent.weather.search(query.get("q"), query.get("lang", "en"))
                    if places is None:
                        return self.respond({"error": "Hava durumu servisine ulaşılamadı."}, 503)
                    return self.respond({"places": places})
                if url.path == "/v1/weather/air":
                    try:
                        air = self.agent.weather.air(query.get("lat"), query.get("lon"))
                    except ValueError as error:
                        return self.respond({"error": str(error)}, 400)
                    if air is None:
                        return self.respond({"error": "Hava durumu servisine ulaşılamadı."}, 503)
                    return self.respond(air)
                if url.path != "/v1/weather":
                    return self.respond({"error": "Bulunamadı."}, 404)
                try:
                    forecast = self.agent.weather.forecast(query.get("lat"), query.get("lon"), query.get("unit", "c"))
                except ValueError as error:
                    return self.respond({"error": str(error)}, 400)
                if forecast is None:
                    return self.respond({"error": "Hava durumu servisine ulaşılamadı."}, 503)
                return self.respond(forecast)
            if self.path.startswith("/v1/apps/icon/"):
                if not self.agent.authorized(self.headers.get("Authorization", "")):
                    return self.respond({"error": "Eşleşme gerekli."}, 401)
                icon = demo.app_icon(self.path.removeprefix("/v1/apps/icon/")) if demo.ENABLED \
                    else self.agent.apps.icon(self.path.removeprefix("/v1/apps/icon/"))
                return self.send_bytes(icon, "image/png") if icon else self.respond({"error": "Bulunamadı."}, 404)
            if self.path.startswith("/v1/media/art/"):
                if not self.agent.authorized(self.headers.get("Authorization", "")):
                    return self.respond({"error": "Eşleşme gerekli."}, 401)
                art_id = self.path.removeprefix("/v1/media/art/")
                art = demo.artwork(art_id) if demo.ENABLED else self.agent.nowplaying.artwork(art_id)
                if not art:
                    return self.respond({"error": "Bulunamadı."}, 404)
                return self.send_bytes(*art)
            if self.path in ("/v1/status", "/v1/videos") or self.path.startswith("/v1/video/"):
                if not self.agent.authorized(self.headers.get("Authorization", "")):
                    return self.respond({"error": "Eşleşme gerekli."}, 401)
                if self.path == "/v1/status":
                    status = {"agent": self.agent.identify(), "cpuCount": os.cpu_count() or 1,
                              "desktopAudio": bool(audio.backend()[0]),
                              "metrics": self.agent.metrics.snapshot,
                              "shortcuts": self.agent.list_shortcuts(enabled_only=True),
                              "webhooks": self.agent.webhook_cards(), "home": self.agent.home_status(),
                              "ai": {**self.agent.ai.snapshot(), "requests": self.agent.bridge.public()},
                              "touchbar": self.agent.touchbar.status(),
                              "extras": self.agent.extras.snapshot(),
                              "nowPlaying": self.agent.nowplaying.snapshot(),
                              "battery": self.agent.power.snapshot(),
                              "toggles": self.agent.toggles.snapshot(),
                              "usage": self.agent.usage.snapshot(),
                              "apps": self.agent.apps.snapshot(),
                              "repos": self.agent.repos.snapshot(),
                              "cast": self.agent.current_cast(),
                              "update": self.agent.updater.tablet_update()}
                    return self.respond(demo.apply(status) if demo.ENABLED else status)
                if self.path == "/v1/videos":
                    return self.respond({"files": self.agent.library.items(), "links": self.agent.links()})
                path = self.agent.library.find(unquote(self.path[len("/v1/video/"):]))
                if path:
                    try:
                        return send_video(self, path)
                    except FileNotFoundError:
                        return self.respond({"error": "Video bulunamadı."}, 404)
                    except (BrokenPipeError, ConnectionResetError, TimeoutError):
                        return
        self.respond({"error": "Bulunamadı."}, 404)

    def hook(self):
        """Loopback calls from the Claude Code hook script, authenticated with the hook secret."""
        if not self.admin_host() or not self.agent.bridge.authorized(self.headers.get("X-Yerel-Hook")):
            return self.respond({"error": "Yetkisiz."}, 403)
        try:
            size = int(self.headers["Content-Length"] or 0)
            if not 0 < size <= 16384:
                raise ValueError
            body = json.loads(self.rfile.read(size))
            if not isinstance(body, dict):
                raise ValueError
        except (ValueError, TypeError, UnicodeError):
            return self.respond({"error": "Geçersiz istek."}, 400)
        bridge = self.agent.bridge
        if self.path == "/hook/request":
            ident = bridge.create(body)
            return self.respond({"id": ident} if ident else {"error": "Geçersiz istek."}, 200 if ident else 400)
        if self.path == "/hook/wait" and isinstance(body.get("id"), str):
            wait = body.get("wait", 4)
            return self.respond(bridge.wait(body["id"], wait if isinstance(wait, (int, float)) else 4))
        if self.path == "/hook/cancel":
            ident, session, kind = body.get("id"), body.get("session"), body.get("kind")
            if isinstance(ident, str) or (isinstance(session, str) and session):
                bridge.cancel(ident if isinstance(ident, str) else None,
                              session if isinstance(session, str) else None, kind if isinstance(kind, str) else None)
                return self.respond({"cancelled": True})
        return self.respond({"error": "Bulunamadı."}, 404)

    def upload_video(self):
        """Saves a video picked on the management page into the video folder, then sends it to the tablets."""
        root = self.agent.library.root
        name = Path(unquote(parse_qs(urlsplit(self.path).query).get("name", [""])[0])).name
        stem, suffix = Path(name).stem, Path(name).suffix.lower()
        if not root or suffix not in VIDEO_TYPES:
            return self.respond({"error": "Bu dosya türü desteklenmiyor."}, 400)
        try:
            size = int(self.headers.get("Content-Length") or 0)
        except ValueError:
            size = 0
        if not 0 < size <= 16 * 1024 ** 3:
            return self.respond({"error": "Dosya boş ya da çok büyük."}, 400)
        clean = "".join(ch for ch in stem if ch.isalnum() or ch in " ._-()").strip()[:80] or "video"
        target = root / f"{clean}{suffix}"
        counter = 2
        while target.exists():
            target = root / f"{clean} {counter}{suffix}"
            counter += 1
        part = target.with_name(target.name + ".part")
        left = size
        try:
            with open(part, "wb") as stream:
                while left > 0:
                    chunk = self.rfile.read(min(1 << 20, left))
                    if not chunk:
                        raise OSError("bağlantı kesildi")
                    stream.write(chunk)
                    left -= len(chunk)
            part.replace(target)
        except OSError:
            part.unlink(missing_ok=True)
            return self.respond({"error": "Dosya kaydedilemedi."}, 500)
        source = self.agent.cast({"file": target.name})
        return self.respond({"saved": target.name, "sent": source})

    def do_POST(self):
        if self.server.admin and self.path.startswith("/hook/"):
            return self.hook()
        if self.server.admin and (not self.admin_host()
                                  or self.headers.get("Origin") != f"http://{self.headers.get('Host')}"):
            return self.respond({"error": "Yerel yönetim arayüzünü kullan."}, 403)
        if self.server.admin and self.path.startswith("/api/video-upload"):
            return self.upload_video()
        try:
            if self.headers.get("Content-Type") != "application/json":
                raise ValueError
            size = int(self.headers["Content-Length"] or 0)
            if not 0 < size <= 4096:
                raise ValueError
            body = json.loads(self.rfile.read(size))
            if not isinstance(body, dict):
                raise ValueError
        except (ValueError, UnicodeError):
            return self.respond({"error": "Geçersiz istek."}, 400)
        if self.server.admin:
            if self.path == "/api/code":
                return self.respond(self.agent.create_code())
            if self.path == "/api/update":
                action = body.get("action")
                if action == "check":
                    threading.Thread(target=self.agent.updater.check, daemon=True).start()
                elif action == "install":
                    self.agent.updater.install()
                elif action == "settings":
                    self.agent.updater.configure(body.get("check"), body.get("install"))
                else:
                    return self.respond({"error": "Geçersiz istek."}, 400)
                return self.respond(self.agent.updater.public())
            if self.path == "/api/permissions" and isinstance(body.get("id"), str):
                done = self.agent.permissions.request(body["id"])
                return self.respond({"requested": done, "permissions": self.agent.permissions.status()}, 200 if done else 400)
            if self.path == "/api/claude-hook" and isinstance(body.get("enabled"), bool):
                done, message = self.agent.bridge.install(body["enabled"])
                return self.respond({"installed": self.agent.bridge.installed(), "message": message}, 200 if done else 500)
            if self.path == "/api/webhook":
                created = self.agent.create_webhook(body.get("title"), body.get("unit", ""))
                return self.respond(created or {"error": "Kart oluşturulamadı."}, 201 if created else 400)
            if self.path == "/api/delete-webhook" and isinstance(body.get("id"), str):
                return self.respond({"deleted": self.agent.delete_webhook(body["id"])})
            if self.path == "/api/repos" and isinstance(body.get("path"), str):
                if not self.agent.set_repo(body["path"].strip(), body.get("action") != "remove"):
                    return self.respond({"error": "Bu klasör ev klasörünün içinde bir Git deposu değil."}, 400)
                return self.respond({"folders": self.agent.repo_folders(), **(self.agent.repos.refresh() or {})})
            if self.path == "/api/shortcut":
                updated = self.agent.set_shortcut(body.get("id"), body.get("enabled"))
                return self.respond({"updated": updated}, 200 if updated else 400)
            if self.path == "/api/cast":
                source = self.agent.cast(body)
                if not source:
                    return self.respond({"error": "Bu adres oynatılamıyor. https:// ile başlayan bir video, YouTube ya da oynatma listesi adresi gir."}, 400)
                return self.respond({"sent": source})
            if self.path == "/api/video-link":
                saved = self.agent.save_link(body.get("title"), body.get("url"), body.get("kind", "web"))
                return self.respond({"saved": saved}, 201 if saved else 400)
            if self.path == "/api/delete-video-link" and isinstance(body.get("id"), str):
                return self.respond({"deleted": self.agent.delete_link(body["id"])})
            if self.path == "/api/revoke" and isinstance(body.get("deviceId"), str):
                return self.respond({"revoked": self.agent.revoke(body["deviceId"])})
        elif self.path.startswith("/v1/webhook/"):
            ident = self.path.removeprefix("/v1/webhook/")
            status = self.agent.receive_webhook(ident, self.headers.get("Authorization", ""), body)
            return self.respond({"accepted": status == 200}, status)
        elif self.path == "/v1/shortcut":
            if not self.agent.authorized(self.headers.get("Authorization", "")):
                return self.respond({"error": "Eşleşme gerekli."}, 401)
            launched = self.agent.run_shortcut(body.get("id"))
            if launched is None:
                return self.respond({"error": "Kısayol etkin değil."}, 404)
            return self.respond({"launched": launched}, 200 if launched else 503)
        elif self.path == "/v1/home":
            if not self.agent.authorized(self.headers.get("Authorization", "")):
                return self.respond({"error": "Eşleşme gerekli."}, 401)
            done = (self.agent.home.control(body.get("id"), body.get("enabled"))
                    if self.agent.home is not None else None)
            if done is None:
                return self.respond({"error": "Bu cihaz için işlem etkin değil."}, 404)
            return self.respond({"applied": done}, 200 if done else 503)
        elif self.path == "/v1/ai/answer":
            if not self.agent.authorized(self.headers.get("Authorization", "")):
                return self.respond({"error": "Eşleşme gerekli."}, 401)
            ident = body.get("id")
            if not isinstance(ident, str) or not self.agent.bridge.answer(ident, body):
                return self.respond({"error": "Bu soru artık açık değil.", "message": "Bu soru artık açık değil."}, 409)
            return self.respond({"answered": True})
        elif self.path == "/v1/touchbar":
            if not self.agent.authorized(self.headers.get("Authorization", "")):
                return self.respond({"error": "Eşleşme gerekli."}, 401)
            bundle, ident = body.get("bundle"), body.get("key")
            if not isinstance(bundle, str) or not isinstance(ident, str) or len(bundle) > 200 or len(ident) > 40:
                return self.respond({"error": "Geçersiz tuş."}, 400)
            done, message = self.agent.touchbar.press(bundle, ident)
            return self.respond({"applied": done, "message": message}, 200 if done else 409)
        elif self.path == "/v1/audio":
            if not self.agent.authorized(self.headers.get("Authorization", "")):
                return self.respond({"error": "Eşleşme gerekli."}, 401)
            action = body.get("action")
            if action == "set":
                done = audio.set_level(body.get("level"))
                return self.respond({"applied": done}, 200 if done else 400)
            if not isinstance(action, str) or action not in audio.ACTIONS:
                return self.respond({"error": "Geçersiz ses işlemi."}, 400)
            done = audio.execute(action)
            return self.respond({"applied": done}, 200 if done else 503)
        elif self.path == "/v1/apps":
            if not self.agent.authorized(self.headers.get("Authorization", "")):
                return self.respond({"error": "Eşleşme gerekli."}, 401)
            bundle = body.get("bundle")
            if demo.ENABLED and isinstance(bundle, str):
                demo.FRONT["bundle"] = bundle
            done = (demo.ENABLED and isinstance(bundle, str)) or \
                (isinstance(bundle, str) and len(bundle) < 200 and self.agent.apps.activate(bundle))
            return self.respond({"applied": True} if done else {"error": "Uygulama öne getirilemedi."}, 200 if done else 409)
        elif self.path == "/v1/toggle":
            if not self.agent.authorized(self.headers.get("Authorization", "")):
                return self.respond({"error": "Eşleşme gerekli."}, 401)
            item = body.get("id")
            if demo.ENABLED:
                return self.respond({"applied": demo.toggle(item)})
            done = self.agent.toggles.run(item) if isinstance(item, str) else False
            return self.respond({"applied": done} if done else {"error": "Değiştirilemedi."}, 200 if done else 409)
        elif self.path == "/v1/media":
            if not self.agent.authorized(self.headers.get("Authorization", "")):
                return self.respond({"error": "Eşleşme gerekli."}, 401)
            action = body.get("action")
            if demo.ENABLED:
                return self.respond({"applied": demo.media(action, body.get("position"))})
            done = self.agent.nowplaying.control(action, body.get("position"))
            return self.respond({"applied": done} if done else {"error": "Çalan bir şey yok."}, 200 if done else 409)
        elif self.path == "/v1/pair":
            result = self.agent.pair(body, self.server.wireless)
            if result:
                return self.respond(result, 201)
            return self.respond({"error": "Kod geçersiz, kullanılmış veya süresi dolmuş."}, 403)
        self.respond({"error": "Bulunamadı."}, 404)


def build_server(address, agent, admin, wireless=False):
    server = ThreadingHTTPServer(address, Handler)
    server.agent = agent
    server.admin = admin
    server.wireless = wireless
    return server


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--admin-port", type=int, default=8766)
    parser.add_argument("--port", type=int, default=8767)
    parser.add_argument("--wifi", action="store_true", help="Yerel Wi-Fi ve kalıcı TLS kimliğini aç")
    parser.add_argument("--wifi-port", type=int, default=8768)
    parser.add_argument("--cert", type=Path, help="Wi-Fi TLS sertifikası (PEM)")
    parser.add_argument("--key", type=Path, help="Wi-Fi TLS özel anahtarı (PEM)")
    parser.add_argument("--state", type=Path, default=Path.home() / ".yerel-panel" / "agent.json")
    parser.add_argument("--name", help="Panelde gösterilecek bilgisayar adı")
    parser.add_argument("--home-assistant", type=Path, help="İsteğe bağlı yerel Home Assistant JSON ayarı")
    parser.add_argument("--videos", type=Path, help="Tabletlere açılacak video dizini")
    args = parser.parse_args()
    if args.videos and not args.videos.is_dir():
        parser.error("--videos mevcut bir dizin olmalı")
    if bool(args.cert) != bool(args.key):
        parser.error("--cert ve --key birlikte verilmeli")
    if args.wifi or args.cert:
        try:
            from discovery import Discovery, hostname
        except ImportError:
            parser.error("Wi-Fi için: python -m pip install -r agent/requirements-wifi.txt")
    agent = Agent(args.state, args.name)
    if args.wifi and not args.cert:
        identity = args.state.with_name(args.state.name + ".tls.pem")
        try:
            args.cert = args.key = persistent_identity(identity, hostname(agent.identify()["id"]))
        except ImportError:
            parser.error("TLS kimliği için: python -m pip install -r agent/requirements-wifi.txt")
    agent.library = VideoLibrary(args.videos)
    agent.home = None
    if args.home_assistant:
        try:
            config = json.loads(args.home_assistant.read_text(encoding="utf-8"))
            if not isinstance(config, dict):
                raise ValueError("Home Assistant ayarı bir JSON nesnesi olmalı.")
            agent.home = HomeAssistant(config)
        except (OSError, ValueError) as error:
            parser.error(f"Home Assistant ayarı okunamadı: {error}")
    with ExitStack() as stack:
        agent.metrics = stack.enter_context(Metrics(agent.path.parent))
        if agent.home is not None:
            stack.enter_context(agent.home)
        usb = stack.enter_context(build_server(("127.0.0.1", args.port), agent, False))
        admin = stack.enter_context(build_server(("127.0.0.1", args.admin_port), agent, True))
        agent.bridge = Bridge(agent.path.parent, admin.server_port)
        agent.updater = Updater(agent.path.parent)
        agent.nowplaying = NowPlaying(agent.path.parent)
        agent.weather = Weather()
        agent.power = Power()
        agent.toggles = Toggles()
        agent.usage = Usage()
        agent.apps = Apps(agent.path.parent)
        agent.repos = Repos(agent.repo_folders)
        agent.updater.start()
        if agent.bridge.installed():
            agent.bridge.write_config()  # keep the hook pointed at this run's port
        listeners = [usb]
        admin.transport = {"usbPort": usb.server_port, "wifiPort": None}
        if args.cert:
            context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
            context.minimum_version = ssl.TLSVersion.TLSv1_2
            context.load_cert_chain(args.cert, args.key)
            der = ssl.PEM_cert_to_DER_cert(first_certificate(args.cert.read_text(encoding="ascii")))
            agent.wifi_pin = hashlib.sha256(der).hexdigest()
            wifi = stack.enter_context(build_server(("0.0.0.0", args.wifi_port), agent, False, True))
            agent.wifi_port = wifi.server_port
            wifi.socket = context.wrap_socket(wifi.socket, server_side=True, do_handshake_on_connect=False)
            stack.enter_context(Discovery(agent.identify()["id"], wifi.server_port))
            listeners.append(wifi)
            admin.transport["wifiPort"] = wifi.server_port
            admin.transport["wifiName"] = hostname(agent.identify()["id"])
        for listener in listeners:
            threading.Thread(target=listener.serve_forever, daemon=True).start()
        print(f"Yönetim: http://127.0.0.1:{admin.server_port}", flush=True)
        try:
            admin.serve_forever()
        except KeyboardInterrupt:
            pass
        finally:
            for listener in listeners:
                listener.shutdown()


if __name__ == "__main__":
    main()
