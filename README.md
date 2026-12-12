<a href="https://scouter-landing.pages.dev/"><img src="docs/readme/hero.png" width="100%" alt="Scouter — Trade from your feed. The floating pill and TSLAx token check on Solana Seeker."></a>

<p align="center">
  <a href="docs/INSTALL.md"><strong>Install on Android</strong></a> &nbsp; · &nbsp;
  <a href="JUDGING.md"><strong>Judge’s guide</strong></a> &nbsp; · &nbsp;
  <a href="https://scouter-landing.pages.dev/#walkthrough"><strong>Walkthrough</strong></a>
</p>

**Scouter lets you check and trade Solana tokens from your X feed or Telegram chat.** Two tokens can share a ticker. Scouter’s native Android overlay opens over the post so you can match the mint address, check liquidity and return to the same conversation or feed.

The floating pill expands when it detects a ticker or Solana address. **CoinGecko API** data drives the liquidity warning and a price check against Jupiter’s quote. On **Solana Seeker**, Seeker Connect hands the mainnet swap to Seed Vault for your approval.

Built in Kotlin and Jetpack Compose for [Long Tail · Seeker Mobile Apps](https://superteam.fun/earn/listing/long-tail-seeker-mobile-apps-with-coingecko-data/). [See what we built during the hackathon](JUDGING.md#built-during-long-tail).

## Try Scouter

[Download the signed 0.5.3 APK](https://github.com/kimbotai1337/scouter/releases/download/v0.5.3-seeker/scouter-scanner-0.5.3.apk) · [Install with ADB](docs/INSTALL.md) · [Verify the build](JUDGING.md#reproduce-the-checks)

The APK and the four captures below are from Scouter 0.5.3. The APK connects to the deployed backend, so you don’t need API keys.

1. **Test wallet signing without a purchase.** On Home, tap **Connect with Seeker**, then **Sign in with Solana**. Review the message in your wallet. When approved, the wallet card reads **Signed in**.
2. **Try a token check without a wallet.** Open **Sandbox → Spot the copycat**. Tap the imitation TSLAx, swipe to review, then choose **Open real**. Select an amount and tap **Paper fill** for a simulated receipt.
3. **See it over a live post.** [Enable the pill and scanner](docs/INSTALL.md#turn-on-token-detection), then open X or Telegram. The [privacy guide](docs/INSTALL.md#scanner-privacy) explains which matches leave the phone.

## On Solana Seeker

### Three tickers in one X post

Before the first tap, the pill shows `$TSLAx` and **+2** for NVDAx and AAPLx. Tap to [see all three](docs/brand-kit/02-seeker/x-picker.png). The post stays in view.

<a href="docs/brand-kit/02-seeker/x-pill.png"><img src="docs/readme/x-pill.png" width="100%" alt="Scouter expands beside three tickers on X and shows $TSLAx +2."></a>

### Two tokens, one ticker

A Telegram message linked to one of [two BAGWORKER mints](docs/brand-kit/02-seeker/telegram-picker.png). That mint had just **$3.2K** in its top pool, which triggered **Danger**. [Details](docs/brand-kit/02-seeker/telegram-details.png) showed the top ten accounts held **85.6%** of supply, including a liquidity pool.

<p align="center">
  <a href="docs/brand-kit/02-seeker/telegram-danger.png"><img src="docs/readme/telegram-danger.png" width="31%" alt="Scouter flags thin liquidity on the BAGWORKER address posted in Telegram."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/x-quote.png"><img src="docs/readme/x-quote.png" width="31%" alt="A SOL to TSLAx quote on X shows weekly candles and the spread against CoinGecko."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/nvdax-receipt.png"><img src="docs/readme/nvdax-receipt.png" width="31%" alt="A separate completed mainnet swap shows 0.00077353 NVDAx received and a Solscan button."></a>
</p>

From left to right, the **BAGWORKER warning**, a **TSLAx quote** and a **separate completed SOL → NVDAx swap**. Prices and balances reflect the time of capture. Data by [CoinGecko API](https://www.coingecko.com/en/api).

[All ten Seeker captures](docs/brand-kit/02-seeker/) · [Full gallery and brand kit](https://scouter-landing.pages.dev/brand/)

## How CoinGecko API is used

| Decision | What Scouter checks |
| --- | --- |
| Is the pool thin? | [Scouter check](worker/src/scouterCheck.ts) flags **Danger** below $10,000 in the top pool. Details also shows holder concentration and mint and freeze authorities. |
| How does the quote compare? | [Fair-price check](worker/src/fairPrice.ts) values both sides using CoinGecko spot prices. It warns if Jupiter’s estimated output is worth more than **3% less** than the input. Missing or stale prices skip the comparison. |
| What changed since I first looked? | Pool candles show price history. [Spotted](docs/brand-kit/02-seeker/spotted.png) uses batch prices to track tokens from the first check, even without a purchase. **Your bag** shows wallet balances, average buy price and profit or loss. |

Scouter assigns its own risk labels. **Verified** means Scouter recognizes the mint or Jupiter verified it. It doesn’t guarantee safety.

<details>
<summary>API endpoints, data sources and attribution</summary>

The Worker uses CoinGecko’s Analyst API when configured and the public GeckoTerminal API otherwise. The detailed holder breakdown and wallet data require Analyst access.

| CoinGecko route under `/onchain` | Purpose |
| --- | --- |
| `/networks/solana/tokens/{mint}?include=top_pools` | Token metadata and top pool selection |
| `/networks/solana/tokens/{mint}/info` | Authorities, holder count, concentration and GT score |
| `/networks/solana/pools/{pool}` | SOL/USDC reference pool |
| `/networks/solana/pools/{pool}/ohlcv/{timeframe}` | Sparklines and candles |
| `/simple/networks/solana/token_price/{mints}` | Batch pricing and quote comparison |
| `/networks/solana/tokens/{mint}/top_holders` | Individual holder shares |
| `/wallets/{addr}/balances` and `/wallets/{addr}/pnl` | Portfolio data |

**Token search.** `/v1/resolve` and `/v1/resolve/batch` return Jupiter’s candidate liquidity and initial price. The picker can show that price until CoinGecko data loads.

**Attribution.** Scouter displays “Data by CoinGecko API” on its data views and shared receipts. The Worker includes `attribution` in health, token, prices and wallet responses, and in the quote’s `fairPrice` object. Search, identity, swap execution and error responses omit it. See the [API contract](worker/API.md) for schemas and cache behavior.

</details>

## How Solana Mobile is used

- **Wallet connection.** [Seeker Connect](android/app/src/main/java/trade/scouter/app/ScouterApp.kt) uses Mobile Wallet Adapter. On Seeker, Seed Vault handles approval. Other Android devices can use a compatible wallet. [Sign In With Solana](android/app/src/main/java/trade/scouter/app/MainViewModel.kt) requests a message signature.
- **Seeker identity.** The [identity lookup](worker/src/identity.ts) checks Seeker Genesis Token ownership and resolves the primary `.skr` domain. When available, Home shows a **Seeker SGT** badge and the wallet name.
- **Mainnet swaps.** The [trade sheet](android/app/src/main/java/trade/scouter/app/sheet/SheetViewModel.kt) asks the wallet to sign a Jupiter Swap V2 order. The [executor](android/app/src/main/java/trade/scouter/app/swap/SeedVaultExecutor.kt) submits the signed transaction through the Worker. The receipt links to Solscan.

## Architecture

<a href="docs/architecture.png">
  <picture>
    <source media="(max-width: 650px)" srcset="docs/readme/architecture-mobile.png">
    <img src="docs/architecture.png" width="100%" alt="The Android app detects tokens locally. Seeker Connect hands signing to Seed Vault. A separate HTTPS connection reaches a Cloudflare Worker for CoinGecko, Jupiter and Solana RPC requests.">
  </picture>
</a>

The [Android scanner](android/app/src/main/java/trade/scouter/app/scanner/ScouterAccessibilityService.kt) extracts tickers and addresses locally. When the pill is on, matches go to a Cloudflare Worker for lookup. This can include wallet addresses. The [Worker](worker/README.md) validates requests, caches market data and keeps provider keys out of the APK.

## Build from source

Scouter started from Solana Mobile’s [`kotlin-compose-minimal` template](https://github.com/kimbotai1337/scouter/commit/004dccca0b37be12a1f14983019ca119e1f82088). Use JDK 25 and Android SDK 37 for Android, and Node.js 22 and npm 10 for the Worker. Run each command from the repository root.

```sh
# Build the Android debug APK and run its unit tests
(cd android && ./gradlew :app:testScannerDebugUnitTest :app:assembleScannerDebug)

# Install the Worker dependencies and run its tests
(cd worker && npm ci && npm run typecheck && npm test)
```

The [configuration example](.env.example) lists the supported settings. See [Android setup](android/README.md) for custom Worker URLs and release signing. To run your own Worker, follow the [Worker setup guide](worker/README.md#setup) and use [`worker/.dev.vars.example`](worker/.dev.vars.example) for local credentials.

## Credits and license

Data by [CoinGecko API](https://www.coingecko.com/en/api). Token search and swaps by Jupiter. Scouter uses Seeker Connect, `@solana-mobile/skr-genesis-token` and `@solana-mobile/skr-domain` from [Solana Mobile](https://solanamobile.com/). Typography by [Inter](https://rsms.me/inter/).

[AGPL-3.0-only](LICENSE) · [Brand kit and dApp Store files](docs/brand-kit/) · [API reference](worker/API.md) · [Implementation and tests](JUDGING.md#trace-each-feature)
