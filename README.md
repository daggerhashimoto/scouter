<a href="https://www.youtube.com/watch?v=T7Tt2ruNa4I"><img src="docs/readme/hero.png" width="100%" alt="Scouter. Trade from your feed on Solana Seeker. Watch the demo."></a>

<p align="center">
  <a href="https://www.youtube.com/watch?v=T7Tt2ruNa4I"><strong>Demo (2:47)</strong></a> ·
  <a href="#install"><strong>Install</strong></a> ·
  <a href="#why-this-only-works-on-seeker"><strong>Seeker</strong></a> ·
  <a href="#for-judges"><strong>For judges</strong></a> ·
  <a href="#how-coingecko-api-is-used"><strong>CoinGecko API</strong></a>
</p>

**Check a Solana token without leaving X or Telegram.** When two tokens share a ticker, tap Scouter’s floating pill to compare mints, inspect on-chain safety and CoinGecko Analyst data, and review a Jupiter quote.

## Install

**Standard 0.6.0 on this branch** adds [Screenshot to Scout, Quick Scout and Select to Scout](docs/INSTALL.md#standard-060). You choose an image, copy a token or highlight text. Full Scanner keeps the floating pill and automatic detection shown in the demo.

The published downloads below are `0.5.9`. Both support wallet signing, mainnet swaps, Sandbox, interactive charts, Quick Settings, and price alerts.

| Download | How to try Scouter 0.5.9 |
| --- | --- |
| [**Standard (dApp Store)**](https://github.com/daggerhashimoto/scouter/releases/download/v0.5.9/scouter-0.5.9.apk) | Open on your phone (no Accessibility service). Search, share text, tap the clipboard pill, or toggle from Quick Settings. |
| [**Full scanner**](https://github.com/daggerhashimoto/scouter/releases/download/v0.5.9/scouter-scanner-0.5.9.apk) | [Install over USB with ADB](docs/INSTALL.md#install-or-update) for automatic token detection in X and Telegram, as shown in the demo. |

[Install guide](docs/INSTALL.md) · [Release and checksums](https://github.com/daggerhashimoto/scouter/releases/tag/v0.5.9)

## Why this only works on Seeker

- **Never leave X or Telegram:** A floating system overlay pill (`TYPE_APPLICATION_OVERLAY`), Android Quick Settings tile, and optional Accessibility token scanner sit directly over your feeds and chats — impossible in a mobile browser or iOS webview.
- **Hardware-backed signing in-sheet:** Connect and approve mainnet swaps directly inside the floating trade sheet via Solana Mobile’s **Seeker Connect** (Mobile Wallet Adapter) and **Seed Vault** biometric confirmation, with client-side Solana v0/legacy transaction verification ([`TxInspector`](android/app/src/main/java/trade/scouter/app/swap/TxInspector.kt)) before signing.
- **Native Seeker identity:** Resolves your **Seeker Genesis Token (SGT)** badge and primary **`.skr` domain** on Home and inside the swap confirmation dialog.
- **Phone-native price alerts:** Toggle **Watch ±10%** in Details or **Alert ±10%** in Spotted; Android’s `JobScheduler` periodically polls CoinGecko batch prices and fires one-tap notifications straight into the trade sheet.

## For judges

The first two checks work on either APK. No SOL, API keys, or scanner permissions needed.

1. **Compare a copycat & explore CoinGecko Analyst intelligence.**
   - On **Home**, tap **Try the pill** (or open **Sandbox**) and tap the red `$SKR` pill to compare the verified mint against the copycat side by side, then tap **Preview verified SKR** → **Practice swap**.
   - For **Token-2022 extensions** (`Permanent delegate: Issuer`), search `$TSLAx` on **Home** or tap **TSLAx** in Sandbox.
   - Drag across the interactive OHLCV chart to inspect candles, then open **Details** to view the **24h flow** bar, **GT Score**, and tap to expand **Largest holders** and **Top traders · Smart money**.
   - Pick an amount (`$10`), check **Scouter fair-price check** (`$10.00 → $… at CoinGecko spot`), and tap **Simulate swap** (or **Paper fill**).

2. **Sign in & see live Seeker identity + CoinGecko portfolio.**
   - On **Home**, tap **Connect with Seeker** (other Android phones show **Connect wallet**), choose **Sign in with Solana**, and approve the message.
   - Home displays **Signed in**, your `.skr` domain and **Seeker Genesis Token** badge (when held), and your live **Solana portfolio** card (total USD value, token count, and SOL/USDC balances).

3. **Scan X or Telegram without switching apps.**
   - In **Full scanner**, enable **Floating pill** (or add the **Scouter** Quick Settings tile) and [Token detection](docs/INSTALL.md#turn-on-token-detection) in Settings.
   - Open any X post or Telegram chat containing `$TICKER`s, Solana mint addresses, or Telegram bot links. Tap the pill to inspect tokens and connect or swap directly inside the sheet.

## On Solana Seeker

**Scouter 0.5.9** running on Solana Seeker — Home identity & live CoinGecko portfolio, single-row `1h/6h/1w/1mo` trade sheet with interactive OHLCV chart & CoinGecko fair-price check, and CoinGecko Analyst Details (Token-2022 permanent delegate, GT Score, 24h order flow, collapsible **Largest holders**, and expanded **Top traders · Smart money**):

<p align="center">
  <a href="docs/brand-kit/02-seeker/home.png"><img src="docs/readme/home.png" width="31%" alt="Scouter 0.5.9 Home on Solana Seeker showing Seeker SGT badge, .skr domain, live CoinGecko Solana portfolio, and active scanner."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/x-quote.png"><img src="docs/readme/x-quote.png" width="31%" alt="Scouter 0.5.9 TSLAx trade sheet with single-row 1h/6h/1w/1mo changes, interactive OHLCV chart, Jupiter quote, CoinGecko fair-price check, and Seed Vault button."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/x-details.png"><img src="docs/readme/x-details.png" width="31%" alt="Scouter 0.5.9 Details panel showing Token-2022 Permanent delegate, GT Score 79/100, 24h flow bar, holder distribution, collapsible Largest holders, Smart Money top traders, and Watch ±10%."></a>
</p>

<a href="docs/brand-kit/02-seeker/x-pill.png"><img src="docs/readme/x-pill.png" width="100%" alt="The floating pill shows TSLAx and two more matches over an X post."></a>

<p align="center">
  <a href="docs/brand-kit/02-seeker/telegram-danger.png"><img src="docs/readme/telegram-danger.png" width="31%" alt="Over Telegram, Scouter flags a $BONK copycat (E1KA...pump) with just $3.3K in its top pool and 100% held by a single wallet."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/confirm-swap.png"><img src="docs/readme/confirm-swap.png" width="31%" alt="Dimmed and blurred mainnet swap confirmation modal showing CoinGecko fair-price check, Jupiter route, .skr wallet, and Sign with Seed Vault."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/tslax-receipt.png"><img src="docs/readme/tslax-receipt.png" width="31%" alt="Completed mainnet SOL to TSLAx swap receipt over X showing 0.00027007 TSLAx received, Solscan link, Share, and Back to X."></a>
</p>

Live X pill overlay, Telegram liquidity warning, dimmed mainnet swap confirmation, and a completed mainnet TSLAx swap receipt over X. [Full 0.5.9 gallery](https://scouter.trade/brand/#seeker).

## How CoinGecko API is used

Scouter’s production Cloudflare Worker (`https://api.scouter.trade`) runs in **CoinGecko Analyst** mode across **9** `/onchain` endpoints:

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

- [Seeker Connect](android/app/src/main/java/trade/scouter/app/ScouterApp.kt) uses Mobile Wallet Adapter (`https://scouter.trade`, verified via [`.well-known/assetlinks.json`](https://scouter.trade/.well-known/assetlinks.json)) for [Sign In With Solana](android/app/src/main/java/trade/scouter/app/MainViewModel.kt) and one-tap in-sheet wallet connect.
- Seed Vault requests [separate approval](android/app/src/main/java/trade/scouter/app/sheet/SheetViewModel.kt) for each mainnet swap on Seeker after client-side [wire transaction verification](android/app/src/main/java/trade/scouter/app/swap/TxInspector.kt).
- Home and the swap confirmation dialog show your [Seeker Genesis Token badge and primary `.skr` name](worker/src/identity.ts) when available.

## Architecture and privacy

Scouter matches tokens on your phone. Standard 0.6.0 reads a single shared or selected image, asks you to check the matches, and looks up only the tokens you approve. Quick Scout reads copied text once on tap. Select to Scout uses the highlighted text. Images and surrounding text stay on the device. Token lookups send matched tickers and Solana addresses, which can include wallet addresses, to a Cloudflare Worker.

In Full Scanner, detection on Android 14 and later includes [temporary X window captures](docs/INSTALL.md#optional-reading-for-open-x-posts) by default. You can turn them off separately.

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
| 13 | Published [0.5.5 APKs](https://github.com/daggerhashimoto/scouter/releases/tag/v0.5.5), submitted `0.5.6` to the Solana Mobile dApp Store, and added guided SKR mint comparison and open-post scanner fixes in `0.5.7`. |
| 14 | Released [v0.5.8](https://github.com/daggerhashimoto/scouter/releases/tag/v0.5.8) (CoinGecko Analyst Smart Money top traders, 24h order flow, Token-2022 extension checks, interactive scrubbable OHLCV charts, live Home portfolio, in-sheet Seed Vault connect, Quick Settings tile, background ±10% price alerts, client-side Solana tx verification, cold-launch ANR fix) and [v0.5.9](https://github.com/daggerhashimoto/scouter/releases/tag/v0.5.9) (full-screen animated Seeker setup walkthrough with Android 16 file-install unlock guide, single-row `1h/6h/1w/1mo` price changes, dimmed/blurred swap confirmation modal, and flavor-isolated Standard APK). |

</details>

---

Powered by [CoinGecko API](https://www.coingecko.com/en/api) · [Jupiter](https://jup.ag/) · [Solana Mobile](https://solanamobile.com/) · [Inter](https://rsms.me/inter/)

[Website](https://scouter.trade/) · [Support](https://scouter.trade/support/) · [Terms](https://scouter.trade/terms/) · [Brand kit](docs/brand-kit/) · [Store assets](docs/brand-kit/01-store/) · [AGPL-3.0-only](LICENSE)
