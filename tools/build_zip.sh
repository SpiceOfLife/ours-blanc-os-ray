#!/usr/bin/env bash
# Package the recovery-flashable ours blanc OS overlay.
# Usage: tools/build_zip.sh path/to/app.apk [version]
set -euo pipefail

APK="${1:?path to the built APK}"
VERSION="${2:-dev}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
STAGE="$(mktemp -d)"
OUT="$ROOT/out"
mkdir -p "$OUT"

cp -r "$ROOT/rom/." "$STAGE/"
mkdir -p "$STAGE/system/priv-app"
cp "$APK" "$STAGE/system/priv-app/OursBlancRay.apk"
sed -i "s/^ro.oursblanc.version=.*/ro.oursblanc.version=$VERSION/" "$STAGE/build.prop.append"
chmod 755 "$STAGE/META-INF/com/google/android/update-binary" "$STAGE/system/etc/init.d/90oursblanc"

ZIP="$OUT/ours-blanc-os-ray-$VERSION.zip"
rm -f "$ZIP"
(cd "$STAGE" && zip -qr9 -X "$ZIP" META-INF system build.prop.append)
rm -rf "$STAGE"
echo "$ZIP"
unzip -l "$ZIP"
