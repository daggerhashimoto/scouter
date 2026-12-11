# Installing Scouter & Two Builds

Detailed installation steps, Android restricted-settings unlock, build flavors, scanner privacy, and APK checksums.

## Two builds, and why

Google Play Protect blocks tap-installing **any** sideloaded APK that declares an accessibility service, with no "Install anyway" option. Scouter ships two flavors with the same package name (`trade.scouter.app`) and release signing key, so one upgrades directly over the other without wiping data:

| Build | File | What it adds | Install |
|---|---|---|---|
| **store** (recommended) | `scouter-0.5.2.apk` | Everything except the scanner. The pill scouts the **clipboard**: copy a token, tap the pill | Tap-install, Play Protect on |
| **scanner** | `scouter-scanner-0.5.2.apk` | On-device scanning of Telegram and X: the pill follows the tokens on screen as you scroll | `adb install` |

## Tap-installing the `store` APK

1. On the phone, download `scouter-0.5.2.apk` from [GitHub Releases](https://github.com/kimbotai1337/scouter/releases/tag/v0.5.2). If the browser warns **"File might be harmful"**, tap **Download anyway**, then open the file.
2. If Android says it isn't allowed to install unknown apps from this source, tap **Settings**, turn on **Allow from this source**, go back and open the file again.
3. Tap **Install**. When Play Protect shows **"App scan recommended"** (before or after that tap, depending on the phone), tap **Scan app**, wait for **"This app looks safe"**, then tap **Install**.

## Turning on the floating pill

The pill floats over other apps, so it needs **Display over other apps**. Android restricts that permission for browser-installed APKs on the first attempt. Unlock it once:

1. On Home, tap **Allow** next to **Display over other apps** in the setup card. Android opens its app list: find **Scouter** (*Disabled*) and switch it on. Android answers **"App was denied access"** — tap **Close**.
2. Open **App info** for Scouter (linked from the setup card), tap **⋮** (top right) and choose **Allow restricted settings**. Confirm with your fingerprint or PIN.
3. Go back and allow **Display over other apps** again.
4. Optionally allow **Notifications** (gives the pill notification a Stop button), then toggle **Pill** on. Copy a mint address or `$TICKER` in any chat and tap the pill.

## Installing the `scanner` build (`adb`)

```sh
adb install -r scouter-scanner-0.5.2.apk
```

Open **Accessibility** settings (linked from Scouter's setup card), find **Scouter token scanner**, and switch it on. `adb install` does not trigger Android's restricted-settings block. Turn the pill on, open Telegram or X, and scroll.

### Scanner privacy

- **Package allowlist:** Receives events only from Telegram (`org.telegram.messenger`, `org.telegram.messenger.web`) and X (`com.twitter.android`).
- **On-device matching:** Reads on-screen text locally, extracts `$TICKER`s and Solana mint addresses, and discards the text immediately.
- **No sensitive fields:** Editable and password fields are skipped — keyboards and messages you are typing are never read.
- **No logging or storage:** Screen text is never stored, logged, or uploaded. Only matched ticker symbols and mint addresses are looked up via the Worker (which disables URL invocation logs) so the pill can turn red before you tap a copycat.

## Verifying the APK

Check your download against the SHA-256 sums printed by [`scripts/release.sh`](../scripts/release.sh):

```sh
shasum -a 256 scouter-0.5.2.apk
```

Release **[v0.5.2](https://github.com/kimbotai1337/scouter/releases/tag/v0.5.2)**:

```text
1d61e24540e9e862abf9cfce2eee57215a603ef0be1ccebdbe462f10098d6fd9  scouter-0.5.2.apk
fd7ece869689deca11b9f3a47ea28498c881fe5b707b75829f3d4e6e02595a72  scouter-scanner-0.5.2.apk
```
