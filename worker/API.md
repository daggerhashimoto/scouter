# Scouter Worker API (v1)

Both Android 0.6.0 editions use `https://api.scouter.trade` in **analyst** mode by default.
The [health endpoint](https://api.scouter.trade/v1/health) reports the Worker version. The Worker and Android APKs are released independently.

The examples below are real responses captured on 2026-12-10 from the same code running under
`wrangler dev` in **public** mode (GeckoTerminal + live Jupiter), trimmed where marked. In analyst
mode `topHolders` and `topTraders` are arrays instead of null.

All responses are JSON (`content-type: application/json`). Every response carries the header
`x-scouter-mode: public|analyst`. Data routes also send `x-scouter-cache: MISS|HIT-MEM|HIT-EDGE|STALE`
(informational only).

**Caching, singleflight, and `stale`.** CoinGecko data is cached in memory (LRU) and at the edge,
with synchronous in-flight request coalescing (singleflight) so concurrent cache misses share one
upstream request. In public mode: prices 20 s, token 60 s, candles 120 s, token info 300 s. In
analyst mode: prices 5 s, token 30 s, candles 60 s, info 120 s, top traders 120 s. Token-2022 mint
extensions are cached for 300 s. If the upstream fails, for example with a GeckoTerminal 429, the
Worker serves the last good copy for up to 15 more minutes and sets `"stale": true` in the body
(`/v1/token`, `/v1/prices`, `/v1/wallet`). Show a small "delayed" hint when `stale` is true.

## CoinGecko endpoint map

In Analyst mode, the [market client](src/services.ts) and [wallet client](src/wallet.ts) use **9**
CoinGecko API endpoints under `/onchain`. Powered by [CoinGecko API](https://www.coingecko.com/en/api).

| Route | Used for |
| --- | --- |
| `/networks/solana/tokens/{mint}?include=top_pools` | Token metadata, 24h pool flow (`txns24h`) and top pool selection |
| `/networks/solana/tokens/{mint}/info` | Mint and freeze authorities, holder concentration, distribution tiers and GT score |
| `/networks/solana/pools/{pool}` | Pool data, including the SOL/USDC reference pool |
| `/networks/solana/pools/{pool}/ohlcv/{timeframe}` | Candles, sparklines and daily data for weekly and monthly charts |
| `/simple/networks/solana/token_price/{mints}` | Batch prices, Spotted P&L, background price alerts and Jupiter quote comparisons |
| `/networks/solana/tokens/{mint}/top_holders` | Individual holders’ shares of supply (top 10 concentration bar + top 5 list) |
| `/networks/solana/tokens/{mint}/top_traders` | Smart money top traders (realized P&L and buy/sell counts) |
| `/wallets/{addr}/balances` | Solana wallet holdings and total portfolio summary |
| `/wallets/{addr}/pnl` | Average buy price, unrealized P&L and realized profit or loss |

## Conventions

- **Modes.** `mode` is `"public"` until a CoinGecko Analyst key is set as a Worker secret, then
  `"analyst"`. The switch happens at runtime and needs no app change. Analyst-only sections
  (`topHolders`, `topTraders`) are `null` in public mode; `/v1/wallet` answers `available: false`.
- **Attribution.** Any body that contains CoinGecko data has `"attribution": "Data by CoinGecko API"`.
  Link [Powered by CoinGecko API](https://www.coingecko.com/en/api) wherever the UI shows those values.
  Candidate liquidity on the resolve routes comes from Jupiter.
- **Scouter verdicts are Scouter's, not CoinGecko's.** `scouterCheck` (token, resolve) and
  `fairPrice` (swap) are Scouter's checks built from CoinGecko and Jupiter inputs. Label them
  "Scouter check" / "Scouter fair-price check" (the `label` field carries the exact string).
- **Numbers.** USD values, percentages and prices are JSON numbers (floats). Token amounts in
  swap routes are **strings of integer base units**, exactly as Jupiter returns them.
- **Nullability.** Any field documented as `| null` can be null whenever the upstream lacks it.
  Never assume presence.
- **Strict params.** Unknown query parameters get a `400`. Send only the documented ones.
- **Rate limit.** 60 requests per minute per IP (per Cloudflare location). Over the limit you get `429`
  with `retry-after: 60`. A `/v1/resolve/batch` call counts once, however many items it carries.

### Error shape (all non-2xx)

```json
{ "error": { "code": "BAD_REQUEST", "message": "q must be a Solana mint address or a ticker ($ optional, 1-12 letters/digits)" } }
```

| HTTP | `code` | When |
|---|---|---|
| 400 | `BAD_REQUEST` | Validation failed (bad mint, unknown param, bad amount, bad body). |
| 400 | `UPSTREAM_JUPITER_REJECTED` | Jupiter rejected the request with a 4xx response other than 408 or 429. `error.details` holds the JSON body when available. |
| 404 | `NOT_FOUND` | Unknown route, or `/v1/token/:mint` for a token CoinGecko onchain doesn't know. |
| 413 | `PAYLOAD_TOO_LARGE` | `/v1/swap/execute` body over 8 KiB. |
| 429 | `RATE_LIMITED` | Per-IP limit hit. Retry after 60 s. |
| 502 | `UPSTREAM_COINGECKO` / `UPSTREAM_JUPITER` / `UPSTREAM_SOLANA` | A provider failed, returned unusable data, or timed out with HTTP 408. Clients may retry reads with backoff. See the execution guidance below for signed requests. |
| 502 | `UPSTREAM_TIMEOUT` | The upstream request or body read failed. Each upstream call has an 8 s timeout. |
| 500 | `INTERNAL` | Bug. |

### Shared types

```ts
type Mint = string            // base58 Solana address, 32–44 chars, decodes to 32 bytes
type Mode = "public" | "analyst"
```

---

## GET /v1/health

No params.

```json
{ "ok": true, "mode": "public", "attribution": "Data by CoinGecko API", "version": "0.1.0" }
```

---

## GET /v1/resolve?q=

Resolves a cashtag/ticker or a mint to ranked token candidates with a copycat filter.

| Param | Rule |
|---|---|
| `q` | A mint, **or** a ticker: optional leading `$`, then 1–12 letters/digits (`$TSLAx`, `BONK`, `wif`). URL-encode `$` as `%24`. |

Response:

```ts
{
  query: { kind: "ticker" | "mint", value: string },   // value: ticker without "$", or the mint
  candidates: Candidate[],      // ranked, best first; up to ~21 (Jupiter page of 20 + injected canonical)
  best: Candidate | null,       // what the app should show by default (null: no confident match)
  clonesFiltered: number,       // count of COPYCAT candidates (computed live, never hardcoded)
  partial: boolean,             // true if the canonical list was used alone or the identity check was incomplete
  mode: Mode
}
type Candidate = {
  mint: Mint, symbol: string, name: string, icon: string | null, decimals: number | null,
  isVerified: boolean,          // Jupiter isVerified === true
  isCanonical: boolean,         // on Scouter's built-in list (SOL, USDC, USDT, JUP, BONK, WIF, NVDAx, TSLAx, AAPLx, SPYx, MSTRx, COINx)
  isToken2022: boolean,
  liquidityUsd: number | null, priceUsd: number | null,   // from Jupiter
  scouterCheck: "VERIFIED" | "UNVERIFIED" | "COPYCAT"
}
```

`scouterCheck` per candidate:
- `VERIFIED`: canonical or Jupiter-verified.
- `COPYCAT`: not verified, and its symbol (case-insensitive, leading `$` stripped) equals the symbol
  of a distinct verified mint in the same result, batch, fresh ticker cache or canonical list.
- `UNVERIFIED`: anything else.

Ranking: for a mint query the queried mint is always first. Otherwise: exact-symbol canonical >
exact-symbol verified > exact-symbol unverified (only when no trusted token has that symbol) >
other verified > other unverified > COPYCAT, then by liquidity. A copycat can never outrank the
real token, however much liquidity it fakes. Ticker queries return `best: null` for related
symbols or more than one exact verified mint. A mint query only selects that address.

Opening an unverified address directly can require one additional ticker search, bounded
to 1.8 seconds. A failed check preserves the address and sets `partial`. A batch uses
only its existing results and fresh cached evidence. No extra upstream requests run while scanning.

Example `GET /v1/resolve?q=%24TSLAx` (trimmed: 3 of 20 candidates shown, one of each kind):

```json
{
  "query": { "kind": "ticker", "value": "TSLAx" },
  "candidates": [
    {
      "mint": "XsDoVfqeBukxuZHWhdvWHBhgEHjGNst4MLodqsJHzoB",
      "symbol": "TSLAx",
      "name": "Tesla xStock",
      "icon": "https://static.datapi.jup.ag/token-icons/e1d90902b191d70826c331e81dee1c19bf7d8884e436626153ff09397c36d278.webp",
      "decimals": 8,
      "isVerified": true,
      "isCanonical": true,
      "isToken2022": true,
      "liquidityUsd": 1276009.4503638486,
      "priceUsd": 350.2317756615183,
      "scouterCheck": "VERIFIED"
    },
    {
      "mint": "4Jt1W3in44v2YUXYYgCw9k7ukorznJ4cnf2okY9hpump",
      "symbol": "TxB",
      "name": "Tesla X bitcoin",
      "icon": "https://static.datapi.jup.ag/token-icons/f2a030a223e21aa0035092fdc7f97c588bd061c68ed517f099b0335ad9370660.webp",
      "decimals": 6,
      "isVerified": false,
      "isCanonical": false,
      "isToken2022": true,
      "liquidityUsd": 2953.262789629372,
      "priceUsd": 0.000002754139404329259,
      "scouterCheck": "UNVERIFIED"
    },
    {
      "mint": "hxXvnkVRYsrvcFsVo8wHK1CQZ6UPeMMd8FwJpgVpump",
      "symbol": "TSLAX",
      "name": "TeslaX",
      "icon": "https://axiomtrading-v2.axiom-cdn.io/GLWNLftMMnuKS6hrcnLQoM6XJaWXisfiGz9qp4pApump.webp",
      "decimals": 6,
      "isVerified": false,
      "isCanonical": false,
      "isToken2022": true,
      "liquidityUsd": 3059.6886632910405,
      "priceUsd": null,
      "scouterCheck": "COPYCAT"
    }
  ],
  "best": { "mint": "XsDoVfqeBukxuZHWhdvWHBhgEHjGNst4MLodqsJHzoB", "symbol": "TSLAx", "…": "same object as candidates[0]" },
  "clonesFiltered": 10,
  "partial": false,
  "mode": "public"
}
```

(Live: 20 Jupiter results = 1 verified, 10 same-symbol copycats (`TSLAx`/`TSLAX`/`tslax`),
9 other unverified tokens such as "TESLA XMAS" and "TxB".)

---

## GET /v1/resolve/batch?q=

Up to 8 `/v1/resolve` lookups in one request, e.g. every token visible on a settled screen. It
**counts as one request** against the per-IP rate limit.

| Param | Rule |
|---|---|
| `q` | 1–8 comma-separated items, in the order you want the results. Each item follows the `/v1/resolve` `q` rules exactly (a mint, or a ticker with optional `$`; send `$` as `%24`). |

Response (`200` whenever `q` itself is well formed, even if every item failed):

```ts
{
  results: {
    q: string,                     // the item exactly as sent
    result: ResolveResponse | null, // same shape as a single lookup, with shared batch evidence
    error: { code: string, message: string } | null   // what /v1/resolve would have returned as error
  }[],                             // same length and order as the items in q
  mode: Mode
}
```

- **Per item, exactly one of `result`/`error` is non-null.** An invalid item (bad ticker, empty item
  such as `a,,b`) gets `BAD_REQUEST`. A Jupiter failure gets `UPSTREAM_JUPITER`/`UPSTREAM_TIMEOUT`,
  except canonical tokens, which still answer from the built-in list (`partial: true`), as on `/v1/resolve`.
  A failed item never fails the others.
- **Whole-request `400 BAD_REQUEST`:** `q` missing or empty, more than 8 items (duplicates count),
  `q` over 520 characters, or any other query parameter.
- **Duplicates** are resolved once. Tickers match case-insensitively with or without `$`, and mints
  match exactly. Each slot still carries its own `q` and `query.value`.
- **Upstream.** Each distinct item costs one Jupiter search (no CoinGecko call), shares the 120 s
  cache with `/v1/resolve`, and runs at most 3 at a time. Bodies hold Jupiter data only, so there is
  no `attribution`, as on `/v1/resolve`. `x-scouter-cache` is the worst status across the items that
  resolved. It is absent when none did.
- **Privacy.** Items are never logged.
- **Copycat warning.** Keep the supplied address. Auto-select a ticker only when `best`
  is the sole verified exact symbol match. Ask the user to choose between variants.
  A failed check leaves identity unknown. A mismatch does not establish fraud.

Example `GET /v1/resolve/batch?q=%24WIF,CDEHLCi63JF6PeaJkqP5cafhhWDTfcVA2R6Likojpump,bad!` (deployed
Worker, analyst mode, 2026-12-11 01:02 UTC; the second item is a fake `$TSLAx`. Trimmed: 1 of 20
`$WIF` candidates shown):

```json
{
  "results": [
    {
      "q": "$WIF",
      "result": {
        "query": { "kind": "ticker", "value": "WIF" },
        "candidates": [
          {
            "mint": "EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm",
            "symbol": "$WIF",
            "name": "dogwifhat",
            "icon": "https://static.datapi.jup.ag/token-icons/485a5bf35f136e6a00400c38e1f9a40dd1289c98bbe52eed6da47378f065c4bc.webp",
            "decimals": 6,
            "isVerified": true,
            "isCanonical": true,
            "isToken2022": false,
            "liquidityUsd": 3499669.155816117,
            "priceUsd": 0.11663117896952248,
            "scouterCheck": "VERIFIED"
          }
        ],
        "best": { "mint": "EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm", "symbol": "$WIF", "…": "same object as candidates[0]" },
        "clonesFiltered": 1,
        "partial": false,
        "mode": "analyst"
      },
      "error": null
    },
    {
      "q": "CDEHLCi63JF6PeaJkqP5cafhhWDTfcVA2R6Likojpump",
      "result": {
        "query": { "kind": "mint", "value": "CDEHLCi63JF6PeaJkqP5cafhhWDTfcVA2R6Likojpump" },
        "candidates": [
          {
            "mint": "CDEHLCi63JF6PeaJkqP5cafhhWDTfcVA2R6Likojpump",
            "symbol": "TSLAx",
            "name": "Tesla xStock",
            "icon": "https://static.datapi.jup.ag/token-icons/7b0f8452b02078cbcf64cda7768cf208a4292ee6034c5d6b4fc3aced1709a0f1.webp",
            "decimals": 6,
            "isVerified": false,
            "isCanonical": false,
            "isToken2022": true,
            "liquidityUsd": 22.223908316365304,
            "priceUsd": 1.7748903851886212e-8,
            "scouterCheck": "COPYCAT"
          }
        ],
        "best": { "mint": "CDEHLCi63JF6PeaJkqP5cafhhWDTfcVA2R6Likojpump", "symbol": "TSLAx", "…": "same object as candidates[0]" },
        "clonesFiltered": 0,
        "partial": false,
        "mode": "analyst"
      },
      "error": null
    },
    {
      "q": "bad!",
      "result": null,
      "error": {
        "code": "BAD_REQUEST",
        "message": "q must be a Solana mint address or a ticker ($ optional, 1-12 letters/digits)"
      }
    }
  ],
  "mode": "analyst"
}
```

---

## GET /v1/token/:mint?tf=

The HUD payload for one token.

| Param | Rule |
|---|---|
| `:mint` | Mint (path). |
| `tf` | Optional candle timeframe: `5m`, `15m`, `1h` (default), `4h`, `1d`, `1w`, `1mo`. Up to 60 candles. Any of them is answered; `timeframes` says which are worth offering. |

```ts
{
  mint: Mint, symbol: string | null, name: string | null,
  image: string | null,                  // CoinGecko image URL
  decimals: number | null, coingeckoCoinId: string | null,
  priceUsd: number | null,
  change: { m5: number|null, h1: number|null, h6: number|null, h24: number|null, w1: number|null, mo1: number|null },  // percent
  volume24hUsd: number | null,
  liquidityUsd: number | null,           // reserve of the top pool (see topPool)
  fdvUsd: number | null, marketCapUsd: number | null,
  gtScore: number | null,                // GeckoTerminal score 0–100
  mintAuthority: boolean | null,         // true = authority still active, false = revoked, null = unknown
  freezeAuthority: boolean | null,
  isToken2022: boolean | null,           // true when mint uses Solana Token-2022 program (from Jupiter metadata)
  extensions: {                          // Solana RPC getAccountInfo(jsonParsed) for Token-2022 mints only, else null
    transferFeeBps: number | null,
    permanentDelegate: boolean,
    transferHook: boolean,
    defaultFrozen: boolean
  } | null,
  txns24h: {                             // top-pool 24h order flow (set when token is pool's base token)
    buys: number, sells: number,
    buyers: number | null, sellers: number | null, uniqueTraders: number | null
  } | null,
  holders: { count: number|null, top10Pct: number|null,
             distribution: { top_10?: number, "11_20"?: number, "21_40"?: number, rest?: number } | null },
  topPool: { address: string, dex: string|null, name: string|null, createdAt: string|null } | null,
  poolUnavailable?: boolean, // pool references missing or unreadable, distinct from an empty list
  timeframe: "5m"|"15m"|"1h"|"4h"|"1d"|"1w"|"1mo",
  timeframes: string[],                  // tf codes to offer, in display order, e.g. ["15m","1h","4h","1d","1w","1mo"]
  candles: [t, o, h, l, c, v][],         // ascending by t (unix seconds), USD, from the top pool; [] if unavailable
  topHolders: { rank: number|null, address: string, label: string|null, amount: number|null,
                percentage: number|null, valueUsd: number|null }[] | null,   // analyst mode only, else null
  topTraders: { address: string, label: string|null, realizedPnlUsd: number|null, unrealizedPnlUsd: number|null,
                totalBuyUsd: number|null, totalSellUsd: number|null, buyCount: number|null, sellCount: number|null }[] | null, // analyst mode only, else null
  isCanonical: boolean, isVerified: boolean | null,   // null = Jupiter unavailable
  scouterCheck: { verdict: "SAFE"|"CAUTION"|"DANGER", reasons: string[], label: "Scouter check" },
  stale: boolean,                        // true = some CoinGecko part is a cached copy served after an upstream error
  mode: Mode, attribution: "Data by CoinGecko API"
}
```

Notes:
- `change.m5/h1/h6` come from the top pool and are only set when the token is that pool's base
  token. Otherwise `h24` falls back to CoinGecko `token_price` while `m5/h1/h6` stay null.
  `change.w1` (7d) and `change.mo1` (30d) are derived from daily pool OHLCV candles (for both base
  and quote-side tokens) whenever sufficient pool history exists.
- Top pool choice: the first GT top pool paired against SOL/USDC/USDT, preferring pools where the
  token is the base. SOL and USDC are pinned to the Orca SOL/USDC pool, because GT's top-pool list
  for them was full of junk pools claiming billions in reserves.
- **Weekly and monthly candles.** CoinGecko's daily OHLCV only allows `aggregate=1`, so `1w` and
  `1mo` are aggregated by the Worker from daily candles: ISO weeks starting Monday 00:00 UTC and
  calendar months UTC, `t` = bucket start, open of the first day, max high, min low, close of the
  last day, summed volume. The newest candle is the current, partial week or month. One daily call
  covers about 6 months; in analyst mode the Worker fetches older pages in parallel with
  `before_timestamp` (back to the pool's creation, at most 60 buckets, never before September 2021)
  and caches them for 12 h. If an older page fails, the candles stop at the gap. Public mode uses
  the most recent page only (the public API keeps 180 days).
- **`timeframes`** is computed from `topPool.createdAt`, clamped to the mode's history window
  (analyst: September 2021 on; public: 180 days): `15m`, `1h`, `4h`, `1d` always, `1w` with at
  least 10 weeks of history, `1mo` with at least 9 months (so never in public mode). No top pool or
  no `createdAt` offers neither long one. `5m` is still accepted but not listed.
- There is no honeypot field on Solana; none is exposed.
- `scouterCheck` rules (first level that matches wins; `reasons` lists every triggered rule, DANGER
  first, then informational notes):
  - **Trusted** = canonical or Jupiter-verified. Mint/freeze authority and Token-2022 issuer extensions
    count **only against untrusted** tokens (USDC and xStocks keep them legitimately).
  - **DANGER**: untrusted with mint authority active; untrusted with freeze authority active; untrusted
    Token-2022 mint with `permanentDelegate`, `defaultFrozen`, or `transferFeeBps >= 500` (≥5%); top
    pool liquidity < $10k; no pool at all.
  - **CAUTION** applies to any token with unavailable pool data, a GT score below 40, top pool liquidity
    below $100k, or a top pool younger than 24 hours, unless a **DANGER** rule takes precedence.
  - For **untrusted** tokens (`isVerified === false && !isCanonical`), Scouter never returns `SAFE`
    (minimum `CAUTION`); a failed token info lookup, a top ten holder share above 50%, a Token-2022
    transfer fee below 5% or transfer hook, or extreme one-sided 24h flow (`buys >= 20 && sells === 0`,
    or `sells >= 20 && sells > buys * 4`) also triggers **CAUTION**. For trusted tokens, issuer
    authorities, Token-2022 issuer extensions, and high concentration appear as informational notes.
    See the [tests for trusted and unverified tokens](test/scouterCheck.test.ts).
  - **SAFE** applies when no warning rule matches. Scouter skips individual metrics with null values.

**Historical example.** This December 10, 2026 response predates the `timeframes` field and
the current holder rule. The top ten accounts held 65.9% of TSLAx. The response shows
`CAUTION`, but today that concentration alone would only add a note because TSLAx is trusted.

`GET /v1/token/XsDoVfqeBukxuZHWhdvWHBhgEHjGNst4MLodqsJHzoB?tf=1h` (3 of 60 candles shown)

```json
{
  "mint": "XsDoVfqeBukxuZHWhdvWHBhgEHjGNst4MLodqsJHzoB",
  "symbol": "TSLAx",
  "name": "Tesla xStock",
  "image": "https://coin-images.coingecko.com/coins/images/55638/large/Ticker_TSLA__Company_Name_Tesla_Inc.__size_200x200_2x.png?1746863299",
  "decimals": 8,
  "coingeckoCoinId": "tesla-xstock",
  "priceUsd": 351.4130000329,
  "change": { "m5": -0.07, "h1": 0.29, "h6": -0.11, "h24": -0.87 },
  "volume24hUsd": 2744772.0285618,
  "liquidityUsd": 1909474.0556,
  "fdvUsd": 80695894.8958855,
  "marketCapUsd": 56315023.6360632,
  "gtScore": 79.22077922077922,
  "mintAuthority": true,
  "freezeAuthority": true,
  "holders": {
    "count": 70982,
    "top10Pct": 65.9416,
    "distribution": { "top_10": 65.9416, "11_20": 9.1182, "21_40": 6.1165, "rest": 18.8237 }
  },
  "topPool": {
    "address": "8aDaBQkTrS6HVMjyc6EZebgdiaXhLYGriDWKWWp1NpFF",
    "dex": "raydium-clmm",
    "name": "TSLAx / USDC",
    "createdAt": "2026-02-11T11:43:11Z"
  },
  "timeframe": "1h",
  "candles": [
    [1796914800, 361.81538588160737, 361.81538588160737, 350.8745052703671, 351.993308915516, 202220.6468175686],
    [1796918400, 351.993308915516, 354.28789710806916, 349.62216567363413, 350.61434634672605, 83955.12169903771],
    [1796922000, 350.61434634672605, 352.9439274783574, 349.25329699091424, 351.4130000328681, 33094.64568315103]
  ],
  "topHolders": null,
  "isCanonical": true,
  "isVerified": true,
  "scouterCheck": {
    "verdict": "CAUTION",
    "reasons": [
      "Top 10 holders own 65.9% of supply",
      "On Scouter's canonical token list",
      "Issuer keeps mint/freeze authority (normal for stablecoins and tokenized stocks)"
    ],
    "label": "Scouter check"
  },
  "stale": false,
  "mode": "public",
  "attribution": "Data by CoinGecko API"
}
```

(`stale` was added after this capture; the rest is verbatim.)

---

## GET /v1/prices?mints=

| Param | Rule |
|---|---|
| `mints` | 1–30 comma-separated mints (duplicates are dropped). |

```ts
{ prices: { [mint: Mint]: { usd: number | null, change24h: number | null } },  // every requested mint is present
  stale: boolean, mode: Mode, attribution: "Data by CoinGecko API" }
```

Cached for 20 s in public mode and 5 s in analyst mode. Don't poll faster than that. Example `GET /v1/prices?mints=So111…112,EPjF…Dt1v`:

```json
{
  "prices": {
    "So11111111111111111111111111111111111111112": { "usd": 59.1252130849636, "change24h": -4.453875368720275 },
    "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v": { "usd": 1.002878707073059, "change24h": 0.2585921504 }
  },
  "stale": false,
  "mode": "public",
  "attribution": "Data by CoinGecko API"
}
```

---

## GET /v1/wallet/:addr?mints=

"Your bag": the wallet's Solana holdings and P&L, from CoinGecko's onchain wallet endpoints
(`/onchain/wallets/{addr}/balances` and `/onchain/wallets/{addr}/pnl`, `networks=solana`). These
are **Analyst-only**, so in public mode the route answers `available: false` without calling anything.

| Param | Rule |
|---|---|
| `:addr` | Wallet address (path), base58, 32 bytes. |
| `mints` | Optional. 1–10 comma-separated mints; only those tokens are returned. Use `So111…112` for SOL: native SOL is reported under that mint. If upstream also lists a wSOL token account, it is added in (not seen in live captures). |

```ts
{
  available: boolean,            // false in public mode: hide the row
  tokens: WalletToken[],         // held tokens only, by value desc; with `mints`, a requested mint that is absent is not held
  totalValueUsd: number | null,  // whole wallet (Solana), ignores `mints`
  totalHoldings: number | null,  // whole wallet token count, ignores `mints`
  truncated: boolean,            // upstream has more holdings than were scanned (first 100, or up to 300 when a requested mint is missing)
  pnlAvailable: boolean,         // false: the P&L call failed, every P&L field is null this time
  asOf: string | null,           // ISO time CoinGecko last updated the balances
  stale: boolean, mode: Mode, attribution: "Data by CoinGecko API"
}
type WalletToken = {
  mint: Mint, symbol: string | null, name: string | null, decimals: number | null,
  image: string | null,          // only filled when `mints` is given (CoinGecko token image)
  amount: number | null,         // UI units (already divided by 10^decimals)
  priceUsd: number | null, valueUsd: number | null, change24h: number | null,   // percent
  // P&L: null when unknown (no swaps recorded for this token, e.g. received by transfer)
  avgBuyPriceUsd: number | null,     // CoinGecko average buy price over all recorded buys
  realizedPnlUsd: number | null,     // CoinGecko realized P&L, whole history
  unrealizedPnlUsd: number | null,   // Scouter-derived: (priceUsd − avgBuyPriceUsd) × amount
  pnlPct: number | null              // Scouter-derived: (priceUsd / avgBuyPriceUsd − 1) × 100, same basis
}
```

Notes:
- **Why unrealized P&L is derived.** CoinGecko's per-token `unrealized_pnl_usd` describes the net
  *traded* position (buys − sells), not the balance: it is null when sells ≥ buys and can be hugely
  negative for a wallet that moved tokens out by transfer (live: −$234M on a 0.01 SOL balance). Scouter
  computes `unrealizedPnlUsd` and `pnlPct` from the amount held now instead, so the $ and % always agree.
- **Tokens without P&L.** CoinGecko only has P&L for tokens the wallet *swapped*. Tokens received by
  transfer (airdrops, CEX withdrawals) have all four P&L fields `null`. A brand-new wallet gives
  `tokens: []` (200, not an error).
- The Worker caches balances by address and page for 30 seconds. Fresh responses carry
  `cache-control: private, max-age=30` (`60` in public mode). Stale responses carry `no-store` so
  callers can display the last known balances without extending their lifetime.
- The first balances and P&L requests run concurrently. A filtered request can scan up to three
  balance pages. The Worker skips a second optional P&L page when its eight-second timeout would
  exceed the 25-second page budget. This leaves time for logos and delivery to the Android client.
- **Privacy.** The address is never logged by Scouter, not echoed in the body and not put in error messages.
- **Errors.** If the balances call fails: `502 UPSTREAM_COINGECKO` / `UPSTREAM_TIMEOUT` (hide the row). A
  failed P&L call does not fail the route (`pnlAvailable: false`).

Example `GET /v1/wallet/6tZT9AUcQn4iHMH79YZEXSy55kDLQ4VbA3PMtfLVNsFX?mints=JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN,So11111111111111111111111111111111111111112`
(Jupiter's public Litterbox buyback wallet; it receives JUP by transfer, so P&L is null; captured
2026-12-10 22:39 UTC under `wrangler dev` in analyst mode):

```json
{
  "available": true,
  "tokens": [
    {
      "mint": "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN",
      "symbol": "JUP",
      "name": "Jupiter",
      "decimals": 6,
      "amount": 201464325.257765,
      "priceUsd": 0.1960071738,
      "valueUsd": 39488453.0152985,
      "change24h": -3.43129587936137,
      "image": "https://coin-images.coingecko.com/coins/images/34188/large/jup.png?1704266489",
      "unrealizedPnlUsd": null,
      "realizedPnlUsd": null,
      "avgBuyPriceUsd": null,
      "pnlPct": null
    },
    {
      "mint": "So11111111111111111111111111111111111111112",
      "symbol": "SOL",
      "name": "Solana",
      "decimals": 9,
      "amount": 1.018536793,
      "priceUsd": 58.8484041808,
      "valueUsd": 59.9392648674798,
      "change24h": -5.18188166578618,
      "image": "https://coin-images.coingecko.com/coins/images/21629/large/solana.jpg?1696520989",
      "unrealizedPnlUsd": null,
      "realizedPnlUsd": null,
      "avgBuyPriceUsd": null,
      "pnlPct": null
    }
  ],
  "totalValueUsd": 39490500.1104092,
  "totalHoldings": 82,
  "truncated": false,
  "pnlAvailable": true,
  "asOf": "2026-12-10T22:39:09Z",
  "stale": false,
  "mode": "analyst",
  "attribution": "Data by CoinGecko API"
}
```

A token with swap history looks like this (one token of a trading wallet, same capture):

```json
{ "mint": "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263", "symbol": "Bonk", "amount": 0.76421,
  "priceUsd": 0.000001877669306, "valueUsd": 0.00000143493366033826,
  "avgBuyPriceUsd": 0.00002790802835815172, "realizedPnlUsd": -238033.54923133267,
  "unrealizedPnlUsd": -0.000019892660691244866, "pnlPct": -93.2719385192557, "…": "other fields as above" }
```

Public mode (`200`):

```json
{ "available": false, "tokens": [], "totalValueUsd": null, "totalHoldings": null, "truncated": false,
  "pnlAvailable": false, "asOf": null, "stale": false, "mode": "public", "attribution": "Data by CoinGecko API" }
```

---

## GET /v1/identity/:addr

Seeker identity for a Solana wallet: **Seeker Genesis Token** ownership (Token-2022 SGT group) via
`@solana-mobile/skr-genesis-token` and **`.skr` domain** via `@solana-mobile/skr-domain`
(`getPrimarySkrDomain`, falling back to owned `.skr` names via `getSkrDomains` when no primary domain is set).

| Param | Rule |
|---|---|
| `:addr` | Wallet address (path), base58, 32 bytes. |

```ts
{
  hasSgt: boolean | null,        // true = holds an SGT, false = none, null = RPC failed while .skr succeeded
  skrDomain: string | null,      // primary ".skr" name (e.g. "alice.skr"), or null if absent / NFT-wrapped / failed
  partial: boolean,              // true = one of the two RPC checks failed (response is uncached: cache-control: no-store)
  stale: boolean,                // true = stale cached copy served after a Solana RPC error
  mode: Mode
}
```

Notes:
- Fresh identity responses carry `cache-control: private, max-age=600`. The Worker can fall back
  to an older result for 15 minutes after expiry. Partial and stale responses carry `no-store`.
  A failed domain lookup returns a partial answer when the SGT check succeeds.
- **No CoinGecko data.** This route reads Solana RPC only, so there is no `attribution` field.
- **Privacy.** The address is never logged by Scouter, not echoed in the body and not put in error
  messages.
- **Solana RPC.** Uses `SOLANA_RPC_URL` when set (recommended in production; the public
  `api.mainnet-beta.solana.com` blocks Cloudflare Workers egress IPs).

---

## GET /v1/swap/order

Proxies Jupiter Swap V2 `GET /swap/v2/order`. Never cached (`cache-control: no-store`).

| Param | Rule |
|---|---|
| `inputMint` | Mint. |
| `outputMint` | Mint, different from `inputMint`. |
| `amount` | Input amount in **base units**: integer string, no leading zeros, ≤ u64. 0.012 SOL = `12000000`. |
| `taker` | Optional wallet address. Without it you get a quote only (`transaction: null`). |

Response: **Jupiter's order JSON at top level, unchanged**, plus one added key, `fairPrice`.
Fields the app needs from Jupiter:

| Field | Meaning |
|---|---|
| `transaction` | `null` without `taker`; `""` when Jupiter couldn't build it (see `errorCode`/`errorMessage`); otherwise a base64 unsigned v0 transaction. The wallet signs it as-is. |
| `requestId` | Pass it to `/v1/swap/execute`. |
| `inAmount`, `outAmount`, `otherAmountThreshold` | Integer strings in base units. |
| `router`, `swapType` | e.g. `"metis"`/`"aggregator"`, `"jupiterz"`/`"rfq"`. On RFQ routes the market maker co-signs inside execute. |
| `slippageBps`, `feeBps`, `priceImpact`, `priceImpactPct`, `inUsdValue`, `outUsdValue`, `gasless` | Jupiter's quote details. |
| `errorCode`, `errorMessage` | Present when Jupiter returns a quote but no transaction. |
| `mode` | **Jupiter's** field (e.g. `"ultra"`), **not** Scouter's mode. Scouter's mode is in `fairPrice.mode` and the `x-scouter-mode` header. |

```ts
fairPrice: {
  cgInputUsd: number, cgOutputUsd: number,            // CoinGecko spot (token_price)
  quoteValueInUsd: number,   // inAmount/10^inDecimals * cgInputUsd
  quoteValueOutUsd: number,  // outAmount/10^outDecimals * cgOutputUsd
  spreadBps: number,         // (in - out) / in * 10000. Positive = quote worse than CG spot; negative = better.
  warning: boolean,          // spreadBps > 300
  label: "Scouter fair-price check",
  mode: Mode, attribution: "Data by CoinGecko API"
} | null                     // null when CG prices/decimals are unavailable or only stale; the order itself still succeeds
```

Example `GET /v1/swap/order?inputMint=So11111111111111111111111111111111111111112&outputMint=EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v&amount=12000000`
(complete apart from `routePlan`, trimmed to 1 entry; this one happened to route via JupiterZ RFQ):

```json
{
  "inputMint": "So11111111111111111111111111111111111111112",
  "outputMint": "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v",
  "inAmount": "12000000",
  "outAmount": "710329",
  "otherAmountThreshold": "710329",
  "swapMode": "ExactIn",
  "slippageBps": 0,
  "priceImpactPct": "0.0008815295905061777",
  "routePlan": [
    {
      "percent": 100,
      "bps": 10000,
      "usdValue": 0.7101490532613272,
      "swapInfo": {
        "ammKey": "Grr9WnZdcetQywtFXog81UhqmnJyvFhb4AT3ipw44mZP",
        "label": "JupiterZ",
        "inputMint": "So11111111111111111111111111111111111111112",
        "outputMint": "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v",
        "inAmount": "12000000",
        "outAmount": "710329"
      }
    }
  ],
  "feeMint": "So11111111111111111111111111111111111111112",
  "feeBps": 2,
  "transaction": null,
  "gasless": true,
  "jitOptimized": false,
  "signatureFeeLamports": 0,
  "signatureFeePayer": null,
  "prioritizationFeeLamports": 0,
  "prioritizationFeePayer": null,
  "rentFeeLamports": 0,
  "rentFeePayer": null,
  "requestId": "01a2610d-85f0-73bb-bb99-c0ab1e491d90",
  "swapType": "rfq",
  "router": "jupiterz",
  "guaranteedPrice": true,
  "quoteId": "c868bd6e-7e0c-5e3b-95b3-e89ec2d0c882",
  "maker": "Grr9WnZdcetQywtFXog81UhqmnJyvFhb4AT3ipw44mZP",
  "taker": null,
  "platformFee": { "feeBps": 2, "feeMint": "So11111111111111111111111111111111111111112" },
  "inUsdValue": 0.7095235872240271,
  "outUsdValue": 0.7101490532613272,
  "swapUsdValue": 0.7101490532613272,
  "priceImpact": 0.08815295905061778,
  "mode": "ultra",
  "totalTime": 64,
  "fairPrice": {
    "cgInputUsd": 59.1252130849636,
    "cgOutputUsd": 1.002878707073059,
    "quoteValueInUsd": 0.709503,
    "quoteValueOutUsd": 0.712374,
    "spreadBps": -40.47,
    "warning": false,
    "label": "Scouter fair-price check",
    "mode": "public",
    "attribution": "Data by CoinGecko API"
  }
}
```

Jupiter 4xx shape (400; illustrative, from the test suite):

```json
{ "error": { "code": "UPSTREAM_JUPITER_REJECTED", "message": "Invalid amount", "details": { "error": "Invalid amount" } } }
```

---

## POST /v1/swap/execute

The Worker forwards the signed transaction once to Jupiter Swap V2 `POST /swap/v2/execute`.
It does not follow redirects or cache the response. The body limit applies to bytes received,
including streamed requests without a `Content-Length` header.

**Do not automatically retry a signed submission.** A lost connection, timeout, 5xx response
or unreadable result can leave execution uncertain. Check wallet history before starting
another trade. The Worker does not deduplicate separate requests sent by a client.

Body (`content-type: application/json`, at most 8 KiB, no other keys):

```json
{ "signedTransaction": "<base64 signed v0 transaction, 100–4096 chars>", "requestId": "<requestId from /v1/swap/order>" }
```

Response: Jupiter's execute JSON passed through unchanged (HTTP 200), e.g.

```json
{ "status": "Success", "signature": "5x…", "code": 0, "slot": "…", "inputAmountResult": "12000000", "outputAmountResult": "710329" }
```

`code === 0` means success. Non-zero `code` with `status: "Failed"` comes back as HTTP 200 too, so
the app must check `code`. If Jupiter answers 4xx, the Worker returns 400
`UPSTREAM_JUPITER_REJECTED` with Jupiter's body in `error.details`. The success example above
follows Jupiter's documented shape; no live swap was executed while writing this.

Validation failure example (400):

```json
{ "error": { "code": "BAD_REQUEST", "message": "signedTransaction: Too small: expected string to have >=100 characters; signedTransaction: must be base64; requestId: invalid requestId" } }
```
