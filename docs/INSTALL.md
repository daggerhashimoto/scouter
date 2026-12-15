# Install Scouter on Android

## Standard 0.6.0

This branch builds `dist/scouter-0.6.0.apk` for the dApp Store. Use the [Android build instructions](../android/README.md#build) or install the signed file with `adb install -r dist/scouter-0.6.0.apk` from the project root. Switching editions replaces the installed app because they share a package name. Use the same signing key and an equal or higher version code to preserve local data.

If you switch back to Full Scanner, Android may ask you to re-enable **Display over other apps** and token detection. Check both in Full Scanner’s setup before starting the pill.

- **Screenshot to Scout** — Share a screenshot to Scouter from Android or select one image on Home. Review the tickers and addresses found on the phone. Tap the preview to zoom. Verify the full address before checking a mint and tap **Scout**. A partial or misread address can be missed. Copy the original if in doubt.
- **Quick Scout** — On Home, expand **Quick Scout** and tap **Add tile**. If Android doesn’t offer the button, edit Quick Settings and add the tile manually. Copy `$WIF` and tap the tile. **Check clipboard** on Home works too. Clips marked sensitive are skipped.
- **Select to Scout** — Highlight `SKR` in a supported app, open the text toolbar’s **⋮** menu and tap **Select to Scout**. Try the selectable example on Home. If the app only offers **Share**, send the selected text to Scouter.
- **Practice** — Open **Sandbox → Compare SKR mints** to compare the verified token with a lookalike. Simulated swaps use no funds.

No overlay, accessibility service or photo library access is needed. Notifications are optional for watched-token price alerts. Replay the guide from **Settings → How to scout**.

## Published downloads for 0.5.9

[Scouter 0.5.9](https://github.com/daggerhashimoto/scouter/releases/tag/v0.5.9) has two signed APKs for the same Android app. Install one. Both include wallet signing, mainnet swaps, Sandbox, interactive charts, background ±10% price alerts, Quick Settings pill tile, visual setup walkthrough, search, sharing, and a clipboard pill.

- [**Full scanner**](https://github.com/daggerhashimoto/scouter/releases/download/v0.5.9/scouter-scanner-0.5.9.apk) adds automatic detection in X (including X Lite) and Telegram (including Telegram X, Beta, Web, Forkgram, Nekogram, Nicegram, and iMe). For the demo, [install it with ADB](#install-or-update).
- [**Standard (dApp Store)**](https://github.com/daggerhashimoto/scouter/releases/download/v0.5.9/scouter-0.5.9.apk) omits the Accessibility service and works without a computer. Use it if Android blocks the full APK in your browser.

## Standard install on your phone

These steps apply to the published 0.5.9 build only.

1. Open `scouter-0.5.9.apk` in Chrome Downloads. If Play Protect recommends a scan, tap **Scan app**. Follow Android’s installation prompts and keep Play Protect enabled. If you temporarily allowed Chrome to install apps, turn that permission off again afterward.
2. Open Scouter. Follow the visual setup walkthrough — or tap **Skip** (or **Explore Sandbox first**) to test the wallet or Sandbox without display or accessibility permissions.
3. To use the floating pill, allow **Display over other apps** and start the pill (or add the **Scouter** tile to Quick Settings). Copy a ticker or mint address, then tap the pill. Automatic detection requires the full scanner build.

On Android 16, Android locks **Display over other apps** for apps installed from a file. Unlock it once: try the switch and tap **Close** on “App was denied access”, then open **App info → ⋮ → Allow restricted settings**, confirm with your PIN or fingerprint, and turn the switch on. Scouter’s setup guide shows each step.

In our test on an Android 16 Seeker, Play Protect blocked the full APK during a clean Chrome install. The standard APK passed the scan and opened the multi-token picker from shared text. We then upgraded to the full build in place using the command below. Results can vary by device.

## Install or update

For the full scanner, use a computer with [Android Debug Bridge (ADB)](https://developer.android.com/tools/releases/platform-tools). You can install directly or upgrade the standard build in place. Uninstalling first deletes local history and settings.

Download `scouter-scanner-0.5.9.apk`. On macOS, run this command from the download folder to check its digest.

```sh
shasum -a 256 scouter-scanner-0.5.9.apk
```

Compare your download with the [published SHA-256 checksums](https://github.com/daggerhashimoto/scouter/releases/download/v0.5.9/SHA256SUMS).

```text
dd49879e9ab160e933a14ef2a84c22e29c46634ee49cff5495a210409fbdfcab  scouter-scanner-0.5.9.apk
e6823990f6a097e9f37b6a95ab0f4ee7ad1915ad723431e71af1c454654810b4  scouter-0.5.9.apk
```

Connect your Seeker by USB, enable USB debugging and authorize your computer on the phone. Run the following command.

```sh
adb install -r scouter-scanner-0.5.9.apk
```

Open Scouter after updating. If you enabled USB debugging just for installation, turn it off when finished.

## Try either build without spending funds

- **Wallet signing & portfolio.** Open **Home → Connect with Seeker → Sign in with Solana**. Review the message in your wallet. After approval, Home shows **Signed in**, your `.skr` domain / SGT badge (if held), and your live CoinGecko wallet portfolio. A live swap requires a separate transaction signature.
- **Guided SKR comparison & simulated swap.** In Standard 0.6.0, tap **Sandbox → Compare SKR mints**. In Full Scanner or 0.5.9, tap **Try the pill** on Home and tap the red SKR pill. Compare the verified and fake addresses side-by-side, choose **Preview verified SKR → Practice swap**, scrub the interactive OHLCV chart, expand **Details** (24h buy/sell flow, GT Score, collapsible **Largest holders** and **Top traders · Smart money**; search `$TSLAx` to see Token-2022 `Permanent delegate`), pick an amount, and tap **Simulate swap**. No funds move.
- **Check the quote.** Compare what you pay with the estimated amount you receive. The **Scouter fair-price check** row shows the USD leg value and whether the Jupiter quote is above, below, or near CoinGecko spot.
- **Reopen & watch tokens.** In **Spotted**, check the source, time, `% since spotted`, and short mint. Tap **Alert ±10%** to receive background notifications on big moves, or **Remove** to prune entries. Sandbox entries reopen in simulation mode.

## Turn on token detection

These steps apply to the full build. Review [what the scanner reads](#scanner-privacy) before enabling it.

1. On **Home**, allow Scouter to **Display over other apps** so the floating pill can appear.
2. From the setup card, open **Accessibility** and enable **Scouter token scanner**. If Android says “App was denied access”, allow restricted settings once in **App info → ⋮**, then turn the switch on.
3. Turn on **Pill**, then open your X feed or a Telegram chat. Tap the pill to inspect a token in a post or message.

Turn off **Token detection** to stop scanning and keep the clipboard pill. Disable the service in Android’s Accessibility settings to revoke access.

In 0.5.6 and later, turning off **Floating pill** also stops scanning, including local text matching. It clears the current matches and keeps your detection preferences for next time. In 0.5.5 and earlier, turn off **Token detection** to stop local matching when the pill is off.

### Optional reading for open X posts

On Android 14 and later, enabling **Token detection** also turns on **Read open X posts** by default. This lets Scouter find `$TICKER` symbols when X hides the open post’s text from the scanner. The pill must be on.

To keep regular scanning without window capture, turn off **Settings → Token detection → Read open X posts**. Scouter remembers your choice when you pause or restart detection. Updating the app alone leaves your current settings unchanged.

The reader waits for the post to settle. Older releases can miss tickers when X hides the text. In 0.5.7, if X updates the window during capture, Scouter discards that frame and can retry once for the same post. Keep the author and body visible together. Scouter skips focused reply fields and uncertain layouts, so it can miss symbols farther down long posts.

Open any X post mentioning `$TICKER` symbols (such as `$TSLAx`, `$NVDAx`, or `$AAPLx`) and tap the pill to compare tokens. Recognition can confuse similar characters. Check the symbol and token details before trading. Scouter only accepts Solana addresses from its text scanner.

## Scanner privacy

[Privacy policy](https://scouter.trade/privacy/) · [Terms](https://scouter.trade/terms/) · [Support](https://scouter.trade/support/)

- **Package allowlist:** Receives events only from Telegram (`org.telegram.messenger`, `org.telegram.messenger.web`, `org.thunderdog.challegram`, `org.telegram.messenger.beta`, `org.forkgram.messenger`, `tw.nekomimi.nekogram`, `app.nicegram`, `com.iMe.android`) and X (`com.twitter.android`, `com.twitter.android.lite`). To tell when you leave them, it also checks the package name of the app in front and which keyboard is set as default.
- **On-device matching:** Scouter checks up to 1,500 nodes per scan. Version 0.5.5 can read off-screen nodes in the window tree. The 0.5.7 scanner uses text and descriptions that Android marks as visible in X or Telegram. It extracts `$TICKER` symbols and Solana addresses, including wallet addresses, and discards the surrounding text.
- **Skipped fields:** Nodes marked editable or password are skipped, so the message you are typing is never read.
- **Optional window capture:** The scanner declares Android’s [screenshot capability](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#takeScreenshotOfWindow(int,%20java.util.concurrent.Executor,%20android.accessibilityservice.AccessibilityService.TakeScreenshotCallback)). Scouter enforces the X-only restriction in its code. With the switch on, it takes a temporary image of the X window when the post text is unavailable. The image may include other visible parts of X. Only the cropped post area goes to on-device recognition. Images and surrounding text are discarded. Turning the switch off stops captures. Disabling Scouter in Accessibility revokes the service’s access.
- **Recognition metrics:** [Google ML Kit](https://developers.google.com/ml-kit/terms) sends performance and usage metrics to Google. The image, post text and recognized symbols stay out of those metrics.
- **What leaves the phone:** Screen text is never stored, logged, or uploaded. While the pill is on, the tickers and addresses matched on screen are sent automatically to the Worker to be looked up, so the pill can turn red before you tap a copycat. The Worker has per-request invocation logs off; it writes error lines only (route, upstream, status, error type, with wallet addresses removed from paths).
- **No backups:** App data (wallet authorization, settings, Spotted, paper fills) is excluded from Android cloud backup and device-to-device transfer.
