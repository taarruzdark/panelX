"""Claude Code hook for Kumanda (formerly Yerel Panel): lets the paired tablet answer while you are away from the Mac.

Usage (written into ~/.claude/settings.json by the management page):
    python yerel_panel_claude_hook.py permission|stop|prompt|tool /path/to/claude-hook.json

It never blocks Claude Code while someone is using this Mac: it only waits for the tablet after the keyboard and
mouse have been idle for a while, and it gives up the moment they are used again. Any error means "no decision",
so Claude Code carries on exactly as without the hook. Standard library only.
"""
import json
import os
import re
import subprocess
import sys
import time
import urllib.request


def idle_seconds():
    if os.environ.get("YEREL_PANEL_FORCE_AWAY") == "1":
        return 10 ** 6
    try:
        output = subprocess.run(["ioreg", "-c", "IOHIDSystem", "-d", "4"], capture_output=True, text=True,
                                timeout=2).stdout
        match = re.search(r'"HIDIdleTime" = (\d+)', output)
        return int(match.group(1)) / 1e9 if match else 0.0
    except (OSError, subprocess.SubprocessError, ValueError):
        return 0.0


def call(config, path, body, timeout=15):
    request = urllib.request.Request(
        f"http://127.0.0.1:{config['port']}/hook/{path}", data=json.dumps(body).encode(),
        headers={"Content-Type": "application/json", "X-Yerel-Hook": config["secret"]}, method="POST")
    with urllib.request.urlopen(request, timeout=timeout) as response:
        return json.loads(response.read() or b"{}")


def note(config_path, event, outcome, idle=None):
    """One line per call in claude-hook.log next to the config: time, event, idle seconds, outcome. No content."""
    try:
        log = os.path.join(os.path.dirname(config_path), "claude-hook.log")
        if os.path.exists(log) and os.path.getsize(log) > 200_000:
            os.replace(log, log + ".1")
        with open(log, "a", encoding="utf-8") as stream:
            stream.write(f"{time.strftime('%Y-%m-%d %H:%M:%S')} {event} idle={'-' if idle is None else int(idle)} {outcome}\n")
    except OSError:
        pass


def summary(tool, data):
    """A short, readable description of what the tool wants to do."""
    if not isinstance(data, dict):
        return ""
    for key in ("command", "file_path", "path", "url", "pattern", "query", "description", "prompt"):
        if isinstance(data.get(key), str) and data[key].strip():
            text = data[key].strip()
            if key == "command" and isinstance(data.get("description"), str):
                text = data["description"].strip() + "\n" + text
            return text[:1200]
    return json.dumps(data, ensure_ascii=False)[:1200]


def wait_for_answer(config, ident, limit):
    deadline = time.time() + limit
    while time.time() < deadline:
        if idle_seconds() < 3:
            return None  # someone is back at the Mac: let the terminal take over
        state = call(config, "wait", {"id": ident, "wait": 4}, timeout=10)
        if state.get("state") == "answered":
            return state.get("answer")
        if state.get("state") == "gone":
            return None
    return None


def main():
    if len(sys.argv) != 3:
        return
    event, config_path = sys.argv[1], sys.argv[2]
    with open(config_path, encoding="utf-8") as stream:
        config = json.load(stream)
    data = json.load(sys.stdin)
    session = str(data.get("session_id") or "")
    project = os.path.basename(str(data.get("cwd") or "")) or "Claude Code"

    if event in ("prompt", "tool"):
        # Answered at the Mac: drop the tablet's open cards for this session.
        call(config, "cancel", {"session": session, "kind": "reply" if event == "prompt" else "permission"}, timeout=3)
        note(config_path, event, "cancel")
        return
    idle = idle_seconds()
    if idle < config.get("awayAfter", 60):
        note(config_path, event, "at-mac", idle)
        return
    note(config_path, event, "to-tablet", idle)

    if event == "permission":
        tool = str(data.get("tool_name") or "Araç")
        ident = call(config, "request", {"kind": "permission", "session": session, "project": project,
                                         "title": f"{tool} izni", "tool": tool,
                                         "detail": summary(tool, data.get("tool_input"))}).get("id")
        if not ident:
            return
        answer = None
        try:
            answer = wait_for_answer(config, ident, config.get("permissionWait", 300))
        finally:
            if answer is None:
                call(config, "cancel", {"id": ident}, timeout=3)
        if answer and isinstance(answer.get("allow"), bool):
            decision = {"behavior": "allow"} if answer["allow"] else {
                "behavior": "deny", "message": "Kullanıcı Kumanda tabletinden reddetti."}
            print(json.dumps({"hookSpecificOutput": {"hookEventName": "PermissionRequest", "decision": decision}}))
        return

    if event == "stop":
        message = str(data.get("last_assistant_message") or "").strip()
        ident = call(config, "request", {"kind": "reply", "session": session, "project": project,
                                         "title": project, "tool": "Claude Code", "detail": message[-1200:]}).get("id")
        if not ident:
            return
        answer = None
        try:
            answer = wait_for_answer(config, ident, config.get("replyWait", 600))
        finally:
            if answer is None:
                call(config, "cancel", {"id": ident}, timeout=3)
        if answer and isinstance(answer.get("reply"), str) and answer["reply"].strip():
            print(json.dumps({"decision": "block", "reason": "Kullanıcının Kumanda tabletinden cevabı: "
                              + answer["reply"].strip()}, ensure_ascii=False))


if __name__ == "__main__":
    try:
        main()
    except Exception as error:  # never break Claude Code: any failure is "no decision"
        if len(sys.argv) == 3:
            note(sys.argv[2], sys.argv[1], "error " + type(error).__name__)
    sys.exit(0)
