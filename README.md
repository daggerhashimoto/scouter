<h1>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/brand-kit/03-brand/scouter.svg">
    <img src="docs/brand-kit/03-brand/scouter-on-light.svg" alt="Scouter" width="242">
  </picture>
</h1>

**Check and trade Solana tokens from your X feed or Telegram chat.**

Scouter is an Android overlay for Solana Seeker. Turn on scanning to spot tickers and token addresses as you scroll. Tap the floating pill to check liquidity, spot possible copycats and review a Jupiter quote. Approve a swap with Seed Vault and return to the same post or message.

Built for the Long Tail hackathon (CoinGecko API × Superteam), Seeker Mobile Apps track. Mainnet only.

[Download Scouter for Android (v0.5.2)](https://github.com/kimbotai1337/scouter/releases/download/v0.5.2/scouter-scanner-0.5.2.apk) · [Demo video](#demo-video) · [Install & privacy guide](docs/INSTALL.md) · [API contract](worker/API.md) · [Brand kit and dApp Store assets](docs/brand-kit/)

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/telegram-picker.jpg" width="240" alt="Picker over a real Solana memecoin group on Telegram: five tokens on screen, two different tokens both called CATMAS and a third ticker marked UNVERIFIED, XMAS and VIRTUAL marked VERIFIED"></td>
    <td align="center"><img src="docs/screenshots/telegram-danger.jpg" width="240" alt="HUD card for the CATMAS address posted in the chat, marked DANGER: top pool $1.6K, top 10 holders 97%, very thin liquidity, Swipe to review"></td>
    <td align="center"><img src="docs/screenshots/details.jpg" width="240" alt="Details on the CATMAS trade sheet: the Scouter check with every reason, the safety grid, the top holders bar, market figures and the mint address"></td>
  </tr>
  <tr>
    <td align="center"><sub>1. Telegram group: five tokens on screen, two different $CATMAS</sub></td>
    <td align="center"><sub>2. The posted $CATMAS: DANGER, $1.6K liquidity, Swipe to review</sub></td>
    <td align="center"><sub>3. Details: every reason, top holders bar and Hold to swap anyway</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/hud-picker.jpg" width="240" alt="Picker over posts by the xStocks account on X: four tokens on screen, TSLAx, NVDAx, SPYx and AAPLx, each marked xSTOCK"></td>
    <td align="center"><img src="docs/screenshots/hud-verified.jpg" width="240" alt="HUD card for TSLAx over an xStocks post on X: price, sparkline, top pool $1.90M, top 10 holders 67%, mint issuer, xSTOCK and VERIFIED badges"></td>
    <td align="center"><img src="docs/screenshots/trade-sheet.jpg" width="240" alt="Trade sheet for JUP/SOL over X: weekly candles, a $0.20 sell quoted on Jupiter, CoinGecko spread and the Seed Vault swap button"></td>
  </tr>
  <tr>
    <td align="center"><sub>4. The same pill over xStocks posts on X</sub></td>
    <td align="center"><sub>5. Real $TSLAx: xSTOCK + VERIFIED, ready to Swipe to Trade</sub></td>
    <td align="center"><sub>6. Trade sheet over X: 1W candles, CoinGecko spread, Seed Vault CTA</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/receipt.jpg" width="240" alt="Receipt of a real swap: 0.00347891 SOL received for 1.0364 JUP, landed on Solana, with links to Solscan and sharing"></td>
    <td align="center"><img src="docs/screenshots/seeker/x-paper-fill.webp" width="240" alt="Simulated TSLAx fill on a Solana Seeker, clearly marked Paper fill"></td>
    <td align="center"><img src="docs/screenshots/spotted.jpg" width="240" alt="Spotted tab: tokens checked from Telegram, X and the clipboard, each with its price then and now and the change since it was spotted"></td>
  </tr>
  <tr>
    <td align="center"><sub>7. Share the receipt for a completed JUP swap or open it on Solscan</sub></td>
    <td align="center"><sub>8. Preview the same flow with a simulated TSLAx paper fill</sub></td>
    <td align="center"><sub>9. Spotted: everything you checked and how it has moved since</sub></td>
  </tr>
</table>

<sub>Taken on a Solana Seeker over live Telegram and X. The JUP receipt shows a real mainnet swap. The TSLAx paper fill moved no funds.</sub>

## How it works

<p align="center">
  <img src="docs/how-it-works.png" width="100%" alt="Four-step Scouter loop: 01 Spot with floating edge pill, 02 Check live HUD and safety grid, 03 Swipe to trade with Jupiter quote and Seed Vault, 04 Return to the post or message with a shareable receipt and Spotted log">
</p>

## Quick start for judges

1. **[Download Scouter](https://github.com/kimbotai1337/scouter/releases/download/v0.5.2/scouter-scanner-0.5.2.apk)** and [install it with ADB](docs/INSTALL.md). This preview requires access to the GitHub repository.
2. **Open the Sandbox tab** — no wallet or permissions needed. Tap the planted fake `$TSLAx` (**COPYCAT** → **Open real**), pick an amount, and tap **Paper fill** to run the full quote-to-receipt flow with zero funds.
3. **Connect on Home (optional)** — tap **Connect with Seeker** → **Sign in with Solana**. Seeker wallets resolve their **`.skr` domain** and show a violet **SEEKER SGT** badge; off-Seeker Android phones fall back to your installed MWA wallet.

To see tokens in your X feed or Telegram chats, enable **Display over other apps** and **Scouter token scanner** from Home, then turn on the pill. The [install guide](docs/INSTALL.md) covers setup, permissions and APK verification.

## How CoinGecko API is used

Every market, safety, chart and portfolio figure comes from the **CoinGecko on-chain API** (Solana network), called through Scouter's Cloudflare Worker with an **Analyst** key (keyless public GeckoTerminal fallback built in).

| CoinGecko endpoint | Plan | What it powers |
|---|---|---|
| `/onchain/networks/solana/tokens/{mint}?include=top_pools` | all | Metadata, price, 24h volume, FDV/MCap and top-pool selection |
| `/onchain/networks/solana/tokens/{mint}/info` | all | Mint & freeze authorities, holder count, top-10 share, GT score |
| `/onchain/networks/solana/pools/{pool}` | all | Pinned SOL/USDC reference pool |
| `/onchain/networks/solana/pools/{pool}/ohlcv/{timeframe}` | all | HUD sparkline and OHLCV candles (`15m`–`1D`, plus aggregated `1W`/`1M`) |
| `/onchain/simple/networks/solana/token_price/{mints}` | all | Picker, Sandbox, Spotted (`% since spotted`) and **CoinGecko spread** check |
| `/onchain/networks/solana/tokens/{mint}/top_holders` | **Analyst** | Top-10 holder concentration bar in Details |
| `/onchain/wallets/{addr}/balances` & `/pnl` | **Analyst** | **Your bag** (held balance, value, avg buy & P&L) |

- **Attribution:** `"Data by CoinGecko API"` appears on every data surface (HUD, picker, trade sheet, Sandbox, Spotted, Settings, share card) and in every Worker JSON response.
- **Scouter checks:** `SAFE / CAUTION / DANGER`, `VERIFIED / COPYCAT`, and spread warnings are Scouter's own rules over CoinGecko + Jupiter data, always labelled `"Scouter check"`. Full caching TTLs and scoring rules: [`worker/API.md`](worker/API.md).

## How Solana Mobile is used

- **Official template:** Scaffolded from `kotlin-compose-minimal` (Kotlin, Jetpack Compose, `targetSdk 37`; untouched scaffold is commit `004dccc`).
- **Seeker Connect & Seed Vault:** `com.solanamobile:seeker-connect` 0.2.0 handles connect, SIWS (`signIn`), and biometric `signTransactions` on `solana:mainnet` (Jupiter Swap V2 `/order` → sign → `/execute`), with automatic MWA handoff on non-Seeker Android phones.
- **Seeker Genesis Token & `.skr`:** Verifies Token-2022 SGT ownership (`@solana-mobile/skr-genesis-token`) and resolves `.skr` names (`@solana-mobile/skr-domain`, with `getSkrDomains` fallback), displayed on Home and in Details.
- **Phone-only UX:** Native `WindowManager` edge pill, on-device Telegram/X accessibility scanner, and a dedicated-task half-sheet Activity that returns you to the same post or message when dismissed.

## Architecture

<p align="center">
  <img src="docs/architecture.png" width="100%" alt="Scouter system architecture: native Kotlin Android app on Solana Seeker connecting to Seed Vault via Seeker Connect and over HTTPS to the Cloudflare Worker proxy, which calls CoinGecko on-chain API, Jupiter V2 and Solana mainnet RPC for SGT and .skr identity">
</p>

- **Android app** ([`android/`](android/README.md)): Kotlin + Compose, on-device token detection, unit tests and release signing guide.
- **Cloudflare Worker** ([`worker/`](worker/README.md)): TypeScript, Hono, zod, 9 validated routes, edge caching and rate limiting. Full schema: [`worker/API.md`](worker/API.md).

## Build from source

Copy [`.env.example`](.env.example) / [`worker/.dev.vars.example`](worker/.dev.vars.example) for Worker secrets (`JUPITER_API_KEY`, optional `COINGECKO_API_KEY` and `SOLANA_RPC_URL`).

```sh
# Worker (unit tests, local dev, deploy)
cd worker && npm ci && npm test && npm run deploy

# Android (JDK 25 + Android SDK 37; points to deployed Worker by default)
cd android && ./gradlew :app:testScannerDebugUnitTest :app:assembleScannerDebug
```

For custom Worker URLs, release builds (`scripts/release.sh`), smoke tests (`scripts/smoke.sh`) and SHA-256 verification, see [`android/README.md`](android/README.md), [`worker/README.md`](worker/README.md) and [`docs/INSTALL.md`](docs/INSTALL.md).

## Demo video

<!-- TODO: add demo video link (YouTube, Loom or X, <= 3 min) -->
*Demo video link coming soon.*

## License and credits

- **License:** [GNU Affero General Public License v3.0 only](LICENSE) (`AGPL-3.0-only`).
- **Market data:** Data by [CoinGecko API](https://www.coingecko.com/en/api).
- **Swaps & verification:** Jupiter (Tokens V2, Swap V2).
- **Solana Mobile:** Seeker Connect, Seed Vault, `@solana-mobile/skr-genesis-token`, `@solana-mobile/skr-domain`.
- **Font:** [Inter](https://rsms.me/inter/) (SIL OFL 1.1).
