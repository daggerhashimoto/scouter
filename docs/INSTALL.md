# Install Scouter on Android

[Scouter 0.6.0](https://github.com/daggerhashimoto/scouter/releases/tag/v0.6.0) has two signed APKs. Choose one for your Android phone.

| Download | How it works |
| --- | --- |
| [**Standard**](https://github.com/daggerhashimoto/scouter/releases/download/v0.6.0/scouter-0.6.0.apk) | [Install on your phone](#standard-install-on-your-phone). Choose a screenshot, share or select text, or check the clipboard with Quick Scout. |
| [**Full Scanner**](https://github.com/daggerhashimoto/scouter/releases/download/v0.6.0/scouter-scanner-0.6.0.apk) | [Install with USB and ADB](#install-or-update). Get automatic detection and the floating pill in X and Telegram, as shown in the demo. |

**Upgrading or switching editions?** Both use the same Android package and signing key. Installing one replaces the other. Update in place to keep your local data. Uninstalling first deletes local history and settings. If you switch back to Full Scanner, Android may ask you to re-enable **Display over other apps** and token detection.

## Checksums

Compare the SHA-256 of your file with the [published checksums](https://github.com/daggerhashimoto/scouter/releases/download/v0.6.0/SHA256SUMS). On macOS, run `shasum -a 256 scouter-0.6.0.apk` in your download folder. For Full Scanner, use `shasum -a 256 scouter-scanner-0.6.0.apk`.

```text
5a0d6f47724d35ccba06081c17b3fb6df2c49b0e7ba502eca91d3a87d5934e52  scouter-0.6.0.apk
7f9c533c21f2b22726c430fa443bdb5a3b49671d17d7438b727cfeab38b2ff2e  scouter-scanner-0.6.0.apk
```

## Standard install on your phone

1. Open `scouter-0.6.0.apk` from Downloads. Follow Android’s installation prompts and keep Play Protect enabled. If you temporarily allowed your browser to install apps, turn that permission off again afterward.
2. Open Scouter and tap **Open Scouter** or **Try the Sandbox**. You can try the app without connecting a wallet.

## Standard 0.6.0

- **Screenshot to Scout** — Share a screenshot to Scouter from Android or select one image on Home. Review the tickers and addresses found on the phone. Tap the preview to zoom. Verify the full address before checking a mint and tap **Scout**. A partial or misread address can be missed. Copy the original if in doubt.
- **Quick Scout** — On Home, expand **Quick Scout** and tap **Add tile**. If Android doesn’t offer the button, edit Quick Settings and add the tile manually. Copy `$WIF` and tap the tile. **Check clipboard** on Home works too. Clips marked sensitive are skipped.
- **Select to Scout** — Highlight `SKR` in a supported app, open the text toolbar’s **⋮** menu and tap **Select to Scout**. Try the selectable example on Home. If the app only offers **Share**, send the selected text to Scouter.
- **Practice** — Open **Sandbox → Compare SKR mints** to compare the verified token with a lookalike. Simulated swaps use no funds.

No overlay, accessibility service or photo library access is needed. Notifications are optional for watched-token price alerts. Replay the guide from **Settings → How to scout**.

## Install or update

For Full Scanner, connect the phone to a computer with [Android Debug Bridge (ADB)](https://developer.android.com/tools/releases/platform-tools) over USB. Enable USB debugging and authorize your computer on the phone. Run this command in the folder containing your verified APK.

```sh
adb install -r scouter-scanner-0.6.0.apk
```

Open Scouter after updating. If you enabled USB debugging just for installation, turn it off when finished. Follow the [Full Scanner setup instructions](#turn-on-token-detection) to start scanning.

## Try either build without spending funds

- **Wallet signing & portfolio.** Open **Home → Connect with Seeker → Sign in with Solana**. Review the message in your wallet. After approval, Home shows **Signed in**, your `.skr` domain / SGT badge (if held), and your live CoinGecko wallet portfolio. A live swap requires a separate transaction signature.
- **Guided SKR comparison & simulated swap.** In Standard, tap **Sandbox → Compare SKR mints**. In Full Scanner, tap **Try the pill** on Home and tap the red SKR pill. Compare the verified and fake addresses side-by-side, choose **Preview verified SKR → Practice swap**, scrub the interactive OHLCV chart, expand **Details** (24h buy/sell flow, GT Score, collapsible **Largest holders** and **Top traders · Smart money**; search `$TSLAx` to see Token-2022 `Permanent delegate`), pick an amount, and tap **Simulate swap**. No funds move.
- **Check the quote.** Compare what you pay with the estimated amount you receive. The **Scouter fair-price check** row shows the USD leg value and whether the Jupiter quote is above, below, or near CoinGecko spot.
- **Reopen & watch tokens.** In **Spotted**, check the source, time, `% since spotted`, and short mint. Tap **Alert ±10%** to receive background notifications on big moves, or **Remove** to prune entries. Sandbox entries reopen in simulation mode.

## Turn on token detection

These steps apply to the full build. Review [what the scanner reads](#scanner-privacy) before enabling it.

1. On **Home**, allow Scouter to **Display over other apps** so the floating pill can appear.
2. From the setup card, open **Accessibility** and enable **Scouter token scanner**. If Android says “App was denied access”, allow restricted settings once in **App info → ⋮**, then turn the switch on.
3. Turn on **Floating pill** and **Token detection**, then open your X feed or a Telegram chat. Tap the pill to inspect a token in a post or message.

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
