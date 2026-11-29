#!/usr/bin/env bash
set -euo pipefail

ASSETS_DIR="app/src/main/assets"
TARGET_XPI="$ASSETS_DIR/ublock_origin.xpi"
FORCE=0

if [[ "${1:-}" == "--force" ]]; then
  FORCE=1
fi

mkdir -p "$ASSETS_DIR"

if [[ -f "$TARGET_XPI" && "$FORCE" -eq 0 ]]; then
  echo "[update-ublock] $TARGET_XPI already exists; skipping download (pass --force to overwrite)."
  exit 0
fi

RELEASE_API="https://api.github.com/repos/gorhill/uBlock/releases/latest"
echo "[update-ublock] Fetching latest uBlock Origin release metadata..."

RELEASE_JSON=""
if ! RELEASE_JSON=$(curl -fsSL --connect-timeout 15 --max-time 30 \
  -H "Accept: application/vnd.github+json" \
  "$RELEASE_API" 2>/dev/null); then
  echo "[update-ublock] WARNING: Failed to query GitHub API. Continuing without uBlock Origin XPI." >&2
  exit 0
fi

ASSET_URL=$(printf '%s' "$RELEASE_JSON" | python3 -c '
import json, re, sys
try:
    data = json.load(sys.stdin)
    for asset in data.get("assets", []):
        name = asset.get("name", "")
        if re.match(r"^uBlock0_.*\.firefox\.signed\.xpi$", name):
            print(asset.get("browser_download_url", ""))
            break
except Exception:
    pass
' 2>/dev/null || true)

if [[ -z "$ASSET_URL" ]]; then
  echo "[update-ublock] WARNING: Signed Firefox XPI asset not found in latest release. Continuing without uBlock Origin XPI." >&2
  exit 0
fi

TMP_XPI="${TARGET_XPI}.tmp"
echo "[update-ublock] Downloading $ASSET_URL..."
if curl -fsSL --connect-timeout 15 --max-time 60 -o "$TMP_XPI" "$ASSET_URL"; then
  mv "$TMP_XPI" "$TARGET_XPI"
  echo "[update-ublock] Saved signed uBlock Origin XPI to $TARGET_XPI"
else
  rm -f "$TMP_XPI"
  echo "[update-ublock] WARNING: Download failed. Continuing without uBlock Origin XPI." >&2
fi

exit 0
