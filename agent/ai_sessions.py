"""Claude Code and Codex session states and Codex quotas, read only from local files on this Mac.

Nothing here contacts a server or changes the tools' configuration:
- Claude Code keeps one ``~/.claude/sessions/<pid>.json`` per open session with a ``status`` field.
- Codex writes ``~/.codex/sessions/YYYY/MM/DD/rollout-*.jsonl`` with task events and its rate limits.
Claude plan limits come from Claude Code itself: a ``get_usage`` control request to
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
        if data.get("kind", "interactive") != "interactive":
            continue  # print/SDK runs, such as this agent's own quota check, are not sessions anyone answers
        # Claude Code writes "busy" while it works, "waiting" (with waitingFor) when it needs you, such as a
        # permission or a question, and "idle" once the turn is over. Only "waiting" asks for a reply.
        status = str(data.get("status") or "idle")
        waiting_for = data.get("waitingFor") if isinstance(data.get("waitingFor"), str) else ""
        state = "working" if status == "busy" else "waiting" if status == "waiting" or waiting_for else "done"
        title = str(data.get("name") or "").strip() or _label(data.get("cwd"))
        sessions.append({
            "tool": "Claude Code" if data.get("entrypoint") != "claude-desktop" else "Claude",
            "title": title[:80],
            "project": _label(data.get("cwd"))[:60],
            "state": state,
            "detail": waiting_for or status,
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
        return sessions, None, 0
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
                    stamp = _epoch(entry.get("timestamp")) or mtime
                    if (limits.get("primary") or limits.get("secondary")) and stamp >= quota_time:
                        quota, quota_time = limits, stamp
        except OSError:
            continue
        age = now - mtime
        if last_event == "task_started" and age < CODEX_STALE_WORK:
            state = "working"
        elif last_event in ("task_complete", "turn_aborted") and age < CODEX_RECENT:
            state = "done"  # Codex logs no approval prompts; a finished task waits for nothing
        else:
            continue
        meta = (_first_line(path) or {}).get("payload") or {}
        if meta.get("cwd") in seen:
            continue  # files are newest first, so the first one per folder is the live one
        seen.add(meta.get("cwd"))
        sessions.append({"tool": "Codex", "title": _label(meta.get("cwd"))[:80], "project": _label(meta.get("cwd"))[:60],
                         "state": state, "detail": last_event, "since": int(mtime)})
    return sessions, quota, quota_time


CLAUDE_INTERVAL = 60
CODEX_INTERVAL = 60
CLAUDE_KINDS = {"session": "5 saat", "weekly_all": "Haftalık", "weekly_sonnet": "Haftalık Sonnet",
                "weekly_opus": "Haftalık Opus"}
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


def codex_binary(home):
    for candidate in (shutil.which("codex"), "/opt/homebrew/bin/codex", "/usr/local/bin/codex",
                      str(home / ".codex" / "bin" / "codex"),
                      "/Applications/ChatGPT.app/Contents/Resources/codex-cli/bin/codex",
                      "/Applications/Codex.app/Contents/Resources/codex"):
        if candidate and os.path.isfile(candidate) and os.access(candidate, os.X_OK):
            return candidate
    return None


def ask_codex(binary, wait=12.0):
    """Asks `codex app-server` for the account's rate limits (account/rateLimits/read); sends no prompt."""
    try:
        process = subprocess.Popen([binary, "app-server"], stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                   stderr=subprocess.DEVNULL, cwd=str(Path.home()))
    except OSError:
        return None

    def send(message):
        process.stdin.write((json.dumps(message) + "\n").encode())
        process.stdin.flush()

    try:
        send({"jsonrpc": "2.0", "id": 1, "method": "initialize",
              "params": {"clientInfo": {"name": "yerel-panel", "version": "1"}}})
        deadline, buffer, asked = time.monotonic() + wait, b"", False
        while time.monotonic() < deadline:
            ready, _, _ = select.select([process.stdout], [], [], 0.25)
            if not ready:
                continue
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
                if message.get("id") == 1 and not asked:
                    send({"jsonrpc": "2.0", "method": "initialized"})
                    send({"jsonrpc": "2.0", "id": 2, "method": "account/rateLimits/read"})
                    asked = True
                elif message.get("id") == 2:
                    return message.get("result")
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


def codex_live(home):
    binary = codex_binary(home)
    result = ask_codex(binary) if binary else None
    limits = (result or {}).get("rateLimits") if isinstance(result, dict) else None
    if not isinstance(limits, dict):
        return None
    windows = []
    for key in ("primary", "secondary"):
        window = limits.get(key)
        if isinstance(window, dict) and isinstance(window.get("usedPercent"), (int, float)):
            minutes = window.get("windowDurationMins") or 0
            label = "5 saat" if minutes == 300 else "Haftalık" if minutes == 10080 else f"{minutes // 60} saat"
            windows.append({"label": label, "usedPercent": float(window["usedPercent"]),
                            "resetsAt": int(window.get("resetsAt") or 0)})
    if not windows:
        return None
    return {"tool": "Codex", "plan": limits.get("planType") or "", "windows": windows, "updatedAt": int(time.time()),
            "source": "Codex", "limitReached": bool(limits.get("rateLimitReachedType"))}


class Poller:
    """Runs a slow fetch in the background at most once per interval while tablets keep asking."""

    def __init__(self, fetch, interval):
        self.fetch, self.interval = fetch, interval
        self.value, self.checked, self.running = None, 0.0, False
        self.lock = threading.Lock()

    def get(self):
        with self.lock:
            if not self.running and time.time() - self.checked > self.interval:
                self.running = True
                threading.Thread(target=self._refresh, daemon=True).start()
            return self.value

    def _refresh(self):
        try:
            result = self.fetch()
        except Exception:  # a broken CLI must never stop the status endpoint
            result = None
        with self.lock:
            if result is not None:
                self.value = result
            self.checked = time.time()
            self.running = False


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
            for entry in limits.get("limits") or []:
                if isinstance(entry, dict) and isinstance(entry.get("percent"), (int, float)):
                    kind = str(entry.get("kind") or "")
                    windows.append({"label": CLAUDE_KINDS.get(kind, kind.replace("_", " ").capitalize()),
                                    "usedPercent": float(entry["percent"]), "resetsAt": _epoch(entry.get("resets_at"))})
            for key, label in ([] if windows else CLAUDE_WINDOWS):
                window = limits.get(key)
                if isinstance(window, dict) and isinstance(window.get("utilization"), (int, float)):
                    windows.append({"label": label, "usedPercent": float(window["utilization"]),
                                    "resetsAt": _epoch(window.get("resets_at"))})
            if windows:
                # Anthropic stamps its reading; prefer that over the moment we asked.
                as_of = _epoch((limits.get("seven_day_breakdown") or {}).get("as_of")) or int(time.time())
                result = {"tool": "Claude", "plan": "", "windows": windows, "updatedAt": min(as_of, int(time.time())),
                          "source": "Claude Code"}
        if result is None:
            result = claude_desktop_quota(self.home)
        with self.lock:
            if result is not None or self.value is None:
                self.value = result
            self.checked = time.time()
            self.running = False


def _settle(quota, now):
    """A window whose reset time has passed is empty again, whatever the last reading said."""
    quota = dict(quota)
    windows = []
    for window in quota.get("windows", []):
        window = dict(window)
        if 0 < window.get("resetsAt", 0) <= now:
            window["usedPercent"], window["resetsAt"] = 0.0, 0
        windows.append(window)
    quota["windows"] = windows
    if quota.get("limitReached") and not any(w["usedPercent"] >= 100 for w in windows):
        quota["limitReached"] = False
    return quota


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
        self.codex = Poller(lambda: codex_live(self.home), CODEX_INTERVAL)

    def snapshot(self):
        with self.lock:
            now = time.time()
            if self.cached is not None and now - self.at < self.ttl:
                return self.cached
            sessions = claude_sessions(self.home)
            codex, limits, limits_time = codex_scan(self.home, now)
            sessions += codex
            order = {"waiting": 0, "working": 1, "done": 2}
            sessions.sort(key=lambda s: (order.get(s["state"], 3), -s["since"]))
            quotas = []
            claude = self.claude.get()
            if claude:
                quotas.append(claude)
            codex_now = self.codex.get()
            if codex_now:
                quotas.append(codex_now)
            elif limits:
                windows = [w for w in (_window(limits.get("primary"), None), _window(limits.get("secondary"), None)) if w]
                if windows:
                    quotas.append({"tool": "Codex", "plan": limits.get("plan_type") or "", "windows": windows,
                                   "updatedAt": int(limits_time), "source": "Codex oturum günlüğü"})
            quotas = [_settle(q, now) for q in quotas]
            self.cached = {"sessions": sessions[:MAX_SESSIONS], "quotas": quotas,
                           "waiting": sum(1 for s in sessions if s["state"] == "waiting")}
            self.at = now
            return self.cached
