# Install Scouter on Android

[Download Scouter v0.5.2](https://github.com/kimbotai1337/scouter/releases/download/v0.5.2/scouter-scanner-0.5.2.apk) from the private GitHub repository. This preview includes token scanning for X and Telegram.

## Install the preview

Use a computer with Android Debug Bridge (ADB). Connect your Seeker by USB, enable USB debugging and authorize the computer on your phone. Run these commands from the folder containing the download.

```sh
shasum -a 256 scouter-scanner-0.5.2.apk
```

Check that the SHA-256 digest matches the [v0.5.2 release](https://github.com/kimbotai1337/scouter/releases/tag/v0.5.2) before installing.

```text
fd7ece869689deca11b9f3a47ea28498c881fe5b707b75829f3d4e6e02595a72  scouter-scanner-0.5.2.apk
```

```sh
adb install -r scouter-scanner-0.5.2.apk
```

Open **Sandbox** to try a paper trade without a wallet, permissions or real funds.

## Turn on token detection

1. On **Home**, allow Scouter to **Display over other apps** so the floating pill can appear.
2. From the setup card, open **Accessibility** and enable **Scouter token scanner**.
3. Turn on **Pill**, then open your X feed or a Telegram chat. Tap the pill to inspect a token in a post or message.

To stop automatic detection, turn off scanning in Scouter or disable the service in Android’s Accessibility settings. You can also copy a ticker or address and tap the pill to check it.

## Scanner privacy

- **Package allowlist:** Receives events only from Telegram (`org.telegram.messenger`, `org.telegram.messenger.web`) and X (`com.twitter.android`).
- **On-device matching:** Reads on-screen text locally, extracts `$TICKER`s and Solana mint addresses, and discards the text immediately.
- **No sensitive fields:** Editable and password fields are skipped — keyboards and messages you are typing are never read.
- **No logging or storage:** Screen text is never stored, logged, or uploaded. Only matched ticker symbols and mint addresses are looked up via the Worker (which disables URL invocation logs) so the pill can turn red before you tap a copycat.
