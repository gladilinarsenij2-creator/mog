#!/bin/bash
# Выпуск обновления: собрать установщик и выложить релиз на GitHub.
# Лаунчеры сами увидят новый релиз (раз в 30 минут) и предложат «Обновить».
# Использование: ./release.sh 2.6.6 "что нового — строка 1" "строка 2"
set -e
V="$1"; shift
cd "$(dirname "$0")/launcher"
sed -i "s/\"version\": \"[0-9.]*\"/\"version\": \"$V\"/" package.json
sed -i "s/!define VER \"[0-9.]*\"/!define VER \"$V\"/" build/installer.nsi
npm ci --silent && npx electron-builder --win --x64 --dir
(cd build && makensis -V2 installer.nsi)
NOTES=$(printf -- '- %s\n' "$@")
gh release create "v$V" dist/MogLauncher-Setup.exe --title "MogLauncher $V" --notes "$NOTES"
