"""Optional local Home Assistant bridge with an explicit entity allowlist."""
from concurrent.futures import ThreadPoolExecutor
import http.client
import ipaddress
import json
import re
import socket
import ssl
import threading
from urllib.parse import urlsplit

LOCAL_NETWORKS = tuple(ipaddress.ip_network(network) for network in (
    "10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16", "127.0.0.0/8",
    "::1/128", "fc00::/7", "fe80::/10",
))
ENTITY = re.compile(r"(light|switch|input_boolean|sensor|binary_sensor)\.[a-z0-9_]{1,80}\Z")
CONTROLS = {"light", "switch", "input_boolean"}


def local_address(address):
    ip = ipaddress.ip_address(address)
    if isinstance(ip, ipaddress.IPv6Address) and ip.ipv4_mapped:
        ip = ip.ipv4_mapped
    return any(ip in network for network in LOCAL_NETWORKS)


def local_socket(host, port, timeout):
    for family, kind, protocol, _, address in socket.getaddrinfo(host, port, type=socket.SOCK_STREAM):
        if not local_address(address[0]):
            continue
        connection = socket.socket(family, kind, protocol)
        try:
            connection.settimeout(timeout)
            connection.connect(address)
            return connection
        except OSError:
            connection.close()
    raise OSError("Home Assistant yerel ağda erişilebilir değil.")


class LocalConnection(http.client.HTTPConnection):
    def __init__(self, host, port, context):
        super().__init__(host, port=port, timeout=3)
        self.context = context

    def connect(self):
        connection = local_socket(self.host, self.port, self.timeout)
        if self.context is None:
            self.sock = connection
        else:
            try:
                self.sock = self.context.wrap_socket(connection, server_hostname=self.host)
            except BaseException:
                connection.close()
                raise


class HomeAssistant:
    def __init__(self, config):
        try:
            base = urlsplit(config["url"])
            hostname = base.hostname
            port = base.port
            allowed = local_address(hostname) if hostname and not hostname.endswith(".local") else bool(hostname)
        except (KeyError, TypeError, AttributeError, ValueError):
            raise ValueError("Home Assistant için yerel bir HTTP(S) adresi gerekli.") from None
        if (not allowed or base.scheme not in ("http", "https") or base.username is not None
                or base.path not in ("", "/") or base.query or base.fragment or port == 0
                or not re.fullmatch(r"[a-z0-9.:%-]+", hostname)):
            raise ValueError("Home Assistant için yerel bir HTTP(S) adresi gerekli.")
        token = config.get("token")
        if not isinstance(token, str) or not re.fullmatch(r"[A-Za-z0-9_.~-]{16,2048}", token):
            raise ValueError("Geçerli bir Home Assistant erişim anahtarı gerekli.")
        entries = config.get("entities")
        if not isinstance(entries, dict) or not 1 <= len(entries) <= 12:
            raise ValueError("Home Assistant için bir ile on iki arası cihaz belirt.")
        self.entities = {}
        for ident, entry in entries.items():
            if not isinstance(ident, str) or not ENTITY.fullmatch(ident) or not isinstance(entry, dict):
                raise ValueError("Home Assistant cihaz kimliği veya ayarları geçersiz.")
            title = entry.get("title", ident)
            if not isinstance(title, str) or not 1 <= len(title.strip()) <= 64 or not title.isprintable():
                raise ValueError("Home Assistant cihaz başlığı geçersiz.")
            domain = ident.split(".", 1)[0]
            control = entry.get("control", False)
            if type(control) is not bool or (control and domain not in CONTROLS):
                raise ValueError("Bu cihaz için açma ve kapama desteği yok.")
            self.entities[ident] = {"id": ident, "title": title.strip(), "control": control}
        self.host = hostname
        self.port = port or (443 if base.scheme == "https" else 80)
        self.tls = ssl.create_default_context() if base.scheme == "https" else None
        self.token = token
        self.stop = threading.Event()
        self.snapshot = [{**entity, "state": None, "unit": ""} for entity in self.entities.values()]
        self.thread = threading.Thread(target=self.poll, name="yerel-home-assistant", daemon=True)

    def request(self, path, body=None):
        connection = LocalConnection(self.host, self.port, self.tls)
        headers = {"Authorization": "Bearer " + self.token, "Accept": "application/json"}
        if body is not None:
            headers["Content-Type"] = "application/json"
        try:
            connection.request("GET" if body is None else "POST", path,
                               None if body is None else json.dumps(body), headers)
            reply = connection.getresponse()
            if not 200 <= reply.status < 300:
                raise OSError("Home Assistant isteği başarısız oldu.")
            if body is None:
                data = reply.read(65537)
                if len(data) > 65536:
                    raise OSError("Home Assistant yanıtı çok büyük.")
                return json.loads(data)
        finally:
            connection.close()

    def read(self, entity):
        try:
            report = self.request("/api/states/" + entity["id"])
            state = report.get("state")
            attributes = report.get("attributes")
            unit = attributes.get("unit_of_measurement") if isinstance(attributes, dict) else ""
            if isinstance(state, str) and state not in ("unavailable", "unknown"):
                return {**entity, "state": state[:100], "unit": unit[:16] if isinstance(unit, str) else ""}
        except (OSError, ValueError, AttributeError, http.client.HTTPException):
            pass
        return {**entity, "state": None, "unit": ""}

    def poll(self):
        with ThreadPoolExecutor(max_workers=4) as pool:
            while not self.stop.is_set():
                self.snapshot = list(pool.map(self.read, self.entities.values()))
                self.stop.wait(8)

    def control(self, entity, enabled):
        if not isinstance(entity, str) or type(enabled) is not bool or not self.entities.get(entity, {}).get("control"):
            return None
        domain = entity.split(".", 1)[0]
        action = "turn_on" if enabled else "turn_off"
        try:
            self.request(f"/api/services/{domain}/{action}", {"entity_id": entity})
            return True
        except (OSError, ValueError, http.client.HTTPException):
            return False

    def __enter__(self):
        self.thread.start()
        return self

    def __exit__(self, *_):
        self.stop.set()
        self.thread.join()
