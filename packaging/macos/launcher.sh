#!/bin/bash
# PanelX.app entry point.
# First open: copies the agent and the bundled Python into ~/Library/Application Support/PanelX and
# registers a per-user LaunchAgent so the agent runs in the background and at every login.
# Later opens: updates the code if this app carries a newer version, makes sure the agent runs, opens the admin page.
# Identity, TLS certificate and pairings live in ~/.yerel-panel and are never touched here, so updates keep pairings.
set -u

RESOURCES="$(cd "$(dirname "$0")/../Resources" && pwd)"
BASE="${YEREL_PANEL_HOME:-$HOME/Library/Application Support/PanelX}"
APP="$BASE/app"
VENV="$BASE/venv"
LOGS="${YEREL_PANEL_LOGS:-$HOME/Library/Logs/PanelX}"
LABEL="tr.yerelpanel.agent"
PLIST="${YEREL_PANEL_PLIST:-$HOME/Library/LaunchAgents/$LABEL.plist}"
ADMIN="http://127.0.0.1:8766"
VIDEOS="${YEREL_PANEL_VIDEOS:-$HOME/Movies/PanelX}"
# Test switches (development only): YEREL_PANEL_STATE puts the identity elsewhere, YEREL_PANEL_NO_LAUNCHD runs the
# agent as a plain background process instead of a LaunchAgent, YEREL_PANEL_NO_OPEN skips opening the browser.
STATE="${YEREL_PANEL_STATE:-}"
# The service runs Python through this helper so macOS names PanelX, not Python, in permission prompts.
HELPER_SOURCE="$RESOURCES/../Helpers/PanelX Agent.app"
HELPER="$BASE/PanelX Agent.app"
# Python carried inside the app for this Mac's architecture; development builds without it fall back to a venv.
RUNTIME_SOURCE="$RESOURCES/runtime/$(/usr/bin/uname -m)/python"
RUNTIME="$BASE/python"
if [ -x "$RUNTIME_SOURCE/bin/python3" ]; then AGENT_PYTHON="$RUNTIME/bin/python3"; else AGENT_PYTHON="$VENV/bin/python"; fi

service_stop() {
  if [ -n "${YEREL_PANEL_NO_LAUNCHD:-}" ]; then
    [ -f "$BASE/agent.pid" ] && kill "$(cat "$BASE/agent.pid")" 2>/dev/null && sleep 1
    rm -f "$BASE/agent.pid"
  else
    /bin/launchctl bootout "gui/$(id -u)/$LABEL" 2>/dev/null
  fi
}

service_start() {
  if [ -n "${YEREL_PANEL_NO_LAUNCHD:-}" ]; then
    "$AGENT_PYTHON" - "$PLIST" "$LOGS/agent.log" "$BASE/agent.pid" <<'PY'
import plistlib, subprocess, sys
arguments = plistlib.load(open(sys.argv[1], "rb"))["ProgramArguments"]
log = open(sys.argv[2], "ab")
process = subprocess.Popen(arguments, stdout=log, stderr=log, stdin=subprocess.DEVNULL, start_new_session=True)
open(sys.argv[3], "w").write(str(process.pid))
PY
  else
    /bin/launchctl bootstrap "gui/$(id -u)" "$PLIST" 2>/dev/null || /bin/launchctl kickstart -k "gui/$(id -u)/$LABEL"
  fi
}

# PanelX was called Kumanda before 0.18.0. Its folders move once to the new names, and a link stays at each old
# path for anything that still points there (Claude Code hooks, an older LaunchAgent until it is rewritten).
move_once() {  # old new
  if [ -d "$1" ] && [ ! -L "$1" ] && [ ! -e "$2" ]; then
    mkdir -p "$(dirname "$2")" && mv "$1" "$2" && ln -s "$2" "$1"
  fi
}
if [ -z "${YEREL_PANEL_HOME:-}" ] && [ -d "$HOME/Library/Application Support/Kumanda" ] \
    && [ ! -L "$HOME/Library/Application Support/Kumanda" ] && [ ! -e "$BASE" ]; then
  /bin/launchctl bootout "gui/$(id -u)/$LABEL" 2>/dev/null  # the running agent lives in the old folder
  move_once "$HOME/Library/Application Support/Kumanda" "$BASE"
  rm -rf "$BASE/Kumanda Agent.app"
fi
[ -z "${YEREL_PANEL_LOGS:-}" ] && move_once "$HOME/Library/Logs/Kumanda" "$LOGS"
[ -z "${YEREL_PANEL_VIDEOS:-}" ] && move_once "$HOME/Movies/Kumanda" "$VIDEOS"
# A Kumanda.app left in Applications by a manual install goes to the Trash (it is this same app, renamed).
OLD_APP="/Applications/Kumanda.app"
THIS_APP="$(cd "$RESOURCES/../.." && pwd)"
if [ -d "$OLD_APP" ] && [ "$OLD_APP" != "$THIS_APP" ] \
    && [ "$(/usr/bin/defaults read "$OLD_APP/Contents/Info" CFBundleIdentifier 2>/dev/null)" = "tr.yerelpanel.mac" ]; then
  mv "$OLD_APP" "$HOME/.Trash/Kumanda $(date '+%Y%m%d-%H%M%S').app" 2>/dev/null
fi

mkdir -p "$BASE" "$LOGS"
# The updater finds the app here to replace it with a newer release.
(cd "$RESOURCES/../.." && pwd) > "$BASE/app-bundle"
# Opened by the updater: install quietly, without bringing up the management page.
[ "${1:-}" = "--no-page" ] && YEREL_PANEL_NO_OPEN=1
exec >>"$LOGS/launcher.log" 2>&1
echo "--- $(date '+%Y-%m-%d %H:%M:%S') açılış"

# Messages follow the first macOS language; unsupported languages get English.
LANGUAGE="$(/usr/bin/defaults read -g AppleLanguages 2>/dev/null | /usr/bin/sed -n '2s/[^a-z]*\([a-z][a-z]\).*/\1/p')"
case "$LANGUAGE" in tr|en|de|fr|es) ;; *) LANGUAGE=en ;; esac

message() {
  case "$LANGUAGE" in
    tr)
      case "$1" in
        no_python) printf 'Python 3.9 veya üzeri bulunamadı. python.org adresinden Python’u ya da Terminal’de '\''xcode-select --install'\'' ile Apple geliştirici araçlarını kur, sonra PanelX’i yeniden aç.' "${2:-}" ;;
        first) printf 'İlk kurulum yapılıyor. Bu bir dakika sürebilir.' "${2:-}" ;;
        update) printf 'Sürüm %s kuruluyor.' "${2:-}" ;;
        copy) printf 'Dosyalar kopyalanamadı.' "${2:-}" ;;
        venv) printf 'Python ortamı oluşturulamadı.' "${2:-}" ;;
        pip) printf 'Python paketleri kurulamadı. İlk kurulum için internet bağlantısı gerekebilir.' "${2:-}" ;;
        plist) printf 'Arka plan servisi yazılamadı.' "${2:-}" ;;
        start) printf 'Arka plan servisi başlatılamadı.' "${2:-}" ;;
        not_running) printf 'Ajan başlamadı. Başka bir PanelX kopyası 8766 portunu kullanıyor olabilir.' "${2:-}" ;;
        details) printf 'Ayrıntı:' "${2:-}" ;;
      esac ;;
    en)
      case "$1" in
        no_python) printf 'Python 3.9 or later was not found. Install Python from python.org, or Apple’s developer tools with '\''xcode-select --install'\'' in Terminal, then open PanelX again.' "${2:-}" ;;
        first) printf 'Setting up for the first time. This can take a minute.' "${2:-}" ;;
        update) printf 'Installing version %s.' "${2:-}" ;;
        copy) printf 'The files could not be copied.' "${2:-}" ;;
        venv) printf 'The Python environment could not be created.' "${2:-}" ;;
        pip) printf 'The Python packages could not be installed. The first setup may need an internet connection.' "${2:-}" ;;
        plist) printf 'The background service could not be written.' "${2:-}" ;;
        start) printf 'The background service could not be started.' "${2:-}" ;;
        not_running) printf 'The agent did not start. Another copy of PanelX may be using port 8766.' "${2:-}" ;;
        details) printf 'Details:' "${2:-}" ;;
      esac ;;
    de)
      case "$1" in
        no_python) printf 'Python 3.9 oder neuer wurde nicht gefunden. Installiere Python von python.org oder Apples Entwicklerwerkzeuge mit '\''xcode-select --install'\'' im Terminal und öffne PanelX dann erneut.' "${2:-}" ;;
        first) printf 'Ersteinrichtung läuft. Das kann eine Minute dauern.' "${2:-}" ;;
        update) printf 'Version %s wird installiert.' "${2:-}" ;;
        copy) printf 'Die Dateien konnten nicht kopiert werden.' "${2:-}" ;;
        venv) printf 'Die Python-Umgebung konnte nicht erstellt werden.' "${2:-}" ;;
        pip) printf 'Die Python-Pakete konnten nicht installiert werden. Die Ersteinrichtung braucht eventuell eine Internetverbindung.' "${2:-}" ;;
        plist) printf 'Der Hintergrunddienst konnte nicht geschrieben werden.' "${2:-}" ;;
        start) printf 'Der Hintergrunddienst konnte nicht gestartet werden.' "${2:-}" ;;
        not_running) printf 'Der Agent ist nicht gestartet. Eventuell nutzt eine andere PanelX-Kopie den Port 8766.' "${2:-}" ;;
        details) printf 'Details:' "${2:-}" ;;
      esac ;;
    fr)
      case "$1" in
        no_python) printf 'Python 3.9 ou ultérieur est introuvable. Installez Python depuis python.org, ou les outils de développement d’Apple avec '\''xcode-select --install'\'' dans le Terminal, puis rouvrez PanelX.' "${2:-}" ;;
        first) printf 'Première installation en cours. Cela peut prendre une minute.' "${2:-}" ;;
        update) printf 'Installation de la version %s.' "${2:-}" ;;
        copy) printf 'Les fichiers n’ont pas pu être copiés.' "${2:-}" ;;
        venv) printf 'L’environnement Python n’a pas pu être créé.' "${2:-}" ;;
        pip) printf 'Les paquets Python n’ont pas pu être installés. La première installation peut nécessiter une connexion Internet.' "${2:-}" ;;
        plist) printf 'Le service d’arrière-plan n’a pas pu être écrit.' "${2:-}" ;;
        start) printf 'Le service d’arrière-plan n’a pas pu démarrer.' "${2:-}" ;;
        not_running) printf 'L’agent n’a pas démarré. Une autre copie de PanelX utilise peut-être le port 8766.' "${2:-}" ;;
        details) printf 'Détails :' "${2:-}" ;;
      esac ;;
    es)
      case "$1" in
        no_python) printf 'No se encontró Python 3.9 o posterior. Instala Python desde python.org, o las herramientas de desarrollo de Apple con '\''xcode-select --install'\'' en Terminal, y vuelve a abrir PanelX.' "${2:-}" ;;
        first) printf 'Instalando por primera vez. Puede tardar un minuto.' "${2:-}" ;;
        update) printf 'Instalando la versión %s.' "${2:-}" ;;
        copy) printf 'No se pudieron copiar los archivos.' "${2:-}" ;;
        venv) printf 'No se pudo crear el entorno de Python.' "${2:-}" ;;
        pip) printf 'No se pudieron instalar los paquetes de Python. La primera instalación puede necesitar conexión a internet.' "${2:-}" ;;
        plist) printf 'No se pudo escribir el servicio en segundo plano.' "${2:-}" ;;
        start) printf 'No se pudo iniciar el servicio en segundo plano.' "${2:-}" ;;
        not_running) printf 'El agente no se inició. Puede que otra copia de PanelX esté usando el puerto 8766.' "${2:-}" ;;
        details) printf 'Detalles:' "${2:-}" ;;
      esac ;;
  esac
}

alert() {
  /usr/bin/osascript -e "display alert \"PanelX\" message \"$1\" as critical" >/dev/null 2>&1
}

notify() {
  /usr/bin/osascript -e "display notification \"$1\" with title \"PanelX\"" >/dev/null 2>&1
}

pick_python() {
  local candidate
  for candidate in /opt/homebrew/bin/python3 /usr/local/bin/python3 /Library/Frameworks/Python.framework/Versions/Current/bin/python3 /usr/bin/python3; do
    [ -x "$candidate" ] || continue
    if [ "$candidate" = /usr/bin/python3 ] && ! /usr/bin/xcode-select -p >/dev/null 2>&1; then
      continue  # the stub would only open the Command Line Tools installer
    fi
    if "$candidate" -c 'import sys; sys.exit(0 if sys.version_info >= (3, 9) else 1)' 2>/dev/null; then
      echo "$candidate"
      return 0
    fi
  done
  return 1
}

agent_running() {
  /usr/bin/curl -s -o /dev/null -m 2 "$ADMIN/" 2>/dev/null
}

write_plist() {
  mkdir -p "$(dirname "$PLIST")" "$VIDEOS"
  "$AGENT_PYTHON" - "$PLIST" "$AGENT_PYTHON" "$APP/agent/server.py" "$LOGS" "$VIDEOS" "$LABEL" "$STATE" \
      "$HELPER/Contents/MacOS/PanelX Agent" <<'PY'
import plistlib, sys
path, python, server, logs, videos, label, state, helper = sys.argv[1:9]
plist = {
    "Label": label,
    "ProgramArguments": [helper, python, "-B", server, "--wifi", "--videos", videos] + (["--state", state] if state else []),
    "AssociatedBundleIdentifiers": ["tr.yerelpanel.mac", "tr.yerelpanel.agent"],
    "RunAtLoad": True,
    "KeepAlive": {"SuccessfulExit": False},
    "ThrottleInterval": 10,
    "ProcessType": "Interactive",
    "StandardOutPath": logs + "/agent.log",
    "StandardErrorPath": logs + "/agent.log",
    "EnvironmentVariables": {"PATH": "/opt/homebrew/bin:/usr/local/bin:/usr/bin:/bin:/usr/sbin:/sbin",
                             "PYTHONUNBUFFERED": "1"},
}
with open(path, "wb") as stream:
    plistlib.dump(plist, stream)
PY
}

NEW_VERSION="$(cat "$RESOURCES/payload/VERSION")"
OLD_VERSION="$(cat "$APP/VERSION" 2>/dev/null || echo yok)"
echo "paket $NEW_VERSION, kurulu $OLD_VERSION"
PAGE="$ADMIN/"
[ "$OLD_VERSION" = yok ] && PAGE="$ADMIN/#kurulum"  # first install: start with the permissions step

if [ "$NEW_VERSION" != "$OLD_VERSION" ] || [ ! -x "$AGENT_PYTHON" ]; then
  if [ ! -x "$RUNTIME_SOURCE/bin/python3" ]; then
    PYTHON="$(pick_python)" || {
      alert "$(message no_python)"
      exit 1
    }
  fi
  [ "$OLD_VERSION" = yok ] && notify "$(message first)" || notify "$(message update "$NEW_VERSION")"
  # Stop the running agent first so it never serves half-copied files.
  service_stop
  # VERSION is written last, so an install cut short is retried on the next open instead of looking complete.
  /usr/bin/rsync -a --delete --exclude VERSION "$RESOURCES/payload/" "$APP/" || { alert "$(message copy) $(message details) $LOGS/launcher.log"; exit 1; }
  rm -rf "$HELPER" && /usr/bin/ditto "$HELPER_SOURCE" "$HELPER" || { alert "$(message copy) $(message details) $LOGS/launcher.log"; exit 1; }
  if [ -x "$RUNTIME_SOURCE/bin/python3" ]; then
    # Self-contained: copy the bundled Python, packages included; no download and no system Python needed.
    rm -rf "$RUNTIME" && /usr/bin/ditto "$RUNTIME_SOURCE" "$RUNTIME" || { alert "$(message copy) $(message details) $LOGS/launcher.log"; exit 1; }
    rm -rf "$VENV"
  else
    if [ ! -x "$VENV/bin/python" ]; then
      "$PYTHON" -m venv "$VENV" || { alert "$(message venv) $(message details) $LOGS/launcher.log"; exit 1; }
    fi
    "$VENV/bin/python" -m pip install --disable-pip-version-check -q \
        -r "$APP/agent/requirements.txt" -r "$APP/agent/requirements-wifi.txt" || {
      alert "$(message pip) $(message details) $LOGS/launcher.log"
      exit 1
    }
  fi
  write_plist || { alert "$(message plist) $(message details) $LOGS/launcher.log"; exit 1; }
  service_start || { alert "$(message start) $(message details) $LOGS/launcher.log"; exit 1; }
  cp "$RESOURCES/payload/VERSION" "$APP/VERSION"
  echo "kuruldu $NEW_VERSION"
elif ! agent_running; then
  [ -f "$PLIST" ] || write_plist
  service_start
fi

for _ in $(seq 1 40); do
  agent_running && break
  sleep 0.5
done
if agent_running; then
  [ -n "${YEREL_PANEL_NO_OPEN:-}" ] || /usr/bin/open "$PAGE"
  echo "çalışıyor"
else
  alert "$(message not_running) $(message details) $LOGS/agent.log"
  exit 1
fi
