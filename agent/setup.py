"""Create the agent environment on macOS, Windows or Linux."""
import argparse
import os
import shlex
import subprocess
import sys
import venv
from pathlib import Path

AGENT = Path(__file__).resolve().parent


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--venv", type=Path, default=AGENT.parent / ".venv")
    parser.add_argument("--usb-only", action="store_true", help="Wi-Fi bağımlılıklarını kurma")
    parser.add_argument("--wheels", type=Path, help="Çevrimdışı kurulum için yerel wheel dizini")
    args = parser.parse_args()
    if sys.version_info < (3, 9):
        parser.error("Python 3.9 veya üzeri gerekli.")
    if args.wheels and not args.wheels.is_dir():
        parser.error("--wheels mevcut bir dizin olmalı.")
    directory = args.venv.resolve()
    executable = directory / ("Scripts/python.exe" if os.name == "nt" else "bin/python")
    if not executable.is_file():
        venv.create(directory, with_pip=True)
    command = [str(executable), "-m", "pip", "--disable-pip-version-check", "install"]
    if args.wheels:
        command.extend(["--no-index", "--find-links", str(args.wheels.resolve())])
    command.extend(["-r", str(AGENT / "requirements.txt")])
    if not args.usb_only:
        command.extend(["-r", str(AGENT / "requirements-wifi.txt")])
    subprocess.run(command, check=True)
    start = [str(executable), str(AGENT / "server.py")]
    if not args.usb_only:
        start.append("--wifi")
    if os.name == "nt":
        display = "& " + " ".join("'" + part.replace("'", "''") + "'" for part in start)
    else:
        display = shlex.join(start)
    print(f"Başlatma komutu: {display}", flush=True)


if __name__ == "__main__":
    main()
