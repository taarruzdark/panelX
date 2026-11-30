"""Claude Code and Codex session states and Codex quotas, read only from local files on this Mac.

Nothing here contacts a server or changes the tools' configuration:
- Claude Code keeps one ``~/.claude/sessions/<pid>.json`` per open session with a ``status`` field.
- Codex writes ``~/.codex/sessions/YYYY/MM/DD/rollout-*.jsonl`` with task events and its rate limits.
Claude plan limits come, like Vorssaint does it, from Claude Code itself: a ``get_usage`` control request to
``claude --print`` in stream-json mode. No prompt is sent, so it costs no tokens; Claude Code asks Anthropic with
its own sign-in, which this agent never reads. If that fails, the percentages the Claude desktop app saved in
``plan-usage-history.json`` are used instead.
"""
import select
import shutil
import subprocess
from datetime import datetime
import json
import os
import threading
import time
from pathlib import Path

CODEX_RECENT = 3 * 3600          # a finished Codex task stays listed as waiting this long
CODEX_STALE_WORK = 15 * 60       # a started task with no log activity this long is treated as abandoned
TAIL_BYTES = 256 * 1024
MAX_SESSIONS = 12


def _alive(pid):
    try:
        os.kill(int(pid), 0)
    except ProcessLookupError:
        return False
    except (PermissionError, ValueError, TypeError):
        return True
    return True


def _tail_lines(path, size=TAIL_BYTES):
    with open(path, "rb") as stream:
        stream.seek(0, os.SEEK_END)
        end = stream.tell()
        stream.seek(max(0, end - size))
        data = stream.read()
    lines = data.split(b"\n")
    if end > size:
        lines = lines[1:]  # first line is probably cut in half
    for raw in lines:
        if raw.strip():
            try:
                yield json.loads(raw)
            except ValueError:
                continue


def _first_line(path):
    try:
        with open(path, "rb") as stream:
            return json.loads(stream.readline(65536))
    except (OSError, ValueError):
        return None


def _label(cwd):
    name = Path(cwd).name if cwd else ""
    return name or "Oturum"


def claude_sessions(home):
    folder = home / ".claude" / "sessions"
    sessions = []
    try:
        files = list(folder.glob("*.json"))
    except OSError:
        return sessions
    for path in files:
        try:
            data = json.loads(path.read_text(encoding="utf-8"))
        except (OSError, ValueError):
            continue
        if not isinstance(data, dict) or not _alive(data.get("pid")):
            continue
        status = str(data.get("status") or "idle")
        working = status == "busy"
        title = str(data.get("name") or "").strip() or _label(data.get("cwd"))
        sessions.append({
            "tool": "Claude Code" if data.get("entrypoint") != "claude-desktop" else "Claude",
            "title": title[:80],
            "project": _label(data.get("cwd"))[:60],
            "state": "working" if working else "waiting",
            "detail": status,
            "since": int(data.get("statusUpdatedAt") or data.get("updatedAt") or 0) // 1000,
        })
    return sessions


def codex_scan(home, now):
    """Returns recent Codex sessions and the newest rate-limit reading."""
    root = home / ".codex" / "sessions"
    sessions, quota, quota_time = [], None, 0
    seen = set()
    try:
        days = sorted((p for p in root.glob("*/*/*") if p.is_dir()), reverse=True)[:3]
    except OSError:
        return sessions, None
    files = []
    for day in days:
        for path in day.glob("rollout-*.jsonl"):
            try:
                files.append((path.stat().st_mtime, path))
            except OSError:
                pass
    files.sort(reverse=True)
    for mtime, path in files[:20]:
        last_event, last_time = None, mtime
        try:
            for entry in _tail_lines(path):
                payload = entry.get("payload") or {}
                kind = payload.get("type")
                if entry.get("type") == "event_msg" and kind in ("task_started", "task_complete", "turn_aborted"):
                    last_event = kind
                if kind == "token_count":
                    limits = payload.get("rate_limits") or {}
                    if (limits.get("primary") or limits.get("secondary")) and mtime >= quota_time:
                        quota, quota_time = limits, mtime
        except OSError:
            continue
        age = now - mtime
        if last_event == "task_started" and age < CODEX_STALE_WORK:
            state = "working"
        elif last_event in ("task_complete", "turn_aborted") and age < CODEX_RECENT:
            state = "waiting"
        else:
            continue
        meta = (_first_line(path) or {}).get("payload") or {}
        if meta.get("cwd") in seen:
            continue  # files are newest first, so the first one per folder is the live one
        seen.add(meta.get("cwd"))
        sessions.append({"tool": "Codex", "title": _label(meta.get("cwd"))[:80], "project": _label(meta.get("cwd"))[:60],
                         "state": state, "detail": last_event, "since": int(mtime)})
    return sessions, quota


CLAUDE_INTERVAL = 300
CLAUDE_ARGS = ["--print", "--input-format", "stream-json", "--output-format", "stream-json", "--verbose",
               "--tools", "", "--mcp-config", '{"mcpServers":{}}', "--strict-mcp-config",
               "--settings", '{"disableAllHooks":true}', "--setting-sources", "", "--no-session-persistence"]
CLAUDE_WINDOWS = (("five_hour", "5 saat"), ("seven_day", "Haftalık"), ("seven_day_opus", "Haftalık Opus"),
                  ("seven_day_sonnet", "Haftalık Sonnet"))


def claude_binary(home):
    for candidate in (shutil.which("claude"), "/opt/homebrew/bin/claude", "/usr/local/bin/claude",
                      str(home / ".local" / "bin" / "claude"), str(home / ".claude" / "local" / "claude")):
        if candidate and os.path.isfile(candidate) and os.access(candidate, os.X_OK):
            return candidate
    return None


def _epoch(text):
    try:
        return int(datetime.fromisoformat(str(text).replace("Z", "+00:00")).timestamp())
    except (TypeError, ValueError):
        return 0


def ask_claude_code(binary, wait=12.0):
    """Runs one usage request; returns Claude Code's rate_limits object or None."""
    env = {**os.environ, "DISABLE_AUTOUPDATER": "1", "DISABLE_TELEMETRY": "1", "DISABLE_ERROR_REPORTING": "1"}
    try:
        process = subprocess.Popen([binary, *CLAUDE_ARGS], stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                   stderr=subprocess.DEVNULL, env=env, cwd=str(Path.home()))
    except OSError:
        return None
    request = 0

    def ask():
        nonlocal request
        request += 1
        line = {"type": "control_request", "request_id": f"usage-{request}", "request": {"subtype": "get_usage"}}
        process.stdin.write((json.dumps(line) + "\n").encode())
        process.stdin.flush()

    try:
        ask()
        deadline, buffer, next_ask = time.monotonic() + wait, b"", time.monotonic() + 2.5
        while time.monotonic() < deadline:
            ready, _, _ = select.select([process.stdout], [], [], 0.25)
            if ready:
                chunk = os.read(process.stdout.fileno(), 65536)
                if not chunk:
                    break
                buffer += chunk
                while b"\n" in buffer:
                    raw, buffer = buffer.split(b"\n", 1)
                    try:
                        message = json.loads(raw)
                    except ValueError:
                        continue
                    if message.get("type") != "control_response":
                        continue
                    limits = ((message.get("response") or {}).get("response") or {}).get("rate_limits")
                    if isinstance(limits, dict):
                        return limits
            if time.monotonic() > next_ask:
                ask()  # the first answer often arrives before Claude Code has fetched the limits
                next_ask = time.monotonic() + 2.5
    except (OSError, ValueError, BrokenPipeError):
        return None
    finally:
        try:
            process.stdin.close()
        except OSError:
            pass
        process.terminate()
        try:
            process.wait(timeout=3)
        except subprocess.TimeoutExpired:
            process.kill()
    return None


def claude_desktop_quota(home):
    """Last percentages the Claude desktop app saved; no reset times are stored there."""
    path = home / "Library" / "Application Support" / "Claude" / "plan-usage-history.json"
    try:
        samples = json.loads(path.read_text(encoding="utf-8")).get("samples") or []
    except (OSError, ValueError, AttributeError):
        return None
    latest = max((s for s in samples if isinstance(s, dict) and isinstance(s.get("u"), dict)),
                 key=lambda s: s.get("t") or 0, default=None)
    if not latest:
        return None
    windows = []
    for key, label in (("fh", "5 saat"), ("sd", "Haftalık")):
        if isinstance(latest["u"].get(key), (int, float)):
            windows.append({"label": label, "usedPercent": float(latest["u"][key]), "resetsAt": 0})
    return {"tool": "Claude", "plan": "", "windows": windows, "updatedAt": int((latest.get("t") or 0) / 1000),
            "source": "Claude uygulaması"} if windows else None


class ClaudeQuota:
    """Refreshes Claude limits in the background every five minutes while tablets keep asking."""

    def __init__(self, home):
        self.home = home
        self.value, self.checked, self.wanted = None, 0.0, 0.0
        self.running = False
        self.lock = threading.Lock()

    def get(self):
        now = time.time()
        with self.lock:
            self.wanted = now
            if not self.running and now - self.checked > CLAUDE_INTERVAL:
                self.running = True
                threading.Thread(target=self._refresh, daemon=True).start()
            return self.value

    def _refresh(self):
        result = None
        binary = claude_binary(self.home)
        limits = ask_claude_code(binary) if binary else None
        if limits:
            windows = []
            for key, label in CLAUDE_WINDOWS:
                window = limits.get(key)
                if isinstance(window, dict) and isinstance(window.get("utilization"), (int, float)):
                    windows.append({"label": label, "usedPercent": float(window["utilization"]),
                                    "resetsAt": _epoch(window.get("resets_at"))})
            if windows:
                result = {"tool": "Claude", "plan": "", "windows": windows, "updatedAt": int(time.time()),
                          "source": "Claude Code"}
        if result is None:
            result = claude_desktop_quota(self.home)
        with self.lock:
            if result is not None or self.value is None:
                self.value = result
            self.checked = time.time()
            self.running = False


def _window(limit, name):
    if not isinstance(limit, dict) or limit.get("used_percent") is None:
        return None
    minutes = limit.get("window_minutes") or 0
    label = name or ("5 saat" if minutes == 300 else "Haftalık" if minutes == 10080 else f"{minutes // 60} saat")
    return {"label": label, "usedPercent": float(limit["used_percent"]), "resetsAt": int(limit.get("resets_at") or 0)}


class AiSessions:
    """Caches the scan for a few seconds; status requests arrive every two seconds per tablet."""

    def __init__(self, home=None, ttl=3.0):
        self.home = Path(home) if home else Path.home()
        self.ttl = ttl
        self.lock = threading.Lock()
        self.cached, self.at = None, 0.0
        self.claude = ClaudeQuota(self.home)

    def snapshot(self):
        with self.lock:
            now = time.time()
            if self.cached is not None and now - self.at < self.ttl:
                return self.cached
            sessions = claude_sessions(self.home)
            codex, limits = codex_scan(self.home, now)
            sessions += codex
            sessions.sort(key=lambda s: (s["state"] != "waiting", -s["since"]))
            quotas = []
            claude = self.claude.get()
            if claude:
                quotas.append(claude)
            if limits:
                windows = [w for w in (_window(limits.get("primary"), None), _window(limits.get("secondary"), None)) if w]
                if windows:
                    quotas.append({"tool": "Codex", "plan": limits.get("plan_type") or "", "windows": windows})
            self.cached = {"sessions": sessions[:MAX_SESSIONS], "quotas": quotas,
                           "waiting": sum(1 for s in sessions if s["state"] == "waiting")}
            self.at = now
            return self.cached
