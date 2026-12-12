# Install Scouter on Android

[Download Scouter 0.5.3](https://github.com/kimbotai1337/scouter/releases/download/v0.5.3-seeker/scouter-scanner-0.5.3.apk) · [Release notes and checksum](https://github.com/kimbotai1337/scouter/releases/tag/v0.5.3-seeker)

Use a Solana Seeker or another ARM64 phone with Android 8.0 or newer. The signed APK connects to the deployed Worker and Solana mainnet. You can check tokens and practice without a wallet or funds.

## Verify and install

Download `scouter-scanner-0.5.3.apk` to a computer with [Android Platform Tools](https://developer.android.com/tools/releases/platform-tools). Run the following commands in the download folder.

```sh
shasum -a 256 scouter-scanner-0.5.3.apk
```

Match the result to this SHA-256 digest before installing.

```text
c78585955dd2630f5a3f0b2ae7699cd4eb1d16a0d68b366c77e9023043862ff4  scouter-scanner-0.5.3.apk
```

Enable USB debugging on the phone, connect it by USB and authorize your computer. Check that `adb devices` lists the phone as `device`, then install.

```sh
adb devices
adb install -r scouter-scanner-0.5.3.apk
```

The package is `trade.scouter.app`, version code 9. This build uses the same signing certificate as the 0.5.2 release. If Android reports a signature mismatch, check for a local debug build. Removing an existing installation clears its local history.

## Check wallet signing without a trade

1. In Scouter, open **Home** and scroll to **Wallet**. The pill and scanner can stay off.
2. Tap **Connect with Seeker**. On another Android phone, use **Connect wallet** with a Mobile Wallet Adapter wallet that supports Sign In With Solana.
3. After connecting, tap **Sign in with Solana**. Review the **Sign in to Scouter** message in the wallet. Approval signs a message and moves no funds.
4. Return to Home and look for **Signed in**. Eligible wallets can also show **Seeker SGT** and a primary `.skr` name. Neither is needed to sign in.

A real swap requires separate transaction approval and spends funds on mainnet. To test the rest of the flow without a transaction, use **Paper fill**.

## Try the copycat exercise

Open **Sandbox → Spot the copycat**, tap the imitation TSLAx and swipe to review the warning. Choose **Open real**, pick an amount and wait for the quote. Tap **Paper fill** for a simulated receipt. The planted example is repeatable. Prices, quotes and real search results can change.

## Turn on token detection

1. On **Home**, allow Scouter to display over other apps. This draws the floating pill.
2. Read the [scanner disclosure](#scanner-privacy). To opt in, tap **Open Accessibility** and enable **Scouter token scanner**. If Android limits this setting, the setup card includes **Need help?**. You can also choose **Use clipboard** or search on Home.
3. Tap **Turn on the pill**. Open an X post or Telegram message containing a ticker such as `$TSLAx`. The pill expands with a match. Tap it, select the token if prompted, then dismiss the overlay to return to the post.

To stop automatic detection, turn off scanning in Scouter or disable the accessibility service in Android settings.

## Scanner privacy

- **Apps.** Android delivers accessibility events from the [supported X and Telegram packages](../android/app/src/scanner/res/xml/accessibility_service_config.xml). To detect when you leave a supported app, Scouter also checks the foreground package and the default keyboard package.
- **On the phone.** The [scanner](../android/app/src/main/java/trade/scouter/app/scanner/ScouterAccessibilityService.kt) examines text and content descriptions in the Android window tree, including nodes that may have scrolled off screen. It skips nodes marked editable or password and discards the surrounding text.
- **Network.** With the pill on, Scouter automatically sends matched tickers and Solana addresses to its Worker for lookup. A match can be a wallet address. The surrounding post or chat stays on the device. Connecting a wallet separately enables identity and balance lookups.
- **History.** Spotted stores tokens you checked and their first prices locally. Paper fills stay on the device.

[Back to the judge’s guide](../JUDGING.md) · [Build from source](../README.md#build-from-source)
