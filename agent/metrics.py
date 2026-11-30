"""Sample local machine metrics once and share the reading across clients."""
import os
import shutil
import threading
import time

try:
    import psutil
except ImportError:
    psutil = None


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
        while not self.stop.wait(1):
            disk = shutil.disk_usage(self.disk_path)
            result = {"disk": {"total": disk.total, "used": disk.used}}
            if psutil:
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
            elif hasattr(os, "getloadavg"):
                result["loadAverage"] = round(os.getloadavg()[0], 2)
            self.snapshot = result

    def __enter__(self):
        self.thread.start()
        return self

    def __exit__(self, *_):
        self.stop.set()
        self.thread.join()
