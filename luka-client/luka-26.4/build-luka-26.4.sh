#!/bin/sh
# Compiles Luka Client 26.4 Right-Shift Menu Fabric mod using JDK 25 directly against unobfuscated MC 26.4 + Fabric API.
set -eu

SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)
JDK25="/opt/homebrew/opt/openjdk@25"
JAVAC="$JDK25/bin/javac"
JAR="$JDK25/bin/jar"
LUKA_26="$HOME/Library/Application Support/luka/26.4"

if [ ! -x "$JAVAC" ]; then
  echo "ERROR: JDK 25 javac not found at $JAVAC" >&2
  exit 1
fi

BUILD_DIR="$SCRIPT_DIR/build/classes"
LIBS_OUT="$SCRIPT_DIR/build/libs"
FAPI_TMP="$SCRIPT_DIR/build/fapi-jars"
rm -rf "$BUILD_DIR" "$FAPI_TMP"
mkdir -p "$BUILD_DIR" "$LIBS_OUT" "$FAPI_TMP"

# Extract nested Fabric API module jars for compile classpath
FAPI_JAR=$(ls "$LUKA_26/game/mods"/fabric-api-*.jar | head -n 1)
python3 - "$FAPI_JAR" "$FAPI_TMP" <<'PY'
import sys, zipfile, os
with zipfile.ZipFile(sys.argv[1]) as zf:
    for n in zf.namelist():
        if n.startswith("META-INF/jars/") and n.endswith(".jar"):
            out = os.path.join(sys.argv[2], os.path.basename(n))
            with open(out, "wb") as f:
                f.write(zf.read(n))
PY

CP=$(find "$LUKA_26/libs" "$FAPI_TMP" -name '*.jar' | paste -sd ':' -)
CP="$CP:$FAPI_JAR"

find "$SCRIPT_DIR/src" -name '*.java' -print0 | xargs -0 "$JAVAC" --release 25 -encoding UTF-8 -cp "$CP" -d "$BUILD_DIR"
cp -R "$SCRIPT_DIR/resources/"* "$BUILD_DIR/"
"$JAR" cf "$LIBS_OUT/luka-26.4-0.1.0.jar" -C "$BUILD_DIR" .
rm -rf "$FAPI_TMP"
echo "==> Built $LIBS_OUT/luka-26.4-0.1.0.jar ($(du -h "$LIBS_OUT/luka-26.4-0.1.0.jar" | cut -f1))"
