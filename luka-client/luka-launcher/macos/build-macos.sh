#!/bin/sh
# Builds luka-launcher and packages a self-contained Apple Silicon Luka.app bundle.
set -eu

SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)
LAUNCHER_DIR=$(cd "$SCRIPT_DIR/.." && pwd)
CLIENT_DIR=$(cd "$LAUNCHER_DIR/.." && pwd)
WORKSPACE_DIR=$(cd "$CLIENT_DIR/.." && pwd)
VULKAN_DIR="${LUKA_VULKAN_DIR:-$WORKSPACE_DIR/luka-vulkan}"
OUT_DIR="${LUKA_DIST_DIR:-$WORKSPACE_DIR/luka-macos-dist}"

JDK21="${JDK21:-/Library/Java/JavaVirtualMachines/zulu-21.jdk/Contents/Home}"
if [ ! -x "$JDK21/bin/javac" ]; then
  JDK21="${JAVA_HOME:-$(/usr/libexec/java_home -v 21 2>/dev/null || /usr/libexec/java_home)}"
fi
JAVAC="$JDK21/bin/javac"
JAR="$JDK21/bin/jar"

echo "==> Building luka-launcher jars with $JDK21"
BUILD_DIR="$LAUNCHER_DIR/build"
DIST_DIR="$LAUNCHER_DIR/dist"
rm -rf "$BUILD_DIR" "$DIST_DIR"
mkdir -p "$BUILD_DIR" "$DIST_DIR"

# Compile all launcher sources targeting Java 8 bytecode (matches upstream build-launcher.ps1)
find "$LAUNCHER_DIR/src" -name '*.java' -print0 | xargs -0 "$JAVAC" --release 8 -encoding UTF-8 -d "$BUILD_DIR"
cp -f "$LAUNCHER_DIR"/res/* "$BUILD_DIR/"
if [ -d "$LAUNCHER_DIR/resources/vex" ]; then
  mkdir -p "$BUILD_DIR/vex"
  cp -f "$LAUNCHER_DIR"/resources/vex/* "$BUILD_DIR/vex/"
fi
printf 'Main-Class: dev.luka.launcher.Main\n' > "$BUILD_DIR/manifest.txt"
"$JAR" cfm "$DIST_DIR/luka-launcher.jar" "$BUILD_DIR/manifest.txt" \
  -C "$BUILD_DIR" dev \
  -C "$BUILD_DIR" vex \
  -C "$BUILD_DIR" logo.png \
  -C "$BUILD_DIR" logo_inner.png \
  -C "$BUILD_DIR" app-icon.png \
  -C "$BUILD_DIR" header.png \
  -C "$BUILD_DIR" Roboto-Regular.ttf \
  -C "$BUILD_DIR" Roboto-Bold.ttf \
  -C "$BUILD_DIR" LICENSE-luka.txt \
  -C "$BUILD_DIR" NOTICE-luka.txt \
  -C "$BUILD_DIR" LICENSE-roboto-apache-2.0.txt \
  -C "$BUILD_DIR" classpath.txt \
  -C "$BUILD_DIR" jvmargs.txt \
  -C "$BUILD_DIR" classpath-1.7.10.txt \
  -C "$BUILD_DIR" jvmargs-1.7.10.txt

BOOT_DIR="$LAUNCHER_DIR/build-boot"
rm -rf "$BOOT_DIR"
mkdir -p "$BOOT_DIR/dev/luka/launcher"
cp "$BUILD_DIR/dev/luka/launcher/Boot.class" "$BOOT_DIR/dev/luka/launcher/"
printf 'Main-Class: dev.luka.launcher.Boot\n' > "$BOOT_DIR/manifest.txt"
"$JAR" cfm "$DIST_DIR/luka-boot.jar" "$BOOT_DIR/manifest.txt" -C "$BOOT_DIR" dev
rm -rf "$BOOT_DIR"

echo "==> Assembling self-contained Vex.app in $OUT_DIR/Vex.app (in-place update to preserve Dock bookmark)"
APP_BUNDLE="$OUT_DIR/Vex.app"
STAGE_BUNDLE="$OUT_DIR/.Vex.app.staging"
APP_CONTENTS="$STAGE_BUNDLE/Contents"
APP_MACOS="$APP_CONTENTS/MacOS"
APP_RES="$APP_CONTENTS/Resources"
APP_DIR="$APP_RES/app"
VK_DIR="$APP_DIR/vulkan"
OVR_MODS="$APP_DIR/macos-overrides/mods"
OVR_VK="$APP_DIR/macos-overrides/renderers/vulkan"

rm -rf "$STAGE_BUNDLE"
mkdir -p "$OUT_DIR" "$APP_MACOS" "$APP_RES" "$VK_DIR" "$OVR_MODS" "$OVR_VK"

# Launcher jars and launch script
cp "$DIST_DIR/luka-launcher.jar" "$DIST_DIR/luka-boot.jar" "$APP_DIR/"
cp "$LAUNCHER_DIR/res/logo.png" "$APP_DIR/logo.png"
cp "$LAUNCHER_DIR/res/app-icon.png" "$APP_DIR/app-icon.png"
cp "$SCRIPT_DIR/luka.sh" "$APP_DIR/luka.sh"
chmod +x "$APP_DIR/luka.sh"

# Bundle Vulkan Loader + MoltenVK ICD for zero-dependency Apple Silicon Vulkan->Metal
VK_LOADER="/opt/homebrew/opt/vulkan-loader/lib/libvulkan.1.dylib"
MVK_LIB="/opt/homebrew/opt/molten-vk/lib/libMoltenVK.dylib"
if [ ! -f "$VK_LOADER" ] || [ ! -f "$MVK_LIB" ]; then
  echo "ERROR: Missing Homebrew vulkan-loader or molten-vk ($VK_LOADER / $MVK_LIB)" >&2
  exit 1
fi
cp -L "$VK_LOADER" "$VK_DIR/libvulkan.1.dylib"
cp -L "$MVK_LIB" "$VK_DIR/libMoltenVK.dylib"
chmod 755 "$VK_DIR/libvulkan.1.dylib" "$VK_DIR/libMoltenVK.dylib"
install_name_tool -id "@loader_path/libvulkan.1.dylib" "$VK_DIR/libvulkan.1.dylib"
install_name_tool -id "@loader_path/libMoltenVK.dylib" "$VK_DIR/libMoltenVK.dylib"

cat > "$VK_DIR/MoltenVK_icd.json" << 'EOF'
{
    "file_format_version" : "1.0.0",
    "ICD": {
        "library_path": "./libMoltenVK.dylib",
        "api_version" : "1.4.0",
        "is_portability_driver" : true
    }
}
EOF

# Stage macOS ARM64 built Vulkan renderer (astatine) and patched 1.8.9 mods
ASTATINE_JAR="$VULKAN_DIR/mc1.8.9/build/libs/astatine-0.1.0+mc1.8.9.jar"
if [ ! -f "$ASTATINE_JAR" ]; then
  echo "ERROR: Missing built Astatine jar: $ASTATINE_JAR" >&2
  exit 1
fi
cp "$ASTATINE_JAR" "$OVR_VK/astatine-0.1.0+mc1.8.9.jar"

CUSTOMSKY_JAR="$CLIENT_DIR/customsky-ornithe/build/libs/customsky-ornithe-0.1.0.jar"
if [ -f "$CUSTOMSKY_JAR" ]; then
  cp "$CUSTOMSKY_JAR" "$OVR_VK/customsky-ornithe-0.1.0.jar"
  echo "    Bundled macOS vulkan override: customsky-ornithe-0.1.0.jar"
fi

for mod in subframe-ornithe cbui-ornithe motionblur-ornithe; do
  MOD_JAR="$CLIENT_DIR/$mod/build/libs/$mod-0.1.0.jar"
  if [ -f "$MOD_JAR" ]; then
    cp "$MOD_JAR" "$OVR_MODS/$mod-0.1.0.jar"
    echo "    Bundled macOS override: $mod-0.1.0.jar"
  fi
done

# Stage custom Luka Client Right-Shift Menu mods (strictly scoped per modern version)
LUKA21_JAR="$CLIENT_DIR/luka-1.21.11/build/libs/luka-1.21.11-0.2.0.jar"
if [ -f "$LUKA21_JAR" ]; then
  mkdir -p "$APP_DIR/macos-overrides/1.21.11/mods"
  cp "$LUKA21_JAR" "$APP_DIR/macos-overrides/1.21.11/mods/luka-1.21.11-0.2.0.jar"
  echo "    Bundled 1.21.11 Right-Shift Menu mod: luka-1.21.11-0.2.0.jar"
fi

LUKA26_JAR="$CLIENT_DIR/luka-26.4/build/libs/luka-26.4-0.1.0.jar"
if [ -f "$LUKA26_JAR" ]; then
  mkdir -p "$APP_DIR/macos-overrides/26.4/mods"
  cp "$LUKA26_JAR" "$APP_DIR/macos-overrides/26.4/mods/luka-26.4-0.1.0.jar"
  echo "    Bundled 26.4 Right-Shift Menu mod: luka-26.4-0.1.0.jar"
fi

# Install crisp vector-rendered macOS AppIcon.icns (fallback to generating from app-icon.png)
if [ -f "$SCRIPT_DIR/AppIcon.icns" ]; then
  cp "$SCRIPT_DIR/AppIcon.icns" "$APP_RES/AppIcon.icns"
else
  ICONSET="$BUILD_DIR/AppIcon.iconset"
  rm -rf "$ICONSET"
  mkdir -p "$ICONSET"
  for sz in 16 32 128 256 512; do
    sips -z "$sz" "$sz" "$LAUNCHER_DIR/res/app-icon.png" --out "$ICONSET/icon_${sz}x${sz}.png" >/dev/null
    sz2=$((sz * 2))
    sips -z "$sz2" "$sz2" "$LAUNCHER_DIR/res/app-icon.png" --out "$ICONSET/icon_${sz}x${sz}@2x.png" >/dev/null
  done
  iconutil -c icns "$ICONSET" -o "$APP_RES/AppIcon.icns"
  rm -rf "$ICONSET"
fi

# Native bundle executable wrapper
cat > "$APP_MACOS/Luka" << 'EOF'
#!/bin/sh
set -eu
HERE=$(cd "$(dirname "$0")" && pwd)
exec "$HERE/../Resources/app/luka.sh" "$@"
EOF
chmod +x "$APP_MACOS/Luka"

# Info.plist
cat > "$APP_CONTENTS/Info.plist" << 'EOF'
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>CFBundleDevelopmentRegion</key>
  <string>en</string>
  <key>CFBundleDisplayName</key>
  <string>Vex</string>
  <key>CFBundleExecutable</key>
  <string>Luka</string>
  <key>CFBundleIconFile</key>
  <string>AppIcon</string>
  <key>CFBundleIdentifier</key>
  <string>wtf.luka.client</string>
  <key>CFBundleInfoDictionaryVersion</key>
  <string>6.0</string>
  <key>CFBundleName</key>
  <string>Vex</string>
  <key>LSHasLocalizedDisplayName</key>
  <true/>
  <key>CFBundlePackageType</key>
  <string>APPL</string>
  <key>CFBundleShortVersionString</key>
  <string>1.9.1-macos</string>
  <key>CFBundleVersion</key>
  <string>1.9.1</string>
  <key>LSArchitecturePriority</key>
  <array>
    <string>arm64</string>
  </array>
  <key>LSMinimumSystemVersion</key>
  <string>13.0</string>
  <key>NSHighResolutionCapable</key>
  <true/>
  <key>NSSupportsAutomaticGraphicsSwitching</key>
  <false/>
  <key>NSDesktopFolderUsageDescription</key>
  <string>Vex saves rendered clips to your Desktop folder when selected as the output folder.</string>
  <key>NSDocumentsFolderUsageDescription</key>
  <string>Vex saves rendered clips to your Documents folder when selected as the output folder.</string>
  <key>NSDownloadsFolderUsageDescription</key>
  <string>Vex saves rendered clips to your Downloads folder when selected as the output folder.</string>
</dict>
</plist>
EOF

# Localized display names so macOS Finder & Dock show "Vex" while preserving Luka.app inode
for lang in en de; do
  mkdir -p "$APP_RES/$lang.lproj"
  cat > "$APP_RES/$lang.lproj/InfoPlist.strings" << 'EOF'
"CFBundleDisplayName" = "Vex";
"CFBundleName" = "Vex";
EOF
done

# Ad-hoc codesign bundled dylibs inside staging, then sync in-place into Luka.app so macOS Dock bookmarks keep working
echo "==> Syncing bundle in-place into $APP_BUNDLE (preserving inode for macOS Dock)"
codesign --force --sign - "$VK_DIR/libMoltenVK.dylib"
codesign --force --sign - "$VK_DIR/libvulkan.1.dylib"
mkdir -p "$APP_BUNDLE/Contents"
rsync -a --delete "$STAGE_BUNDLE/Contents/" "$APP_BUNDLE/Contents/"
rm -rf "$STAGE_BUNDLE"

echo "==> Ad-hoc signing $APP_BUNDLE"
codesign --force --deep --sign - "$APP_BUNDLE"
touch "$APP_BUNDLE"

# Convenience CLI launcher symlink alongside Vex.app
ln -sf "Vex.app/Contents/Resources/app/luka.sh" "$OUT_DIR/luka.sh"

echo "==> Built and updated bundle in-place: $APP_BUNDLE"
ls -lh "$APP_BUNDLE/Contents/Resources/app/vulkan" \
  "$APP_BUNDLE/Contents/Resources/app/macos-overrides/renderers/vulkan" \
  "$APP_BUNDLE/Contents/Resources/app/macos-overrides/mods"
