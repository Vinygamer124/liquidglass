#!/usr/bin/env bash
# Copies the library into an app that has no Haze dependency (OpenGL-only build).
# Usage: tools/sync-to-app.sh <app>/src/main/java/io/github/liquidglass
# LiquidGlass.kt and LiquidGlassState.kt are NOT copied: the app copies drop the Haze engine and must be merged by hand.
set -euo pipefail
src="$(dirname "$0")/../liquidglass/src/main/kotlin/io/github/liquidglass"
dst="${1:?destination directory}"
mkdir -p "$dst/internal" "$dst/components"
cp "$src"/LiquidGlassStyle.kt "$dst"/
cp "$src"/components/*.kt "$dst/components/"
for f in "$src"/internal/*.kt; do
  [ "$(basename "$f")" = HazeGlassLayer.kt ] || cp "$f" "$dst/internal/"
done
echo "synced to $dst"
