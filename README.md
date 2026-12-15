<a href="https://www.youtube.com/watch?v=T7Tt2ruNa4I"><img src="docs/readme/hero.png" width="100%" alt="Scouter. Trade from your feed on Solana Seeker. Watch the Full Scanner demo."></a>

<p align="center">
  <a href="#install"><strong>Install 0.6.0</strong></a> ·
  <a href="docs/readme/standard-0.6.0.mp4?raw=1"><strong>Standard (0:49 MP4)</strong></a> ·
  <a href="https://www.youtube.com/watch?v=T7Tt2ruNa4I"><strong>Full Scanner (2:47)</strong></a> ·
  <a href="#for-judges"><strong>For judges</strong></a> ·
  <a href="#how-coingecko-api-is-used"><strong>CoinGecko API</strong></a>
</p>

**Two tokens can share a ticker. Check the mint before you swap.** Scouter finds Solana tokens in screenshots, posts and chats on Android. Compare matching addresses, inspect liquidity and holders, then check a Jupiter quote against CoinGecko’s spot price.

## Install

Choose one signed **0.6.0** APK for an ARM64 phone running Android 8.0 or later. Both editions include search, charts, price alerts, Sandbox and wallet-approved swaps. Installing one edition replaces the other.

| Download | How to use it |
| --- | --- |
| [**Standard APK**](https://github.com/daggerhashimoto/scouter/releases/download/v0.6.0/scouter-0.6.0.apk) | [Install on your phone](docs/INSTALL.md#standard-install-on-your-phone). [Check a screenshot, copied text or a selection](#standard-on-android). No overlay permission or Accessibility service. |
| [**Full Scanner APK**](https://github.com/daggerhashimoto/scouter/releases/download/v0.6.0/scouter-scanner-0.6.0.apk) | [Install over USB with ADB](docs/INSTALL.md#install-or-update). Enable the floating pill and automatic detection in X and Telegram, as shown in the [Full Scanner demo](https://www.youtube.com/watch?v=T7Tt2ruNa4I). |

[Install guide](docs/INSTALL.md) · [SHA-256 checksums](https://github.com/daggerhashimoto/scouter/releases/download/v0.6.0/SHA256SUMS) · [Release notes](https://github.com/daggerhashimoto/scouter/releases/tag/v0.6.0) · [0.6.0 source](https://github.com/daggerhashimoto/scouter/tree/v0.6.0)

## Standard on Android

- **Screenshot to Scout** — Share one image to Scouter or pick it on Home. Review the matches on your phone. Only checked tokens go to lookup. Mint addresses start unchecked.
- **Quick Scout** — Copy a ticker or mint and tap the Quick Settings tile. Scouter reads the clipboard once and skips clips marked sensitive.
- **Select to Scout** — Highlight text and choose **Select to Scout** in the Android text menu. In apps without that option, use **Share → Scouter**.

<p align="center">
  <a href="docs/brand-kit/01-store/standard-0.6.0/previews/02-screenshot.png"><img src="docs/brand-kit/01-store/standard-0.6.0/previews/02-screenshot.png" width="31%" alt="Review BONK, WIF and SKR from a screenshot before looking them up"></a>&nbsp;
  <a href="docs/brand-kit/01-store/standard-0.6.0/previews/03-quick.png"><img src="docs/brand-kit/01-store/standard-0.6.0/previews/03-quick.png" width="31%" alt="Add Quick Scout to Android Quick Settings or check the clipboard from Home"></a>&nbsp;
  <a href="docs/brand-kit/01-store/standard-0.6.0/previews/04-selection.png"><img src="docs/brand-kit/01-store/standard-0.6.0/previews/04-selection.png" width="31%" alt="Choose Select to Scout in the Android text menu with SKR highlighted"></a>
</p>

[See all eight Standard screens](docs/brand-kit/01-store/standard-0.6.0/#store-previews) · [Try the sample screenshot](https://raw.githubusercontent.com/daggerhashimoto/scouter/main/docs/readme/sample-feed.png)

## For judges

**Start without a wallet.** The first two checks need no SOL or API keys. Screenshot recognition works offline. Token data and quotes need an internet connection.

1. **Check a screenshot in Standard.** Save [this Sandbox feed](https://raw.githubusercontent.com/daggerhashimoto/scouter/main/docs/readme/sample-feed.png) on your phone. Open **Home → Screenshot to Scout** and choose the image. Leave only WIF and BONK checked, then tap **Scout 2 tokens**. Pick one to see its price, mint and top pool.
2. **Compare two SKR mints in either edition.** In Standard, open **Sandbox → Compare SKR mints**. In Full Scanner, tap **Try the pill** on Home and tap the red SKR pill. Compare the verified mint with the lookalike. Choose **Preview verified SKR → Practice swap**, pick an amount and review the fair-price check. **Simulate swap** moves no funds.
3. **Try automatic detection in Full Scanner.** Enable [Floating pill and Token detection](docs/INSTALL.md#turn-on-token-detection). Open a post in X or a Telegram message containing `$TSLAx`. Tap the pill, scrub the chart and expand **Details** to see the permanent delegate, 24h flow, largest holders and top traders.

For a wallet demo, open **Home → Connect with Seeker → Sign in with Solana**. After you approve the sign-in message, Home shows portfolio balances and, when available, your `.skr` name and Seeker Genesis Token badge. A live swap needs a separate transaction approval.

## On Solana Seeker

**Full Scanner** opens a token card over X or Telegram. Check the mint, review the trade and return to the post. These Seeker captures show **Full Scanner 0.5.9**. The [Standard screens](#standard-on-android) show **0.6.0** on an Android 16 emulator.

<p align="center">
  <a href="docs/brand-kit/02-seeker/home.png"><img src="docs/readme/home.png" width="31%" alt="Scouter 0.5.9 Home on Solana Seeker showing Seeker SGT badge, .skr domain, live CoinGecko Solana portfolio, and active scanner."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/x-quote.png"><img src="docs/readme/x-quote.png" width="31%" alt="Scouter 0.5.9 TSLAx trade sheet with single-row 1h/6h/1w/1mo changes, interactive OHLCV chart, Jupiter quote, CoinGecko fair-price check, and Seed Vault button."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/x-details.png"><img src="docs/readme/x-details.png" width="31%" alt="Scouter 0.5.9 Details panel showing Token-2022 Permanent delegate, GT Score 79/100, 24h flow bar, holder distribution, collapsible Largest holders, Smart Money top traders, and Watch ±10%."></a>
</p>

<details>
<summary>See the X pill, Telegram warning, confirmation and receipt</summary>

<a href="docs/brand-kit/02-seeker/x-pill.png"><img src="docs/readme/x-pill.png" width="100%" alt="The floating pill shows TSLAx and two more matches over an X post."></a>

<p align="center">
  <a href="docs/brand-kit/02-seeker/telegram-danger.png"><img src="docs/readme/telegram-danger.png" width="31%" alt="Over Telegram, Scouter flags a $BONK copycat (E1KA...pump) with just $3.3K in its top pool and 100% held by a single wallet."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/confirm-swap.png"><img src="docs/readme/confirm-swap.png" width="31%" alt="Dimmed and blurred mainnet swap confirmation modal showing CoinGecko fair-price check, Jupiter route, .skr wallet, and Sign with Seed Vault."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/tslax-receipt.png"><img src="docs/readme/tslax-receipt.png" width="31%" alt="Completed mainnet SOL to TSLAx swap receipt over X showing 0.00027007 TSLAx received, Solscan link, Share, and Back to X."></a>
</p>

[Full Scanner gallery](docs/brand-kit/02-seeker/)

</details>

## How CoinGecko API is used

The [Scouter API](https://api.scouter.trade/v1/health) uses nine CoinGecko Analyst endpoints under `/onchain`.

| Feature | CoinGecko Analyst endpoints | How the data helps |
| --- | --- | --- |
| Token safety & flow | `tokens/{mint}?include=top_pools`, `tokens/{mint}/info` | Top-pool liquidity, GT score, 24h buys/sells & unique traders, multi-interval `1h/6h/24h/1w/1mo` changes, holder distribution tiers, and authorities (combined with Solana RPC Token-2022 mint extension inspection). Scouter flags [Danger](worker/src/scouterCheck.ts) below **$10,000** liquidity or on dangerous untrusted authorities/extensions. |
| Interactive OHLCV charts | `pools/{pool}`, `pools/{pool}/ohlcv/{timeframe}` | Touch-scrubbable candlesticks across `15m`, `1h`, `4h`, `1d`, `1w`, and `1mo` with live OHLC readout and haptic ticks. |
| Holders & Smart Money | `tokens/{mint}/top_holders`, `tokens/{mint}/top_traders` | Visual top-10 concentration bar, collapsible **Largest holders** with Solscan links, and collapsible **Top traders · Smart money** showing realized P&L and buy/sell counts. |
| Fair-price swap check | `simple/networks/solana/token_price/{mints}` | Scouter [warns](worker/src/fairPrice.ts) when a Jupiter quote falls more than **3%** below fresh CoinGecko spot value, showing the USD leg comparison inline. |
| Wallet portfolio & Your bag | `wallets/{addr}/balances`, `wallets/{addr}/pnl` | Live Solana portfolio summary on Home (total USD, holdings count, SOL/USDC), plus per-token holdings, average buy price, unrealized P&L, and realized P&L inside the HUD and trade sheet. |
| Spotted & ±10% alerts | `simple/networks/solana/token_price/{mints}` | Tracks `% since spotted` across your history and powers background Android `JobScheduler` ±10% price-move notifications. |

Scouter assigns the risk labels. Verification doesn’t guarantee safety. [Data sources and full API reference](worker/API.md).

## How Solana Mobile is used

- [Seeker Connect](https://github.com/daggerhashimoto/scouter/blob/v0.6.0/android/app/src/main/java/trade/scouter/app/ScouterApp.kt) uses Mobile Wallet Adapter (`https://scouter.trade`, verified via [`.well-known/assetlinks.json`](https://scouter.trade/.well-known/assetlinks.json)) for [Sign In With Solana](https://github.com/daggerhashimoto/scouter/blob/v0.6.0/android/app/src/main/java/trade/scouter/app/MainViewModel.kt) and one-tap in-sheet wallet connect.
- Seed Vault requests [separate approval](https://github.com/daggerhashimoto/scouter/blob/v0.6.0/android/app/src/main/java/trade/scouter/app/sheet/SheetViewModel.kt) for each mainnet swap on Seeker after client-side [wire transaction verification](https://github.com/daggerhashimoto/scouter/blob/v0.6.0/android/app/src/main/java/trade/scouter/app/swap/TxInspector.kt).
- Home and the swap confirmation dialog show your [Seeker Genesis Token badge and primary `.skr` name](worker/src/identity.ts) when available.
- For price alerts, turn on **Watch ±10%** in Details or **Alert ±10%** in Spotted. Android checks watched tokens periodically and opens the trade sheet when you tap an alert.

## Architecture and privacy

**Standard** processes the image or text you choose on the phone. It sends selected token queries to the Worker. It never requests permission to draw over other apps.

**Full Scanner** automatically looks up matches while the pill and token detection are on. On Android 14 and later, [Read open X posts](docs/INSTALL.md#optional-reading-for-open-x-posts) can use temporary captures of the X window. You can switch it off separately.

In either edition, a matched address can be a wallet address. Screenshots and surrounding text stay on the device.

[Privacy policy](https://scouter.trade/privacy/) · [Scanner permissions](docs/INSTALL.md#scanner-privacy) · [Full Scanner flow](docs/how-it-works.png)

<details>
<summary>View the Full Scanner architecture</summary>

<a href="docs/architecture.png">
  <picture>
    <source media="(max-width: 650px)" srcset="docs/readme/architecture-mobile.png">
    <img src="docs/architecture.png" width="100%" alt="Android detects tokens locally. The wallet signs transactions. A Cloudflare Worker keeps provider keys out of the APK and calls CoinGecko, Jupiter and Solana RPC.">
  </picture>
</a>

</details>

## Build and verify

Build both APKs from the [`v0.6.0` tag](https://github.com/daggerhashimoto/scouter/tree/v0.6.0). It contains the exact Android sources and manifest checks for this release. The Kotlin and Jetpack Compose app uses the hosted Worker by default. Provider keys stay on the server.

- [Android](android/README.md#build) · JDK 25 and Android SDK 37
- [Worker](worker/README.md#setup) · Node.js 22 and npm 10 · [`.env.example`](.env.example)

<details>
<summary>Build 0.6.0 from a fresh checkout and run the tests</summary>

```sh
git clone --depth 1 --branch v0.6.0 https://github.com/daggerhashimoto/scouter.git scouter-0.6.0
cd scouter-0.6.0/android
./gradlew \
  testStoreDebugUnitTest \
  testScannerDebugUnitTest \
  assembleStoreDebug \
  assembleScannerDebug
../scripts/check-editions.sh \
  app/build/outputs/apk/store/debug/app-store-debug.apk \
  app/build/outputs/apk/scanner/debug/app-scanner-debug.apk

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
| 13 | Published [v0.5.5](https://github.com/daggerhashimoto/scouter/releases/tag/v0.5.5), submitted `0.5.6` for dApp Store review and added guided SKR mint comparison in `0.5.7`. |
| 14 | Shipped interactive charts, price alerts, portfolio balances and transaction checks in [v0.5.8](https://github.com/daggerhashimoto/scouter/releases/tag/v0.5.8). [v0.5.9](https://github.com/daggerhashimoto/scouter/releases/tag/v0.5.9) added the Seeker setup guide, improved swap confirmation and separated the Standard APK. |
| 15 | Released [v0.6.0](https://github.com/daggerhashimoto/scouter/releases/tag/v0.6.0) with screenshot review, a Quick Settings clipboard action and Android text selection in Standard. Full Scanner retains the floating pill and automatic detection. |

</details>

---

Powered by [CoinGecko API](https://www.coingecko.com/en/api) · [Jupiter](https://jup.ag/) · [Solana Mobile](https://solanamobile.com/) · [Inter](https://rsms.me/inter/)

[Website](https://scouter.trade/) · [Support](https://scouter.trade/support/) · [Terms](https://scouter.trade/terms/) · [Brand kit](docs/brand-kit/) · [Standard store assets](docs/brand-kit/01-store/standard-0.6.0/) · [AGPL-3.0-only](LICENSE)
