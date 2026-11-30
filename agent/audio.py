"""Fixed desktop audio actions exposed to paired clients."""
import platform
import shutil
import subprocess

ACTIONS = {"quieter", "louder", "mute"}
MAC_SCRIPTS = {
    "quieter": "set n to (output volume of (get volume settings)) - 5\nif n < 0 then set n to 0\nset volume output volume n",
    "louder": "set n to (output volume of (get volume settings)) + 5\nif n > 100 then set n to 100\nset volume output volume n",
    "mute": "if output muted of (get volume settings) then\nset volume without output muted\nelse\nset volume with output muted\nend if",
}


def backend():
    if platform.system() == "Darwin":
        return shutil.which("osascript"), "mac"
    if platform.system() == "Linux":
        for program in ("wpctl", "pactl"):
            executable = shutil.which(program)
            if executable:
                return executable, program
    return None, None


def set_level(level):
    """Sets the output volume to a whole percentage between 0 and 100."""
    if not isinstance(level, int) or isinstance(level, bool) or not 0 <= level <= 100:
        return False
    executable, kind = backend()
    if not executable:
        return False
    if kind == "mac":
        args = ["-e", f"set volume output volume {level}"]
    elif kind == "wpctl":
        args = ["set-volume", "@DEFAULT_AUDIO_SINK@", f"{level}%"]
    else:
        args = ["set-sink-volume", "@DEFAULT_SINK@", f"{level}%"]
    return _run(executable, args)


def _run(executable, args):
    try:
        return subprocess.run([executable, *args], check=False, timeout=4,
                              stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL,
                              stderr=subprocess.DEVNULL).returncode == 0
    except (OSError, subprocess.SubprocessError):
        return False


def execute(action):
    executable, kind = backend()
    if not executable or action not in ACTIONS:
        return False
    if kind == "mac":
        args = ["-e", MAC_SCRIPTS[action]]
    elif kind == "wpctl":
        if action == "mute":
            args = ["set-mute", "@DEFAULT_AUDIO_SINK@", "toggle"]
        else:
            args = ["set-volume", "-l", "1.0", "@DEFAULT_AUDIO_SINK@",
                    "5%+" if action == "louder" else "5%-"]
    else:
        if action == "mute":
            args = ["set-sink-mute", "@DEFAULT_SINK@", "toggle"]
        else:
            args = ["set-sink-volume", "@DEFAULT_SINK@", "+5%" if action == "louder" else "-5%"]
    try:
        return subprocess.run([executable, *args], check=False, timeout=4,
                              stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL,
                              stderr=subprocess.DEVNULL).returncode == 0
    except (OSError, subprocess.SubprocessError):
        return False
