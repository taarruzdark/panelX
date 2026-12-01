#!/bin/bash
# Prepares the Python runtimes Kumanda.app carries: CPython from astral-sh/python-build-standalone for Apple
# Silicon and Intel, each with the agent's packages installed into its own site-packages. Downloads are checked
# against the release's SHA256SUMS before they are unpacked.
#   packaging/macos/prepare_runtime.sh OUTPUT_DIR
# Result: OUTPUT_DIR/arm64/python and OUTPUT_DIR/x86_64/python. Already prepared runtimes are reused.
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../.." && pwd)"
OUT="${1:?kullanım: prepare_runtime.sh ÇIKTI_KLASÖRÜ}"
RELEASE="20261124"
PYTHON="3.12.16"
BASE_URL="https://github.com/astral-sh/python-build-standalone/releases/download/$RELEASE"
STAMP="$PYTHON+$RELEASE $(cat "$ROOT/agent/requirements.txt" "$ROOT/agent/requirements-wifi.txt" | shasum -a 256 | cut -c1-12)"

mkdir -p "$OUT/downloads"
if [ -f "$OUT/STAMP" ] && [ "$(cat "$OUT/STAMP")" = "$STAMP" ] && [ -x "$OUT/arm64/python/bin/python3" ] && [ -x "$OUT/x86_64/python/bin/python3" ]; then
  echo "Python çalışma ortamları hazır ($STAMP)."
  exit 0
fi

curl -sSfL -o "$OUT/downloads/SHA256SUMS" "$BASE_URL/SHA256SUMS"
for pair in "arm64 aarch64" "x86_64 x86_64"; do
  set -- $pair
  name="cpython-$PYTHON+$RELEASE-$2-apple-darwin-install_only.tar.gz"
  file="$OUT/downloads/$name"
  [ -f "$file" ] || curl -sSfL -o "$file" "$BASE_URL/${name//+/%2B}"
  want="$(grep " $name\$" "$OUT/downloads/SHA256SUMS" | awk '{print $1}')"
  got="$(shasum -a 256 "$file" | awk '{print $1}')"
  if [ -z "$want" ] || [ "$want" != "$got" ]; then
    echo "SHA256 uyuşmuyor: $name" >&2
    rm -f "$file"
    exit 1
  fi
  rm -rf "${OUT:?}/$1"
  mkdir -p "$OUT/$1"
  tar -xzf "$file" -C "$OUT/$1"
done

# Packages are fetched as ready-made wheels for each target, using the host-architecture Python's pip.
HOST="$OUT/arm64/python/bin/python3"
[ "$(uname -m)" = "x86_64" ] && HOST="$OUT/x86_64/python/bin/python3"
for arch in arm64 x86_64; do
  if [ "$arch" = arm64 ]; then
    platforms=(macosx_11_0_arm64 macosx_10_9_universal2 macosx_10_12_universal2)
  else
    platforms=(macosx_10_9_x86_64 macosx_10_12_x86_64 macosx_10_13_x86_64 macosx_10_15_x86_64 macosx_11_0_x86_64
               macosx_10_9_universal2 macosx_10_12_universal2)
  fi
  args=()
  for platform in "${platforms[@]}"; do args+=(--platform "$platform"); done
  "$HOST" -m pip install --quiet --disable-pip-version-check --only-binary=:all: "${args[@]}" \
    --python-version 3.12 --implementation cp --abi cp312 --abi abi3 --abi none \
    --target "$OUT/$arch/python/lib/python3.12/site-packages" \
    -r "$ROOT/agent/requirements.txt" -r "$ROOT/agent/requirements-wifi.txt"
  # Tests, headers and caches are not needed to run the agent.
  find "$OUT/$arch/python" \( -name __pycache__ -o -name test -o -name tests -o -name idle_test \) -type d -prune -exec rm -rf {} +
  rm -rf "$OUT/$arch/python/include" "$OUT/$arch/python/share" "$OUT/$arch/python/lib/python3.12/ensurepip" \
         "$OUT/$arch/python/lib/python3.12/idlelib" "$OUT/$arch/python/lib/python3.12/tkinter" \
         "$OUT/$arch/python/lib/python3.12/turtledemo" "$OUT/$arch/python/lib/tcl"* "$OUT/$arch/python/lib/tk"* \
         "$OUT/$arch/python/lib/itcl"* "$OUT/$arch/python/lib/thread"*
done
printf '%s\n' "$STAMP" > "$OUT/STAMP"
echo "Python çalışma ortamları hazırlandı ($STAMP)."
