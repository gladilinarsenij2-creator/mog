#!/bin/bash
# сборка мода для 1.21.11 против client-intermediary.jar (имена class_xxx/method_xxx)
set -e
cd "$(dirname "$0")"
U=/mnt/user-data/uploads/.moglauncher
MC=$U/instances/fabric-1.21.11/.fabric/remappedJars/minecraft-1.21.11-0.20.1/client-intermediary.jar
SRC="src /home/claude/mogcommon /home/claude/mog21core"
CP="$MC:/tmp/cp21/fapi_x:/home/claude/mogstubs/out:$(paste -sd: /tmp/cp26/libs.txt)"
rm -rf out && mkdir out
javac -nowarn -encoding UTF-8 --release 21 -proc:none -cp "$CP" -d out $(find $SRC -name "*.java")
cp -r res/* out/ && rm -rf out/org
(cd out && rm -f ../moglauncher-client-1.21.11.jar && zip -qr ../moglauncher-client-1.21.11.jar .)
echo built
