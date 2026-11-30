"""Advertise a stable DNS-SD service and refresh its IPv4 addresses."""
import ipaddress
import socket
import threading

SERVICE_TYPE = "_yerelpanel._tcp.local."


def hostname(agent_id):
    return f"yp-{agent_id}.local"


class Discovery:
    def __init__(self, agent_id, port):
        import ifaddr
        from zeroconf import IPVersion, ServiceInfo, Zeroconf

        self.ifaddr = ifaddr
        self.info_class = ServiceInfo
        self.name = f"YerelPanel-{agent_id}.{SERVICE_TYPE}"
        self.host = hostname(agent_id) + "."
        self.port = port
        self.zeroconf_class = Zeroconf
        self.ip_version = IPVersion.V4Only
        self.zeroconf = None
        self.stop = threading.Event()
        self.addresses = []
        self.thread = threading.Thread(target=self.run, daemon=True)

    def refresh(self):
        addresses = sorted({
            socket.inet_aton(item.ip)
            for adapter in self.ifaddr.get_adapters()
            for item in adapter.ips
            if isinstance(item.ip, str)
            and not ipaddress.ip_address(item.ip).is_loopback
        })
        if addresses == self.addresses:
            return
        if self.zeroconf is not None:
            self.zeroconf.close()
            self.zeroconf = None
        self.addresses = []
        if addresses:
            info = self.info_class(SERVICE_TYPE, self.name, addresses=addresses,
                                   port=self.port, server=self.host)
            zeroconf = self.zeroconf_class(ip_version=self.ip_version)
            try:
                zeroconf.register_service(info)
            except BaseException:
                zeroconf.close()
                raise
            self.zeroconf = zeroconf
            self.addresses = addresses

    def run(self):
        while not self.stop.wait(5):
            try:
                self.refresh()
            except (OSError, RuntimeError) as error:
                print(f"Yerel keşif güncellenemedi: {error}", flush=True)

    def __enter__(self):
        try:
            self.refresh()
            self.thread.start()
            return self
        except BaseException:
            if self.zeroconf is not None:
                self.zeroconf.close()
            raise

    def __exit__(self, *_):
        self.stop.set()
        self.thread.join()
        if self.zeroconf is not None:
            self.zeroconf.close()
