#!/usr/bin/env bash
set -euo pipefail

# Pinned uBlock Origin version so every build bundles the same signed XPI.
# Override with: UBLOCK_VERSION=1.78.2 bash tools/update-ublock.sh
# or:             bash tools/update-ublock.sh --force --version=1.78.2
UBLOCK_VERSION="${UBLOCK_VERSION:-1.78.2}"

ASSETS_DIR="app/src/main/assets"
TARGET_XPI="$ASSETS_DIR/ublock_origin.xpi"
FORCE=0

for arg in "$@"; do
  case "$arg" in
    --force)
      FORCE=1
      ;;
    --version=*)
      UBLOCK_VERSION="${arg#*=}"
      ;;
    *)
      echo "[update-ublock] Unknown argument: $arg" >&2
      exit 2
      ;;
  esac
done

if [[ ! "$UBLOCK_VERSION" =~ ^[0-9A-Za-z._-]+$ ]]; then
  echo "[update-ublock] Invalid uBlock Origin version: $UBLOCK_VERSION" >&2
  exit 2
fi

mkdir -p "$ASSETS_DIR"

if [[ -f "$TARGET_XPI" && "$FORCE" -eq 0 ]]; then
  echo "[update-ublock] $TARGET_XPI already exists; skipping download (pass --force to overwrite)."
  exit 0
fi

DOWNLOAD_URL="https://github.com/gorhill/uBlock/releases/download/${UBLOCK_VERSION}/uBlock0_${UBLOCK_VERSION}.firefox.signed.xpi"
TMP_XPI="${TARGET_XPI}.tmp"

echo "[update-ublock] Downloading uBlock Origin ${UBLOCK_VERSION}..."
if curl -fsSL --connect-timeout 15 --max-time 60 -o "$TMP_XPI" "$DOWNLOAD_URL"; then
  mv "$TMP_XPI" "$TARGET_XPI"
  echo "[update-ublock] Saved signed uBlock Origin XPI to $TARGET_XPI"
else
  rm -f "$TMP_XPI"
  echo "[update-ublock] WARNING: Download failed. Continuing without uBlock Origin XPI." >&2
fi

exit 0
