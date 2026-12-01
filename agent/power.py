"""The Mac's battery in detail: charge, charging state, time left, power draw, cycles and health.

Everything is read locally from the battery's own registry entry (ioreg) and, once an hour, the health summary from
system_profiler. Desktop Macs have no battery; they report only their power source.
"""
import platform
import re
import subprocess
import threading
import time

TTL, HEALTH_TTL = 10, 3600


def _run(args, timeout=5):
    try:
        return subprocess.run(args, capture_output=True, text=True, timeout=timeout, stdin=subprocess.DEVNULL).stdout
    except (OSError, subprocess.SubprocessError):
        return ""


def _signed(value):
    """ioreg prints some signed 64-bit numbers as unsigned."""
    value = int(value)
    return value - (1 << 64) if value >= 1 << 63 else value


def parse_ioreg(text):
    values = {}
    for key, raw in re.findall(r'"([A-Za-z0-9]+)" = (Yes|No|-?\d+)', text):
        if key not in values:
            values[key] = raw == "Yes" if raw in ("Yes", "No") else int(raw)
    watts = re.search(r'"AdapterDetails" = \{[^}]*"Watts"=(\d+)', text)
    if watts:
        values["AdapterWatts"] = int(watts.group(1))
    return values


class Power:
    def __init__(self):
        self.available = platform.system() == "Darwin"
        self.lock = threading.Lock()
        self.cached, self.at = None, 0.0
        self.health, self.health_at, self.health_busy = None, 0.0, False

    def snapshot(self):
        if not self.available:
            return None
        with self.lock:
            if self.cached is not None and time.monotonic() - self.at < TTL:
                return self.cached
        values = parse_ioreg(_run(["/usr/sbin/ioreg", "-rw0", "-c", "AppleSmartBattery"]))
        if not values.get("BatteryInstalled"):
            data = {"present": False}
        else:
            remaining = values.get("TimeRemaining")
            to_full = values.get("AvgTimeToFull")
            external, charging = bool(values.get("ExternalConnected")), bool(values.get("IsCharging"))
            volts = values.get("Voltage", 0) / 1000
            amps = _signed(values.get("InstantAmperage", values.get("Amperage", 0))) / 1000
            data = {"present": True, "percent": values.get("CurrentCapacity"), "charging": charging,
                    "external": external, "full": bool(values.get("FullyCharged")),
                    # Minutes; 65535 means macOS is still estimating.
                    "minutesLeft": remaining if not external and remaining and remaining < 65535 else None,
                    "minutesToFull": to_full if charging and to_full and to_full < 65535 else None,
                    "watts": round(abs(volts * amps), 1) if volts and amps else None,
                    "adapterWatts": values.get("AdapterWatts"), "cycles": values.get("CycleCount"),
                    "designCycles": values.get("DesignCycleCount9C")}
            data.update(self._health())
        with self.lock:
            self.cached, self.at = data, time.monotonic()
        return data

    def _health(self):
        with self.lock:
            stale = time.monotonic() - self.health_at > HEALTH_TTL or self.health is None
            if stale and not self.health_busy:
                self.health_busy = True
                threading.Thread(target=self._read_health, daemon=True).start()
            return dict(self.health or {})

    def _read_health(self):
        text = _run(["/usr/sbin/system_profiler", "SPPowerDataType"], timeout=20)
        health = {}
        condition = re.search(r"Condition:\s*(.+)", text)
        capacity = re.search(r"Maximum Capacity:\s*%?\s*(\d+)\s*%?", text)
        if condition:
            health["condition"] = condition.group(1).strip()
        if capacity:
            health["capacity"] = int(capacity.group(1))
        with self.lock:
            self.health, self.health_at, self.health_busy = health, time.monotonic(), False
            if self.cached:
                self.cached = {**self.cached, **health}
