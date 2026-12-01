"""Quick toggles: a fixed list of Mac switches and actions a paired tablet may use, nothing else.

Switches report their state: dark mode, microphone muted, keep awake. Actions do one thing: put the display to
sleep, lock the screen. Like the Touch Bar keys, the tablet only names an item from this list; it never sends
commands. Dark mode goes through System Events (the Automation permission Kumanda already asks for), locking the
screen sends its keyboard shortcut (Accessibility), the rest needs no permission.
"""
import os
import platform
import subprocess
import threading
import time

TTL = 2.0
ITEMS = ("dark", "mic", "awake", "display", "lock")
SWITCHES = ("dark", "mic", "awake")


def _run(args, timeout=4):
    try:
        result = subprocess.run(args, capture_output=True, text=True, timeout=timeout, stdin=subprocess.DEVNULL)
    except (OSError, subprocess.SubprocessError):
        return None
    return result.stdout.strip() if result.returncode == 0 else None


def _osascript(source):
    return _run(["/usr/bin/osascript", "-e", source])


class Toggles:
    def __init__(self):
        self.available = platform.system() == "Darwin"
        self.lock = threading.Lock()
        self.cached, self.at = None, 0.0
        self.caffeinate = None
        self.mic_level = 75  # restored when the microphone is turned back on

    # ---- state -----------------------------------------------------------------------------

    def snapshot(self):
        if not self.available:
            return None
        with self.lock:
            if self.cached is not None and time.monotonic() - self.at < TTL:
                return self.cached
        dark = _run(["/usr/bin/defaults", "read", "-g", "AppleInterfaceStyle"]) == "Dark"
        level = _osascript("input volume of (get volume settings)")
        try:
            mic_muted = int(level) == 0
        except (TypeError, ValueError):
            mic_muted = None
        data = {"dark": dark, "mic": mic_muted, "awake": self._awake()}
        with self.lock:
            self.cached, self.at = data, time.monotonic()
        return data

    def _awake(self):
        return self.caffeinate is not None and self.caffeinate.poll() is None

    # ---- changes ---------------------------------------------------------------------------

    def run(self, item):
        """Returns True when the switch flipped or the action ran."""
        if not self.available or item not in ITEMS:
            return False
        if item == "dark":
            done = _osascript('tell application "System Events" to tell appearance preferences '
                              'to set dark mode to not dark mode') is not None
        elif item == "mic":
            done = self._toggle_mic()
        elif item == "awake":
            done = self._toggle_awake()
        elif item == "display":
            done = _run(["/usr/bin/pmset", "displaysleepnow"]) is not None
        else:
            done = _osascript('tell application "System Events" to keystroke "q" '
                              'using {control down, command down}') is not None
        with self.lock:
            self.cached = None
        return done

    def _toggle_mic(self):
        level = _osascript("input volume of (get volume settings)")
        try:
            level = int(level)
        except (TypeError, ValueError):
            return False
        if level > 0:
            self.mic_level = level
            target = 0
        else:
            target = self.mic_level or 75
        return _osascript(f"set volume input volume {target}") is not None

    def _toggle_awake(self):
        if self._awake():
            self.caffeinate.terminate()
            self.caffeinate = None
            return True
        try:
            # -w ties it to the agent: if the agent stops, the Mac may sleep again.
            self.caffeinate = subprocess.Popen(["/usr/bin/caffeinate", "-di", "-w", str(os.getpid())],
                                               stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL,
                                               stderr=subprocess.DEVNULL)
        except OSError:
            self.caffeinate = None
            return False
        return True
