"""Writes and signs kumanda-update.json for a release.

    KUMANDA_UPDATE_KEY="$(cat update-signing-key.pem)" \
      python3 packaging/release/make_manifest.py VERSION DMG APK OUTPUT_DIR

The manifest names the release files with their sizes and SHA256 digests. Its Ed25519 signature goes to
kumanda-update.json.sig (base64). Installed copies of Kumanda only act on a manifest whose signature matches the
public key in agent/updater.py, so the private key must stay a GitHub secret.
"""
import base64
import hashlib
import json
import os
import sys
from pathlib import Path

from cryptography.hazmat.primitives import serialization


def describe(path):
    data = Path(path).read_bytes()
    return {"name": Path(path).name, "size": len(data), "sha256": hashlib.sha256(data).hexdigest()}


def main():
    if len(sys.argv) != 5:
        sys.exit(__doc__)
    version, dmg, apk, out = sys.argv[1:5]
    major, minor, patch = (int(part) for part in version.split("."))
    manifest = {
        "version": version,
        "mac": describe(dmg),
        "android": {**describe(apk), "versionCode": major * 10000 + minor * 100 + patch},
    }
    body = (json.dumps(manifest, indent=2, sort_keys=True) + "\n").encode()
    pem = os.environ.get("KUMANDA_UPDATE_KEY", "").encode()
    if not pem.strip():
        sys.exit("KUMANDA_UPDATE_KEY boş: güncelleme imza anahtarı gerekli.")
    key = serialization.load_pem_private_key(pem, password=None)
    signature = base64.b64encode(key.sign(body)).decode()
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    (out / "kumanda-update.json").write_bytes(body)
    (out / "kumanda-update.json.sig").write_text(signature + "\n", encoding="ascii")
    print(f"kumanda-update.json {version}: {manifest['mac']['name']}, {manifest['android']['name']}")


if __name__ == "__main__":
    main()
