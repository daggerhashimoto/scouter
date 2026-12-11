# Scouter

**Check any Solana token you see in a chat, and trade it without leaving the chat.**

Copycat tokens and look-alike tickers fly past in Telegram and X. Search `$TSLAx` and you get the real Tesla xStock plus about ten clones with the same ticker and a sliver of its liquidity. Scouter is a native Android app for the Solana Seeker. A floating pill picks up the tokens in front of you. One tap shows a live card with a copycat filter, liquidity, mint and freeze authorities and holder concentration. One swipe opens a trade sheet that signs a Jupiter swap with Seed Vault, then drops you back in the chat.

Built for the Long Tail hackathon (CoinGecko API × Superteam), Seeker Mobile Apps track. Mainnet only.

[Download APK (v0.5.2)](https://github.com/kimbotai1337/scouter/releases/tag/v0.5.2) · [Demo video](#demo-video) · [Worker API contract](worker/API.md)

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
    <td align="center"><img src="docs/screenshots/receipt.jpg" width="240" alt="Receipt of a real swap: 0.00347891 SOL received for 1.0364 JUP, landed on Solana, View on Solscan, Share and Back to chat"></td>
    <td align="center"><img src="docs/screenshots/share-card.jpg" width="240" alt="Share card for the same swap: SWAPPED ON SOLANA, sold 1.0363 JUP for 0.003478 SOL, the weekly JUP chart with the fill marked, fill price, time, route and transaction"></td>
    <td align="center"><img src="docs/screenshots/spotted.jpg" width="240" alt="Spotted tab: tokens checked from Telegram, X and the clipboard, each with its price then and now and the change since it was spotted"></td>
  </tr>
  <tr>
    <td align="center"><sub>7. Real mainnet swap landed on Solana, with Back to chat</sub></td>
    <td align="center"><sub>8. Share posts this receipt card straight back into the chat</sub></td>
    <td align="center"><sub>9. Spotted: everything you checked and how it has moved since</sub></td>
  </tr>
</table>

All taken on a Seeker over the real Telegram and X apps. The swap is a real mainnet trade, and the share card is the image Scouter posts back into the chat.

## Quick start for judges

1. **Install the store APK.** On the phone, download `scouter-0.5.2.apk` from [GitHub Releases](https://github.com/kimbotai1337/scouter/releases/tag/v0.5.2). The browser may warn **"File might be harmful"**: tap **Download anyway**, then open the file.
   - If Android says it isn't allowed to install unknown apps from this source, tap **Settings**, turn on **Allow from this source**, go back and open the file again.
   - Tap **Install**. Play Protect shows **"App scan recommended"** (before or after that tap, depending on the phone): tap **Scan app**, wait for **"This app looks safe"**, then **Install**.
2. **Open the Sandbox tab.** It needs no wallet and no permissions. Tap a token to open the HUD card, as the pill would. One of them is a planted fake `$TSLAx`: Scouter marks it **COPYCAT**. **Swipe to review** opens the trade sheet, where **Open real** switches to the verified TSLAx. Pick an amount and tap **Paper fill** to see the full quote-to-receipt flow without money. (On a verified token the card says **Swipe to Trade**.)
3. **Connect the wallet (optional).** On Home, tap **Connect with Seeker**, then **Sign in with Solana**. On a Seeker wallet, Home immediately verifies your **Seeker Genesis Token** (**SEEKER SGT** badge) and resolves your **`.skr` domain** on-chain. On an Android phone that isn't a Seeker, the button reads **Connect wallet** and opens your installed Solana wallet app instead of Seed Vault. A real swap needs mainnet SOL or USDC; amounts start at $1.

### Turn on the pill

The pill floats over other apps, so it needs **Display over other apps**. Android restricts that permission for apps installed from a file, so the first attempt is denied. Unlock it once:

1. On Home, tap **Allow** next to **Display over other apps** in the setup card. Android opens its list of apps: find **Scouter** (it shows *Disabled*) and switch it on. Android answers **"App was denied access"**. Tap **Close**.
2. Open **App info** for Scouter (the setup card has a button for it), tap **⋮** (top right) and choose **Allow restricted settings**. Confirm with your fingerprint or PIN (**"Verify that it's you"**).
3. Go back and allow **Display over other apps** again. It now works.
4. Optionally allow **Notifications** (the pill's notification has a Stop button). Then tap **Start** next to **Start the pill**. Copy a mint address or a `$TICKER` in any chat, then tap the pill.

## Two builds, and why

Play Protect blocks tap-installing **any** APK that declares an accessibility service, with no "Install anyway" option. So Scouter ships two flavors with the same package name and signing key; one replaces the other.

| Build | File | What it adds | Install |
|---|---|---|---|
| **store** (recommended) | `scouter-<version>.apk` | Everything except the scanner. The pill scouts the **clipboard**: copy a token, tap the pill | Tap-install, Play Protect on |
| **scanner** | `scouter-scanner-<version>.apk` | On-device scanning of Telegram and X: the pill follows the tokens on screen as you scroll | `adb install` |

**Installing the scanner build:**

```sh
adb install -r scouter-scanner-0.5.2.apk
```

Then open the phone's **Accessibility** settings (Scouter's setup card links there), find **Scouter token scanner** and switch it on. `adb install` does not trigger the restricted-settings block. Start the pill as above, open a Telegram chat or the X feed, and scroll.

**Scanner privacy.** The service only receives events from Telegram (`org.telegram.messenger`, `org.telegram.messenger.web`) and X (`com.twitter.android`). It reads on-screen text on the phone, matches `$TICKER`s and Solana addresses, and discards the text immediately. Only the matched tokens leave the service. Editable and password fields are skipped, so the keyboard and the message you are typing are never read. Screen text is never stored, logged or uploaded. So the pill can warn you before you tap, the tokens it sees on screen (ticker symbols and mint addresses only, never message text) are looked up through the Worker, which doesn't log requests.

## Features

- **The pill.** A small overlay at the screen edge. In the scanner build it follows the tokens on screen (up to 8) and shows `$JUP` or `$JUP +2`, then tucks away. If one of them is a copycat, the pill turns red and leads with it until it scrolls off screen. In the store build a tap scouts the clipboard.
- **HUD card.** Price with a sparkline, top pool liquidity, top 10 holder share, mint authority, a status badge and the main reason behind it. Swipe to Trade.
- **Multi-token picker.** A message with several tokens shows them all first, each marked **VERIFIED**, **xSTOCK**, **UNVERIFIED** or **COPYCAT**. A bare `$TICKER` resolves to the verified token, with "N copycats filtered out" and the clones hidden behind a toggle.
- **Trade sheet.** OHLCV candles (15m, 1h, 4h, 1D, plus 1W and 1M when the top pool has the history), Buy/Sell with SOL or USDC, amount chips ($1, $5, $10, $25, Custom, plus MAX once a connected wallet holds the input token), a live Jupiter quote, the **CoinGecko spread** check, the full **Scouter check** with every reason and the safety grid under Details, and the **Seed Vault** swap button. A copycat gets a red banner and an "Open real" link to the verified token. With a wallet connected, it pays with whatever the wallet can afford, and says so (with a one-tap fix) when it can't.
- **Hold to swap anyway.** A real swap of a COPYCAT or DANGER token needs a 1.2 s hold, not a tap.
- **Receipt.** After a fill: the amount counts up, then **Share** posts a receipt image (logo, price line with the fill marked, the Scouter verdict) back into the chat, **View on Solscan** for real swaps, and **Back to chat**. A paper receipt says "simulated" on its amount line, not just in a banner, and the image never shows a wallet address.
- **Your bag.** With a wallet connected, the HUD shows what you hold of that token, its value and P&L (needs the Worker's CoinGecko Analyst key).
- **Seeker identity.** When connected, Home verifies your Token-2022 **Seeker Genesis Token** (violet **SEEKER SGT** badge) and resolves your **`.skr` domain** on-chain, also reflected in the trade sheet's Details footer.
- **Spotted.** Every token you open is logged, with "% since spotted" from live prices.
- **Sandbox.** A permission-free demo feed with real tokens, xStocks and one planted fake.
- **Paper fill.** Records the live quote as a fill and shows the receipt, for judges with an empty wallet. It always works, even when the wallet can't afford the amount.
- **Other entry points.** Paste an address or `$TICKER` on Home, or share a Telegram or X message to Scouter from the Android share sheet.

## How CoinGecko API is used

All market and safety data comes from the **CoinGecko on-chain API** (Solana network), called by the Scouter Worker with a CoinGecko **Analyst** key. Without a key the Worker falls back to the public GeckoTerminal API, which serves the same paths, and the Analyst-only features switch off.

| CoinGecko endpoint | Plan | What it powers in the app | Worker cache (Analyst mode) |
|---|---|---|---|
| `/onchain/networks/solana/tokens/{mint}?include=top_pools` | all | Name, logo, price, 24 h volume, FDV and market cap; picks the **top pool** (paired with SOL, USDC or USDT) for liquidity and the chart | 30 s |
| `/onchain/networks/solana/tokens/{mint}/info` | all | **Mint and freeze authority**, **holder count and top 10 share**, GT score: the safety grid and Scouter check inputs | 120 s |
| `/onchain/networks/solana/pools/{pool}` | all | The pinned SOL/USDC reference pool (CoinGecko's top-pool list for SOL and USDC includes junk pools) | 30 s |
| `/onchain/networks/solana/pools/{pool}/ohlcv/{timeframe}` | all | Candles in the trade sheet and the HUD sparkline (15m, 1h, 4h, 1d, and daily pages for 1w and 1mo; up to 60 candles) | 60 s (older daily pages 12 h) |
| `/onchain/simple/networks/solana/token_price/{mints}` | all | Prices in the picker, Sandbox and Spotted ("% since spotted"), and the **CoinGecko spread** check on every swap quote | 5 s |
| `/onchain/networks/solana/tokens/{mint}/top_holders` | **Analyst** | Top 10 holders bar in the trade sheet's Details: largest first, rest of supply muted, coloured by concentration, largest holder's share and label | 120 s |
| `/onchain/wallets/{addr}/balances` | **Analyst** | **Your bag**: the amount and value you hold | 30 s |
| `/onchain/wallets/{addr}/pnl` | **Analyst** | **Your bag**: average buy price and P&L | 30 s |

- **Weekly and monthly candles.** The Worker aggregates them from CoinGecko daily pool OHLCV, paging back with `before_timestamp` (Analyst; the public API keeps 180 days, so there it offers weekly only).
- **Caching.** The Worker caches each response at the edge (Cache API) and in memory, with the TTLs above (longer in public mode). If CoinGecko errors, it serves the last good copy for up to 15 minutes, marked `stale`. The swap spread check never uses stale prices.
- **Attribution.** **"Data by CoinGecko API" is shown on every data surface**: the HUD card, the picker, the trade sheet, Sandbox, Spotted, Settings and the share card. Every Worker response that carries CoinGecko data includes it too.
- **Scouter's own verdicts.** The **Scouter check** (SAFE / CAUTION / DANGER with reasons), the **VERIFIED / COPYCAT** labels and the **CoinGecko spread** warning are Scouter's own computations from CoinGecko and Jupiter inputs. They are not CoinGecko fields, and the app labels them "Scouter check". Rules: [`worker/API.md`](worker/API.md#get-v1tokenminttf).

## How Solana Mobile is used

- **Native Kotlin app from the official template.** Scaffolded from the Solana Mobile `kotlin-compose-minimal` template (Kotlin, Jetpack Compose, target SDK 37). The untouched scaffold is the second commit in the history.
- **Seeker Connect.** One `SeekerConnect` client (`com.solanamobile:seeker-connect` 0.2.0) handles **connect** and **Sign-In With Solana** (`signIn`, statement "Sign in to Scouter") from Home.
- **Seeker Genesis Token (SGT) and `.skr` domain.** Once a wallet connects, the Worker verifies SGT ownership (`hasSeekerGenesisToken`, `@solana-mobile/skr-genesis-token`) and resolves its `.skr` name (`getPrimarySkrDomain` with `getSkrDomains` fallback, `@solana-mobile/skr-domain`) against Solana mainnet. Home displays the wallet's `.skr` name and a violet **SEEKER SGT** badge, and the trade sheet reflects the `.skr` identity.
- **Seed Vault signing.** The swap is **Jupiter Swap V2**: the Worker gets an order with your address as taker, the app has the Seed Vault wallet sign it with `signTransactions`, and the Worker submits it to Jupiter's `/execute`. The wallet asks for your fingerprint. There is no Solana SDK and no key material in the app. A cancelled prompt is treated as "cancelled", not an error.
- **Phone-only features.** The overlay pill and the accessibility scanner only make sense on a phone: they work on top of Telegram and X, and the trade sheet opens as a half-sheet over the chat in its own task, so dismissing it returns you to the conversation.
- **Other Android phones.** Seeker Connect reports whether the Seeker's certified wallet will answer. If it won't, Mobile Wallet Adapter hands off to whichever Solana wallet is installed, and the app says "wallet" wherever it would say Seed Vault. Only Seed Vault on a Seeker has been tested.
- **Mainnet.** The chain is `solana:mainnet` everywhere; real swaps run on mainnet.

## Architecture

<p align="center">
  <img src="docs/architecture.png" width="100%" alt="Scouter system architecture: native Kotlin Android app on Solana Seeker connecting to Seed Vault via Seeker Connect and over HTTPS to the Cloudflare Worker proxy, which holds all secrets and calls CoinGecko on-chain API, Jupiter V2 and Solana mainnet RPC for SGT and .skr identity">
</p>

- **Android app** (`android/`): pill (`overlay/`), scanner (`scanner/`), HUD and trade sheet (`sheet/SheetActivity`), Home, Sandbox, Spotted and Settings tabs. It holds **no API keys**. Developer notes: [`android/README.md`](android/README.md).
- **Worker** (`worker/`, TypeScript, Hono, zod): **holds the CoinGecko, Jupiter and Solana RPC keys**, exposes nine fixed, validated routes (it is not an open relay), **caches** CoinGecko, Jupiter and Solana RPC reads, and **rate-limits** each IP to 60 requests a minute. Route contract: [`worker/API.md`](worker/API.md).
- **Jupiter** is used for ticker search and the verified flag (Tokens V2 `search`), and for swaps (Swap V2 `order` and `execute`).

## Build from source

### Android

Needs JDK 25 (Android Studio's bundled JBR works) and the Android SDK with platform 37.

```sh
cd android
./gradlew :app:testStoreDebugUnitTest :app:testScannerDebugUnitTest   # unit tests
./gradlew :app:assembleStoreDebug :app:assembleScannerDebug              # debug APKs
adb install -r app/build/outputs/apk/store/debug/app-store-debug.apk
```

Flavors are `store` (default) and `scanner`; see [Two builds](#two-builds-and-why).

**Point the app at your own Worker.** The app's base URL comes from the Gradle property `scouterApiBaseUrl` (no trailing slash):

```sh
./gradlew :app:assembleStoreDebug -PscouterApiBaseUrl=https://<your-worker>.workers.dev
# or put scouterApiBaseUrl=https://<your-worker>.workers.dev in android/local.properties (git-ignored)
```

Without it, builds use the deployed Scouter Worker. Settings shows the URL a build was made with.

### Worker

```sh
cd worker
npm ci
cp .dev.vars.example .dev.vars        # fill in your own keys; .dev.vars is git-ignored
npm test                              # vitest in the Workers runtime, upstreams stubbed
npm run dev:local                     # wrangler dev
npx wrangler login && npm run deploy  # wrangler deploy
npx wrangler secret put JUPITER_API_KEY
npx wrangler secret put COINGECKO_API_KEY   # optional; enables Analyst mode
npx wrangler secret put SOLANA_RPC_URL      # optional; mainnet RPC for SGT + .skr identity
```

Variables are listed in [`worker/.dev.vars.example`](worker/.dev.vars.example) (also mirrored in [`.env.example`](.env.example)). `scripts/smoke.sh <worker-url>` checks every deployed route.

### Release

```sh
cp android/keystore.properties.example android/keystore.properties   # point it at your release keystore
scripts/release.sh
```

It builds both flavors with R8, refuses to run without a release keystore or to ship a debug-signed APK, writes `dist/scouter-<version>.apk` and `dist/scouter-scanner-<version>.apk`, and prints their SHA-256.

## Verifying the APK

Each GitHub release lists the SHA-256 printed by `scripts/release.sh`. Check your download before installing:

```sh
shasum -a 256 scouter-0.5.2.apk
```

Latest release: **[v0.5.2](https://github.com/kimbotai1337/scouter/releases/tag/v0.5.2)**

```text
1d61e24540e9e862abf9cfce2eee57215a603ef0be1ccebdbe462f10098d6fd9  scouter-0.5.2.apk
fd7ece869689deca11b9f3a47ea28498c881fe5b707b75829f3d4e6e02595a72  scouter-scanner-0.5.2.apk
```

## Demo video

<!-- TODO: add demo video link (YouTube, Loom or X, <= 3 min) -->
*Demo video link coming soon.*

## License and credits

- **License:** Scouter (the Android app and the Worker) is free software under the [GNU Affero General Public License v3.0 only](LICENSE) (`AGPL-3.0-only`). You may use, change and share it; if you distribute a changed version, or run a changed Worker as a network service, you must offer its source under the same license.
- **Market data:** Data by [CoinGecko API](https://www.coingecko.com/en/api).
- **Swaps and token search:** Jupiter (Swap V2, Tokens V2).
- **Wallet & Seeker identity:** Solana Mobile Seeker Connect, Seed Vault, `@solana-mobile/skr-genesis-token` and `@solana-mobile/skr-domain`.
- **Font:** [Inter](https://rsms.me/inter/), SIL Open Font License 1.1 (`android/app/src/main/assets/licenses/Inter-OFL.txt`).
