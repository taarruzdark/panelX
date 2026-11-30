"""Move an existing agent identity into the standard place so the installed app keeps its pairings.

Copies the state file (agent id, pairings, webhooks, links) and the Wi-Fi TLS certificate and key into
~/.yerel-panel, where the app's agent looks for them. Tablets keep working because the agent id, the access
tokens and the certificate fingerprint they pinned stay the same. Nothing is overwritten.

    python agent/migrate.py --state OLD.json [--cert cert.pem --key key.pem] [--to ~/.yerel-panel]
"""
import argparse
import json
import shutil
import sys
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--state", type=Path, required=True, help="Mevcut ajan durum dosyası")
    parser.add_argument("--cert", type=Path, help="Mevcut Wi-Fi TLS sertifikası (PEM)")
    parser.add_argument("--key", type=Path, help="Mevcut Wi-Fi TLS özel anahtarı (PEM)")
    parser.add_argument("--to", type=Path, default=Path.home() / ".yerel-panel", help="Hedef klasör")
    args = parser.parse_args()

    target_state = args.to / "agent.json"
    target_tls = args.to / "agent.json.tls.pem"
    if target_state.exists() or target_tls.exists():
        sys.exit(f"{args.to} içinde zaten bir ajan kimliği var; üzerine yazılmadı.")
    try:
        state = json.loads(args.state.read_text(encoding="utf-8"))
        if not isinstance(state, dict) or not state.get("id"):
            raise ValueError
    except (OSError, ValueError):
        sys.exit("Durum dosyası okunamadı veya bir ajan kimliği içermiyor.")
    if bool(args.cert) != bool(args.key):
        sys.exit("--cert ve --key birlikte verilmeli.")

    args.to.mkdir(parents=True, exist_ok=True)
    args.to.chmod(0o700)
    shutil.copy2(args.state, target_state)
    target_state.chmod(0o600)
    if args.cert:
        combined = args.cert.read_bytes().rstrip(b"\n") + b"\n" + args.key.read_bytes()
        target_tls.write_bytes(combined)
        target_tls.chmod(0o600)
    hook = args.state.parent / "claude-hook.json"
    if hook.exists() and not (args.to / "claude-hook.json").exists():
        shutil.copy2(hook, args.to / "claude-hook.json")
        (args.to / "claude-hook.json").chmod(0o600)
    print(f"Ajan kimliği {state['id']} → {args.to}")
    print(f"{len(state.get('devices', {}))} eşleşme taşındı." if isinstance(state.get("devices"), dict)
          else "Eşleşmeler taşındı.")


if __name__ == "__main__":
    main()
