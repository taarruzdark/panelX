"""Today's and this week's AI usage from the logs Claude Code and Codex keep on this Mac.

Claude Code writes every reply with its token usage to ~/.claude/projects/*/*.jsonl (the same reply can appear on
several lines, one per content block, so replies are counted once by message id). Codex writes a token_count event
per turn to ~/.codex/sessions/YYYY/MM/DD/rollout-*.jsonl. Only token counts and timestamps are read: no prompts,
replies or file names leave this module. Files are read incrementally, so a busy session costs little to follow.
"""
import datetime
import json
import threading
import time
from pathlib import Path

DAYS, TTL, IDLE_AFTER = 7, 60, 120
EMPTY = {"input": 0, "output": 0, "cacheRead": 0, "cacheWrite": 0, "replies": 0}


def _day(stamp):
    """Local calendar day of an ISO timestamp in UTC."""
    try:
        moment = datetime.datetime.fromisoformat(stamp.replace("Z", "+00:00"))
    except (AttributeError, ValueError):
        return None
    return moment.astimezone().date().isoformat()


class _File:
    """Running totals per day for one log, plus where reading stopped."""

    def __init__(self):
        self.offset = 0
        self.size = 0
        self.days = {}
        self.seen = set()

    def add(self, day, values):
        totals = self.days.setdefault(day, dict(EMPTY))
        for key, value in values.items():
            totals[key] += value


class Usage:
    def __init__(self, home=None):
        self.home = Path(home) if home else Path.home()
        self.lock = threading.Lock()
        self.files = {"claude": {}, "codex": {}}
        self.cached, self.at, self.wanted = None, 0.0, 0.0
        self.thread = None

    def snapshot(self):
        with self.lock:
            self.wanted = time.monotonic()
            if self.thread is None or not self.thread.is_alive():
                self.thread = threading.Thread(target=self._loop, name="kumanda-usage", daemon=True)
                self.thread.start()
            return self.cached

    def _loop(self):
        while time.monotonic() - self.wanted < IDLE_AFTER:
            data = self.read()
            with self.lock:
                self.cached = data
            time.sleep(TTL)

    def read(self):
        cutoff = time.time() - (DAYS + 1) * 86400
        self._scan("claude", self.home.glob(".claude/projects/*/*.jsonl"), cutoff, self._claude_line)
        self._scan("codex", self.home.glob(".codex/sessions/*/*/*/rollout-*.jsonl"), cutoff, self._codex_line)
        today = datetime.date.today()
        days = []
        for back in range(DAYS - 1, -1, -1):
            day = (today - datetime.timedelta(days=back)).isoformat()
            entry = {"date": day}
            for tool in ("claude", "codex"):
                totals = dict(EMPTY)
                for log in self.files[tool].values():
                    for key, value in log.days.get(day, {}).items():
                        totals[key] += value
                entry[tool] = totals
            days.append(entry)
        return {"days": days, "updatedAt": int(time.time())}

    def _scan(self, tool, paths, cutoff, parse):
        known = self.files[tool]
        alive = set()
        for path in paths:
            try:
                stat = path.stat()
            except OSError:
                continue
            if stat.st_mtime < cutoff:
                continue
            alive.add(path)
            log = known.get(path)
            if log is None or stat.st_size < log.size:  # new or rewritten
                log = known[path] = _File()
            if stat.st_size == log.offset:
                continue
            try:
                with open(path, "rb") as stream:
                    stream.seek(log.offset)
                    chunk = stream.read()
            except OSError:
                continue
            end = chunk.rfind(b"\n") + 1  # leave a half-written last line for next time
            for line in chunk[:end].splitlines():
                if b"usage" not in line and b"token_count" not in line:
                    continue
                try:
                    parse(log, json.loads(line))
                except (ValueError, TypeError, AttributeError):
                    continue
            log.offset += end
            log.size = stat.st_size
        for path in list(known):
            if path not in alive:
                del known[path]

    @staticmethod
    def _claude_line(log, entry):
        if entry.get("type") != "assistant":
            return
        message = entry.get("message") or {}
        usage = message.get("usage")
        ident = message.get("id") or entry.get("requestId")
        if not isinstance(usage, dict) or not ident or ident in log.seen:
            return
        log.seen.add(ident)
        day = _day(entry.get("timestamp"))
        if day:
            log.add(day, {"input": int(usage.get("input_tokens") or 0), "output": int(usage.get("output_tokens") or 0),
                          "cacheRead": int(usage.get("cache_read_input_tokens") or 0),
                          "cacheWrite": int(usage.get("cache_creation_input_tokens") or 0), "replies": 1})

    @staticmethod
    def _codex_line(log, entry):
        payload = entry.get("payload") or {}
        if payload.get("type") != "token_count":
            return
        last = ((payload.get("info") or {}).get("last_token_usage")) or {}
        if not last:
            return
        day = _day(entry.get("timestamp"))
        cached = int(last.get("cached_input_tokens") or 0)
        if day:
            log.add(day, {"input": max(0, int(last.get("input_tokens") or 0) - cached),
                          "output": int(last.get("output_tokens") or 0), "cacheRead": cached,
                          "cacheWrite": int(last.get("cache_write_input_tokens") or 0), "replies": 1})
