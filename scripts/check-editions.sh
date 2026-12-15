#!/usr/bin/env bash
# Verify the merged binary manifests, including permissions added by dependencies.
set -euo pipefail
if [[ $# -ne 2 ]]; then
  echo "Usage: $0 STORE.apk SCANNER.apk" >&2
  exit 2
fi
SDK="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}"
AAPT2="${AAPT2:-$(ls -1 "$SDK"/build-tools/*/aapt2 | sort -V | tail -1)}"
store="$("$AAPT2" dump xmltree "$1" --file AndroidManifest.xml)"
scanner="$("$AAPT2" dump xmltree "$2" --file AndroidManifest.xml)"
require_entry() {
  if [[ "$1" != *"$2"* ]]; then
    echo "error: $3 is missing $2" >&2
    exit 1
  fi
}
forbid_entry() {
  if [[ "$1" == *"$2"* ]]; then
    echo "error: $3 unexpectedly includes $2" >&2
    exit 1
  fi
}

for name in SYSTEM_ALERT_WINDOW FOREGROUND_SERVICE FOREGROUND_SERVICE_SPECIAL_USE PillService BIND_ACCESSIBILITY_SERVICE ScouterAccessibilityService; do
  forbid_entry "$store" "$name" Standard
  require_entry "$scanner" "$name" "Full Scanner"
done
for name in READ_MEDIA_IMAGES READ_MEDIA_VISUAL_USER_SELECTED READ_EXTERNAL_STORAGE MANAGE_EXTERNAL_STORAGE WRITE_EXTERNAL_STORAGE android.permission.CAMERA; do
  forbid_entry "$store" "$name" Standard
done
for name in android.intent.action.PROCESS_TEXT SelectionActivity ScreenshotActivity 'image/*'; do
  require_entry "$store" "$name" Standard
  forbid_entry "$scanner" "$name" "Full Scanner"
done
for name in ScouterTileService BIND_QUICK_SETTINGS_TILE android.intent.action.SEND ShareActivity text/plain; do
  require_entry "$store" "$name" Standard
  require_entry "$scanner" "$name" "Full Scanner"
done
echo "Verified Standard and Full Scanner manifest boundaries."
