"""Sample local machine metrics once and share the reading across clients."""
import os
import platform
import shutil
import subprocess
import threading
import time

try:
    import psutil
except ImportError:
    psutil = None


PRESSURE = {1: "normal", 2: "warning", 4: "critical"}


def memory_pressure():
    """macOS memory pressure level from sysctl; None elsewhere or when unavailable."""
    if platform.system() != "Darwin":
        return None
    try:
        level = int(subprocess.run(["/usr/sbin/sysctl", "-n", "kern.memorystatus_vm_pressure_level"],
                                   capture_output=True, text=True, timeout=2).stdout.strip())
    except (OSError, ValueError, subprocess.SubprocessError):
        return None
    return PRESSURE.get(level)


class Metrics:
    def __init__(self, disk_path):
        self.disk_path = disk_path
        self.stop = threading.Event()
        self.snapshot = {}
        self.thread = threading.Thread(target=self.sample, name="yerel-metrics", daemon=True)

    def sample(self):
        if psutil:
            psutil.cpu_percent()
        previous = None
        counter, pressure = 0, None
        while not self.stop.wait(1):
            disk = shutil.disk_usage(self.disk_path)
            result = {"disk": {"total": disk.total, "used": disk.used}}
            if psutil:
                try:
                    battery = psutil.sensors_battery()
                except (OSError, RuntimeError, AttributeError):
                    battery = None
                if battery is not None:
                    result["battery"] = {"percent": round(battery.percent), "charging": bool(battery.power_plugged)}
                result["uptime"] = int(time.time() - psutil.boot_time())
                memory = psutil.virtual_memory()
                result["memory"] = {"total": memory.total, "used": memory.total - memory.available}
                result["cpuPercent"] = psutil.cpu_percent()
                net = psutil.net_io_counters()
                now = time.monotonic()
                if net is not None and previous is not None:
                    prior_time, sent, received = previous
                    result["network"] = {
                        "sentPerSecond": round(max(0, net.bytes_sent - sent) / (now - prior_time)),
                        "receivedPerSecond": round(max(0, net.bytes_recv - received) / (now - prior_time)),
                    }
                previous = (now, net.bytes_sent, net.bytes_recv) if net is not None else None
            if counter % 5 == 0:
                pressure = memory_pressure()
            if pressure:
                result["memoryPressure"] = pressure
            counter += 1
            if not psutil and hasattr(os, "getloadavg"):
                result["loadAverage"] = round(os.getloadavg()[0], 2)
            self.snapshot = result

    def __enter__(self):
        self.thread.start()
        return self

    def __exit__(self, *_):
        self.stop.set()
        self.thread.join()
