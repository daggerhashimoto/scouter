# Scouter for Android

Native Kotlin and Jetpack Compose app for the Solana Seeker. Package `trade.scouter.app`, minSdk 26, target and compile SDK 37.

## Build

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"   # JBR 25; the Gradle daemon is pinned to 25
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools                    # needs platforms;android-37.0

./gradlew :app:assembleDebug :app:testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Worker URL

The app reaches every API through the Scouter Cloudflare Worker. Its base URL becomes `BuildConfig.SCOUTER_API_BASE_URL`, resolved in this order:

1. `-PscouterApiBaseUrl=https://…` on the Gradle command line
2. `scouterApiBaseUrl=https://…` in `android/local.properties` (git-ignored)
3. the default `https://scouter-api.cagindonmez.workers.dev` (the deployed Worker)

Write it without a trailing slash. Settings shows the URL the build was made with.

## Lab: on-phone spike tests (debug builds only)

Open **Settings → Open Lab (debug)**. Every step is logged on screen and to logcat:

```sh
adb logcat -s ScouterLab
```

Use **Copy** to put the whole log on the clipboard.

1. **Device.** Shows the SDK level, Android release, model, wallet availability and grant status. **Ping Worker** calls `/v1/health`.
2. **Wallet.** Connect, then SIWS, then Sign message. Connect logs the wallet's capabilities, including whether `features` lists `solana:signTransactions`.
3. **Swap spike.** Defaults to 12,000,000 lamports (0.012 SOL, about $1) from SOL to USDC.
   - **Sign only** fetches `/v1/swap/order`, has the wallet sign, and stops. Nothing is sent.
   - **Order → sign → execute** also posts to `/v1/swap/execute` and spends real funds.
   - The go/no-go is whether the wallet signs. A Jupiter route error is not a no-go.
4. **Overlay spike.** Grant **Overlay permission**, then turn on **Pill running**.
   - Open Telegram and tap the pill. The sheet should open over Telegram, and dismissing it should return you to Telegram.
   - Run it once with Scouter in recents and once without. Run it again with **Pill opens default-affinity sheet** turned on.
   - Close the sheet by dismissing it, not by pressing Home. A sheet left open hides the pill until you turn **Pill running** off and on again.
   - The log records the task id and `isTaskRoot` for every sheet, and each "Overlay attached" line records the window `type=`. Note the type with each result. "Background launch likely blocked" means no sheet appeared within 2 s of a tap.
   - **Use TYPE_ACCESSIBILITY_OVERLAY** tests whether the pill can work with only the accessibility grant. Restart the pill after changing it.
   - For the share-sheet path, share a message from Telegram or X to **Scouter** or to **Scouter (default affinity)**.
5. **Accessibility spike.** Enable "Scouter token scanner" under **Accessibility settings**, then scroll a Telegram chat or the X feed.
   - Matches show up in the log and on the pill.
   - **Dump trees** logs the structure of the next 5 scanned screens: node class, view id, and the lengths of `text` and `contentDescription`. It never logs the text itself.

### Restricted settings

Android blocks the accessibility toggle, and possibly the overlay permission, for apps installed from a browser or file manager. If a grant is greyed out:

1. Try to enable it once, so the "Restricted setting" dialog appears.
2. Open **App info** (Lab button) → ⋮ menu → **Allow restricted settings**, and confirm with your PIN.
3. Go back and enable the grant.

`adb install` does not trigger this restriction. Record what the Seeker actually does in PLAN.md §7.

## Layout

| Path | What |
|---|---|
| `ScouterApp` | App singletons: one `SeekerConnect` (mainnet, identity "Scouter"), the Ktor client, `ScouterApi`, settings, the detections flow, the overlay controller |
| `MainActivity`, `ui/` | The Home, Sandbox, Spotted and Settings tabs, and the "Obsidian Glass" theme |
| `sheet/` | `SheetActivity`: the translucent half-sheet. It has its own `taskAffinity` and is the share target |
| `scanner/` | `TokenExtractor`, `DetectionGate`, `ScouterAccessibilityService` |
| `overlay/` | `OverlayController` and the draggable edge pill |
| `data/` | Worker client and its models, plus DataStore settings |
| `swap/` | Conversion between UI amounts and base units |
| `wallet/` | `walletMessage()`: maps a Seeker Connect failure to a user message, with a `cancelled` flag |
| `src/debug/` | The Lab and `DefaultAffinitySheetActivity`. Neither is in release builds |

The pill is hosted without a foreground service. While the accessibility service is connected, the pill uses the service's context: the system binding keeps the process alive and exempts it from background-launch limits. Otherwise it uses the app context, which works while the overlay permission is granted.

Privacy: the accessibility service only reads Telegram and X. It matches text on the phone and discards the text right away. Only the matched `$TICKER` or mint leaves the service.
