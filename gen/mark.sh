#!/bin/bash
set -eu
cd "$(dirname "$0")/../launcher"
inkscape src/ui/hit.svg -w 256 -o src/ui/logo.png >/dev/null
inkscape src/ui/hit-mask.svg -w 256 -o src/ui/logo-w.png >/dev/null
magick src/ui/logo-w.png -channel RGB -negate +channel src/ui/logo-w.png
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cat >"$tmp/tile.svg" <<'SVG'
<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 80 80">
<defs><linearGradient id="tile" x2=".32" y2="1"><stop stop-color="#4b4078"/><stop offset=".54" stop-color="#282246"/><stop offset="1" stop-color="#121126"/></linearGradient></defs>
<rect x="1" y="1" width="78" height="78" fill="url(#tile)" rx="20" stroke="#8478b8" stroke-opacity=".6"/>
<g transform="translate(9,10) scale(.93)">
SVG
sed '1d;$d' src/ui/hit.svg >>"$tmp/tile.svg"
echo '</g></svg>' >>"$tmp/tile.svg"
inkscape "$tmp/tile.svg" -w 512 -o build/icon.png >/dev/null
magick build/icon.png -define icon:auto-resize=256,128,64,48,32,24,16 build/icon.ico
