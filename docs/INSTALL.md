# Install Scouter on Android

[Download Scouter v0.5.4](https://github.com/daggerhashimoto/scouter/releases/download/v0.5.4/scouter-scanner-0.5.4.apk) for Solana Seeker. The signed APK includes token detection for X and Telegram.

## Install or update

Use a computer with Android Debug Bridge (ADB). Connect your Seeker by USB, enable USB debugging and authorize the computer on your phone. Run these commands from the folder containing the download.

```sh
shasum -a 256 scouter-scanner-0.5.4.apk
```

Check that the SHA-256 digest matches the [v0.5.4 release](https://github.com/daggerhashimoto/scouter/releases/tag/v0.5.4) before installing.

```text
80821847514036000916b8faed901dce00f943af08978f3d73aa49a09753517c  scouter-scanner-0.5.4.apk
```

```sh
adb install -r scouter-scanner-0.5.4.apk
```

Open Scouter after updating and make sure the pill is running if you use token detection. To try a paper trade without a wallet, permissions or real funds, open **Sandbox**.

## Turn on token detection

1. On **Home**, allow Scouter to **Display over other apps** so the floating pill can appear.
2. From the setup card, open **Accessibility** and enable **Scouter token scanner**.
3. Turn on **Pill**, then open your X feed or a Telegram chat. Tap the pill to inspect a token in a post or message.

To stop automatic detection, turn off scanning in Scouter or disable the service in Android’s Accessibility settings. You can also copy a ticker or address and tap the pill to check it.

### Optional reading for open X posts

On Android 14 and later, enabling **Token detection** also turns on **Read open X posts** by default. This lets Scouter find `$TICKER` symbols when X hides the open post’s text from the scanner. The pill must be on.

To keep regular scanning without window capture, turn off **Settings → Token detection → Read open X posts**. Scouter remembers your choice when you pause or restart detection. Updating the app alone leaves your current settings unchanged.

The reader waits for the post to settle. It requires the author row and the body to be visible together, so it can miss symbols farther down long posts. It skips focused reply fields and uncertain layouts. Recognition can confuse similar characters. Check the symbol and token details before trading. Scouter only accepts Solana addresses from its existing text scanner.

## Scanner privacy

- **Package allowlist:** Receives events only from Telegram (`org.telegram.messenger`, `org.telegram.messenger.web`) and X (`com.twitter.android`). To tell when you leave them, it also checks the package name of the app in front and which keyboard is set as default.
- **On-device matching:** Reads the text and content descriptions of the Telegram or X window locally, including nodes scrolled off screen in the window tree (up to 1,500 nodes per scan), extracts `$TICKER`s and Solana addresses, and discards the text immediately. Any Solana address matches, so a wallet address on screen is picked up too.
- **Skipped fields:** Nodes marked editable or password are skipped, so the message you are typing is never read.
- **Optional window capture:** The scanner declares Android’s [screenshot capability](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#takeScreenshotOfWindow(int,%20java.util.concurrent.Executor,%20android.accessibilityservice.AccessibilityService.TakeScreenshotCallback)). Scouter enforces the X-only restriction in its code. With the switch on, it takes a temporary image of the X window when the post text is unavailable. The image may include other visible parts of X. Only the cropped post area goes to on-device recognition. Images and surrounding text are discarded. Turning the switch off stops captures. Disabling Scouter in Accessibility revokes the service’s access.
- **Recognition metrics:** [Google ML Kit](https://developers.google.com/ml-kit/terms) sends performance and usage metrics to Google. The image, post text and recognized symbols stay out of those metrics.
- **What leaves the phone:** Screen text is never stored, logged, or uploaded. While the pill is on, the tickers and addresses matched on screen are sent automatically to the Worker to be looked up, so the pill can turn red before you tap a copycat. The Worker has per-request invocation logs off; it writes error lines only (route, upstream, status, error type, with wallet addresses removed from paths).
- **No backups:** App data (wallet authorization, settings, Spotted, paper fills) is excluded from Android cloud backup and device-to-device transfer.
