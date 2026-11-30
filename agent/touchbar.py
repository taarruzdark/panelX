"""Touch Bar–style context keys: the front app decides which allowlisted shortcuts the tablet shows.

The tablet never sends key codes or scripts. It names a key from the list this module gave it, and the key
only runs while the same app is still in front. Keystrokes go through System Events, which needs the
Accessibility permission for the process running the agent; media and slide keys use the app's own
AppleScript commands instead.
"""
import platform
import re
import shutil
import subprocess
import threading
import time

# Special keys by macOS virtual key code; letters are typed by character so any keyboard layout works.
CODES = {"left": 123, "right": 124, "down": 125, "up": 126, "escape": 53, "space": 49, "return": 36,
         "tab": 48, "delete": 51}
MODS = {"cmd": "command down", "shift": "shift down", "alt": "option down", "ctrl": "control down"}


def key(ident, title, icon, combo):
    return {"id": ident, "title": title, "icon": icon, "combo": combo}


def script(ident, title, icon, source):
    return {"id": ident, "title": title, "icon": icon, "script": source}


BROWSER = [key("back", "Geri", "back", "cmd+left"), key("forward", "İleri", "forward", "cmd+right"),
           key("reload", "Yenile", "reload", "cmd+r"), key("address", "Adres", "search", "cmd+l"),
           key("tab", "Yeni sekme", "plus", "cmd+t"), key("reopen", "Geri aç", "undo", "cmd+shift+t"),
           key("close", "Sekmeyi kapat", "close", "cmd+w")]
FINDER = [key("back", "Geri", "back", "cmd+left"), key("forward", "İleri", "forward", "cmd+right"),
          key("window", "Yeni pencere", "plus", "cmd+n"), key("folder", "Yeni klasör", "folder", "cmd+shift+n"),
          key("look", "Önizle", "eye", "space"), key("info", "Bilgi", "info", "cmd+i"),
          key("trash", "Çöpe at", "trash", "cmd+delete")]
EDITOR = [key("palette", "Komutlar", "command", "cmd+shift+p"), key("open", "Dosya aç", "search", "cmd+p"),
          key("find", "Projede ara", "find", "cmd+shift+f"), key("panel", "Panel", "panel", "cmd+j"),
          key("sidebar", "Kenar çubuğu", "sidebar", "cmd+b"), key("save", "Kaydet", "save", "cmd+s"),
          key("undo", "Geri al", "undo", "cmd+z")]
TERMINAL = [key("tab", "Yeni sekme", "plus", "cmd+t"), key("clear", "Temizle", "clear", "cmd+k"),
            key("interrupt", "Durdur ^C", "stop", "ctrl+c"), key("up", "Önceki komut", "up", "up"),
            key("enter", "Enter", "return", "return"), key("escape", "Esc", "escape", "escape"),
            key("close", "Sekmeyi kapat", "close", "cmd+w")]
CHAT = [key("new", "Yeni sohbet", "plus", "cmd+n"), key("search", "Ara", "search", "cmd+k"),
        key("sidebar", "Kenar çubuğu", "sidebar", "cmd+shift+s"), key("escape", "Durdur", "stop", "escape"),
        key("enter", "Gönder", "return", "return"), key("undo", "Geri al", "undo", "cmd+z")]


def media(app):
    return [script("previous", "Önceki", "previous", f'tell application "{app}" to previous track'),
            script("play", "Oynat / duraklat", "play", f'tell application "{app}" to playpause'),
            script("next", "Sonraki", "next", f'tell application "{app}" to next track')]


SLIDES = [key("previous", "Önceki slayt", "back", "left"), key("next", "Sonraki slayt", "forward", "right"),
          key("play", "Sunumu başlat", "play", "cmd+alt+p"), key("escape", "Sunumdan çık", "close", "escape")]
SYSTEM = [key("mission", "Mission Control", "grid", "ctrl+up"), key("spotlight", "Spotlight", "search", "cmd+space"),
          key("switch", "Uygulama değiştir", "switch", "cmd+tab"), key("shot", "Ekran görüntüsü", "camera", "cmd+shift+5"),
          key("copy", "Kopyala", "copy", "cmd+c"), key("paste", "Yapıştır", "paste", "cmd+v"),
          key("lock", "Kilitle", "lock", "ctrl+cmd+q")]

PROFILES = [
    ("Tarayıcı", BROWSER, ("com.apple.Safari", "com.google.Chrome", "org.mozilla.firefox", "com.microsoft.edgemac",
                           "com.brave.Browser", "company.thebrowser.Browser", "com.operasoftware.Opera")),
    ("Finder", FINDER, ("com.apple.finder",)),
    ("Kod", EDITOR, ("com.microsoft.VSCode", "com.todesktop.230313mzl4w4u92", "dev.zed.Zed", "com.exafunction.windsurf",
                     "com.visualstudio.code.oss")),
    ("Terminal", TERMINAL, ("com.apple.Terminal", "com.googlecode.iterm2", "com.mitchellh.ghostty", "dev.warp.Warp-Stable")),
    ("Sohbet", CHAT, ("com.anthropic.claudefordesktop", "com.openai.chat", "com.openai.codex")),
    ("Müzik", media("Music"), ("com.apple.Music",)),
    ("Spotify", media("Spotify"), ("com.spotify.client",)),
    ("Sunum", SLIDES, ("com.apple.iWork.Keynote", "com.microsoft.Powerpoint")),
]


def profile_for(bundle):
    for name, keys, bundles in PROFILES:
        if bundle in bundles:
            return name, keys
    return "Sistem", SYSTEM


def applescript_for(combo):
    parts = combo.split("+")
    final = parts[-1]
    modifiers = [MODS[p] for p in parts[:-1]]
    using = f" using {{{', '.join(modifiers)}}}" if modifiers else ""
    if final in CODES:
        return f'tell application "System Events" to key code {CODES[final]}{using}'
    if re.fullmatch(r"[a-z0-9]", final):
        return f'tell application "System Events" to keystroke "{final}"{using}'
    raise ValueError(combo)


class TouchBar:
    def __init__(self):
        self.available = platform.system() == "Darwin" and bool(shutil.which("lsappinfo") and shutil.which("osascript"))
        self.lock = threading.Lock()
        self.cached, self.at = None, 0.0

    def front(self):
        """Name and bundle of the front app; lsappinfo lists visible apps front to back and needs no permission."""
        with self.lock:
            now = time.monotonic()
            if self.cached is not None and now - self.at < 1.0:
                return self.cached
            app = None
            try:
                listing = subprocess.run(["lsappinfo", "visibleProcessList"], capture_output=True, text=True,
                                         timeout=2).stdout
                match = re.search(r'(ASN:0x[0-9a-f]+-0x[0-9a-f]+)-"([^"]*)"', listing)
                if match:
                    info = subprocess.run(["lsappinfo", "info", "-only", "bundleid", match.group(1)],
                                          capture_output=True, text=True, timeout=2).stdout
                    bundle = re.search(r'bundleID="([^"]+)"', info)
                    app = {"name": match.group(2).replace("_", " "), "bundle": bundle.group(1) if bundle else ""}
            except (OSError, subprocess.SubprocessError):
                app = None
            self.cached, self.at = app, now
            return app

    def status(self):
        if not self.available:
            return None
        app = self.front() or {"name": "", "bundle": ""}
        name, keys = profile_for(app["bundle"])
        return {"app": app, "profile": name,
                "keys": [{"id": k["id"], "title": k["title"], "icon": k["icon"]} for k in keys]}

    def press(self, bundle, ident):
        """Returns (ok, message). Refuses when another app came to the front since the tablet drew the keys."""
        if not self.available:
            return False, "Bu bilgisayarda kullanılamıyor."
        with self.lock:
            self.cached = None
        app = self.front() or {"bundle": ""}
        if app["bundle"] != bundle:
            return False, "Öndeki uygulama değişti."
        _, keys = profile_for(bundle)
        entry = next((k for k in keys if k["id"] == ident), None)
        if entry is None:
            return False, "Bu tuş tanımlı değil."
        source = entry.get("script") or applescript_for(entry["combo"])
        try:
            result = subprocess.run(["osascript", "-e", source], capture_output=True, text=True, timeout=4,
                                    stdin=subprocess.DEVNULL)
        except (OSError, subprocess.SubprocessError):
            return False, "Tuş gönderilemedi."
        if result.returncode != 0:
            if "1002" in result.stderr or "not allowed" in result.stderr or "-25211" in result.stderr:
                return False, "Mac’te Erişilebilirlik izni gerekli: Sistem Ayarları › Gizlilik ve Güvenlik › Erişilebilirlik."
            return False, "Tuş gönderilemedi."
        return True, entry["title"]
