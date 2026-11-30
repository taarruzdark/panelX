"""macOS privacy permissions the agent can use, with their state and a way to ask for each.

- Accessibility: needed to send keyboard shortcuts (Touch Bar widget). Queried with AXIsProcessTrusted; asking
  shows the system prompt and adds the agent's Python to the list in System Settings.
- Automation of System Events: also needed for shortcuts. macOS offers no silent query, so the state is unknown
  until a harmless request is made; that request itself shows the system prompt the first time.
- Local Network: needed for tablets on Wi-Fi (macOS 15 and later). It cannot be queried; it counts as granted
  once a tablet has reached the agent over Wi-Fi.
Everything here runs inside the agent process, so the answers are about the agent itself.
"""
import ctypes
import ctypes.util
import platform
import subprocess
import threading
import time

PANES = {
    "accessibility": "x-apple.systempreferences:com.apple.preference.security?Privacy_Accessibility",
    "automation": "x-apple.systempreferences:com.apple.preference.security?Privacy_Automation",
    "network": "x-apple.systempreferences:com.apple.preference.security?Privacy_LocalNetwork",
}


def _frameworks():
    services = ctypes.cdll.LoadLibrary("/System/Library/Frameworks/ApplicationServices.framework/ApplicationServices")
    foundation = ctypes.cdll.LoadLibrary("/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation")
    return services, foundation


def accessibility_trusted(prompt=False):
    if platform.system() != "Darwin":
        return None
    try:
        services, foundation = _frameworks()
        if not prompt:
            services.AXIsProcessTrusted.restype = ctypes.c_bool
            return bool(services.AXIsProcessTrusted())
        key = ctypes.c_void_p.in_dll(services, "kAXTrustedCheckOptionPrompt")
        true = ctypes.c_void_p.in_dll(foundation, "kCFBooleanTrue")
        keys, values = (ctypes.c_void_p * 1)(key), (ctypes.c_void_p * 1)(true)
        foundation.CFDictionaryCreate.restype = ctypes.c_void_p
        foundation.CFDictionaryCreate.argtypes = [ctypes.c_void_p, ctypes.c_void_p, ctypes.c_void_p, ctypes.c_long,
                                                  ctypes.c_void_p, ctypes.c_void_p]
        options = foundation.CFDictionaryCreate(
            None, keys, values, 1, ctypes.addressof(ctypes.c_char.in_dll(foundation, "kCFTypeDictionaryKeyCallBacks")),
            ctypes.addressof(ctypes.c_char.in_dll(foundation, "kCFTypeDictionaryValueCallBacks")))
        services.AXIsProcessTrustedWithOptions.restype = ctypes.c_bool
        services.AXIsProcessTrustedWithOptions.argtypes = [ctypes.c_void_p]
        trusted = bool(services.AXIsProcessTrustedWithOptions(options))
        foundation.CFRelease.argtypes = [ctypes.c_void_p]
        foundation.CFRelease(options)
        return trusted
    except (OSError, ValueError, AttributeError):
        return None


def automation_state():
    """Asks System Events for something harmless; macOS shows its permission prompt on the first call."""
    try:
        result = subprocess.run(["/usr/bin/osascript", "-e", 'tell application id "com.apple.systemevents" to count processes'],
                                capture_output=True, text=True, timeout=60, stdin=subprocess.DEVNULL)
    except (OSError, subprocess.SubprocessError):
        return "unknown"
    if result.returncode == 0:
        return "granted"
    return "missing" if "-1743" in result.stderr or "not allowed" in result.stderr.lower() else "unknown"


class Permissions:
    def __init__(self):
        self.mac = platform.system() == "Darwin"
        self.lock = threading.Lock()
        self.automation = "unknown"
        self.checking = False
        self.wifi_seen = 0.0

    def note_wifi_client(self):
        self.wifi_seen = time.time()

    def _check_automation(self):
        state = automation_state()
        with self.lock:
            self.automation = state
            self.checking = False

    def _watch_automation(self):
        deadline = time.time() + 180
        while time.time() < deadline:
            state = automation_state()
            with self.lock:
                self.automation = state
            if state == "granted":
                break
            time.sleep(3)
        with self.lock:
            self.checking = False

    def status(self):
        if not self.mac:
            return []
        trusted = accessibility_trusted()
        with self.lock:
            automation, checking = self.automation, self.checking
        return [
            {"id": "accessibility", "title": "Erişilebilirlik",
             "why": "Touch Bar tuşlarının Mac’e klavye kısayolu göndermesi için.",
             "state": "granted" if trusted else "missing" if trusted is False else "unknown"},
            {"id": "automation", "title": "Otomasyon · System Events",
             "why": "Kısayolların öndeki uygulamaya iletilmesi için.",
             "state": "checking" if checking else automation},
            {"id": "network", "title": "Yerel Ağ",
             "why": "Tabletin Wi-Fi üzerinden bu Mac’i bulup bağlanması için. Tablet Wi-Fi ile ilk bağlandığında doğrulanır.",
             "state": "granted" if self.wifi_seen else "unknown"},
        ]

    def request(self, ident):
        """Shows the system prompt where macOS has one, and opens the matching System Settings pane."""
        if not self.mac or ident not in PANES:
            return False
        if ident == "accessibility":
            if accessibility_trusted(prompt=True):
                return True
        elif ident == "automation":
            with self.lock:
                if self.checking:
                    return True
                denied = self.automation == "missing"
                self.checking = True
            if not denied:
                threading.Thread(target=self._check_automation, daemon=True).start()
                return True
            # Already refused once: macOS will not ask again, so open Settings and watch for the switch.
            threading.Thread(target=self._watch_automation, daemon=True).start()
        subprocess.Popen(["/usr/bin/open", PANES[ident]], stdin=subprocess.DEVNULL,
                         stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        return True
