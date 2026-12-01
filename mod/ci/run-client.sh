#!/bin/bash
# Запускает клиент Minecraft + Fabric + мод MogLauncher без экрана (xvfb + mesa) и сохраняет лог.
# Нужно, чтобы видеть ошибки миксинов без ПК игрока. Код игры никуда не коммитится.
set -u
MC="$1"; MODDIR="$2"; CORE="$3"; OUT="$4"; mkdir -p "$OUT"; W=$(mktemp -d); cd "$W"
LOG="$OUT/run-$MC.txt"; : > "$LOG"
dl() { curl -sSfL --retry 3 -o "$2" "$1"; }
dl https://piston-meta.mojang.com/mc/game/version_manifest_v2.json manifest.json
dl "$(jq -r --arg v "$MC" '.versions[] | select(.id==$v) | .url' manifest.json)" ver.json
dl "$(jq -r .downloads.client.url ver.json)" client.jar
mkdir -p libs; jq -r '.libraries[] | .downloads.artifact.url // empty' ver.json | grep -v "natives-windows\|natives-macos\|arm64\|aarch_64" | while read u; do dl "$u" "libs/$(basename "$u")" || true; done
LOADER=0.20.1
dl "https://meta.fabricmc.net/v2/versions/loader/$MC/$LOADER/profile/json" fprofile.json
jq -r '.libraries[] | "\(.url)|\(.name)"' fprofile.json | while IFS='|' read url name; do
  IFS=: read g a v <<< "$name"; p="${g//.//}/$a/$v/$a-$v.jar"; dl "${url%/}/$p" "libs/$a-$v.jar" || echo "нет $name" >> "$LOG"; done
MAIN=$(jq -r .mainClass fprofile.json)
mkdir -p game/mods
FAPI=$(curl -sSfL "https://api.modrinth.com/v2/project/fabric-api/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%22$MC%22%5D" | jq -r '.[0].files[0].url')
dl "$FAPI" game/mods/fabric-api.jar; mkdir -p fapi_x; (cd fapi_x && unzip -qo ../game/mods/fabric-api.jar && for j in META-INF/jars/*.jar; do unzip -qo "$j" -x 'META-INF/*' 2>/dev/null; done)
# собираем мод
M=$GITHUB_WORKSPACE/mod; mkdir -p stubs && javac -nowarn -d stubs $(find $M/mogstubs -name "*.java")
CP="client.jar:fapi_x:stubs:$(ls libs/*.jar | paste -sd:)"
if [ -f "$M/ci/jars/moglauncher-client-$MC.jar" ]; then cp "$M/ci/jars/moglauncher-client-$MC.jar" game/mods/moglauncher.jar; else
mkdir out; javac -nowarn -encoding UTF-8 --release 25 -proc:none -cp "$CP" -d out $(find $M/$MODDIR/src $M/mogcommon $M/$CORE -name "*.java") >> "$LOG" 2>&1 || { echo "COMPILE FAIL" >> "$LOG"; exit 0; }
cp -r $M/$MODDIR/res/* out/ && rm -rf out/org; (cd out && zip -qr ../game/mods/moglauncher.jar .); fi
# доп. моды из Modrinth (как ставит лаунчер), чтобы ловить конфликты
for slug in ${EXTRA_MODS:-}; do
  u=$(curl -sSfL "https://api.modrinth.com/v2/project/$slug/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%22$MC%22%5D" | jq -r '([.[] | select(.version_type=="release")][0] // .[0]).files[0].url // empty')
  [ -n "$u" ] && dl "$u" "game/mods/$slug.jar" && echo "мод $slug" >> "$LOG" || echo "нет мода $slug под $MC" >> "$LOG"
done
# своя тест-настройка: сразу в мир
# тестовый ресурспак с «большим» предметом (как кастомные головы на серверах)
R=game/resourcepacks/mogtest; mkdir -p $R/assets/mogtest/items $R/assets/mogtest/models/item
echo '{"pack":{"pack_format":80,"min_format":[65,0],"max_format":[999,0],"description":"mogtest"}}' > $R/pack.mcmeta
echo '{"model":{"type":"minecraft:model","model":"mogtest:item/big"}}' > $R/assets/mogtest/items/big.json
echo '{"parent":"minecraft:block/cube_all","textures":{"all":"minecraft:block/emerald_block"},"display":{"gui":{"rotation":[30,225,0],"scale":[1.3,1.3,1.3]}}}' > $R/assets/mogtest/models/item/big.json
printf 'resourcePacks:["vanilla","file/mogtest"]\ntutorialStep:none\nguiScale:3\n' > game/options.txt
mkdir -p game/config; echo "selftest=1" > game/config/moglauncher-selftest.txt
QP=""
if [ "${RUN_SERVER:-0}" = "1" ]; then
  echo "selftest=server" > game/config/moglauncher-selftest.txt
  mkdir -p srv; dl "$(jq -r .downloads.server.url ver.json)" srv/server.jar
  (cd srv && echo "eula=true" > eula.txt && printf 'online-mode=false\nwhite-list=false\nenforce-whitelist=false\nserver-port=25565\nlevel-type=minecraft\\:flat\nspawn-protection=0\n' > server.properties)
  : > srv/in.txt
  (cd srv && tail -f in.txt | java -Xmx1G -jar server.jar nogui > "$OUT/server-$MC.txt" 2>&1 &)
  for i in $(seq 1 90); do grep -q "Done (" "$OUT/server-$MC.txt" 2>/dev/null && break; sleep 2; done
  echo "сервер: $(grep -c 'Done (' $OUT/server-$MC.txt)" >> "$LOG"
  printf 'whitelist off\nop MogTest\n' >> srv/in.txt; sleep 2
  QP="--quickPlayMultiplayer 127.0.0.1:25565"
fi
RCP="$(ls libs/*.jar | paste -sd:):client.jar"
export LIBGL_ALWAYS_SOFTWARE=1 MESA_GL_VERSION_OVERRIDE=4.5 SDL_VIDEO_X11_FORCE_EGL=1 SDL_VIDEO_FORCE_EGL=1 SDL_VIDEO_DRIVER=${SDL_DRIVER:-x11}
timeout ${RUN_TIMEOUT:-330} xvfb-run -a -s "-screen 0 1280x720x24 +extension GLX +render -noreset" java -Xmx2G -Dfabric.gameJarPath=client.jar -Dmixin.debug.verbose=true -Dmixin.debug.countInjections=true \
  -cp "$RCP" $MAIN --gameDir game --assetsDir assets --assetIndex x --version $MC --accessToken 0 --username MogTest --uuid 00000000-0000-0000-0000-000000000001 --userType legacy --width 1280 --height 720 $QP \
  >> "$OUT/stdout-$MC.txt" 2>&1
echo "exit $?" >> "$LOG"
cp game/logs/latest.log "$OUT/latest-$MC.log" 2>/dev/null
ls game/screenshots >> "$LOG" 2>/dev/null; cp game/screenshots/*.png "$OUT/" 2>/dev/null
true
