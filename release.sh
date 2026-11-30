#!/bin/bash
# Выпуск обновления: собрать установщик и выложить его в ветку `updates`.
# Лаунчеры проверяют updates/latest.json раз в 30 минут и предлагают «Обновить».
# Использование: ./release.sh 2.6.6 "что нового 1" "что нового 2"
set -e
V="$1"; shift
ROOT="$(cd "$(dirname "$0")" && pwd)"; REPO=$(git -C "$ROOT" remote get-url origin)
cd "$ROOT/launcher"
sed -i "s/\"version\": \"[0-9.]*\"/\"version\": \"$V\"/" package.json
sed -i "s/!define VER \"[0-9.]*\"/!define VER \"$V\"/" build/installer.nsi
npm ci --silent && npx electron-builder --win --x64 --dir
(cd build && makensis -V2 installer.nsi)
T=$(mktemp -d); cp dist/MogLauncher-Setup.exe "$T/"; cd "$T"
NOTES=$(printf '"%s",' "$@"); NOTES="[${NOTES%,}]"
OWNER_REPO=$(echo "$REPO" | sed -E 's#.*github.com[:/]##; s#\.git$##')
cat > latest.json <<J
{ "version": "$V", "url": "https://raw.githubusercontent.com/$OWNER_REPO/updates/MogLauncher-Setup.exe", "size": $(stat -c %s MogLauncher-Setup.exe), "notes": $NOTES }
J
git init -q -b updates && git add -A && git commit -qm "Обновление $V" && git push -f "$REPO" updates
echo "Готово: $V выложена, лаунчеры обновятся сами."
