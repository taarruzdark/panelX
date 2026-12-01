"""Lets a paired tablet answer Claude Code: permission prompts and replies when a turn ends.

Claude Code runs ``yerel_panel_claude_hook.py`` (installed into ``~/.claude/settings.json`` only when the user
presses Install in the management page). The hook asks this agent over loopback with a secret, the request shows
on the tablet, and the tablet's answer goes back to the hook. The hook only waits while nobody has used the Mac's
keyboard or mouse for a while, so at the desk everything stays in the terminal as before.
"""
import json
import os
import secrets
import shutil
import sys
import threading
import time
import uuid
from pathlib import Path

HOOK_SCRIPT = Path(__file__).resolve().parent / "yerel_panel_claude_hook.py"
MARKER = "yerel_panel_claude_hook.py"
REQUEST_LIFETIME = 15 * 60
EVENTS = (("PermissionRequest", "permission", 330), ("Stop", "stop", 630),
          ("UserPromptSubmit", "prompt", 5), ("PostToolUse", "tool", 5))


class Bridge:
    def __init__(self, state_dir, port):
        # Absolute: Claude Code runs the hook from each session's own folder.
        self.config_path = Path(state_dir).resolve() / "claude-hook.json"
        self.port = port
        self.lock = threading.Condition()
        self.requests = {}
        self.secret = self._secret()

    def _secret(self):
        try:
            data = json.loads(self.config_path.read_text(encoding="utf-8"))
            if isinstance(data.get("secret"), str) and len(data["secret"]) >= 32:
                return data["secret"]
        except (OSError, ValueError):
            pass
        return secrets.token_hex(32)

    def write_config(self):
        """The hook reads the port and secret from here; the file is private to the user."""
        data = {"port": self.port, "secret": self.secret, "awayAfter": 60, "permissionWait": 300, "replyWait": 600}
        self.config_path.parent.mkdir(parents=True, exist_ok=True)
        temporary = self.config_path.with_suffix(".tmp")
        temporary.write_text(json.dumps(data), encoding="utf-8")
        temporary.chmod(0o600)
        temporary.replace(self.config_path)

    def authorized(self, header):
        return isinstance(header, str) and secrets.compare_digest(header, self.secret)

    # ---- requests ------------------------------------------------------------------------------

    def _expire(self):
        now = time.time()
        for ident in [i for i, r in self.requests.items() if now - r["created"] > REQUEST_LIFETIME]:
            del self.requests[ident]

    def create(self, body):
        kind = body.get("kind")
        if kind not in ("permission", "reply"):
            return None
        text = lambda key, limit: str(body.get(key) or "")[:limit]
        request = {"id": uuid.uuid4().hex, "kind": kind, "session": text("session", 80), "project": text("project", 80),
                   "title": text("title", 120), "tool": text("tool", 60), "detail": text("detail", 1200),
                   "created": time.time(), "answer": None}
        with self.lock:
            self._expire()
            # One open card per session and kind: a newer prompt replaces an older one.
            for ident in [i for i, r in self.requests.items()
                          if r["session"] == request["session"] and r["kind"] == kind and r["answer"] is None]:
                del self.requests[ident]
            self.requests[request["id"]] = request
            self.lock.notify_all()
        return request["id"]

    def wait(self, ident, seconds):
        deadline = time.time() + max(0.0, min(float(seconds), 10.0))
        with self.lock:
            while True:
                request = self.requests.get(ident)
                if request is None:
                    return {"state": "gone"}
                if request["answer"] is not None:
                    del self.requests[ident]
                    return {"state": "answered", "answer": request["answer"]}
                left = deadline - time.time()
                if left <= 0:
                    return {"state": "waiting"}
                self.lock.wait(left)

    def cancel(self, ident=None, session=None, kind=None):
        with self.lock:
            for key in list(self.requests):
                request = self.requests[key]
                if key == ident or (session and request["session"] == session and (kind is None or request["kind"] == kind)):
                    del self.requests[key]
            self.lock.notify_all()

    def answer(self, ident, body):
        """Answers from the tablet: {"allow": bool} for permission, {"reply": text} or {"dismiss": true} for replies."""
        with self.lock:
            request = self.requests.get(ident)
            if request is None or request["answer"] is not None:
                return False
            if request["kind"] == "permission" and isinstance(body.get("allow"), bool):
                request["answer"] = {"allow": body["allow"]}
            elif request["kind"] == "reply" and body.get("dismiss") is True:
                request["answer"] = {"dismiss": True}
            elif request["kind"] == "reply" and isinstance(body.get("reply"), str) and 0 < len(body["reply"].strip()) <= 4000:
                request["answer"] = {"reply": body["reply"].strip()}
            else:
                return False
            self.lock.notify_all()
            return True

    def public(self):
        with self.lock:
            self._expire()
            return [{key: r[key] for key in ("id", "kind", "session", "project", "title", "tool", "detail")}
                    | {"created": int(r["created"])}
                    for r in sorted(self.requests.values(), key=lambda r: r["created"]) if r["answer"] is None]

    # ---- install into Claude Code ---------------------------------------------------------------

    @staticmethod
    def settings_path():
        return Path.home() / ".claude" / "settings.json"

    def installed(self):
        try:
            return MARKER in self.settings_path().read_text(encoding="utf-8")
        except OSError:
            return False

    def _command(self, event):
        if os.name == "nt":
            # Double quotes read the same in cmd.exe and in Git Bash, the two shells Claude Code uses on Windows. The
            # script always exits 0; a missing Python gives cmd's 9009, which Claude Code shows but never treats as
            # "block" (only exit code 2 does).
            quote = lambda value: '"' + str(value).replace('"', '') + '"'
            return f"{quote(sys.executable)} {quote(HOOK_SCRIPT)} {event} {quote(self.config_path)}"
        quote = lambda value: "'" + str(value).replace("'", "'\\''") + "'"
        # "|| true": if the agent is moved or removed, Python's exit code 2 must not read as "block" to Claude Code.
        return f"{quote(sys.executable)} {quote(HOOK_SCRIPT)} {event} {quote(self.config_path)} || true"

    def current(self):
        """True when the installed hooks point at this agent's script, Python and config."""
        try:
            text = self.settings_path().read_text(encoding="utf-8")
        except OSError:
            return False
        return all(self._command(name).replace("\\", "\\\\").replace('"', '\\"') in text for _, name, _ in EVENTS)

    def install(self, enable):
        """Adds or removes this agent's hooks. Other hooks are kept; a backup is written next to the file first."""
        path = self.settings_path()
        try:
            original = path.read_text(encoding="utf-8") if path.exists() else "{}"
            settings = json.loads(original or "{}")
        except (OSError, ValueError):
            return False, "~/.claude/settings.json okunamadı veya geçerli JSON değil; dosyaya dokunulmadı."
        if not isinstance(settings, dict):
            return False, "~/.claude/settings.json beklenen biçimde değil; dosyaya dokunulmadı."
        hooks = settings.get("hooks") if isinstance(settings.get("hooks"), dict) else {}
        for event, _, _ in EVENTS:
            groups = hooks.get(event) if isinstance(hooks.get(event), list) else []
            kept = []
            for group in groups:
                if not isinstance(group, dict):
                    kept.append(group)
                    continue
                handlers = [h for h in group.get("hooks", []) if not (isinstance(h, dict) and MARKER in str(h.get("command", "")))]
                if handlers:
                    kept.append({**group, "hooks": handlers})
            hooks[event] = kept
        if enable:
            self.write_config()
            for event, name, timeout in EVENTS:
                group = {"hooks": [{"type": "command", "command": self._command(name), "timeout": timeout}]}
                if event in ("PermissionRequest", "PostToolUse"):
                    group["matcher"] = "*"
                hooks[event].append(group)
        hooks = {event: groups for event, groups in hooks.items() if groups}
        if hooks:
            settings["hooks"] = hooks
        else:
            settings.pop("hooks", None)
        try:
            path.parent.mkdir(parents=True, exist_ok=True)
            if path.exists():
                shutil.copy2(path, path.with_name("settings.json.yerel-panel-yedek"))
            temporary = path.with_name("settings.json.yerel-panel-tmp")
            temporary.write_text(json.dumps(settings, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
            temporary.replace(path)
        except OSError:
            return False, "~/.claude/settings.json yazılamadı."
        with self.lock:
            self.requests.clear()
            self.lock.notify_all()
        return True, "Kuruldu." if enable else "Kaldırıldı."
