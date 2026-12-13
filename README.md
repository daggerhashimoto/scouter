<a href="https://www.youtube.com/watch?v=ymUD10fh3Tw"><img src="docs/readme/hero.png" width="100%" alt="Scouter. Trade from your feed on Solana Seeker. Watch the demo."></a>

<p align="center">
  <a href="https://www.youtube.com/watch?v=ymUD10fh3Tw"><strong>Demo (2:34)</strong></a> ·
  <a href="#install"><strong>Install</strong></a> ·
  <a href="#for-judges"><strong>For judges</strong></a>
</p>

**Check a Solana token without leaving X or Telegram.** When two tokens share a ticker, tap Scouter’s floating pill to compare mints, check liquidity and review a Jupiter quote.

## Install

Choose one APK. Both support wallet signing, swaps and Sandbox. Scouter 0.5.6 has been submitted to the Solana Mobile dApp Store.

| Download | How to try Scouter 0.5.5 |
| --- | --- |
| [**Quick install**](https://github.com/daggerhashimoto/scouter/releases/download/v0.5.5/scouter-0.5.5.apk) | Open on your phone. Search for a token or share text to Scouter. |
| [**Full scanner**](https://github.com/daggerhashimoto/scouter/releases/download/v0.5.5/scouter-scanner-0.5.5.apk) | [Install over USB with ADB](docs/INSTALL.md#install-or-update) for automatic detection, as shown in the demo. |

[Install guide](docs/INSTALL.md) · [Release and checksums](https://github.com/daggerhashimoto/scouter/releases/tag/v0.5.5)

## For judges

The first two checks work on either APK. No SOL, API keys or scanner permissions needed.

1. **Spot a copycat.** In Sandbox, tap the imitation TSLAx. Swipe to review the warning and tap **Open real**. Pick an amount, wait for a quote and tap **Paper fill** to simulate a swap.

2. **Sign in.** On Home, tap **Connect with Seeker** (other phones show **Connect wallet**). Choose **Sign in with Solana** and approve the message. Home should show **Signed in**.

3. **Scan a post.** In Full scanner, enable **Floating pill** and [Token detection](docs/INSTALL.md#turn-on-token-detection) in Settings. Find [this reply](https://x.com/scoutertrade/status/2131752313320804684) in the X feed. Tap the pill to see TSLAx, NVDAx and AAPLx.

**Building from source?** [Scouter 0.5.7](docs/INSTALL.md#try-the-057-source-build) adds a guided SKR comparison, open-post scanner fixes and a clearer view of each quote against CoinGecko spot.

[0:08 Sign-in](https://www.youtube.com/watch?v=ymUD10fh3Tw&t=8s) · [0:50 Swap](https://www.youtube.com/watch?v=ymUD10fh3Tw&t=50s) · [1:20 Two WIF mints](https://www.youtube.com/watch?v=ymUD10fh3Tw&t=80s) · [2:06 Your bag](https://www.youtube.com/watch?v=ymUD10fh3Tw&t=126s)

## On Solana Seeker

<a href="docs/brand-kit/02-seeker/x-pill.png"><img src="docs/readme/x-pill.png" width="100%" alt="The floating pill shows TSLAx and two more matches over an X post."></a>

<p align="center">
  <a href="docs/brand-kit/02-seeker/telegram-danger.png"><img src="docs/readme/telegram-danger.png" width="31%" alt="Scouter flags a Telegram token with just $3.2K in its top pool."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/x-quote.png"><img src="docs/readme/x-quote.png" width="31%" alt="A Jupiter quote for TSLAx shows a 0.27% spread against CoinGecko."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/nvdax-receipt.png"><img src="docs/readme/nvdax-receipt.png" width="31%" alt="A separate mainnet swap receipt shows 0.00077353 NVDAx received for SOL."></a>
</p>

Telegram liquidity warning, TSLAx quote and a separate NVDAx swap receipt. [Full 0.5.3 gallery](https://scouter.trade/brand/#seeker).

## How CoinGecko API is used

| Feature | How the data helps |
| --- | --- |
| Token check | See holder concentration and pool liquidity. Scouter flags [Danger](worker/src/scouterCheck.ts) below **$10,000** in the top pool. |
| Swap quote | Scouter [warns](worker/src/fairPrice.ts) when Jupiter’s quote falls more than **3%** below the value implied by fresh CoinGecko spot prices. |
| Your bag | Compare exact mints against your holdings. Check your balance and unrealized P&L on the card and average entry in Details when available. |
| Spotted | Batch prices show what changed since your first check, even if you never bought the token. |

Scouter assigns the risk labels. Verification doesn’t guarantee safety. [Data sources and API reference](worker/API.md).

## How Solana Mobile is used

- [Seeker Connect](android/app/src/main/java/trade/scouter/app/ScouterApp.kt) uses Mobile Wallet Adapter for [Sign In With Solana](android/app/src/main/java/trade/scouter/app/MainViewModel.kt).
- Seed Vault requests [separate approval](android/app/src/main/java/trade/scouter/app/sheet/SheetViewModel.kt) for each mainnet swap on Seeker.
- Home shows a [Seeker Genesis Token badge and primary `.skr` name](worker/src/identity.ts) when available.

## Architecture and privacy

Scouter matches tokens on your phone. With the pill on, it sends matched tickers and Solana addresses, including wallet addresses, to a Cloudflare Worker. Images and surrounding text stay on the device.

On Android 14 and later, detection includes [temporary X window captures](docs/INSTALL.md#optional-reading-for-open-x-posts) by default. You can turn them off separately.

[Privacy policy](https://scouter.trade/privacy/) · [Scanner permissions](docs/INSTALL.md#scanner-privacy) · [How it works](docs/how-it-works.png)

<details>
<summary>View the architecture diagram</summary>

<a href="docs/architecture.png">
  <picture>
    <source media="(max-width: 650px)" srcset="docs/readme/architecture-mobile.png">
    <img src="docs/architecture.png" width="100%" alt="Android detects tokens locally. The wallet signs transactions. A Cloudflare Worker keeps provider keys out of the APK and calls CoinGecko, Jupiter and Solana RPC.">
  </picture>
</a>

</details>

## Build and verify

The Kotlin and Jetpack Compose app uses the hosted Worker by default. Provider keys stay on the server.

- [Android](android/README.md#build) · JDK 25 and Android SDK 37
- [Worker](worker/README.md#setup) · Node.js 22 and npm 10 · [`.env.example`](.env.example)

<details>
<summary>Build and test from the repository root</summary>

```sh
cd android
./gradlew \
  testStoreDebugUnitTest \
  testScannerDebugUnitTest \
  assembleStoreDebug \
  assembleScannerDebug

cd ../worker
npm ci
npm run typecheck
npm test
```

</details>

<details>
<summary>Long Tail development timeline</summary>

Built for [Long Tail · Seeker Mobile Apps](https://superteam.fun/earn/listing/long-tail-seeker-mobile-apps-with-coingecko-data/).

| December 2026 | Milestone |
| --- | --- |
| 10 | Started from Solana Mobile’s [Kotlin Compose template](https://github.com/daggerhashimoto/scouter/commit/004dccca0b37be12a1f14983019ca119e1f82088) and built the [trade sheet and Sandbox](https://github.com/daggerhashimoto/scouter/commit/a4ebbd7d2881e5670587e68ebd7ace2fcf2bbcb0). |
| 11 | Added [Seeker identity](https://github.com/daggerhashimoto/scouter/commit/0ac65c6d612ac416188f9edac33eb32a4f4d45d3) to Home and the trade sheet. |
| 12 | Added [open X post detection and trade confirmation checks](https://github.com/daggerhashimoto/scouter/commit/d1f40cb50232460d9e1e64bbcec084a54c8c7487). |
| 13 | Published both [0.5.5 APKs](https://github.com/daggerhashimoto/scouter/releases/tag/v0.5.5) with linked data credits and privacy details. |

</details>

---

Powered by [CoinGecko API](https://www.coingecko.com/en/api) · [Jupiter](https://jup.ag/) · [Solana Mobile](https://solanamobile.com/) · [Inter](https://rsms.me/inter/)

[Website](https://scouter.trade/) · [Support](https://scouter.trade/support/) · [Terms](https://scouter.trade/terms/) · [Brand kit](docs/brand-kit/) · [Store assets](docs/brand-kit/01-store/) · [AGPL-3.0-only](LICENSE)
