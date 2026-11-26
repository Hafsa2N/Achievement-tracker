#!/usr/bin/env sh
# Builds a single self-contained AchievementTracker.jar (FlatLaf bundled inside).
# Requires JDK 17 or newer.   Usage:  ./build.sh
set -e
cd "$(dirname "$0")"
FLATLAF="lib/flatlaf-3.5.4.jar"
rm -rf out
javac --release 17 -encoding UTF-8 -cp "$FLATLAF" -d out $(find src -name '*.java')

# Unpack FlatLaf into the output so the jar runs on its own.
(cd out && jar xf "../$FLATLAF" && rm -f META-INF/MANIFEST.MF && find . -name module-info.class -delete)

printf 'Main-Class: tracker.Main\nMulti-Release: true\nEnable-Native-Access: ALL-UNNAMED\n' > out/manifest.txt
jar --create --file AchievementTracker.jar --manifest out/manifest.txt -C out .
echo "Built AchievementTracker.jar  ->  run with:  java -jar AchievementTracker.jar"
