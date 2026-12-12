<a href="https://scouter.trade/"><img src="docs/readme/hero.png" width="100%" alt="Scouter — Trade from your feed. The floating pill and TSLAx token check on Solana Seeker."></a>

<p align="center">
  <a href="https://scouter.trade/#walkthrough"><strong>Walkthrough</strong></a> &nbsp; · &nbsp;
  <a href="docs/INSTALL.md"><strong>Install</strong></a> &nbsp; · &nbsp;
  <a href="https://scouter.trade/brand/"><strong>Brand kit</strong></a>
</p>

**Scouter lets you check and trade Solana tokens from your X feed or Telegram chat.** Tap the floating pill to match a ticker to its mint address, inspect liquidity and review a Jupiter quote. Close the overlay to return to the same post.

Built for the **Seeker Mobile Apps** track of the CoinGecko API × Superteam Long Tail hackathon.

## Install Scouter 0.5.4

| Choose one APK | How to try it |
| --- | --- |
| [**Full experience**](https://github.com/daggerhashimoto/scouter/releases/download/v0.5.4/scouter-scanner-0.5.4.apk) · recommended for the demo | [Install over USB with ADB](docs/INSTALL.md#install-or-update) for automatic detection in X and Telegram. |
| [**Quick install**](https://github.com/daggerhashimoto/scouter/releases/download/v0.5.4/scouter-0.5.4.apk) · phone only | Open the APK on your phone. Search, share text to Scouter, or copy a ticker and tap the pill. For automatic detection, upgrade to the full build. |

Both support wallet signing and swaps. To test signing without spending funds, open **Home → Connect with Seeker → Sign in with Solana** and review the message in your wallet. Look for **Signed in** on Home. Live swaps require separate approval.

[Release notes and checksums](https://github.com/daggerhashimoto/scouter/releases/tag/v0.5.4) · [Installation and permissions](docs/INSTALL.md)

## How it works

<a href="docs/how-it-works.png">
  <picture>
    <source media="(max-width: 650px)" srcset="docs/readme/flow-mobile.png">
    <img src="docs/how-it-works.png" width="100%" alt="Tap the pill, check liquidity and top holders, compare the Jupiter quote with CoinGecko and choose between a Seed Vault swap and a paper fill.">
  </picture>
</a>

### Try it without a wallet

1. Install either APK above. You can skip pill setup for this exercise.
2. Open **Sandbox → Spot the copycat**. Tap the imitation TSLAx, swipe to review the warning and choose **Open real** to compare it with the verified token.
3. Pick an amount, wait for a quote and tap **Paper fill**. You get a simulated receipt without signing a transaction or spending funds.

To reproduce the demo with the full build, [enable token detection](docs/INSTALL.md#turn-on-token-detection). Open [Scouter’s launch post](https://x.com/scoutertrade/status/2131736465201598860) in the X Android app and scroll to the reply with `$TSLAx`, `$NVDAx` and `$AAPLx`. Tap the pill to see all three matches. The [privacy guide](docs/INSTALL.md#scanner-privacy) explains what Scouter reads and sends.

## On Solana Seeker

These [screenshots](docs/brand-kit/02-seeker/) show **Scouter 0.5.3**. Select any phone for the original capture. Prices and balances reflect the time of capture.

### Three tickers in one X post

As you scroll past this post, the Scouter pill expands automatically on the right. It shows `$TSLAx` and a **+2** badge for the other two tickers, NVDAx and AAPLx.

<a href="docs/brand-kit/02-seeker/x-pill.png"><img src="docs/readme/x-pill.png" width="100%" alt="Before any tap, the Scouter pill shows $TSLAx +2 beside the TSLAx, NVDAx and AAPLx tickers in an xStocks post on X."></a>

Tap the pill to see all three matches. Here, selecting **TSLAx** revealed **$1.91M** in its top pool. Swipe to open the chart, then enter an amount to compare Jupiter’s quote with the CoinGecko price.

<p align="center">
  <a href="docs/brand-kit/02-seeker/x-picker.png"><img src="docs/readme/x-picker.png" width="31%" alt="Three tokens in one X post. Scouter lists TSLAx, NVDAx and AAPLx."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/x-verified.png"><img src="docs/readme/x-verified.png" width="31%" alt="The verified TSLAx check shows a $1.91M top pool and an issuer-controlled mint."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/x-quote.png"><img src="docs/readme/x-quote.png" width="31%" alt="The SOL to TSLAx quote shows weekly candles, estimated output and the spread against CoinGecko."></a>
</p>

### Two tokens, one ticker

A Telegram message mentioned `$BAGWORKER`. Two tokens matched, but only one had the address in the message. Scouter flagged **Danger** because that token had just **$3.2K** in its top pool. [The holder chart](docs/brand-kit/06-twitter/twitter-holders.png) shows that the top ten holders, including a liquidity pool, accounted for **85.6%** of supply.

<p align="center">
  <a href="docs/brand-kit/02-seeker/telegram-picker.png"><img src="docs/readme/telegram-picker.png" width="39%" alt="Two BAGWORKER results on Telegram. The first matches the address in the message."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/telegram-danger.png"><img src="docs/readme/telegram-danger.png" width="39%" alt="Scouter flags thin liquidity on the posted mint and shows $3.2K in its top pool."></a>
</p>

### Practice, trade and track

**Sandbox** lets you inspect a planted copycat. The middle screen is a **separate, completed mainnet swap** from SOL to NVDAx. You can share the receipt or open the transaction on Solscan. **Spotted** tracks price changes from your first check, even for tokens you never bought.

<p align="center">
  <a href="docs/brand-kit/02-seeker/sandbox-copycat.png"><img src="docs/readme/sandbox-copycat.png" width="31%" alt="Sandbox flags an imitation TSLAx with no liquidity pool."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/nvdax-receipt.png"><img src="docs/readme/nvdax-receipt.png" width="31%" alt="A completed Solana mainnet swap. The receipt shows 0.00077353 NVDAx received and links to Solscan and sharing."></a>&nbsp;
  <a href="docs/brand-kit/02-seeker/spotted.png"><img src="docs/readme/spotted.png" width="31%" alt="Spotted compares the first and latest prices for tokens checked on Telegram, X and Android sharing."></a>
</p>

## Architecture

<a href="docs/architecture.png">
  <picture>
    <source media="(max-width: 650px)" srcset="docs/readme/architecture-mobile.png">
    <img src="docs/architecture.png" width="100%" alt="The Android app detects tokens locally. Seeker Connect hands signing to Seed Vault. A separate HTTPS connection reaches a Cloudflare Worker for CoinGecko, Jupiter and Solana RPC requests.">
  </picture>
</a>

**On the phone.** The [Kotlin and Jetpack Compose app](android/README.md) matches tickers and Solana addresses locally in X and Telegram. It skips password and editable fields and discards the screen text. On Android 14 and later, enabling detection includes [reading open X posts](docs/INSTALL.md#optional-reading-for-open-x-posts) from temporary X window captures by default. You can turn this off separately. While the pill is on, Scouter automatically sends matches to the Worker for lookup. A match can be a wallet address.

**At the edge.** The [Cloudflare Worker](worker/README.md) validates requests, keeps provider keys out of the APK and caches market data. Jupiter Tokens V2 supplies token search and verification. The Worker queries Solana RPC to check Seeker Genesis Token ownership and resolve `.skr` names.

**In the wallet.** Seeker Connect handles Sign In With Solana and requests approval from Seed Vault. Other Android phones can use a Mobile Wallet Adapter wallet. For a live swap, Scouter requests a Jupiter Swap V2 order, asks the wallet to sign it and sends the signed transaction through the Worker for execution on Solana mainnet.

## How Scouter uses CoinGecko

The quote screen compares Jupiter’s estimated output with fresh CoinGecko prices. Scouter warns when the quote is more than **3%** below the reference value. It skips that comparison if fresh prices are unavailable.

| What you see | CoinGecko on-chain data |
| --- | --- |
| Token check | Price, volume, top pool liquidity, mint and freeze authorities |
| Chart | Pool candles from 15 minutes to one day, aggregated for weekly and monthly views |
| Details | Holder concentration and the largest holders’ shares |
| Sandbox and Spotted | Current prices for multiple tokens in one request |
| Your bag | Wallet balances, average buy price and profit or loss |

Scouter assigns its own [risk labels](worker/src/scouterCheck.ts). For example, a top pool under $10,000 triggers **Danger**. **Verified** identifies a token on Scouter’s list or verified by Jupiter. It doesn’t guarantee safety.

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

## Build from source

Scouter started from Solana Mobile’s [`kotlin-compose-minimal` template](https://github.com/daggerhashimoto/scouter/commit/004dccca0b37be12a1f14983019ca119e1f82088). The Android build requires JDK 25 and Android SDK 37. It connects to the deployed Worker by default. Run each command from the repository root.

```sh
# Build the Android debug APK and run its unit tests
(cd android && ./gradlew :app:testScannerDebugUnitTest :app:assembleScannerDebug)

# Install the Worker dependencies and run its tests
(cd worker && npm ci && npm test)
```

See [Android setup](android/README.md) for custom Worker URLs and release signing. To run your own Worker, follow the [Worker setup guide](worker/README.md#setup) and use [`worker/.dev.vars.example`](worker/.dev.vars.example) for local credentials.

## Credits and license

Data by [CoinGecko API](https://www.coingecko.com/en/api). Token search and swaps by Jupiter. Scouter uses Seeker Connect, `@solana-mobile/skr-genesis-token` and `@solana-mobile/skr-domain` from [Solana Mobile](https://solanamobile.com/). Typography by [Inter](https://rsms.me/inter/).

[AGPL-3.0-only](LICENSE) · [Brand kit and dApp Store files](docs/brand-kit/) · [API reference](worker/API.md)
