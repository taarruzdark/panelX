#!/bin/bash
# Yerel Panel.app entry point.
# First open: copies the agent into ~/Library/Application Support/Yerel Panel, builds its Python environment and
# registers a per-user LaunchAgent so the agent runs in the background and at every login.
# Later opens: updates the code if this app carries a newer version, makes sure the agent runs, opens the admin page.
# Identity, TLS certificate and pairings live in ~/.yerel-panel and are never touched here, so updates keep pairings.
set -u

RESOURCES="$(cd "$(dirname "$0")/../Resources" && pwd)"
BASE="${YEREL_PANEL_HOME:-$HOME/Library/Application Support/Yerel Panel}"
APP="$BASE/app"
VENV="$BASE/venv"
LOGS="${YEREL_PANEL_LOGS:-$HOME/Library/Logs/Yerel Panel}"
LABEL="tr.yerelpanel.agent"
PLIST="${YEREL_PANEL_PLIST:-$HOME/Library/LaunchAgents/$LABEL.plist}"
ADMIN="http://127.0.0.1:8766"
VIDEOS="${YEREL_PANEL_VIDEOS:-$HOME/Movies/Yerel Panel}"
# Test switches (development only): YEREL_PANEL_STATE puts the identity elsewhere, YEREL_PANEL_NO_LAUNCHD runs the
# agent as a plain background process instead of a LaunchAgent, YEREL_PANEL_NO_OPEN skips opening the browser.
STATE="${YEREL_PANEL_STATE:-}"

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
    "$VENV/bin/python" - "$PLIST" "$LOGS/agent.log" "$BASE/agent.pid" <<'PY'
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

mkdir -p "$BASE" "$LOGS"
exec >>"$LOGS/launcher.log" 2>&1
echo "--- $(date '+%Y-%m-%d %H:%M:%S') açılış"

alert() {
  /usr/bin/osascript -e "display alert \"Yerel Panel\" message \"$1\" as critical" >/dev/null 2>&1
}

notify() {
  /usr/bin/osascript -e "display notification \"$1\" with title \"Yerel Panel\"" >/dev/null 2>&1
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
  "$VENV/bin/python" - "$PLIST" "$VENV/bin/python" "$APP/agent/server.py" "$LOGS" "$VIDEOS" "$LABEL" "$STATE" <<'PY'
import plistlib, sys
path, python, server, logs, videos, label, state = sys.argv[1:8]
plist = {
    "Label": label,
    "ProgramArguments": [python, "-B", server, "--wifi", "--videos", videos] + (["--state", state] if state else []),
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

if [ "$NEW_VERSION" != "$OLD_VERSION" ] || [ ! -x "$VENV/bin/python" ]; then
  PYTHON="$(pick_python)" || {
    alert "Python 3.9 veya üzeri bulunamadı. python.org adresinden Python’u ya da Terminal’de 'xcode-select --install' ile Apple geliştirici araçlarını kur, sonra Yerel Panel’i yeniden aç."
    exit 1
  }
  [ "$OLD_VERSION" = yok ] && notify "İlk kurulum yapılıyor. Bu bir dakika sürebilir." || notify "Sürüm $NEW_VERSION kuruluyor."
  # Stop the running agent first so it never serves half-copied files.
  service_stop
  # VERSION is written last, so an install cut short is retried on the next open instead of looking complete.
  /usr/bin/rsync -a --delete --exclude VERSION "$RESOURCES/payload/" "$APP/" || { alert "Dosyalar kopyalanamadı. Ayrıntı: $LOGS/launcher.log"; exit 1; }
  if [ ! -x "$VENV/bin/python" ]; then
    "$PYTHON" -m venv "$VENV" || { alert "Python ortamı oluşturulamadı. Ayrıntı: $LOGS/launcher.log"; exit 1; }
  fi
  WHEELS=()
  [ -d "$RESOURCES/wheels" ] && WHEELS=(--find-links "$RESOURCES/wheels")
  "$VENV/bin/python" -m pip install --disable-pip-version-check -q ${WHEELS[@]+"${WHEELS[@]}"} \
      -r "$APP/agent/requirements.txt" -r "$APP/agent/requirements-wifi.txt" || {
    alert "Python paketleri kurulamadı. İlk kurulum için internet bağlantısı gerekebilir. Ayrıntı: $LOGS/launcher.log"
    exit 1
  }
  write_plist || { alert "Arka plan servisi yazılamadı. Ayrıntı: $LOGS/launcher.log"; exit 1; }
  service_start || { alert "Arka plan servisi başlatılamadı. Ayrıntı: $LOGS/launcher.log"; exit 1; }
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
  alert "Ajan başlamadı. Başka bir Yerel Panel kopyası 8766 portunu kullanıyor olabilir. Ayrıntı: $LOGS/agent.log"
  exit 1
fi
