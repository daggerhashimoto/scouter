# Install Scouter on Android

[Scouter 0.5.5](https://github.com/daggerhashimoto/scouter/releases/tag/v0.5.5) has two signed APKs for the same Android app. Install one. Both include wallet signing, mainnet swaps, Sandbox, search, sharing and a clipboard pill.

- [**Full experience**](https://github.com/daggerhashimoto/scouter/releases/download/v0.5.5/scouter-scanner-0.5.5.apk) adds automatic detection in X and Telegram. For the demo, [install it with ADB](#install-or-update).
- [**Quick install**](https://github.com/daggerhashimoto/scouter/releases/download/v0.5.5/scouter-0.5.5.apk) works without a computer. Use it if Android blocks the full APK in your browser.

## Quick install on your phone

1. Open `scouter-0.5.5.apk` in Chrome Downloads. Follow Android’s installation prompts and keep Play Protect enabled. If you temporarily allowed Chrome to install apps, turn that permission off again afterward.
2. Open Scouter. You can choose **Set up later** to test the wallet or Sandbox without display or accessibility permissions.
3. To use the floating pill, allow **Display over other apps** and start the pill. Copy a ticker or mint address, then tap the pill. Automatic detection requires the full build.

In our 0.5.4 test on an Android 16 Seeker, Play Protect blocked the full APK during a clean Chrome install. Quick install passed the scan and opened the three-token picker from shared text. We then upgraded to the full build using the command below. Results can vary by device.

## Install or update

For the full experience, use a computer with [Android Debug Bridge (ADB)](https://developer.android.com/tools/releases/platform-tools). You can install directly or upgrade Quick install in place. Uninstalling first deletes local history and settings.

Download `scouter-scanner-0.5.5.apk`. On macOS, run this command from the download folder to check its digest.

```sh
shasum -a 256 scouter-scanner-0.5.5.apk
```

Compare your download with the [published SHA-256 checksums](https://github.com/daggerhashimoto/scouter/releases/download/v0.5.5/SHA256SUMS).

```text
b587852d38f54632f3202db42f568a48f2bd86136c671bba60e69f10d0ffe64f  scouter-scanner-0.5.5.apk
23bab2993388882dd66f6675463482e5508595a91f4c67746b00216a4f17a24d  scouter-0.5.5.apk
```

Connect your Seeker by USB, enable USB debugging and authorize your computer on the phone. Run the following command.

```sh
adb install -r scouter-scanner-0.5.5.apk
```

Open Scouter after updating. If you enabled USB debugging just for installation, turn it off when finished.

## Try either build without spending funds

- **Wallet signing.** Open **Home → Connect with Seeker → Sign in with Solana**. Review the message in your wallet. After approval, check for **Signed in** on Home. A live swap requires a separate transaction signature.
- **Simulated swap.** Open **Sandbox → Spot the copycat**, tap the imitation TSLAx and swipe to review. Choose **Open real**, pick an amount, then tap **Paper fill**.

## Turn on token detection

These steps apply to the full build. Review [what the scanner reads](#scanner-privacy) before enabling it.

1. On **Home**, allow Scouter to **Display over other apps** so the floating pill can appear.
2. From the setup card, open **Accessibility** and enable **Scouter token scanner**.
3. Turn on **Pill**, then open your X feed or a Telegram chat. Tap the pill to inspect a token in a post or message.

To stop automatic detection, turn off scanning in Scouter or disable the service in Android’s Accessibility settings. You can also copy a ticker or address and tap the pill to check it.

### Optional reading for open X posts

On Android 14 and later, enabling **Token detection** also turns on **Read open X posts** by default. This lets Scouter find `$TICKER` symbols when X hides the open post’s text from the scanner. The pill must be on.

To keep regular scanning without window capture, turn off **Settings → Token detection → Read open X posts**. Scouter remembers your choice when you pause or restart detection. Updating the app alone leaves your current settings unchanged.

The reader waits for the post to settle. It requires the author row and the body to be visible together, so it can miss symbols farther down long posts. It skips focused reply fields and uncertain layouts. Recognition can confuse similar characters. Check the symbol and token details before trading. Scouter only accepts Solana addresses from its existing text scanner.

## Scanner privacy

[Privacy policy](https://scouter.trade/privacy/) · [Terms](https://scouter.trade/terms/) · [Support](https://scouter.trade/support/)

- **Package allowlist:** Receives events only from Telegram (`org.telegram.messenger`, `org.telegram.messenger.web`) and X (`com.twitter.android`). To tell when you leave them, it also checks the package name of the app in front and which keyboard is set as default.
- **On-device matching:** Reads the text and content descriptions of the Telegram or X window locally, including nodes scrolled off screen in the window tree (up to 1,500 nodes per scan), extracts `$TICKER`s and Solana addresses, and discards the text immediately. Any Solana address matches, so a wallet address on screen is picked up too.
- **Skipped fields:** Nodes marked editable or password are skipped, so the message you are typing is never read.
- **Optional window capture:** The scanner declares Android’s [screenshot capability](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#takeScreenshotOfWindow(int,%20java.util.concurrent.Executor,%20android.accessibilityservice.AccessibilityService.TakeScreenshotCallback)). Scouter enforces the X-only restriction in its code. With the switch on, it takes a temporary image of the X window when the post text is unavailable. The image may include other visible parts of X. Only the cropped post area goes to on-device recognition. Images and surrounding text are discarded. Turning the switch off stops captures. Disabling Scouter in Accessibility revokes the service’s access.
- **Recognition metrics:** [Google ML Kit](https://developers.google.com/ml-kit/terms) sends performance and usage metrics to Google. The image, post text and recognized symbols stay out of those metrics.
- **What leaves the phone:** Screen text is never stored, logged, or uploaded. While the pill is on, the tickers and addresses matched on screen are sent automatically to the Worker to be looked up, so the pill can turn red before you tap a copycat. The Worker has per-request invocation logs off; it writes error lines only (route, upstream, status, error type, with wallet addresses removed from paths).
- **No backups:** App data (wallet authorization, settings, Spotted, paper fills) is excluded from Android cloud backup and device-to-device transfer.
