"""Sample data for screenshots: with KUMANDA_DEMO=1 the agent shows tablets made-up sessions, quotas, a pending
question and a generic computer name instead of anything from this computer. Live readings such as CPU, memory
and volume stay real; they say nothing about the user."""
import math
import os
import struct
import time
import zlib
from pathlib import Path

ENABLED = os.environ.get("KUMANDA_DEMO") == "1"
# KUMANDA_DEMO_ASK=0 leaves out the pending question (and the banner it raises on every page).
ASK = os.environ.get("KUMANDA_DEMO_ASK", "1") != "0"
# KUMANDA_DEMO_APP names a file holding "bundle id|app name": the Touch Bar then acts as if that app were in front,
# so its keys can be shown for any app without switching apps on this Mac. Changing the file switches the keys.
APP_FILE = os.environ.get("KUMANDA_DEMO_APP")
NAME = "MacBook Pro"


def ai():
    now = int(time.time())
    return {
        "sessions": [
            {"tool": "Claude", "title": "Add dark mode to settings", "project": "weather-app",
             "state": "waiting" if ASK else "working", "detail": "permission" if ASK else "busy", "since": now - 40},
            {"tool": "Codex", "title": "Fix flaky login test", "project": "api-server", "state": "working",
             "detail": "busy", "since": now - 300},
            {"tool": "Claude", "title": "Write release notes", "project": "docs", "state": "idle",
             "detail": "", "since": now - 1800},
        ],
        "quotas": [
            {"tool": "Claude", "plan": "Max", "updatedAt": now, "source": "demo",
             "windows": [{"label": "5 saat", "usedPercent": 38.0, "resetsAt": now + 2 * 3600 + 900},
                         {"label": "Haftalık", "usedPercent": 21.0, "resetsAt": now + 4 * 86400}]},
            {"tool": "Codex", "plan": "Plus", "updatedAt": now, "source": "demo",
             "windows": [{"label": "5 saat", "usedPercent": 64.0, "resetsAt": now + 3600 + 1200},
                         {"label": "Haftalık", "usedPercent": 47.0, "resetsAt": now + 2 * 86400}]},
        ],
        "waiting": 1 if ASK else 0,
        "requests": [{"id": "demo", "kind": "permission", "session": "demo", "project": "weather-app",
                      "title": "Add dark mode to settings", "tool": "Bash", "detail": "npm test -- settings",
                      "created": now - 40}] if ASK else [],
    }


TRACKS = [("Midnight Drive", "Neon Harbor", "Coastal Lights", 228, (255, 94, 98), (88, 36, 160)),
          ("Paper Planes", "Juniper Lane", "Small Weather", 196, (36, 198, 220), (81, 74, 157)),
          ("Golden Hour", "The Quiet Rooms", "Afterglow", 254, (247, 183, 51), (252, 74, 26))]
PLAYER = {"track": 0, "playing": True, "start": time.time() - 71, "paused_at": 71.0}
_ART = {}


def _png(top, bottom, size=320):
    """A soft two-colour cover with a ring, as PNG bytes, written without any image library."""
    rows = []
    for y in range(size):
        row = bytearray(b"\x00")
        for x in range(size):
            t = (x + y) / (2 * size)
            r, g, b = (int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
            d = math.hypot(x - size * 0.62, y - size * 0.38)
            if abs(d - size * 0.22) < size * 0.012:
                r, g, b = (min(255, c + 70) for c in (r, g, b))
            row += bytes((r, g, b))
        rows.append(bytes(row))
    raw = zlib.compress(b"".join(rows), 9)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xffffffff)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", raw) + chunk(b"IEND", b""))


def artwork(art_id):
    for index, track in enumerate(TRACKS):
        if art_id == f"demo{index}":
            if art_id not in _ART:
                _ART[art_id] = _png(track[4], track[5])
            return _ART[art_id], "image/png"
    return None


def _position():
    if PLAYER["playing"]:
        return time.time() - PLAYER["start"]
    return PLAYER["paused_at"]


def now_playing():
    title, artist, album, duration, _, _ = TRACKS[PLAYER["track"]]
    position = _position()
    if position >= duration:
        media("next")
        return now_playing()
    return {"app": "Music", "bundle": "com.apple.Music", "state": "playing" if PLAYER["playing"] else "paused",
            "title": title, "artist": artist, "album": album, "duration": float(duration),
            "position": round(position, 1), "at": time.time(), "art": f"demo{PLAYER['track']}"}


def media(action, position=None):
    """Lets the demo's buttons behave like a real player."""
    if action == "playpause":
        if PLAYER["playing"]:
            PLAYER["paused_at"] = _position()
        else:
            PLAYER["start"] = time.time() - PLAYER["paused_at"]
        PLAYER["playing"] = not PLAYER["playing"]
    elif action in ("next", "previous"):
        PLAYER["track"] = (PLAYER["track"] + (1 if action == "next" else -1)) % len(TRACKS)
        PLAYER["start"], PLAYER["paused_at"] = time.time(), 0.0
    elif action == "seek" and isinstance(position, (int, float)):
        PLAYER["start"], PLAYER["paused_at"] = time.time() - float(position), float(position)
    else:
        return False
    return True


TOGGLES = {"dark": True, "mic": False, "awake": False}


def toggle(item):
    if item in TOGGLES:
        TOGGLES[item] = not TOGGLES[item]
        return True
    return item in ("display", "lock")


def apply(status):
    """Replaces the personal parts of a /v1/status reply."""
    status["agent"] = {**status["agent"], "name": NAME}
    status["ai"] = ai()
    # The first three open real apps; the rest only fill the card for screenshots.
    status["shortcuts"] = [{"id": key, "title": title, "enabled": True} for key, title in (
        ("files", "Dosyalar"), ("calculator", "Hesap makinesi"), ("editor", "Metin düzenleyici"),
        ("demo-terminal", "Terminal"), ("demo-music", "Music"), ("demo-notes", "Notes"))]
    status["webhooks"] = [{"id": "demo-temp", "title": "Office temperature", "unit": "°C", "value": 22.5,
                           "updatedAt": int(time.time()) - 60}]
    extras = dict(status.get("extras") or {})
    extras["volumes"] = [{"name": "Macintosh HD", "used": 312_000_000_000, "total": 994_000_000_000}]
    extras["devices"] = []
    extras["processes"] = [{"name": name, "cpu": cpu, "memory": mb * 1_048_576} for name, cpu, mb in (
        ("Xcode", 14.2, 2310), ("Safari", 6.8, 940), ("node", 5.1, 410), ("Docker", 3.7, 1650),
        ("Music", 1.9, 220), ("Finder", 0.8, 160), ("Mail", 0.6, 310), ("Kumanda", 0.4, 60))]
    extras["docker"] = {"running": True, "containers": [
        {"name": "postgres", "image": "postgres:16", "state": "running", "status": "Up 3 hours"},
        {"name": "redis", "image": "redis:7", "state": "running", "status": "Up 3 hours"}]}
    status["extras"] = extras
    status["nowPlaying"] = now_playing()
    status["toggles"] = dict(TOGGLES)
    status["battery"] = {"present": True, "percent": 76, "charging": True, "external": True, "full": False,
                         "minutesLeft": None, "minutesToFull": 48, "watts": 38.5, "adapterWatts": 70,
                         "cycles": 142, "designCycles": 1000, "condition": "Normal", "capacity": 96}
    if APP_FILE:
        try:
            bundle, name = Path(APP_FILE).read_text(encoding="utf-8").strip().split("|", 1)
        except (OSError, ValueError):
            bundle = name = ""
        if bundle:
            from touchbar import profile_for
            profile, keys = profile_for(bundle)
            status["touchbar"] = {"app": {"name": name, "bundle": bundle}, "profile": profile,
                                  "keys": [{"id": k["id"], "title": k["title"], "icon": k["icon"]} for k in keys]}
    return status
