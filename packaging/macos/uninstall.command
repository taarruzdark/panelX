#!/bin/bash
# Removes PanelX from this Mac: Claude Code hooks first, then the background service, app files and logs.
# The identity and pairings in ~/.yerel-panel are kept unless you choose to delete them.
set -u
BASE="$HOME/Library/Application Support/PanelX"
LABEL="tr.yerelpanel.agent"
PLIST="$HOME/Library/LaunchAgents/$LABEL.plist"

echo "PanelX bu Mac’ten kaldırılacak."
read -r -p "Devam edilsin mi? [e/H] " answer
[ "$answer" = "e" ] || [ "$answer" = "E" ] || { echo "Vazgeçildi."; exit 0; }

# Claude Code hooks point at files about to be deleted; remove them while the agent code still exists.
PYTHON="$BASE/python/bin/python3"
[ -x "$PYTHON" ] || PYTHON="$BASE/venv/bin/python"
if [ -x "$PYTHON" ] && [ -f "$BASE/app/agent/ai_bridge.py" ]; then
  "$PYTHON" - "$BASE/app/agent" <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from pathlib import Path
from ai_bridge import Bridge
bridge = Bridge(Path.home() / ".yerel-panel", 8766)
if bridge.installed():
    print("Claude Code hook’ları:", bridge.install(False)[1])
PY
fi

/bin/launchctl bootout "gui/$(id -u)/$LABEL" 2>/dev/null && echo "Arka plan servisi durduruldu."
rm -f "$PLIST"
rm -rf "$BASE" "$HOME/Library/Logs/PanelX"
# Links left at the paths of the app's former name, Kumanda.
for old in "$HOME/Library/Application Support/Kumanda" "$HOME/Library/Logs/Kumanda" "$HOME/Movies/Kumanda"; do
  [ -L "$old" ] && rm -f "$old"
done
echo "Uygulama dosyaları silindi."

read -r -p "Eşleşmeler ve ajan kimliği (~/.yerel-panel) de silinsin mi? Silinirse tabletler yeniden eşleştirilmeli. [e/H] " wipe
if [ "$wipe" = "e" ] || [ "$wipe" = "E" ]; then
  rm -rf "$HOME/.yerel-panel"
  echo "Ajan kimliği ve eşleşmeler silindi."
else
  echo "Ajan kimliği ve eşleşmeler ~/.yerel-panel içinde bırakıldı."
fi
echo "PanelX.app dosyasını Çöp Sepeti’ne taşıyabilirsin."
