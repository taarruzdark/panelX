"""An explicitly configured directory of videos shared with paired tablets."""
import mimetypes
import re
from pathlib import Path
from urllib.parse import quote

VIDEO_TYPES = {".mp4", ".m4v", ".webm", ".mov", ".mkv", ".3gp"}


class VideoLibrary:
    def __init__(self, root):
        self.root = Path(root).resolve() if root else None

    def find(self, name):
        if not self.root or not name or Path(name).name != name or Path(name).suffix.lower() not in VIDEO_TYPES:
            return None
        try:
            path = self.root / name
            if not path.is_symlink() and path.is_file() and path.resolve().parent == self.root:
                return path
        except OSError:
            pass
        return None

    def items(self):
        if not self.root:
            return []
        return [{"title": file.name, "path": "/v1/video/" + quote(file.name, safe="")}
                for file in sorted(self.root.iterdir()) if self.find(file.name)][:100]


def send_video(handler, path):
    with path.open("rb") as stream:
        stream.seek(0, 2)
        size = stream.tell()
        start, end = 0, size - 1
        header = handler.headers.get("Range")
        if header:
            match = re.fullmatch(r"bytes=([0-9]{0,18})-([0-9]{0,18})", header)
            if not match or not any(match.groups()):
                return handler.respond({"error": "Geçersiz video aralığı."}, 416)
            first, last = match.groups()
            if first:
                start = int(first)
                if last:
                    end = min(end, int(last))
            else:
                start = max(0, size - int(last))
            if start > end:
                handler.send_response(416)
                handler.send_header("Content-Range", f"bytes */{size}")
                handler.send_header("Content-Length", "0")
                handler.end_headers()
                return
        handler.send_response(206 if header else 200)
        handler.send_header("Content-Type", mimetypes.guess_type(path.name)[0] or "application/octet-stream")
        handler.send_header("Cache-Control", "private, no-store")
        handler.send_header("Accept-Ranges", "bytes")
        handler.send_header("Content-Length", str(end - start + 1))
        if header:
            handler.send_header("Content-Range", f"bytes {start}-{end}/{size}")
        handler.end_headers()
        stream.seek(start)
        remaining = end - start + 1
        while remaining:
            block = stream.read(min(remaining, 128 * 1024))
            if not block:
                break
            handler.wfile.write(block)
            remaining -= len(block)
