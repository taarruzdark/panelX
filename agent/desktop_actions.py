"""Allowlisted interactive desktop shortcuts, with no shell evaluation."""
import os
import platform
import shutil
import subprocess
from pathlib import Path

LABELS = {
    "files": "Dosyalar",
    "calculator": "Hesap makinesi",
    "editor": "Metin düzenleyici",
}


def commands():
    home = str(Path.home())
    system = platform.system()
    if system == "Darwin":
        return {
            "files": ["/usr/bin/open", home],
            "calculator": ["/usr/bin/open", "-b", "com.apple.calculator"],
            "editor": ["/usr/bin/open", "-b", "com.apple.TextEdit"],
        }
    if system == "Windows":
        windows = Path(os.environ.get("SystemRoot", r"C:\Windows")).resolve()
        system32 = windows / "System32"
        candidates = {
            "files": [windows / "explorer.exe", home],
            "calculator": [system32 / "calc.exe"],
            "editor": [system32 / "notepad.exe"],
        }
        return {key: [str(item) for item in command] for key, command in candidates.items()
                if command[0].is_file()}
    if system == "Linux":
        result = {}
        opener = shutil.which("xdg-open")
        if opener:
            result["files"] = [opener, home]
        for ident, candidates in {
            "calculator": ("gnome-calculator", "kcalc", "mate-calc", "galculator", "xcalc"),
            "editor": ("gnome-text-editor", "gedit", "kate", "mousepad", "xed", "leafpad"),
        }.items():
            for candidate in candidates:
                executable = shutil.which(candidate)
                if executable:
                    result[ident] = [executable]
                    break
        return result
    return {}


def launch(command):
    try:
        process = subprocess.Popen(command, stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL,
                                   stderr=subprocess.DEVNULL)
        try:
            return process.wait(timeout=0.4) == 0
        except subprocess.TimeoutExpired:
            return True
    except OSError:
        return False
