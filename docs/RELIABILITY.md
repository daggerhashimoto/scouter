# Scouter reliability and performance audit

This review covers Scouter's Android runtime in both distribution variants and the Worker it calls. It includes scanner events, the overlay, navigation, chart data, Spotted, Sandbox, settings, wallet identity and balances, quote preparation, signing, receipts and upstream services. Priority 1 covers unintended or ambiguous trade actions. Priority 2 covers data loss, incorrect displays, crashes and unnecessary work.

## Plan and findings

| Priority | Failure or cost | Change | Regression check |
| --- | --- | --- | --- |
| 1 | OkHttp sent the same signed POST twice after a simulated HTTP 408. | Mark only the execution body as single-use. Refuse redirects at the Worker and treat timeouts as unknown outcomes. | Count POSTs at a loopback server with the Android HTTP engine. |
| 1 | Editing an amount left an old quote actionable. A second tap or token change could race an outstanding fill. | Retire the ticket when editing, cancel superseded loads and lock the form during approval. | Exercise pending, MAX, preset, editing and confirmation states. |
| 1 | A cancelled hold could keep its timer alive after the button was disabled. | Cancel the frame job with the gesture. Require a fresh hold after cancellation. | Interrupt the gesture and advance beyond the hold duration. |
| 1 | A replacement order could refer to a different wallet or pair. A lost execution response suggested an immediate retry. | Validate the pair, input, output and account. Check the account again after approval. Retire ambiguous orders, refresh balances and direct the user to wallet history. | Simulate changed accounts, missing fields and ambiguous execution results. |
| 1 | Stale prices or a balance from a previous wallet could size a new trade. | Refresh prices when needed. Recheck MAX against the wallet cache and reject stale and pre-swap balances. | Expire data with a fake clock and change the account during approval. |
| 2 | The sheet could fetch the same prices twice and repeat chart calculations on every frame. | Defer trade prices until expansion, share in-flight requests and reuse conversions and chart ranges. | Count requests, cancel a waiting caller and check chart reuse. |
| 2 | A full Spotted log fetched seven batches serially and retained prices for evicted rows. | Limit simultaneous reads, keep partial results and discard evicted prices. | Measure scheduled batches with a fake clock and simulate partial failure. |
| 2 | A broad accessibility tree could fetch many more children than the node budget. Pending scans could repopulate a cleared screen. | Bound traversal, skip invisible text without listeners and cancel pending work on shutdown, disable or screen-off. | Exercise wide and cyclic trees, missing children, cleanup and event throttling. Review the service lifecycle separately. |
| 2 | An overlay attachment failure could leave the service marked running. Receipt shares could race one another. | Restore lifecycle state on failure and serialize image generation. | Check overlay paths and test rendering with simulated orders. |
| 2 | Unreadable files could be mistaken for empty history, and failed writes could destroy the last good copy. Duplicate log entries could crash the list. | Distinguish I/O failures from invalid data, publish completed writes atomically, deduplicate loaded rows and retry preference reads with scanning off. | Simulate disk errors and recover saved history and settings. |
| 2 | Optional upstream requests delayed candles. Bad upstream bodies could enter the cache, and case folding could mix distinct mint keys. | Start dependent requests as soon as their inputs are ready. Validate responses before caching and preserve mint case. | Control upstream order and inject malformed, incomplete and failed responses. |
| 2 | A slow wallet scan could exhaust the Android request timeout. A failed domain lookup could erase a known identity. | Skip a second optional PnL page when the budget is low. Propagate partial identity results and avoid caching them. | Test fast and slow pagination and simulate an unavailable domain provider. |

## Baseline

The initial suite passed 283 unit tests in each Android variant and 126 Worker tests. The Worker type check and Android lint tasks completed. Baseline lint included existing dependency, resource and device compatibility warnings.

## Measurements

| Scenario | Before | After | Evidence |
| --- | --- | --- | --- |
| Fake execution endpoint returns HTTP 408 | 2 submissions | 1 submission | `SwapTransportTest` reproduced the retry before the fix and passed afterward. It also observed zero submissions after a wallet change during approval. |
| 200 Spotted entries, seven batches, each delayed 100 ms | 700 ms serial schedule | 300 ms, peak concurrency 3 | `SpottedPricesTest` uses virtual time. Provider latency will vary. |
| One root with 100,000 child slots | The old loop requested every slot | 1,499 child lookups plus the root | `TreeWalkTest` counts attempts including missing children and checks node release. |
| Startup plus rapid changes of amount | Independent fetch paths | 1 shared SOL/USDC request | `QuotePricesTest` also verifies expiry, cancellation and stale fallback behavior. |
| Optional token information held open | Chart request waited for it | Chart request starts while information is pending | `worker/test/reliability.test.ts` controls completion order with upstream stubs. |

## Verification results

| Check | Result |
| --- | --- |
| Android Scanner and Store debug unit tests | 312 passed in each variant, zero skips or failures |
| Android builds | Both debug apps and their test APKs assembled. Kotlin compiled for both release variants. Gradle exposes unit-test tasks only for debug. |
| Android lint | Zero errors and 18 warnings per debug variant. The existing warnings cover dependency versions, vector and launcher assets, ChromeOS ABI support, a debug fixture orientation and a Compose modifier name. |
| Seeker instrumentation | Five passed. Three confirmation-dialog tests, one interrupted hold and one test opening both receipt images through the app's FileProvider. |
| Worker | TypeScript check passed and 146 tests passed across ten test files. |

Run the local checks from the repo root with the Android SDK, JDK and project dependencies available.

```sh
(
  cd android &&
  ./gradlew :app:testScannerDebugUnitTest :app:testStoreDebugUnitTest \
    :app:assembleScannerDebug :app:assembleStoreDebug \
    :app:assembleScannerDebugAndroidTest :app:assembleStoreDebugAndroidTest \
    :app:compileScannerReleaseKotlin :app:compileStoreReleaseKotlin \
    :app:lintScannerDebug :app:lintStoreDebug
)
(cd worker && npm run typecheck && npm test)
```

The device tests are under `android/app/src/androidTest/java/trade/scouter/app/sheet/`.
The test run used a temporary Store debug build with its own application ID. Both test packages were removed afterward. The installed Scanner release retained its version and update time.

## Verification boundaries

Local HTTP tests use inert transaction bytes, a simulated signer and a loopback server. Worker tests stub upstream services. No mainnet transaction, live provider load test, production deployment or private wallet interaction was performed. A single-use request body prevents the observed transport retry. Separate client submissions are still independent requests. An interrupted execution may need verification in wallet history.

Before a production release, measure frame times and battery use through a long Telegram and X scrolling session, and repeat the screen-off, permission-revocation and reconnection checks with the scanner service enabled. The unit tests exercise the underlying traversal, throttle and state logic. They cannot reproduce the operating system delivering accessibility events or killing the app during a wallet handoff.
