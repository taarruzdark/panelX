"""Git repositories chosen on the management page: branch, changes, ahead/behind and the last commit.

Only folders added on this Mac's management page are read, with `git status` and `git log -1`; nothing is fetched
from remotes, so "ahead" and "behind" compare with the last fetch. Git runs only if it is really installed (the
/usr/bin/git stub would otherwise ask to install Apple's developer tools).
"""
import os

import osapi
import shutil
import subprocess
import threading
import time
from pathlib import Path

TTL, IDLE_AFTER, LIMIT = 20, 120, 12


def git_binary():
    if osapi.WINDOWS:
        return osapi.find_tool("git", windows=("C:/Program Files/Git/cmd/git.exe", "{local}/Programs/Git/cmd/git.exe"))
    for candidate in ("/opt/homebrew/bin/git", "/usr/local/bin/git"):
        if os.access(candidate, os.X_OK):
            return candidate
    path = shutil.which("git")
    if path and path != "/usr/bin/git":
        return path
    try:
        tools = subprocess.run(["/usr/bin/xcode-select", "-p"], capture_output=True, timeout=3).returncode == 0
    except (OSError, subprocess.SubprocessError):
        tools = False
    return "/usr/bin/git" if tools and os.access("/usr/bin/git", os.X_OK) else None


def valid(path):
    """A repository folder under the home folder, or None."""
    try:
        folder = Path(os.path.expanduser(str(path))).resolve()
    except (OSError, RuntimeError):
        return None
    home = Path.home().resolve()
    if home not in folder.parents and folder != home:
        return None
    return folder if (folder / ".git").exists() else None


def read(git, folder):
    def run(*args):
        try:
            result = subprocess.run([git, "-C", str(folder), *args], capture_output=True, text=True, timeout=8,
                                    stdin=subprocess.DEVNULL, env={**os.environ, "GIT_OPTIONAL_LOCKS": "0"})
        except (OSError, subprocess.SubprocessError):
            return None
        return result.stdout if result.returncode == 0 else None

    status = run("status", "--porcelain=v2", "--branch")
    if status is None:
        return {"name": folder.name, "error": True}
    branch, ahead, behind, changed, untracked, conflicts = "", 0, 0, 0, 0, 0
    for line in status.splitlines():
        if line.startswith("# branch.head "):
            branch = line.split(" ", 2)[2]
        elif line.startswith("# branch.ab "):
            parts = line.split()
            ahead, behind = abs(int(parts[2])), abs(int(parts[3]))
        elif line.startswith(("1 ", "2 ")):
            changed += 1
        elif line.startswith("u "):
            conflicts += 1
        elif line.startswith("? "):
            untracked += 1
    last = (run("log", "-1", "--format=%ct%x1f%s") or "").strip().split("\x1f", 1)
    return {"name": folder.name, "branch": branch, "ahead": ahead, "behind": behind, "changed": changed,
            "untracked": untracked, "conflicts": conflicts,
            "lastCommit": int(last[0]) if last and last[0].isdigit() else None,
            "subject": last[1][:120] if len(last) > 1 else ""}


class Repos:
    def __init__(self, folders):
        """{@code folders} returns the list of chosen paths (kept in the agent's own data)."""
        self.folders = folders
        self.lock = threading.Lock()
        self.cached, self.wanted, self.thread = None, 0.0, None

    def snapshot(self):
        if not self.folders():
            return None
        with self.lock:
            self.wanted = time.monotonic()
            if self.thread is None or not self.thread.is_alive():
                self.thread = threading.Thread(target=self._loop, name="panelx-repos", daemon=True)
                self.thread.start()
            return self.cached

    def refresh(self):
        with self.lock:
            self.cached = None
        return self.read()

    def _loop(self):
        while time.monotonic() - self.wanted < IDLE_AFTER:
            data = self.read()
            with self.lock:
                self.cached = data
            time.sleep(TTL)

    def read(self):
        git = git_binary()
        if not git:
            return {"repos": [], "git": False}
        repos = []
        for path in self.folders()[:LIMIT]:
            folder = valid(path)
            repos.append(read(git, folder) if folder else {"name": Path(path).name, "error": True})
        return {"repos": repos, "git": True}
