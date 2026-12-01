"""The few operating-system calls the agent needs, one place per platform (macOS, Windows, Linux).

Modules ask here instead of calling platform tools themselves, so adding a platform means filling in this file:
whether a process is alive, how long the keyboard and mouse have been idle, and where a command-line tool lives.
"""
import os
import platform
import re
import shutil
import subprocess
from pathlib import Path

SYSTEM = platform.system()
MAC, WINDOWS, LINUX = SYSTEM == "Darwin", SYSTEM == "Windows", SYSTEM == "Linux"


def pid_alive(pid):
    """True when a process with this id exists. Never signals it: on Windows os.kill(pid, 0) would send Ctrl-C."""
    try:
        pid = int(pid)
    except (TypeError, ValueError):
        return False
    if pid <= 0:
        return False
    if WINDOWS:
        try:
            import psutil
            return psutil.pid_exists(pid)
        except ImportError:
            return _windows_pid_alive(pid)
    try:
        os.kill(pid, 0)
    except ProcessLookupError:
        return False
    except PermissionError:
        return True
    except OSError:
        return False
    return True


def _windows_pid_alive(pid):
    import ctypes
    from ctypes import wintypes
    kernel32 = ctypes.WinDLL("kernel32", use_last_error=True)
    handle = kernel32.OpenProcess(0x1000, False, pid)  # PROCESS_QUERY_LIMITED_INFORMATION
    if not handle:
        return ctypes.get_last_error() == 5  # access denied: it exists
    try:
        code = wintypes.DWORD()
        return bool(kernel32.GetExitCodeProcess(handle, ctypes.byref(code))) and code.value == 259  # STILL_ACTIVE
    finally:
        kernel32.CloseHandle(handle)


def idle_seconds():
    """Seconds since the last keyboard or mouse input in this user's session; 0 when unknown."""
    try:
        if MAC:
            output = subprocess.run(["/usr/sbin/ioreg", "-c", "IOHIDSystem", "-d", "4"], capture_output=True,
                                    text=True, timeout=2).stdout
            match = re.search(r'"HIDIdleTime" = (\d+)', output)
            return int(match.group(1)) / 1e9 if match else 0.0
        if WINDOWS:
            import ctypes
            from ctypes import wintypes

            class LastInput(ctypes.Structure):
                _fields_ = [("cbSize", wintypes.UINT), ("dwTime", wintypes.DWORD)]

            info = LastInput(ctypes.sizeof(LastInput), 0)
            if not ctypes.windll.user32.GetLastInputInfo(ctypes.byref(info)):
                return 0.0
            # Both counters are milliseconds since boot and wrap together every 49.7 days.
            return ((ctypes.windll.kernel32.GetTickCount() - info.dwTime) & 0xFFFFFFFF) / 1000.0
        if LINUX and shutil.which("xprintidle"):
            output = subprocess.run(["xprintidle"], capture_output=True, text=True, timeout=2).stdout.strip()
            return int(output) / 1000.0 if output.isdigit() else 0.0
    except (OSError, subprocess.SubprocessError, ValueError, AttributeError):
        pass
    return 0.0


def find_tool(name, mac=(), windows=(), unix=()):
    """A command-line tool on PATH, or in one of the usual install places of this platform; None when missing."""
    home = Path.home()
    found = shutil.which(name)  # on Windows this also finds name.exe / name.cmd through PATHEXT
    candidates = [found] if found else []
    if WINDOWS:
        appdata = os.environ.get("APPDATA", str(home / "AppData" / "Roaming"))
        local = os.environ.get("LOCALAPPDATA", str(home / "AppData" / "Local"))
        candidates += [str(Path(p.format(home=home, appdata=appdata, local=local))) for p in windows]
        candidates += [str(Path(appdata) / "npm" / f"{name}.cmd"), str(home / ".local" / "bin" / f"{name}.exe")]
    else:
        candidates += [p.format(home=home) for p in (mac if MAC else ()) + tuple(unix)]
        candidates += [f"/opt/homebrew/bin/{name}", f"/usr/local/bin/{name}", str(home / ".local" / "bin" / name)]
    for candidate in candidates:
        if candidate and os.path.isfile(candidate) and (WINDOWS or os.access(candidate, os.X_OK)):
            return candidate
    return None
