"""Local HTTP agent and loopback-only management service."""
import argparse
import hashlib
import hmac
import json
import os
import platform
import secrets
import socket
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

GUI = Path(__file__).resolve().parents[1] / "gui"
PAIR_SECONDS = 120
PAIR_ATTEMPTS = 8


class Agent:
    def __init__(self, path):
        self.path = path
        self.lock = threading.Lock()
        self.code = ""
        self.expires = 0
        self.attempts = 0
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

    def identify(self):
        return {"id": self.data["id"], "name": socket.gethostname(),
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
            return {"code": self.code, "seconds": PAIR_SECONDS}

    def pair(self, body):
        code, name = body.get("code"), body.get("name")
        if not isinstance(code, str) or not code.isascii() or len(code) != 8:
            return None
        if not isinstance(name, str) or not 1 <= len(name.strip()) <= 64:
            return None
        with self.lock:
            if self.attempts == 0 or time.monotonic() >= self.expires:
                return None
            self.attempts -= 1
            if not hmac.compare_digest(code, self.code):
                return None
            token, key = secrets.token_urlsafe(32), secrets.token_hex(16)
            entry = {"name": name.strip(), "hash": hashlib.sha256(token.encode()).hexdigest()}
            data = {**self.data, "devices": {**self.data["devices"], key: entry}}
            self.save(data)
            self.data = data
            self.attempts = 0
            return {"agent": self.identify(), "deviceId": key, "token": token}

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
                         "connect-src 'self'; frame-ancestors 'none'; base-uri 'none'")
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
            if self.path == "/api/admin":
                return self.respond({"agent": self.agent.identify(), "devices": self.agent.list_devices(),
                                     "transport": self.server.transport})
            assets = {"/": ("index.html", "text/html"), "/app.css": ("app.css", "text/css"),
                      "/app.js": ("app.js", "text/javascript")}
            if self.path in assets:
                filename, kind = assets[self.path]
                return self.send_bytes((GUI / filename).read_bytes(), kind + "; charset=utf-8")
        else:
            if self.path == "/v1/identify":
                return self.respond(self.agent.identify())
            if self.path == "/v1/status":
                if not self.agent.authorized(self.headers.get("Authorization", "")):
                    return self.respond({"error": "Eşleşme gerekli."}, 401)
                return self.respond({"agent": self.agent.identify(), "cpuCount": os.cpu_count()})
        self.respond({"error": "Bulunamadı."}, 404)

    def do_POST(self):
        if self.server.admin and (not self.admin_host()
                                  or self.headers.get("Origin") != f"http://{self.headers.get('Host')}"):
            return self.respond({"error": "Yerel yönetim arayüzünü kullan."}, 403)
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
            if self.path == "/api/revoke" and isinstance(body.get("deviceId"), str):
                return self.respond({"revoked": self.agent.revoke(body["deviceId"])})
        elif self.path == "/v1/pair":
            result = self.agent.pair(body)
            if result:
                return self.respond(result, 201)
            return self.respond({"error": "Kod geçersiz, kullanılmış veya süresi dolmuş."}, 403)
        self.respond({"error": "Bulunamadı."}, 404)


def build_server(address, agent, admin):
    server = ThreadingHTTPServer(address, Handler)
    server.agent = agent
    server.admin = admin
    return server


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--admin-port", type=int, default=8766)
    parser.add_argument("--port", type=int, default=8767)
    parser.add_argument("--bind", default="127.0.0.1", choices=["127.0.0.1"])
    parser.add_argument("--state", type=Path, default=Path.home() / ".yerel-panel" / "agent.json")
    args = parser.parse_args()
    agent = Agent(args.state)
    with build_server((args.bind, args.port), agent, False) as device:
        with build_server(("127.0.0.1", args.admin_port), agent, True) as admin:
            admin.transport = {"host": args.bind, "port": device.server_port}
            threading.Thread(target=device.serve_forever, daemon=True).start()
            print(f"Yönetim: http://127.0.0.1:{admin.server_port}", flush=True)
            try:
                admin.serve_forever()
            except KeyboardInterrupt:
                pass
            finally:
                device.shutdown()


if __name__ == "__main__":
    main()
