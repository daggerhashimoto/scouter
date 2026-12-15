# Scouter Standard 0.6.0

Package `trade.scouter.app` uses version code 16. The dApp Store artifact is `scouter-0.6.0.apk`.

## Changes for this review

We removed `SYSTEM_ALERT_WINDOW`, the floating window, its foreground service and the display permission request from the dApp Store edition. This APK has no accessibility service or automatic screen capture. Android opens a regular Scouter activity when the user shares an image, chooses a text action or taps the Quick Settings tile.

## How to test

No wallet connection, signature or funds are needed for these checks.

1. **Screenshot to Scout** — Take a screenshot of the welcome screen with the `$SKR` chart. To reopen it, go to **Settings → How to scout → Show guide**. Share the screenshot to **Scouter** from Android or choose it via **Home → Screenshot to Scout**. Uncheck SKR to see the button disable. Check it again, tap **Scout 1 token** and close the token card to return. Text recognition runs on the phone. Mint addresses start unchecked.
2. **Select to Scout** — On Home, expand **Select to Scout** and long-press the sample **SKR**. Select **⋮ → Select to Scout** in Android’s toolbar to open the token card. The source text is unchanged. Apps that omit this action can share the selected text to Scouter instead.
3. **Quick Scout** — On Home, expand **Quick Scout → Add tile** and confirm in Android. You can also add the tile manually in Quick Settings. Copy `$BONK`, then tap **Quick Scout** in the shade. The foreground activity checks the clipboard once. Clips marked sensitive are skipped. Scouter has no background clipboard listener.
4. **Sandbox** — Open **Sandbox → Compare SKR mints** for a practice comparison. The simulation moves no funds.

## Permission use

- Internet and network state support token lookups, market information, quotes, wallet activity and the bundled recognition SDK.
- Notifications are optional for price alerts on tokens the user chooses to watch.
- The Android Quick Settings binding permission restricts who can bind to the tile. The tile does not run a foreground service.
- Android grants access to the single shared or selected image. The app requests no camera, photo library or storage permission.
- Google ML Kit processes screenshots on-device and reports usage and performance metrics. These exclude the screenshot, text and recognition results.

Privacy and terms are available offline in Settings.
