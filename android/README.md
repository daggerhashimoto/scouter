# Scouter for Android

Native Kotlin and Jetpack Compose app for the Solana Seeker. Package `trade.scouter.app`, minSdk 26, target and compile SDK 37.
For what Scouter is and how to install it, see the [project README](../README.md).

## Build

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"   # JBR 25; the Gradle daemon is pinned to 25
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools                    # needs platforms;android-37.0

./gradlew :app:testStoreDebugUnitTest :app:testScannerDebugUnitTest \
  :app:assembleStoreDebug :app:assembleScannerDebug :app:lintStoreDebug :app:lintScannerDebug

adb install -r app/build/outputs/apk/scanner/debug/app-scanner-debug.apk
```

### Android build variants

Both release APKs use the application ID `trade.scouter.app` and the same signing key. Installing one over the other keeps local data. Both support search, sharing, Sandbox, wallet signing and swaps.

| Flavor | What it has | Install |
|---|---|---|
| `store` | Screenshot review with bundled OCR, Quick Scout tile and Select to Scout | [Standard 0.6.0](../docs/INSTALL.md#standard-060) |
| `scanner` (default) | Full scanner with automatic detection in Telegram and X | [Install with ADB](../docs/INSTALL.md#install-or-update) |

Only `src/scanner` includes the foreground pill service, overlay window, accessibility reader and permission walkthrough. Only `src/store` registers image shares (`ACTION_SEND`, `image/*`) and selection (`ACTION_PROCESS_TEXT`, `text/plain`). The tile keeps the same component name in both editions. The private sheet consumes a one-shot clipboard request after it gains focus.

Run the same compiled manifest check as the release script from the Android directory.

```sh
../scripts/check-editions.sh \
  app/build/outputs/apk/store/debug/app-store-debug.apk \
  app/build/outputs/apk/scanner/debug/app-scanner-debug.apk
```

### Keep Standard alongside Full Scanner on a Seeker

For a private install of Standard, run the following from `android/` with the phone connected. Use the Android SDK build tools on your PATH and the same signing setup as the release build. Set `ANDROID_SERIAL` to the intended Seeker if more than one device is connected.

```sh
./gradlew -PscouterInstall=standard :app:assembleStoreRelease
apk=app/build/outputs/apk/store/release/app-store-release.apk
test "$(aapt2 dump packagename "$apk")" = trade.scouter.app.standard &&
  apksigner verify "$apk" &&
  adb install -r "$apk"
```

The mint icon is **Scouter Standard**. It has its own wallet connection, Spotted history, notification permission and Quick Scout tile. It can be removed independently. Both apps can handle text shares, so pick Scouter Standard to test this build. The optional ID applies only to `store`. The next build writes to the same APK path, so check the package before every install.

For hardware tests, use `./gradlew -PscouterInstall=testbed :app:connectedStoreDebugAndroidTest` with only the test phone connected. The temporary app `trade.scouter.app.standard.testbed` keeps test data separate from both personal installations. A normal store build and the release script use the published ID `trade.scouter.app` and would replace Full Scanner on that device.

### Checking the Standard experience

The two download links above describe the published release. This branch prepares Standard 0.6.1 (version code 17). A fresh private install has its own profile. Updating that same private package preserves its data.

- **First run and shortcuts.** Try the SKR sample without a wallet, or use the system screenshot picker. Home keeps Wallet separate from search. Expand **How to scout** to add Quick Scout or practice Android’s text selection menu. The tile reads copied text only after a tap and unlock. Its help follows Android’s add and remove callbacks.
- **Lookups.** Search, selected text, shared text and clipboard actions accept a single bare ticker or extract explicit cashtags and complete mints. A URL alone offers recovery. Several matches open a chooser. The screenshot review holds the image and highlighted matches in memory. Select one or choose several, check addresses explicitly, and use **Edit picks** to return from a result. Closing the review releases it.
- **Ambiguous screenshot tickers.** If a supported xStock appears to end in `y`, the reader checks two crops of that word on the device. Both must agree on the complete cashtag before the review offers the `x` reading first. You can switch back before lookup. Check `$NVDAx`, a literal `$NVDAY`, and a screenshot containing both. Text and mint addresses bypass this correction.
- **Results and quotes.** Inspect the full mint and its checks before opening the chart. Verify the keyboard and Quote button both reject 0 and 10001, then try 0.01 and 5. Standard warns above 3% absolute price impact. At 10% or more it pauses an order if the independent spot comparison is unavailable or stale. These thresholds also apply to refreshed orders and leave the quote arithmetic unchanged.
- **History and watches.** Spotted records the first check method for new entries. Showing the last check on Home is off by default. Denying notifications keeps the watch paused. A blocked post leaves the reference price and cooldown alone. Clearing history offers a choice to keep or stop watches. Stopping the last watch cancels the periodic job.
- **Practice.** Verify the violet simulation label from the amount entry through the shared receipt. Cancel the share sheet and try **Check my screenshot**. A practice run does not require a wallet.

Use `src/testStore` for Standard business rules and `src/androidTestStore` for UI and Android integration. The debug build also contains a lab-only text receiver named **Scouter (default affinity)**. Check share routing on the signed build to see the actual release chooser.

### Worker URL

The app reaches every API through the Scouter Cloudflare Worker. Its base URL becomes `BuildConfig.SCOUTER_API_BASE_URL`, resolved in this order:

1. `-PscouterApiBaseUrl=https://…` on the Gradle command line
2. `scouterApiBaseUrl=https://…` in `android/local.properties` (git-ignored)
3. the default `https://api.scouter.trade` (the deployed Worker)

Write it without a trailing slash. Settings shows the URL the build was made with.

## Release build

Release builds are shrunk with R8 (`proguard-rules.pro`), not debuggable, and ship only `arm64-v8a` native libs.

1. **Keystore (once).** Create a keystore and write its passwords into `android/keystore.properties`, using `keystore.properties.example` as the template. Both `keystore.properties` and `android/keystore/` are git-ignored. Back up the keystore: updates must be signed with the same key.

   ```sh
   keytool -genkeypair -keystore keystore/scouter-release.jks -storetype PKCS12 -alias scouter \
     -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Scouter, O=Scouter"
   ```

   Without `keystore.properties`, Gradle signs release builds with the debug key and prints a warning.
2. **Build.** From the repo root, run `scripts/release.sh`. It requires `keystore.properties`, builds both flavors and prints the SHA-256 sums. Verify the signing certificate with `apksigner verify --print-certs` on both APKs.
3. **Publish.** Attach `dist/scouter-<version>.apk` (Standard / dApp Store), `dist/scouter-scanner-<version>.apk` (Full scanner) and `SHA256SUMS` to the same release. Update the [README](../README.md#install) and [install guide](../docs/INSTALL.md).

The release key differs from the debug key, so uninstall a debug build before installing a release build. To decode a release stack trace, run `retrace` with `app/build/outputs/mapping/<variant>/mapping.txt` from the same build.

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
4. **Overlay spike** (scanner flavor only). Grant **Overlay permission**, then turn on **Pill running**. It starts and stops `PillService` and saves the "Start pill" setting, like the Home toggle.
   - Open Telegram and tap the pill. The sheet should open over Telegram, and dismissing it should return you to Telegram.
   - Run it once with Scouter in recents and once without. Run it again with **Pill opens default-affinity sheet** turned on.
   - Close the sheet by dismissing it, not by pressing Home. A sheet left open hides the pill until you turn **Pill running** off and on again.
   - The log records the task id and `isTaskRoot` for every sheet, and each "Overlay attached" line records the window `type=`. Note the type with each result. "Background launch likely blocked" means no sheet appeared within 2 s of a tap.
   - With no fresh detection, the tap opens the sheet in clipboard mode. Copy a mint or `$TICKER` first.
   - For the share-sheet path, share a message from Telegram or X to **Scouter** or to **Scouter (default affinity)**.
5. **Accessibility spike** (scanner flavor only). Enable "Scouter token scanner" under **Accessibility settings**, then scroll a Telegram chat or the X feed.
   - Matches show up in the log and on the pill.
   - **Dump trees** logs the structure of the next 5 scanned screens: node class, view id, and the lengths of `text` and `contentDescription`. It never logs the text itself.

### Restricted settings

Android may restrict Accessibility for apps installed from a browser or file manager. Keep Play Protect enabled. Use the [Standard APK](../docs/INSTALL.md#standard-install-on-your-phone) for manual lookup or follow the [ADB guide](../docs/INSTALL.md#install-or-update) for the full scanner.

## Layout

| Path | What |
|---|---|
| `ScouterApp` | App singletons: one `SeekerConnect` (mainnet, identity `Scouter` / `https://scouter.trade`), the Ktor client, `ScouterApi`, settings, optional scanner controls and `PriceAlertStore` |
| `MainActivity`, `ui/` | The Home (with live CoinGecko wallet portfolio), Spotted (with ±10% alerts and removal), Sandbox and Settings tabs, and the "Obsidian Glass" theme (`ui/theme/Glass.kt`, `ui/components/GlassKit.kt`) |
| `sheet/` | `SheetActivity` (non-exported): compact **HUD** card (`Hud.kt`) and full **trade sheet** (`TradeSheet.kt`) with interactive scrubbable OHLCV chart, Token-2022 security, 24h order flow, Top 5 Holders, and Top Traders (Smart Money). `ShareActivity` (exported) receives `ACTION_SEND` text shares |
| `scanner/` | `TokenExtractor` (cashtags, Solana mints, Telegram bot deep links), `DetectionGate`, `ScouterAccessibilityService` (declared only in `src/scanner`, covers X, X Lite, Telegram, Telegram X/Beta/Web, Forkgram, Nekogram, Nicegram, iMe) |
| `src/scanner/.../overlay/` | `PillService`, `OverlayController`, draggable edge pill and its Quick Settings switch |
| `src/store/.../scout/`, `src/store/.../overlay/` | Single-image review, read-only selection action and momentary Quick Scout tile |
| `alerts/` | `PriceAlertStore` and `PriceAlertJobService` (`JobScheduler` periodic 15-min CoinGecko `/v1/prices` watcher with one-tap trade notifications) |
| `ui/home/` | Home (Seeker Genesis Token badge, `.skr` domain, live CoinGecko portfolio summary), full-screen animated visual setup walkthrough (`SetupWalkthrough.kt`, `GuidePlayer.kt`, `Unlock.kt`), plus the setup card and `SetupViewModel` shared with Settings |
| `data/` | Worker client and its models, corruption-safe DataStore settings, and `fsync`-backed atomic JSON stores |
| `data/SpottedStore`, `ui/spotted/` | The Spotted log: `spotted.json` (last 200, one entry per mint) written when the sheet loads a token, with "% since spotted" from `/v1/prices`, per-token ±10% alerts, and remove/clear controls |
| `swap/` | Base-unit math, `TxInspector` (pre-signing Solana legacy/v0 wire transaction verification), `SeedVaultExecutor`, and `PaperExecutor` |
| `wallet/` | `walletMessage()`: maps a Seeker Connect failure to a user message, with a `cancelled` flag |
| `src/debug/` | The Lab, `DefaultAffinitySheetActivity` and `DesignBackdropActivity`. None is in release builds |

### The pill in Full Scanner

`PillService` hosts the pill in Full Scanner. It is a `specialUse` foreground service with a "Scouter pill is on" notification and a Stop action; Stop also turns the saved "Start pill" setting off. The window is a `TYPE_APPLICATION_OVERLAY`, so the overlay permission is the only grant the pill needs. Notifications are optional: the service runs without them.

- **Start:** only from a visible activity (the Home or Settings toggle, or the Lab). `MainActivity.onResume` restarts it if "Start pill" is on and the overlay grant is present. After a reboot it stays off until Scouter is opened.
- **Label:** the pill follows `ScreenTokensHub.state`, the tokens on screen now (up to 8). New tokens extend the label (`$JUP`, or `$JUP +2` for several) for 8 s, then it tucks to an edge handle with a count. It hides while the HUD or sheet is open.
- **Tap:** with tokens on screen, opens the HUD for that set; with none, opens the HUD in **clipboard mode**.
- **Detections:** in `scanner`, the accessibility service publishes into `ScreenTokensHub`. It never hosts a window. In `store` nothing publishes.
- **HUD:** the pill and Android sharing open a picker or token card. A same-symbol mismatch shows both mints where the verified counterpart is unambiguous. The user explicitly selects the mint to inspect. The trade sheet asks for confirmation before wallet approval.
- **Sandbox:** **Try the pill** opens a sample conversation using the same extraction, identity and market paths. **Practice swap** only requests a public quote. The Sandbox flag follows the request and ticket through navigation and reopening a Sandbox entry from Spotted. The wallet executor rejects these tickets before requesting an order or signature.

Clipboard mode: the sheet reads the clipboard once, in `onWindowFocusChanged` (posted to the decor view for Android 10–12 focus reliability), because Android only lets the focused app read it. Clips marked sensitive or non-text clips are skipped. The text goes to `clipboardTokens` (every mint and `$TICKER` in it, up to 8) and is then dropped; it is never logged. `SheetActivity` is `exported="false"` (Android share intents enter through `ShareActivity`), and only a pill tap arms the clipboard read, so another app can never trigger one. If nothing is found, the sheet shows a search box.

The accessibility service checks Telegram and X only while the screen is on, the pill is running and token detection is enabled. Stopping the pill clears current matches, cancels automatic lookups and discards pending recognition results. Only matched `$TICKER` symbols and Solana addresses go to Scouter for lookup. **Read open X posts** uses Android 14+ window capture and a bundled ML Kit model for cashtags. It turns on with token detection unless the user has switched it off. See the [scanner privacy guide](../docs/INSTALL.md#scanner-privacy) for data handling and metrics.

Both builds show the full privacy policy and terms offline in Settings. The [common HTML](app/src/main/res/raw/) covers both editions for the website. [Standard’s local policy](app/src/store/res/raw/privacy.html) covers its manual actions. Keep the shared disclosures in sync. Use one block per line and absolute HTTPS links.

## Design harness (debug)

Lab section **6 · Design harness** opens `DesignBackdropActivity`, a fake chat in dark or light, and can publish a fake on-screen token set, copy a test CA or message, and open the HUD for BONK (verified), the fake TSLAx (copycat, danger) and a WIF copycat. From adb:

```sh
adb shell am start -n trade.scouter.app/.lab.DesignBackdropActivity --ez light true --es hud BONK
adb shell am start -n trade.scouter.app/.lab.DesignBackdropActivity --ez pill true --es screen set
```

Extras: `light`, `pill` (start the pill), `copy` (`ca`, `message`), `source` (a package name), `screen` (`jup`, `set`, `clear`), `hud` (comma-separated queries), `sheet` (open expanded), `fixture=loading`.

## Fonts

The UI uses [Inter](https://rsms.me/inter/) 4.1 (`res/font/inter_*.ttf`) under the SIL Open Font License 1.1; the license text is in `app/src/main/assets/licenses/Inter-OFL.txt`.
