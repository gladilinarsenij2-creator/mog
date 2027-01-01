#!/bin/bash
# сборка мода для 26.2: javac 21 против классов 26.2 (версия class-файлов понижена до 65)
set -e
cd "$(dirname "$0")"
SRC="src /home/claude/mogcommon /home/claude/mog26core"
CP="/tmp/cp26/mc:/tmp/cp26/fapi_x:/home/claude/mogstubs/out:$(paste -sd: /tmp/cp26/libs.txt)"
rm -rf out && mkdir out
javac -nowarn -encoding UTF-8 --release 21 -proc:none -cp "$CP" -d out $(find $SRC -name "*.java")
cp -r res/* out/ && rm -rf out/org
# мод должен грузиться на Java 25 — версию class-файлов оставляем 65 (Java 21), это нормально
(cd out && rm -f ../moglauncher-client-26.2.jar && zip -qr ../moglauncher-client-26.2.jar .)
echo built
