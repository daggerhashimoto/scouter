# scouter-api (Cloudflare Worker)

API proxy for the Scouter Android app. It holds every API key (the APK holds none) and exposes a
small set of fixed, validated routes over CoinGecko onchain data (GeckoTerminal in public mode),
Jupiter Tokens V2, Jupiter Swap V2 and Solana RPC for Seeker identity. See the [route contract](./API.md).

The Android app uses [the hosted Worker](https://api.scouter.trade/v1/health) by default. No local keys are needed to try it. Follow the steps below to run your own Worker.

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
| `COINGECKO_API_KEY` | no | When set (non-empty), the Worker switches to **analyst** mode: base URL `https://pro-api.coingecko.com/api/v3/onchain` with header `x-cg-pro-api-key`, and `topHolders` and `topTraders` (Smart Money) are filled. When unset, **public** mode uses `https://api.geckoterminal.com/api/v2` (same paths). No redeploy is needed; `wrangler secret put` takes effect at once. |
| `SOLANA_RPC_URL` | recommended | Mainnet JSON-RPC endpoint for `/v1/identity/:addr` (SGT + `.skr` domain). Defaults to `https://api.mainnet-beta.solana.com` locally, which blocks Cloudflare Workers egress IPs; set a Helius, QuickNode or Alchemy URL when deployed. |

For a separate deployment, change the Worker name and remove or replace the custom domain in `wrangler.jsonc` first. Set each secret you use in the Cloudflare CLI prompt.

```sh
npx wrangler secret put JUPITER_API_KEY
npx wrangler secret put COINGECKO_API_KEY   # optional
npx wrangler secret put SOLANA_RPC_URL      # recommended
```

## Develop

Use local development with your own `.dev.vars`. If your network restricts access to an upstream provider, use a remote development Worker with its own secrets.

```sh
npm run dev:local    # wrangler dev
npm run dev          # wrangler dev --remote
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

- **GeckoTerminal public** limits requests by egress IP. The Worker caches upstream
  JSON with per-mode TTLs (public: prices 20 s, token 60 s, OHLCV 120 s, info 300 s; analyst: 5/30/60/120 s).
  If an upstream call errors, it serves the last good copy for up to 15 more minutes (`stale: true`,
  `x-scouter-cache: STALE`). Swap fair-price checks never use stale prices.
- **Jupiter** limits depend on the API plan. Token search is cached
  for 120 s and per-mint metadata for 6 h. Canonical tickers still resolve from the built-in list
  when Jupiter is rate limited (`partial: true`). Swap order and execute calls are never cached.
