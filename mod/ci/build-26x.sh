#!/bin/bash
# Сборка мода MogLauncher под новую версию 26.x на GitHub Actions (там есть интернет к Mojang/Fabric/Modrinth).
# Код Minecraft никуда не коммитится — только наш мод и лог компиляции.
set -u
MC="$1"; OUT="$2"; mkdir -p "$OUT"; W=$(mktemp -d); cd "$W"
LOG="$OUT/build-$MC.log"; : > "$LOG"
dl() { curl -sSfL --retry 3 -o "$2" "$1"; }
dl https://piston-meta.mojang.com/mc/game/version_manifest_v2.json manifest.json
VURL=$(jq -r --arg v "$MC" '.versions[] | select(.id==$v) | .url' manifest.json)
[ -z "$VURL" ] && { echo "нет версии $MC" >> "$LOG"; exit 0; }
dl "$VURL" ver.json
dl "$(jq -r .downloads.client.url ver.json)" client.jar
mkdir -p libs; jq -r '.libraries[] | .downloads.artifact.url // empty' ver.json | while read u; do dl "$u" "libs/$(basename "$u")" || true; done
dl https://maven.fabricmc.net/net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar libs/fabric-loader.jar
FAPI=$(curl -sSfL "https://api.modrinth.com/v2/project/fabric-api/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%22$MC%22%5D" | jq -r '.[0].files[0].url')
echo "fabric-api: $FAPI" >> "$LOG"
dl "$FAPI" fapi.jar; mkdir -p fapi_x; (cd fapi_x && unzip -qo ../fapi.jar && for j in META-INF/jars/*.jar; do unzip -qo "$j" -x 'META-INF/*' 2>/dev/null; done)
M=$GITHUB_WORKSPACE/mod
mkdir -p stubs && javac -nowarn -d stubs $(find $M/mogstubs -name "*.java")
CP="client.jar:fapi_x:stubs:$(ls libs/*.jar | paste -sd:)"
rm -rf out && mkdir out
SRC=$(find $M/mogmod263/src $M/mogcommon $M/mog263core -name "*.java")
if javac -nowarn -encoding UTF-8 --release 25 -proc:none -Xmaxerrs 500 -cp "$CP" -d out $SRC >> "$LOG" 2>&1; then
  cp -r $M/mogmod263/res/* out/ && rm -rf out/org
  sed -i "s/\"minecraft\": \"[^\"]*\"/\"minecraft\": \"$MC\"/" out/fabric.mod.json
  (cd out && zip -qr "$OUT/moglauncher-client-$MC.jar" .)
  echo "OK" >> "$LOG"
else
  echo "FAIL" >> "$LOG"
fi
# сигнатуры нужных классов — чтобы чинить код без доступа к игре
javap -constants -cp "$CP" com.mojang.blaze3d.platform.InputConstants > "$OUT/const-$MC.txt" 2>&1
for c in $(cat $M/ci/javap-$MC.txt 2>/dev/null); do javap -p -cp "$CP" "$c" >> "$OUT/javap-$MC.txt" 2>&1; done
unzip -l client.jar | awk "{print \$4}" | grep -i "hand\|input\|sdl\|keyboard\|Mouse" > "$OUT/classes-$MC.txt"; ls libs > "$OUT/libs-$MC.txt"
true
