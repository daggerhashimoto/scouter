# Install Scouter on Android

[Scouter 0.6.0](https://github.com/daggerhashimoto/scouter/releases/tag/v0.6.0) has two signed APKs. Choose one for an ARM64 phone running Android 8.0 or later.

| Download | How it works |
| --- | --- |
| [**Standard**](https://github.com/daggerhashimoto/scouter/releases/download/v0.6.0/scouter-0.6.0.apk) | [Install on your phone](#standard-install-on-your-phone). Choose a screenshot, share or select text, or check the clipboard with Quick Scout. |
| [**Full Scanner**](https://github.com/daggerhashimoto/scouter/releases/download/v0.6.0/scouter-scanner-0.6.0.apk) | [Install with USB and ADB](#install-or-update). Get automatic detection and the floating pill in X and Telegram, as shown in the demo. |

**Upgrading or switching editions?** Both use the same Android package and signing key. Installing one replaces the other. Update in place to keep your local data. Uninstalling first deletes local history and settings. If you used the clipboard pill in Standard 0.5.9, use **Quick Scout** in Standard 0.6.0. To keep the floating pill, choose Full Scanner. When switching back, you may need to re-enable **Display over other apps** and token detection.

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

[Download the walkthrough (0:49 MP4)](readme/standard-0.6.0.mp4?raw=1)

[Sample screenshot](https://raw.githubusercontent.com/daggerhashimoto/scouter/main/docs/readme/sample-feed.png) · [All eight screens](brand-kit/01-store/standard-0.6.0/#store-previews)

- **Screenshot to Scout** — Share a screenshot to Scouter from Android or select one image on Home. Review the matches and tap the preview to zoom. Mint addresses start unchecked. Verify every character against the original before selecting an address. Tap **Scout** to look up the checked tokens. If an address is hard to read, copy it from the original post and use Quick Scout.
- **Quick Scout** — On Home, expand **Quick Scout** and tap **Add tile**. If Android doesn’t offer the button, edit Quick Settings and add the tile manually. Copy `$WIF` and tap the tile. **Check clipboard** on Home works too. Clips marked sensitive are skipped.
- **Select to Scout** — Highlight `SKR` in a supported app, open the text toolbar’s **⋮** menu and tap **Select to Scout**. Try the selectable example on Home. If the app only offers **Share**, send the selected text to Scouter.
- **Practice** — Open **Sandbox → Compare SKR mints** to compare the verified token with a lookalike. Simulated swaps use no funds.

**Try it with the sample feed.** Save the [image](https://raw.githubusercontent.com/daggerhashimoto/scouter/main/docs/readme/sample-feed.png), open **Home → Screenshot to Scout** and select it. You should see TSLAX, WIF, BONK and JUP. Leave only WIF and BONK checked and tap **Scout 2 tokens**. The feed is a Sandbox example. Picking its screenshot from Home opens an ordinary lookup. Use **Sandbox** for a simulated swap.

**If recognition misses a ticker**, try a closer crop with a visible dollar sign such as `$SKR`. Pick one image up to 12 MB. You can also take a screenshot of the welcome chart in **Settings → How to scout → Show guide** and share it to Scouter.

**Standard privacy.** Android grants access to the single image you pick or share. Recognition works offline. Google ML Kit reports usage and performance metrics that exclude the image, source text and results. Looking up market data sends the chosen tickers or addresses to the Scouter API. A matched address can be a wallet address.

Standard has no overlay, Accessibility service or photo library permission. Notifications are optional for price alerts. [Read the privacy policy](https://scouter.trade/privacy/).

## Install or update

**Full Scanner only.** To install the [edition shown in the demo](https://www.youtube.com/watch?v=T7Tt2ruNa4I), connect the phone to a computer with [Android Debug Bridge (ADB)](https://developer.android.com/tools/releases/platform-tools) over USB. Enable USB debugging and authorize your computer on the phone. Run this command in the folder containing your verified APK.

```sh
adb install -r scouter-scanner-0.6.0.apk
```

Open Scouter after updating. If you enabled USB debugging just for installation, turn it off when finished. Follow the [Full Scanner setup instructions](#turn-on-token-detection) to start scanning.

## Try either build without spending funds

1. **Compare mints.** In Standard, open **Sandbox → Compare SKR mints**. In Full Scanner, tap **Try the pill** on Home, then tap the red SKR pill. Compare the verified and unverified addresses, liquidity and holder concentration.
2. **Inspect a token.** Choose **Preview verified SKR → Practice swap**. Drag across the candlestick chart. Open **Details** for trading activity, **Largest holders** and **Top traders · Smart money**.
3. **Check a quote.** Pick an amount and compare what you pay with what you receive. The **Scouter fair-price check** compares the Jupiter quote with CoinGecko’s spot price. Tap **Simulate swap**. No funds move.
4. **Revisit it.** Open **Spotted** for the source, time, price change and short mint. Use **Alert ±10%** to watch a token or **Remove** to delete the entry. Sandbox entries reopen in simulation mode.

**Optional wallet sign-in.** On Seeker, tap **Home → Connect with Seeker → Sign in with Solana**. Other Android phones show **Connect wallet**. Review the sign-in message before approving it. The wallet card shows balances and, when held, a Seeker Genesis Token badge and primary `.skr` name. Live swaps require a separate wallet approval.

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
