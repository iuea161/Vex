#!/bin/sh
# Compiles unified Luka Client 1.21.11 Right-Shift Menu Fabric mod against Fabric's Intermediary 1.21.11 jar.
set -eu

SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)
JDK21="/Library/Java/JavaVirtualMachines/zulu-21.jdk/Contents/Home"
JAVAC="$JDK21/bin/javac"
JAR="$JDK21/bin/jar"
LUKA_121="$HOME/Library/Application Support/luka/1.21.11"
INTERM_JAR="$LUKA_121/game/.fabric/remappedJars/minecraft-1.21.11-0.20.1/client-intermediary.jar"

if [ ! -f "$INTERM_JAR" ]; then
  echo "ERROR: Missing Intermediary jar: $INTERM_JAR" >&2
  exit 1
fi

BUILD_DIR="$SCRIPT_DIR/build/classes"
LIBS_OUT="$SCRIPT_DIR/build/libs"
FAPI_TMP="$SCRIPT_DIR/build/fapi-jars"
rm -rf "$BUILD_DIR" "$FAPI_TMP"
mkdir -p "$BUILD_DIR" "$LIBS_OUT" "$FAPI_TMP"

FAPI_JAR=$(ls "$LUKA_121/game/mods"/fabric-api-*.jar | head -n 1)
python3 - "$FAPI_JAR" "$FAPI_TMP" <<'PY'
import sys, zipfile, os
with zipfile.ZipFile(sys.argv[1]) as zf:
    for n in zf.namelist():
        if n.startswith("META-INF/jars/") and n.endswith(".jar"):
            out = os.path.join(sys.argv[2], os.path.basename(n))
            with open(out, "wb") as f:
                f.write(zf.read(n))
PY

CP=$(find "$LUKA_121/libs" "$FAPI_TMP" -name '*.jar' ! -name 'minecraft-1.21.11-client.jar' | paste -sd ':' -)
CP="$INTERM_JAR:$FAPI_JAR:$CP"

find "$SCRIPT_DIR/src" -name '*.java' -print0 | xargs -0 "$JAVAC" --release 21 -proc:none -encoding UTF-8 -cp "$CP" -d "$BUILD_DIR"
cp -R "$SCRIPT_DIR/resources/"* "$BUILD_DIR/"
"$JAR" cf "$LIBS_OUT/luka-1.21.11-0.2.0.jar" -C "$BUILD_DIR" .
rm -rf "$FAPI_TMP"
echo "==> Built $LIBS_OUT/luka-1.21.11-0.2.0.jar ($(du -h "$LIBS_OUT/luka-1.21.11-0.2.0.jar" | cut -f1))"
