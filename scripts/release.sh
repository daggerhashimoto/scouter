#!/usr/bin/env bash
# Build the signed release APKs (store + scanner), copy them to dist/ and print their SHA-256.
#   scripts/release.sh
# Needs android/keystore.properties (see android/keystore.properties.example). Without it Gradle
# would sign with the debug key, so this script refuses to run.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ANDROID="$ROOT/android"
DIST="$ROOT/dist"

export ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}"
if [[ -z "${JAVA_HOME:-}" && -d "/Applications/Android Studio.app/Contents/jbr/Contents/Home" ]]; then
  export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
fi
if [[ -n "${JAVA_HOME:-}" ]]; then
  export PATH="$JAVA_HOME/bin:$PATH"
fi

if [[ ! -f "$ANDROID/keystore.properties" ]]; then
  echo "error: android/keystore.properties is missing; release APKs would be debug-signed." >&2
  echo "       Copy android/keystore.properties.example and point it at the release keystore." >&2
  exit 1
fi

(cd "$ANDROID" && ./gradlew --console=plain -PscouterInstall=store :app:assembleStoreRelease :app:assembleScannerRelease)

OUT="$ANDROID/app/build/outputs/apk"
STORE_APK="$OUT/store/release/app-store-release.apk"
SCANNER_APK="$OUT/scanner/release/app-scanner-release.apk"
"$ROOT/scripts/check-editions.sh" "$STORE_APK" "$SCANNER_APK"
# Side-by-side previews have a different app identity and must stay out of dist/.
AAPT2="${AAPT2:-$(ls -1 "$ANDROID_HOME"/build-tools/*/aapt2 | sort -V | tail -1)}"
if [[ "$("$AAPT2" dump packagename "$STORE_APK")" != "trade.scouter.app" ]]; then
  echo "Unexpected Standard application ID. Refusing to package a private installation." >&2
  exit 1
fi

# Both builds instantiate the bundled ML Kit registrars reflectively. Debug tests do not run R8.
for flavor in store scanner; do
  SEEDS="$ANDROID/app/build/outputs/mapping/${flavor}Release/seeds.txt"
  for registrar in common.internal.CommonComponentRegistrar vision.common.internal.VisionCommonRegistrar vision.text.internal.TextRegistrar; do
    if ! grep -Fxq "com.google.mlkit.$registrar: ${registrar##*.}()" "$SEEDS"; then
      echo "error: missing ML Kit constructor for $registrar in the shrunk $flavor build" >&2
      exit 1
    fi
  done
done

# The store flavor's versionName (the scanner adds "-scanner").
VERSION="$(sed -n 's/.*"versionName": *"\([^"]*\)".*/\1/p' "$OUT/store/release/output-metadata.json")"
[[ -n "$VERSION" ]] || { echo "error: could not read versionName" >&2; exit 1; }

# Refuse an APK signed with the Android debug key.
APKSIGNER="$(ls -d "$ANDROID_HOME"/build-tools/*/apksigner 2>/dev/null | sort -V | tail -1 || true)"
if [[ -n "$APKSIGNER" ]]; then
  for apk in "$STORE_APK" "$SCANNER_APK"; do
    certs="$("$APKSIGNER" verify --print-certs "$apk" 2>/dev/null)" \
      || { echo "error: apksigner could not verify $apk" >&2; exit 1; }
    if grep -q "CN=Android Debug" <<<"$certs"; then
      echo "error: $apk is signed with the debug key" >&2; exit 1
    fi
  done
fi

mkdir -p "$DIST"
cp "$STORE_APK" "$DIST/scouter-$VERSION.apk"
cp "$SCANNER_APK" "$DIST/scouter-scanner-$VERSION.apk"

echo
echo "Scouter $VERSION release APKs (SHA-256):"
(cd "$DIST" && shasum -a 256 "scouter-$VERSION.apk" "scouter-scanner-$VERSION.apk")
