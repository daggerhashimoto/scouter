# scouter-api (Cloudflare Worker)

API proxy for the Scouter Android app. It holds every API key (the APK holds none) and exposes a
small set of fixed, validated routes over CoinGecko onchain data (GeckoTerminal in public mode),
Jupiter Tokens V2 and Jupiter Swap V2. Route contract: [API.md](./API.md).

Stack: TypeScript, Hono, zod, Workers Rate Limiting binding (60 req/min per IP), Cache API plus
an in-isolate memory cache, Vitest with `@cloudflare/vitest-plugin` (the renamed `vitest-pool-workers`).

## Setup

```sh
cd worker
npm ci          # .npmrc sets legacy-peer-deps (npm 10 crashes resolving vitest peers without it)
cp .dev.vars.example .dev.vars && chmod 600 .dev.vars   # then fill in the keys
```

## Secrets

| Name | Required | Effect |
|---|---|---|
| `JUPITER_API_KEY` | yes | Sent as `x-api-key` to `api.jup.ag`. |
| `COINGECKO_API_KEY` | no | When set (non-empty), the Worker switches to **analyst** mode: base URL `https://pro-api.coingecko.com/api/v3/onchain` with header `x-cg-pro-api-key`, and `topHolders` is filled. When unset, **public** mode uses `https://api.geckoterminal.com/api/v2` (same paths). No redeploy is needed; `wrangler secret put` takes effect at once. |
| `SOLANA_RPC_URL` | recommended | Mainnet JSON-RPC endpoint for `/v1/identity/:addr` (SGT + `.skr` domain). Defaults to `https://api.mainnet-beta.solana.com` locally, which blocks Cloudflare Workers egress IPs; set a Helius, QuickNode or Alchemy URL when deployed. |

Set them on the deployed Worker without echoing the value:

```sh
grep '^JUPITER_API_KEY=' .dev.vars | cut -d= -f2- | npx wrangler secret put JUPITER_API_KEY
grep '^COINGECKO_API_KEY=' .dev.vars | cut -d= -f2- | npx wrangler secret put COINGECKO_API_KEY
grep '^SOLANA_RPC_URL=' .dev.vars | cut -d= -f2- | npx wrangler secret put SOLANA_RPC_URL
# back to public mode:
npx wrangler secret delete COINGECKO_API_KEY
```

## Develop

`coingecko.com` is blocked on the dev Mac's network, so anything that touches the Pro API has to
run on Cloudflare:

```sh
npm run dev          # wrangler dev --remote (runs on Cloudflare's edge, uses deployed secrets)
npm run dev:local    # wrangler dev (local; fine for public mode: GeckoTerminal + Jupiter are reachable)
```

## Test

```sh
npm test             # vitest in the Workers runtime; all upstream fetches are stubbed from test/fixtures
npm run typecheck
../scripts/smoke.sh https://api.scouter.trade   # live check of every route
```

Tests override `JUPITER_API_KEY` with a dummy and turn caching off (`SCOUTER_CACHE=off`), so
`.dev.vars` never leaks into test output. Any unexpected outbound fetch fails the test.

## Deploy

`wrangler.jsonc` binds `api.scouter.trade` to the production Worker. Keep `workers_dev` enabled while older app builds still use it. For a separate deployment, replace the custom domain with your own or remove the `routes` entry.

```sh
npx wrangler deploy
```

The Cloudflare account email must be verified first, otherwise the deploy fails with error 10034.

## Upstream limits to remember

- **GeckoTerminal public** (no CoinGecko key): rate limited per egress IP. From the dev Mac it
  returned 429 after 5–6 quick calls and stayed blocked for over 30 s. The Worker caches upstream
  JSON with per-mode TTLs (public: prices 20 s, token 60 s, OHLCV 120 s, info 300 s; analyst: 5/30/60/120 s).
  If an upstream call errors, it serves the last good copy for up to 15 more minutes (`stale: true`,
  `x-scouter-cache: STALE`). Swap fair-price checks never use stale prices.
- **Jupiter** with the current key allows about 10 requests per window. Token search is cached
  for 120 s and per-mint metadata for 6 h. Canonical tickers still resolve from the built-in list
  when Jupiter is rate limited (`partial: true`). Swap order and execute calls are never cached.
