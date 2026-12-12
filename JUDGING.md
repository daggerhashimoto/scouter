# Scouter on Solana Seeker

[Install on Android](docs/INSTALL.md) · [Product walkthrough](https://scouter-landing.pages.dev/#walkthrough) · [Seeker track](https://superteam.fun/earn/listing/long-tail-seeker-mobile-apps-with-coingecko-data/)

A Solana trader sees a ticker in a post. Several tokens share that symbol. Which one did the author mean, and how much liquidity does it have? Scouter answers both questions over the original post. Dismissing the overlay puts the reader back where they were scrolling.

<a href="docs/how-it-works.png">
  <picture>
    <source media="(max-width: 650px)" srcset="docs/readme/flow-mobile.png">
    <img src="docs/how-it-works.png" width="100%" alt="Tap the pill, check the mint, review the quote, then approve in Seed Vault or choose a paper fill.">
  </picture>
</a>

## Try it on a phone

| Try | What to look for |
| --- | --- |
| **Home → Connect with Seeker → Sign in with Solana** | Review the sign-in message in the wallet. After approval, Home changes from **Connected** to **Signed in**. This signs a message without moving funds. |
| **Sandbox → Spot the copycat → imitation TSLAx** | Review the warning and select **Open real**. Compare the two tokens. The imitation is planted for this exercise. Choose **Paper fill** for a simulated receipt. |
| **[Enable the pill](docs/INSTALL.md#turn-on-token-detection)** and view a post containing `$TSLAx`, `$NVDAx` and `$AAPLx` in the X Android app | The pill expands before a tap. Tap to open the list, choose TSLAx and inspect its pool. Dismiss the sheet to return to the post. |

A wallet is optional for token checks. A live swap is a separate action on Solana mainnet and spends real funds. The sign-in and Sandbox checks above require no purchase.

## Follow the evidence

**One ticker, two mints.** In a [public Telegram post](docs/brand-kit/02-seeker/telegram-picker.png), the author included a BAGWORKER address. Scouter matched it to one of two results. At capture time the [top pool held $3.2K](docs/brand-kit/02-seeker/telegram-danger.png), below Scouter’s $10,000 danger threshold. [Details](docs/brand-kit/02-seeker/telegram-details.png) showed 85.6% of supply in the top ten accounts, **including a liquidity pool**. The warning describes liquidity, without making a claim about the author or token issuer.

**One quote and a separate trade.** The [TSLAx screen](docs/brand-kit/02-seeker/x-quote.png) shows an estimate. The [completed NVDAx receipt](docs/brand-kit/02-seeker/nvdax-receipt.png) records a different, wallet-approved mainnet swap from SOL to **0.00077353 NVDAx**. The in-app receipt opens the transaction in Solscan. The published screenshot is visual evidence only.

Data by [CoinGecko API](https://www.coingecko.com/en/api). Jupiter supplies search candidates and swap quotes. Values reflect the time of capture.

## Trace each feature

| On the device | Implementation | Check |
| --- | --- | --- |
| The pill expands over another app | [Android accessibility service](android/app/src/main/java/trade/scouter/app/scanner/ScouterAccessibilityService.kt) → [pill state](android/app/src/main/java/trade/scouter/app/overlay/PillState.kt) | [Visible tokens](android/app/src/test/java/trade/scouter/app/scanner/ScreenTokenTrackerTest.kt) · [pill states](android/app/src/test/java/trade/scouter/app/overlay/PillStateTest.kt) |
| Multiple results for one ticker | [Jupiter search](worker/src/resolve.ts) → [picker](android/app/src/main/java/trade/scouter/app/sheet/SheetLogic.kt) | [Candidate ranking](worker/test/resolve.test.ts) · [list merging](android/app/src/test/java/trade/scouter/app/sheet/ListMergeTest.kt) |
| A thin pool triggers a warning | [Pool and holder parsing](worker/src/hud.ts) → [Scouter check](worker/src/scouterCheck.ts) | [Liquidity, authorities and missing data](worker/test/scouterCheck.test.ts) |
| Jupiter output is compared with CoinGecko spot prices | [Order route](worker/src/index.ts) → [USD calculation](worker/src/fairPrice.ts) | [Spread and missing inputs](worker/test/fairPrice.test.ts) |
| A wallet can show a Seeker Genesis Token badge and a primary `.skr` name | [Solana RPC lookup](worker/src/identity.ts) → [Home](android/app/src/main/java/trade/scouter/app/ui/home/HomeScreen.kt) | [Identity checks](worker/test/identity.test.ts) · [name fallback](android/app/src/test/java/trade/scouter/app/ui/home/WalletIdentityDisplayTest.kt) |
| Sign-in and live swaps use different wallet requests | [Seeker Connect and MWA](android/app/src/main/java/trade/scouter/app/ScouterApp.kt) · [sign a message](android/app/src/main/java/trade/scouter/app/MainViewModel.kt) · [sign a transaction](android/app/src/main/java/trade/scouter/app/sheet/SheetViewModel.kt) | [Mainnet execution](android/app/src/main/java/trade/scouter/app/swap/SeedVaultExecutor.kt) · [paper execution tests](android/app/src/test/java/trade/scouter/app/swap/PaperExecutorTest.kt) |

## Reproduce the checks

On December 12, 2026, the following checks ran against [3b121fd](https://github.com/kimbotai1337/scouter/commit/3b121fdcc520aed360b2ad36063895b3c3865eed), which contains the 0.5.3 app and Worker source. Run from the repository root with JDK 25, Android SDK 37, Node.js 22 and npm 10.

```sh
(cd android && ./gradlew :app:testScannerDebugUnitTest :app:assembleScannerDebug :app:lintScannerDebug)
(cd worker && npm ci && npm run typecheck && npm test)
```

- **Android** passed 281 unit tests across 34 suites. The debug APK built. Lint reported 0 errors and 18 warnings.
- **Worker** passed type checking and 126 tests across 9 files. Tests use fixtures, so they need no production keys.
- **Deployed API** passed [20 smoke checks](scripts/smoke.sh) in Analyst mode with no warnings. These include an unsigned quote and rejection of a malformed execution request. They do not sign or submit a valid transaction.

To repeat the live checks with `curl` and `jq`, run the following command. Market data and upstream availability can change.

```sh
scripts/smoke.sh https://scouter-api.cagindonmez.workers.dev
```

## Built during Long Tail

| December 2026 | Changes |
| --- | --- |
| 10 | Started from [Solana Mobile’s untouched Kotlin Compose template](https://github.com/kimbotai1337/scouter/commit/004dccca0b37be12a1f14983019ca119e1f82088). Added the [Worker](https://github.com/kimbotai1337/scouter/commit/df511153bf6c3a6816dffa26d8de3308220a1c59), [Android scanner and wallet shell](https://github.com/kimbotai1337/scouter/commit/032f04f7e8b57aeaa40bd937859546ede4e2c53f) and [trade sheet and Sandbox](https://github.com/kimbotai1337/scouter/commit/a4ebbd7d2881e5670587e68ebd7ace2fcf2bbcb0). |
| 11 | Added [copycat warnings before a tap](https://github.com/kimbotai1337/scouter/commit/6c7b740cd4f9292229500f2eb8dbe7468ea0c61f), [on-chain identity checks](https://github.com/kimbotai1337/scouter/commit/f6153b556afeb169180ff2f657d3358debbe09d9) and [Seeker identity in the app](https://github.com/kimbotai1337/scouter/commit/0ac65c6d612ac416188f9edac33eb32a4f4d45d3). |
| 12 | Refined the [app, pill and overlay](https://github.com/kimbotai1337/scouter/commit/08b65cf4b38e561487e0a0a0221a93f0b8cd74ee) and captured [ten screens on Seeker](docs/brand-kit/02-seeker/). |

## Scope and limitations

- Scanning requires explicit Android permissions and supports the listed [X and Telegram packages](android/app/src/scanner/res/xml/accessibility_service_config.xml). It relies on text that the app exposes to Android. [What is sent for lookup](docs/INSTALL.md#scanner-privacy).
- The [Worker](worker/README.md) keeps provider keys server-side. Without Analyst access, the public GeckoTerminal fallback lacks the detailed holder breakdown and wallet data. Missing fresh prices disable the quote comparison. Risk labels are Scouter’s own interpretation.
- Seeker identity depends on the connected account and RPC availability. A `.skr` name is a domain lookup. Scouter does not require an SKR token balance.
- The [dApp Store package](docs/brand-kit/01-store/) includes listing copy, icon, banner and eight previews. Store review and approval are separate from the hackathon build.
