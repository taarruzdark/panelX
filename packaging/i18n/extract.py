"""Collects the Turkish source texts that the tablet and the management page show, and checks the tables.

    python3 packaging/i18n/extract.py            # print missing keys per language
    python3 packaging/i18n/extract.py --keys     # print every key, one JSON string per line

Sources: string literals in the Android code (adjacent "a" + "b" literals joined), Turkish messages in the agent
(they reach the screen through the tablet's and the page's translation), text and label attributes in
gui/index.html, string literals in gui/app.js, and the {0}-patterns listed below for texts built at run time.
"""
import html.parser
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
LANGS = ("en", "de", "fr", "es")
TURKISH = re.compile(r"[çğıöşüÇĞİÖŞÜâ]")
WORDY = re.compile(r"[A-Za-zÇĞİÖŞÜçğıöşü]{2}")
SKIP = re.compile(r"^(https?:|/v1/|/api/|#|\.|[a-z0-9_.-]+$|[A-Z0-9_]+$|%|\{\"|application/|text/|image/)")
# Texts assembled at run time in gui/app.js; the page translates them as patterns.
GUI_PATTERNS = ["{0} saniye kaldı", "Yerel Wi-Fi adı · {0}", "{0} cihaz", "{0} cihazının erişimini kaldır?",
                "{0} etkinleştirildi.", "{0} kapatıldı.", "{0} bilgisayar videosu paylaşılıyor", "{0} · Doğrudan video",
                "{0} · Web", "{0} kaynağını kaldır", "{0} kaynağını kaldır?", "{0} / {1} cihaz erişilebilir", "{0} · {1}",
                "{0} reddedilmiş. “Ayarları aç” ile Sistem Ayarları’nda Python’u aç; açtığında burada görünür.",
                "Sıradaki: {0}."]
# Internal errors that never reach a user.
INTERNAL = {"Wrong agent", "Wrong USB agent", "Ajan isteği reddetti", "Yanıt çok büyük", "Bearer ", "Content-Type",
            "Authorization", "HH:mm", "EEEE, MMMM d", "Camera unavailable", "Türkçe", "English", "Deutsch", "Français",
            "Español", "Claude Code", "Home Assistant", "Touch Bar", "Codex", "Claude", "Docker", "Mac", "Normal", "Disk",
            "PanelX", "Spotify", "Safari", "Finder"}
TERMINAL_ONLY = {"migrate.py", "setup.py"}
# Same in every language, shown only in a terminal, read by Claude rather than a person, or date patterns.
INTERNAL |= {"Enter", "Esc", "Mission Control", "Spotlight", "Terminal", "Pomodoro", "Tablet", "Video", "Wi‑Fi",
             "New York", "Paris", "San Francisco", "Tokyo", "Toronto", "LLLL yyyy", "d MMMM EEEE", "Saat %d:%02d",
             "shortcut-chip enabled", "Kullanıcı PanelX tabletinden reddetti.",
             "Kullanıcının PanelX tabletinden cevabı: ", "--cert ve --key birlikte verilmeli",
             "--videos mevcut bir dizin olmalı", "Panelde gösterilecek bilgisayar adı", "Tabletlere açılacak video dizini",
             "TLS dosyasında PEM sertifikası bulunamadı.", "TLS kimliği için: python -m pip install -r agent/requirements-wifi.txt",
             "Wi-Fi TLS sertifikası (PEM)", "Wi-Fi TLS özel anahtarı (PEM)",
             "Wi-Fi için: python -m pip install -r agent/requirements-wifi.txt", "Yerel Wi-Fi ve kalıcı TLS kimliğini aç",
             "İsteğe bağlı yerel Home Assistant JSON ayarı", "Bearer", "Kullanıcının PanelX tabletinden cevabı:", "Linux", "Windows", "macOS", "EEEE d MMMM", "EEEE, d 'de' MMMM", "EEEE, d. MMMM", "güncelleme", "tamam", "digest mismatch", "too large", "· Open-Meteo", "EEE d", "MMMM d", "d 'de' MMMM", "d MMMM", "d. MMMM", "Referer", "bağlantı kesildi"}


def java_literals(text):
    text = re.sub(r"//[^\n]*", "", text)
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    literal = r'"((?:[^"\\\n]|\\.)*)"'
    for match in re.finditer(literal + r'(?:\s*\+\s*' + literal + r')*', text):
        parts = re.findall(literal, match.group(0))
        yield "".join(parts).encode().decode("unicode_escape").encode("latin-1").decode("utf-8")


def python_literals(text):
    text = re.sub(r'"""[\s\S]*?"""', "", text)
    for match in re.finditer(r'(?<![\w])"((?:[^"\\\n]|\\.)*)"', text):
        yield match.group(1)
    for match in re.finditer(r"(?<![\w])'((?:[^'\\\n]|\\.)*)'", text):
        yield match.group(1)


def keep(value, require_turkish=False):
    value = value.strip()
    if not value or not WORDY.search(value) or SKIP.match(value) or value in INTERNAL:
        return False
    if value.upper() == value or (("/" in value or "_" in value) and " " not in value):
        return False  # word-clock words of other languages, time zone ids, paths
    if require_turkish:
        return bool(TURKISH.search(value)) or bool(re.search(r"\b(ve|bir|için|yok|kaldı|saat|Haftalık)\b", value))
    return bool(TURKISH.search(value)) or " " in value or value[:1].isupper()


class Page(html.parser.HTMLParser):
    def __init__(self):
        super().__init__()
        self.found, self.skip = [], 0

    def handle_starttag(self, tag, attrs):
        if tag in ("script", "style"):
            self.skip += 1
        for name, value in attrs:
            if name in ("placeholder", "aria-label", "title", "alt") and value:
                self.found.append(value.strip())

    def handle_endtag(self, tag):
        if tag in ("script", "style"):
            self.skip -= 1

    def handle_data(self, data):
        if not self.skip and data.strip():
            self.found.append(data.strip())


def keys():
    found = set()
    for path in sorted((ROOT / "android" / "src").rglob("*.java")):
        if path.name in ("WifiAgent.java", "RangeVideo.java", "PairingKey.java", "PairingQr.java"):
            continue
        for value in java_literals(path.read_text(encoding="utf-8")):
            if keep(value) and not re.search(r"\(\)|=|\.java|android\.", value) or (keep(value) and "{0}" in value):
                found.add(value)
    # Permission titles are shown on the management page even without Turkish letters.
    permissions = (ROOT / "agent" / "permissions.py").read_text(encoding="utf-8")
    found.update(re.findall(r'"title": "([^"]+)"', permissions))
    for path in sorted((ROOT / "agent").glob("*.py")):
        if path.name in TERMINAL_ONLY:
            continue
        for value in python_literals(path.read_text(encoding="utf-8")):
            if keep(value, require_turkish=True) and not value.startswith(("~/", "/")):
                found.add(value)
    page = Page()
    page.feed((ROOT / "gui" / "index.html").read_text(encoding="utf-8"))
    found.update(value for value in page.found if keep(value))
    script = (ROOT / "gui" / "app.js").read_text(encoding="utf-8")
    for value in re.findall(r"'((?:[^'\\\n]|\\.)*)'", script):
        if keep(value):
            found.add(value.strip())
    found.update(GUI_PATTERNS)
    # Touch Bar key titles and profile names come from the agent without Turkish letters, so list them directly.
    touchbar = (ROOT / "agent" / "touchbar.py").read_text(encoding="utf-8")
    found.update(t for t in re.findall(r'(?:key|script)\("[a-z_]+", "([^"]+)"', touchbar) if t not in INTERNAL)
    found.update(name for name in re.findall(r'^\s*\("([^"]+)", [A-Z_]+', touchbar, flags=re.M) if name not in INTERNAL)
    found.update(["%{0} kaldı", " (sol)", " (kutu)"])
    return sorted(found)


def main():
    all_keys = keys()
    if "--keys" in sys.argv:
        for key in all_keys:
            print(json.dumps(key, ensure_ascii=False))
        return
    for code in LANGS:
        path = ROOT / "gui" / "i18n" / f"{code}.json"
        table = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}
        missing = [key for key in all_keys if key not in table]
        print(f"{code}: {len(table)} çeviri, {len(missing)} eksik")


if __name__ == "__main__":
    main()
