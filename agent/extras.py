"""Local readings for extra widgets: busiest processes, volume level, Docker containers, device batteries, volumes.

Everything is read on this computer and nothing here changes it. Sampling runs only while a tablet has asked
within the last minute, and the slow sources (Docker, Bluetooth) refresh less often than the fast ones.
"""
import json
import os
import platform
import re
import shutil
import subprocess
import threading
import time

try:
    import psutil
except ImportError:
    psutil = None

IDLE_AFTER = 60
TOP_PROCESSES = 8


def _run(args, timeout=4):
    try:
        result = subprocess.run(args, capture_output=True, text=True, timeout=timeout, stdin=subprocess.DEVNULL)
        return result.stdout if result.returncode == 0 else None
    except (OSError, subprocess.SubprocessError):
        return None


def volume_level():
    if platform.system() != "Darwin":
        return None
    output = _run(["osascript", "-e", "get volume settings"])
    if not output:
        return None
    level = re.search(r"output volume:(\d+)", output)
    muted = re.search(r"output muted:(true|false)", output)
    if not level:
        return None
    return {"level": int(level.group(1)), "muted": bool(muted and muted.group(1) == "true")}


def docker_containers():
    docker = shutil.which("docker") or next((p for p in (os.path.expanduser("~/.docker/bin/docker"),
                                                          "/usr/local/bin/docker", "/opt/homebrew/bin/docker")
                                             if os.path.isfile(p)), None)
    if not docker:
        return None
    output = _run([docker, "ps", "--all", "--format", "{{json .}}"], timeout=5)
    if output is None:
        return {"running": False, "containers": []}
    containers = []
    for line in output.splitlines():
        try:
            item = json.loads(line)
        except ValueError:
            continue
        containers.append({"name": str(item.get("Names", ""))[:60], "image": str(item.get("Image", ""))[:60],
                           "state": str(item.get("State", "")), "status": str(item.get("Status", ""))[:60]})
    containers.sort(key=lambda c: (c["state"] != "running", c["name"]))
    return {"running": True, "containers": containers[:12]}


def device_batteries():
    """Apple keyboards, mice and trackpads from ioreg; AirPods-style cases from system_profiler."""
    if platform.system() != "Darwin":
        return None
    devices = []
    output = _run(["ioreg", "-r", "-k", "BatteryPercent", "-l"]) or ""
    name = None
    for line in output.splitlines():
        product = re.search(r'"Product" = "([^"]+)"', line)
        if product:
            name = product.group(1)
        percent = re.search(r'"BatteryPercent" = (\d+)', line)
        if percent and name:
            devices.append({"name": name[:40], "percent": int(percent.group(1))})
            name = None
    profile = _run(["system_profiler", "SPBluetoothDataType", "-json"], timeout=10)
    try:
        data = json.loads(profile) if profile else {}
    except ValueError:
        data = {}
    for controller in data.get("SPBluetoothDataType", []):
        for entry in controller.get("device_connected", []) or []:
            for device, info in entry.items():
                if not isinstance(info, dict):
                    continue
                for key, label in (("device_batteryLevelMain", ""), ("device_batteryLevelLeft", " (sol)"),
                                   ("device_batteryLevelRight", " (sağ)"), ("device_batteryLevelCase", " (kutu)")):
                    value = str(info.get(key, "")).rstrip("%")
                    if value.isdigit() and not any(d["name"] == device[:40] + label for d in devices):
                        devices.append({"name": (device[:40] + label), "percent": int(value)})
    return devices


def volumes():
    if not psutil:
        return None
    result = []
    for part in psutil.disk_partitions(all=False):
        mount = part.mountpoint
        # On macOS "/" is the sealed read-only system; the user's data lives on /System/Volumes/Data.
        main = mount == "/System/Volumes/Data" or (mount == "/" and platform.system() != "Darwin")
        if not main and not (mount.startswith(("/Volumes/", "/media/", "/mnt/")) and mount != "/Volumes/Recovery"):
            continue
        if "ro" in part.opts.split(",") and not main:
            continue
        try:
            usage = psutil.disk_usage(mount)
        except OSError:
            continue
        name = "Bu bilgisayar" if main else os.path.basename(mount)
        result.append({"name": name[:40], "used": usage.used, "total": usage.total})
    return result[:6]


class Extras:
    def __init__(self):
        self.lock = threading.Lock()
        self.data = {}
        self.wanted = 0.0
        self.thread = None
        self.processes = {}

    def snapshot(self):
        with self.lock:
            self.wanted = time.monotonic()
            if self.thread is None or not self.thread.is_alive():
                self.thread = threading.Thread(target=self.loop, name="yerel-extras", daemon=True)
                self.thread.start()
            return dict(self.data)

    def top_processes(self):
        if not psutil:
            return None
        seen, rows = set(), []
        for process in psutil.process_iter(["pid", "name", "memory_info"]):
            pid = process.info["pid"]
            seen.add(pid)
            tracked = self.processes.setdefault(pid, process)
            try:
                cpu = tracked.cpu_percent(None)
            except (psutil.NoSuchProcess, psutil.AccessDenied, psutil.ZombieProcess):
                continue
            memory = process.info.get("memory_info")
            rows.append({"name": str(process.info.get("name") or "?")[:40], "cpu": round(cpu, 1),
                         "memory": int(memory.rss) if memory else 0})
        for pid in list(self.processes):
            if pid not in seen:
                del self.processes[pid]
        rows.sort(key=lambda r: (r["cpu"], r["memory"]), reverse=True)
        return rows[:TOP_PROCESSES]

    def loop(self):
        tick = 0
        while time.monotonic() - self.wanted < IDLE_AFTER:
            update = {"processes": self.top_processes(), "volume": volume_level()}
            if tick % 5 == 0:
                update["volumes"] = volumes()
                update["docker"] = docker_containers()
            if tick % 30 == 0:
                update["devices"] = device_batteries()
            with self.lock:
                self.data.update({key: value for key, value in update.items()})
            tick += 1
            time.sleep(2)
