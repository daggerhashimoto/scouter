# Install Scouter on Android

[Scouter 0.6.1](https://github.com/daggerhashimoto/scouter/releases/tag/v0.6.1) runs on ARM64 phones with Android 8.0 or later, including Solana Seeker. Choose one APK.

| Download | When to use it |
| --- | --- |
| [**Standard**](https://github.com/daggerhashimoto/scouter/releases/download/v0.6.1/scouter-0.6.1.apk) | [Install on your phone](#standard-install-on-your-phone). Choose tokens from a screenshot, copy a ticker or select text in another app. |
| [**Full Scanner**](https://github.com/daggerhashimoto/scouter/releases/download/v0.6.1/scouter-scanner-0.6.1.apk) | [Install with USB and ADB](#install-or-update). Use the floating pill for automatic token detection in X and Telegram. |

**Updating or switching editions.** Both public APKs use `trade.scouter.app`, version code 17 and the same signing key. Installing one replaces the other. Install the new APK over the current one to keep your history and settings. Uninstalling first deletes local data.

If you used the clipboard pill in Standard 0.5.9, use **Quick Scout** instead. In Full Scanner the Quick Settings tile toggles the floating pill. After switching back to Full Scanner, check that Android still allows **Display over other apps** and **Scouter token scanner**.

## Checksums

Compare the file you downloaded with the [release checksums](https://github.com/daggerhashimoto/scouter/releases/download/v0.6.1/SHA256SUMS). On macOS, run `shasum -a 256 scouter-0.6.1.apk` or `shasum -a 256 scouter-scanner-0.6.1.apk` in your download folder. If the hash differs, delete that download and get a fresh copy from the release.

```text
cfdea482fe25671efe084cc4f9291e96e295a69db6f29e87ad9ff21d892734b2  scouter-0.6.1.apk
7aaf7520ceeb077437348d6fcdd0cde5aa7a2e6d93a9ee2f8bd3dea6d464ae9a  scouter-scanner-0.6.1.apk
```

## Standard install on your phone

1. Open `scouter-0.6.1.apk` from Downloads and follow Android’s prompts. Keep Play Protect enabled. If you temporarily allowed your browser to install apps, turn that permission off afterward.
2. On first launch, tap **Try a sample** on the SKR chart to compare two mints, **Choose my screenshot** to pick an image, or **Skip** to go to Home. You can try all three lookup methods without a wallet.

## Standard 0.6.1

[Watch the Seeker walkthrough (50s MP4)](readme/standard-0.6.1.mp4?raw=1) · [Sample screenshot](https://raw.githubusercontent.com/daggerhashimoto/scouter/v0.6.1/docs/readme/sample-feed.png) · [Eight screens](brand-kit/01-store/standard-0.6.1/#store-previews)

### Screenshot to Scout

Share one screenshot with Scouter or open **Home → Choose screenshot**. Recognition works offline. You need a connection to look up the tokens.

1. Save the [sample feed](https://raw.githubusercontent.com/daggerhashimoto/scouter/v0.6.1/docs/readme/sample-feed.png) on your phone and select it. Scouter should find TSLAx, WIF, BONK and JUP.
2. Tap **WIF** to see the match in the image. Tap **Choose several**, select **BONK**, then tap **Check 2 tokens**.
3. Open either result to see the price, mint address and top pool. Tap **Edit picks** to return to the screenshot and change your selection.

**Check uncertain matches.** If an xStock ticker appears to end in `y`, Scouter checks two crops of that word on your phone. If both read `$NVDAx` instead of `$NVDAy`, for example, the review shows `$NVDAx` and offers **Use $NVDAy**. Compare it with the highlighted text. Mint addresses start unchecked. Verify every character against the original before selecting one.

**If a match is missing**, crop closer to the text and keep the dollar sign visible. Pick a single image up to 12 MB. For an incomplete address, copy the full mint from the source and use Quick Scout.

### Quick Scout

On Home, expand **Quick Scout** and tap **Add tile**. You can also add the tile by editing Android Quick Settings. Copy `$WIF`, open Quick Settings and tap **Quick Scout**. If the phone is locked, unlock it first. **Home → Check clipboard** works without the tile.

Scouter reads the clipboard once when the result screen takes focus. It skips clips marked sensitive. You may still see the previous app behind the card because the background is translucent. Dismiss the card to return. Standard has no permission to draw over other apps.

### Select to Scout

On Home, expand **Select to Scout** and long-press the sample **SKR** text. Choose **Select to Scout** from Android’s text menu, sometimes under **⋮**. The same action works in other apps that support it. If it’s missing, use **Share → Scouter** or copy the ticker. A post link alone doesn’t include the post text.

### Standard privacy

Android grants access to the image you select or share. Scouter has no photo library permission or Accessibility service. For an image, only confirmed tickers and addresses go to the Scouter API. A matched Solana address can be a wallet address. [ML Kit](https://developers.google.com/ml-kit/terms) sends usage and performance metrics to Google, excluding the image, text and recognition results.

Notifications are optional for price alerts. [Read the privacy policy](https://scouter.trade/privacy/).

## Install or update

**Full Scanner only.** This is the [edition shown in the X and Telegram demo](https://www.youtube.com/watch?v=T7Tt2ruNa4I). Use [Android Debug Bridge (ADB)](https://developer.android.com/tools/releases/platform-tools) on a computer. Connect your phone by USB, enable USB debugging and authorize the computer on the phone. In the folder containing your verified APK, run the following command.

```sh
adb install -r scouter-scanner-0.6.1.apk
```

Open Scouter after updating. If you enabled USB debugging just for installation, turn it off when finished. Follow the [Full Scanner setup instructions](#turn-on-token-detection) to start scanning.

## Try either build without spending funds

1. **Compare mints.** In Standard, open **Sandbox → Compare SKR mints**. In Full Scanner, tap **Try the pill** on Home, then tap the red SKR pill. Compare the addresses, liquidity and holder concentration.
2. **Inspect a token.** Choose **Preview verified SKR → Practice swap**. Drag across the chart. Open **Details** for trading activity, **Largest holders** and **Top traders · Smart money**.
3. **Simulate a swap.** Pick an amount and review the estimated output. The fair-price check compares the Jupiter quote with CoinGecko’s spot price. In Sandbox, tap **Practice swap** in Standard or **Simulate swap** in Full Scanner. No funds move. Opening a screenshot of the sample feed from Home starts an ordinary lookup. Use Sandbox for practice.
4. **Track a token.** Open **Spotted** to see price changes since your first check. In Standard, tap **Watch ±10%** to set an alert. Use **Watches** to manage it. When you clear your history, you can keep or stop your watches. In Full Scanner, use **Alert ±10%** in Spotted.

**Optional wallet sign-in.** In Standard, tap **Wallet** on Home to open the wallet controls. Full Scanner shows these controls on Home. Connect with Seeker or a compatible wallet and choose **Sign in with Solana**. Review the sign-in message before approving it. Live swaps need separate approval in your wallet.

## Turn on token detection

**Full Scanner only.** Review [what the scanner reads](#scanner-privacy) before enabling it.

1. On **Home**, allow Scouter to **Display over other apps** so the floating pill can appear.
2. From the setup card, open **Accessibility** and enable **Scouter token scanner**. If Android says “App was denied access”, allow restricted settings once in **App info → ⋮**, then turn the switch on.
3. Turn on **Floating pill** and **Token detection**, then open your X feed or a Telegram chat. Tap the pill to inspect a token in a post or message.

Turn off **Token detection** to stop scanning and keep the clipboard pill. Disable the service in Android’s Accessibility settings to revoke access.

Turn off **Floating pill** or tap the **Scouter** Quick Settings tile to stop the pill and automatic detection together. This clears the current matches and keeps your detection preferences for next time.

### Optional reading for open X posts

On Android 14 and later, enabling **Token detection** also turns on **Read open X posts** by default. This lets Scouter find `$TICKER` symbols when X hides the open post’s text from the scanner. The pill must be on.

To keep regular scanning without window capture, turn off **Settings → Token detection → Read open X posts**. Scouter remembers your choice when you pause or restart detection. Updating the app alone leaves your current settings unchanged.

Keep the author and post body visible together. Scouter waits for the post to settle and skips focused reply fields and uncertain layouts. It can miss symbols farther down a long post.

Open any X post mentioning `$TICKER` symbols (such as `$TSLAx`, `$NVDAx`, or `$AAPLx`) and tap the pill to compare tokens. Recognition can confuse similar characters. Check the symbol and token details before trading. Full Scanner reads Solana addresses from visible text. Its temporary X captures are used for cashtags.

## Scanner privacy

[Privacy policy](https://scouter.trade/privacy/) · [Terms](https://scouter.trade/terms/) · [Support](https://scouter.trade/support/)

- **Package allowlist** — Receives events only from Telegram (`org.telegram.messenger`, `org.telegram.messenger.web`, `org.thunderdog.challegram`, `org.telegram.messenger.beta`, `org.forkgram.messenger`, `tw.nekomimi.nekogram`, `app.nicegram`, `com.iMe.android`) and X (`com.twitter.android`, `com.twitter.android.lite`). To tell when you leave them, it also checks the package name of the app in front and which keyboard is set as default.
- **On-device matching** — Full Scanner checks up to 1,500 nodes per scan. It extracts cashtags and Solana addresses from text and descriptions that Android marks visible in X or Telegram, then discards the surrounding text.
- **Skipped fields** — The scanner ignores nodes Android marks as editable or password fields.
- **Optional window capture** — The scanner declares Android’s [screenshot capability](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#takeScreenshotOfWindow(int,%20java.util.concurrent.Executor,%20android.accessibilityservice.AccessibilityService.TakeScreenshotCallback)). Scouter enforces the X-only restriction in its code. With the switch on, it takes a temporary image of the X window when the post text is unavailable. The image may include other visible parts of X. Only the cropped post area goes to on-device recognition. Images and surrounding text are discarded. Turning the switch off stops captures. Disabling Scouter in Accessibility revokes the service’s access.
- **Recognition metrics** — [Google ML Kit](https://developers.google.com/ml-kit/terms) sends performance and usage metrics to Google. The image, post text and recognized symbols stay out of those metrics.
- **What leaves the phone** — While automatic detection is active, matching tickers and Solana addresses go to the Worker for lookup. A matched address can be a wallet address. Surrounding screen text and captures stay on your device.
- **Backups** — App data (wallet authorization, settings, Spotted, paper fills) is excluded from Android cloud backup and device-to-device transfer.
