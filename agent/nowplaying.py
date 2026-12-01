"""What Music or Spotify is playing on this Mac, with cover art and basic transport controls.

macOS keeps its system-wide "now playing" information for Apple-signed apps, so this module asks the two players
that publish their own AppleScript dictionaries. Each app is only asked while it is already running (checked with
lsappinfo), so nothing is launched. The first request makes macOS ask once whether Kumanda may control the app.
Sampling runs only while a tablet asked within the last minute.

Cover art: Music hands over the image bytes; Spotify gives an image address on its own CDN (i.scdn.co), which the
Mac downloads. Images are cached by track and only the last few are kept.
"""
import hashlib
import platform
import re
import shutil
import subprocess
import threading
import time
import urllib.request
from pathlib import Path

INTERVAL, IDLE_AFTER = 1.5, 60
ART_LIMIT, ART_KEEP = 3_000_000, 6
SEP = "\x1f"

PLAYERS = (
    {"app": "Music", "bundle": "com.apple.Music", "durationScale": 1.0, "script": f'''
tell application id "com.apple.Music"
    set playerState to player state as string
    if playerState is "stopped" then return playerState
    set t to current track
    set sep to ASCII character 31
    return playerState & sep & (name of t) & sep & (artist of t) & sep & (album of t) & sep & (duration of t) ¬
        & sep & (player position) & sep & (persistent ID of t) & sep & (count of artworks of t)
end tell'''},
    {"app": "Spotify", "bundle": "com.spotify.client", "durationScale": 0.001, "script": '''
tell application id "com.spotify.client"
    set playerState to player state as string
    if playerState is "stopped" then return playerState
    set t to current track
    set sep to ASCII character 31
    return playerState & sep & (name of t) & sep & (artist of t) & sep & (album of t) & sep & (duration of t) ¬
        & sep & (player position) & sep & (id of t) & sep & (artwork url of t)
end tell'''},
)
COMMANDS = {"playpause": "playpause", "next": "next track", "previous": "previous track"}


def _osascript(source, timeout=4):
    try:
        result = subprocess.run(["/usr/bin/osascript", "-e", source], capture_output=True, text=True,
                                timeout=timeout, stdin=subprocess.DEVNULL)
    except (OSError, subprocess.SubprocessError):
        return None
    return result.stdout.strip() if result.returncode == 0 else None


def running(bundle):
    try:
        output = subprocess.run(["/usr/bin/lsappinfo", "find", f"bundleid={bundle}"], capture_output=True,
                                text=True, timeout=2, stdin=subprocess.DEVNULL).stdout
    except (OSError, subprocess.SubprocessError):
        return False
    return "ASN:" in output


def _number(text):
    try:
        return float(str(text).replace(",", "."))
    except ValueError:
        return 0.0


class NowPlaying:
    def __init__(self, state_dir):
        self.available = platform.system() == "Darwin" and bool(shutil.which("osascript"))
        self.art_dir = Path(state_dir) / "nowplaying-art"
        self.lock = threading.Lock()
        self.data = None
        self.wanted = 0.0
        self.thread = None
        self.art = {}  # art id -> Path
        self.pending_art = set()

    # ---- reading ---------------------------------------------------------------------------

    def snapshot(self):
        if not self.available:
            return None
        with self.lock:
            self.wanted = time.monotonic()
            if self.thread is None or not self.thread.is_alive():
                self.thread = threading.Thread(target=self._loop, name="kumanda-nowplaying", daemon=True)
                self.thread.start()
            return dict(self.data) if self.data else None

    def _loop(self):
        while time.monotonic() - self.wanted < IDLE_AFTER:
            data = self.read()
            with self.lock:
                self.data = data
            time.sleep(INTERVAL)

    def read(self):
        """The playing player wins; otherwise the first paused one."""
        found = []
        for player in PLAYERS:
            if not running(player["bundle"]):
                continue
            output = _osascript(player["script"])
            if not output:
                continue
            parts = output.split(SEP)
            state = parts[0].strip().lower()
            if state not in ("playing", "paused") or len(parts) < 8:
                continue
            track_id = parts[6].strip()
            art_id = hashlib.sha256(f"{player['app']}:{track_id}".encode()).hexdigest()[:16] if track_id else ""
            item = {"app": player["app"], "bundle": player["bundle"], "state": state,
                    "title": parts[1][:200], "artist": parts[2][:200], "album": parts[3][:200],
                    "duration": round(_number(parts[4]) * player["durationScale"], 1),
                    "position": round(_number(parts[5]), 1), "at": time.time(), "art": None}
            if art_id:
                if art_id in self.art:
                    item["art"] = art_id
                else:
                    self._fetch_art(player, art_id, parts[7].strip())
            found.append(item)
            if state == "playing":
                break
        found.sort(key=lambda entry: entry["state"] != "playing")
        return found[0] if found else None

    # ---- cover art -------------------------------------------------------------------------

    def _fetch_art(self, player, art_id, hint):
        if art_id in self.pending_art:
            return
        self.pending_art.add(art_id)
        threading.Thread(target=self._save_art, args=(player, art_id, hint), daemon=True).start()

    def _save_art(self, player, art_id, hint):
        try:
            self.art_dir.mkdir(parents=True, exist_ok=True)
            target = self.art_dir / art_id
            if player["app"] == "Music":
                if not hint.isdigit() or int(hint) < 1:
                    return
                # AppleScript writes the image bytes straight to the file.
                _osascript(f'''
tell application id "com.apple.Music" to set imageData to raw data of artwork 1 of current track
set f to open for access (POSIX file "{target}") with write permission
try
    set eof f to 0
    write imageData to f
end try
close access f''', timeout=8)
            else:
                if not re.fullmatch(r"https://i\.scdn\.co/image/[A-Za-z0-9]+", hint):
                    return
                request = urllib.request.Request(hint, headers={"User-Agent": "Kumanda"})
                with urllib.request.urlopen(request, timeout=8) as response:
                    data = response.read(ART_LIMIT + 1)
                if len(data) > ART_LIMIT:
                    return
                target.write_bytes(data)
            if target.exists() and 0 < target.stat().st_size <= ART_LIMIT and image_type(target.read_bytes()[:12]):
                with self.lock:
                    self.art[art_id] = target
                    self._prune()
            else:
                target.unlink(missing_ok=True)
        except (OSError, ValueError):
            pass
        finally:
            self.pending_art.discard(art_id)

    def _prune(self):
        while len(self.art) > ART_KEEP:
            oldest = next(iter(self.art))
            self.art.pop(oldest).unlink(missing_ok=True)

    def artwork(self, art_id):
        """(bytes, content type) for a cached cover, or None."""
        with self.lock:
            path = self.art.get(art_id)
        if not path:
            return None
        try:
            data = path.read_bytes()
        except OSError:
            return None
        kind = image_type(data[:12])
        return (data, kind) if kind else None

    # ---- controls --------------------------------------------------------------------------

    def control(self, action, position=None):
        """Sends a transport command to the player shown on tablets; returns True when it went through."""
        with self.lock:
            current = dict(self.data) if self.data else None
        if not current:
            return False
        bundle = current["bundle"]
        if bundle not in {p["bundle"] for p in PLAYERS} or not running(bundle):
            return False
        if action == "seek":
            if not isinstance(position, (int, float)) or isinstance(position, bool):
                return False
            seconds = max(0.0, min(float(position), float(current.get("duration") or 0)))
            command = f"set player position to {seconds:.1f}"
        elif action in COMMANDS:
            command = COMMANDS[action]
        else:
            return False
        done = _osascript(f'tell application id "{bundle}" to {command}') is not None
        if done:
            threading.Thread(target=self._refresh_soon, daemon=True).start()
        return done

    def _refresh_soon(self):
        time.sleep(0.3)
        data = self.read()
        with self.lock:
            self.data = data


def image_type(head):
    if head.startswith(b"\x89PNG"):
        return "image/png"
    if head.startswith(b"\xff\xd8"):
        return "image/jpeg"
    return None
