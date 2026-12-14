import { Hono, type Context } from "hono";
import { z } from "zod";
import { combineStatus, type CacheCtx, type CacheStatus } from "./cache";
import {
  DAILY_PAGE_LIMIT,
  DAY_SEC,
  aggregateCandles,
  availableTimeframes,
  isLongTimeframe,
  isoToSec,
  mergePages,
  periodChangePct,
  planHistoryPages,
  type LongTimeframe,
} from "./candles";
import { canonicalByMint, canonicalByTicker, normSymbol } from "./canonical";
import { ATTRIBUTION, modeOf, type AppEnv, type Env } from "./env";
import { ApiError, UpstreamError, errorBody, knownErrorResponse } from "./errors";
import { getMintExtensions } from "./extensions";
import { computeFairPrice } from "./fairPrice";
import {
  CANDLE_LIMIT,
  PINNED_POOLS,
  TF_MAP,
  hoursSince,
  parseAuthority,
  parseCandles,
  parseHolders,
  parseTopHolders,
  parseTopTraders,
  pickTopPool,
  poolFromResource,
} from "./hud";
import { rankCandidates, type JupToken } from "./resolve";
import { scouterCheck } from "./scouterCheck";
import {
  cachedSearch,
  cgTtl,
  getCgInfo,
  getCgPool,
  getCgToken,
  getDailyHistory,
  getPoolOhlcv,
  getPrices,
  getTokenMeta,
  getTopHolders,
  getTopTraders,
  jupSearch,
  toNum,
  type OhlcvSpec,
} from "./services";
import { jupGet, jupPost } from "./upstream";
import {
  EXECUTE_MAX_BODY_BYTES,
  executeBodySchema,
  mintParamSchema,
  orderQuerySchema,
  parseResolveQuery,
  pricesQuerySchema,
  resolveBatchQuerySchema,
  resolveQuerySchema,
  type ResolveQuery,
  tokenQuerySchema,
  walletParamSchema,
  walletQuerySchema,
} from "./validate";
import { redactPath, scanWallet, toWalletToken } from "./wallet";
import { IDENTITY_TTL_SEC, getWalletIdentity } from "./identity";

const app = new Hono<AppEnv>();

function cacheCtx(c: Context<AppEnv>): CacheCtx {
  let waitUntil: CacheCtx["waitUntil"];
  try {
    const ec = c.executionCtx;
    waitUntil = (p) => ec.waitUntil(p);
  } catch {
    waitUntil = undefined;
  }
  return { env: c.env, waitUntil };
}

function zodMessage(err: z.ZodError): string {
  return err.issues
    .slice(0, 3)
    .map((i) => (i.path.length ? `${i.path.join(".")}: ${i.message}` : i.message))
    .join("; ");
}

function parseOr400<T>(schema: z.ZodType<T>, input: unknown): T {
  const r = schema.safeParse(input);
  if (!r.success) throw new ApiError(400, "BAD_REQUEST", zodMessage(r.error));
  return r.data;
}

// ---------------------------------------------------------------- middleware

app.use("*", async (c, next) => {
  c.header("x-scouter-mode", modeOf(c.env));
  const rl = c.env.RATE_LIMITER;
  if (rl) {
    const ip = c.req.header("cf-connecting-ip") ?? "unknown";
    let ok = true;
    try {
      ok = (await rl.limit({ key: `ip:${ip}` })).success;
    } catch {
      ok = true; // fail open if the binding errors
    }
    if (!ok) {
      return c.json(errorBody("RATE_LIMITED", "Too many requests: limit is 60 per minute per IP"), 429, {
        "retry-after": "60",
      });
    }
  }
  await next();
});

app.onError((err, c) => {
  const known = knownErrorResponse(err);
  if (known) return c.json(known.body, known.status as 400);
  console.error(JSON.stringify({ msg: "unhandled", route: redactPath(c.req.path), name: (err as Error)?.name }));
  return c.json(errorBody("INTERNAL", "Internal error"), 500);
});

app.notFound((c) => c.json(errorBody("NOT_FOUND", "No such route"), 404));

// ---------------------------------------------------------------- routes

app.get("/v1/health", (c) => {
  parseOr400(z.object({}).strict(), c.req.query());
  return c.json({ ok: true, mode: modeOf(c.env), attribution: ATTRIBUTION, version: c.env.VERSION ?? "dev" });
});

const BAD_RESOLVE_Q = "q must be a Solana mint address or a ticker ($ optional, 1-12 letters/digits)";

/** Jupiter's search page for a parsed query. Throws on failure, unless a canonical token can still answer. */
interface ResolveFetch {
  tokens: JupToken[];
  partial: boolean;
  cacheStatus: CacheStatus;
}

async function fetchResolveTokens(ctx: CacheCtx, route: string, rq: ResolveQuery): Promise<ResolveFetch> {
  const canon = rq.kind === "ticker" ? canonicalByTicker(rq.ticker) : canonicalByMint(rq.mint);
  try {
    const r = await jupSearch(ctx, route, rq.kind === "ticker" ? rq.ticker : rq.mint);
    if (r.status === "STALE") throw new UpstreamError("jupiter", 503);
    return { tokens: r.value, partial: false, cacheStatus: r.status };
  } catch (e) {
    // Jupiter down or rate-limited: still answer canonical tickers from the built-in list.
    if (!canon) throw e;
    return { tokens: [], partial: true, cacheStatus: "MISS" };
  }
}

/** The /v1/resolve body. */
function resolveBody(f: ResolveFetch, rq: ResolveQuery, env: Env, evidence: JupToken[] = []) {
  return { ...rankCandidates(f.tokens, rq, evidence), partial: f.partial, mode: modeOf(env) };
}

function symbolToCheck(f: ResolveFetch, rq: ResolveQuery): string | null {
  if (rq.kind !== "mint") return null;
  const token = f.tokens.find((t) => t.id === rq.mint);
  const symbol = normSymbol(token?.symbol);
  if (!token || token.isVerified || canonicalByMint(rq.mint) || canonicalByTicker(symbol)) return null;
  return /^[a-z0-9]{1,12}$/.test(symbol) ? symbol : null;
}

/** Same key space as jupSearch's cache: tickers case-insensitive, mints exact. */
const resolveKey = (rq: ResolveQuery) => (rq.kind === "ticker" ? `t:${rq.ticker.toLowerCase()}` : `m:${rq.mint}`);

/** Runs fn over xs with at most `limit` in flight; results keep input order. fn must not throw. */
async function mapLimit<T, R>(xs: T[], limit: number, fn: (x: T) => Promise<R>): Promise<R[]> {
  const out = new Array<R>(xs.length);
  let next = 0;
  const worker = async () => {
    while (next < xs.length) {
      const i = next++;
      out[i] = await fn(xs[i]);
    }
  };
  await Promise.all(Array.from({ length: Math.min(limit, xs.length) }, worker));
  return out;
}

app.get("/v1/resolve", async (c) => {
  const { q } = parseOr400(resolveQuerySchema, c.req.query());
  const rq = parseResolveQuery(q);
  if (!rq) throw new ApiError(400, "BAD_REQUEST", BAD_RESOLVE_Q);
  const ctx = cacheCtx(c);
  const f = await fetchResolveTokens(ctx, "resolve", rq);
  const symbol = symbolToCheck(f, rq);
  if (symbol && !f.tokens.some((t) => t.isVerified && normSymbol(t.symbol) === symbol)) {
    // A deliberate inspection can spend one more search. Never substitute the ticker's winner.
    const match = await withTimeout(jupSearch(ctx, "resolve", symbol), 1800, null);
    const incomplete = !match || match.status === "STALE";
    c.header("x-scouter-cache", combineStatus(f.cacheStatus, match?.status ?? "MISS"));
    return c.json(resolveBody({ ...f, partial: incomplete }, rq, c.env, incomplete ? [] : match.value));
  }
  c.header("x-scouter-cache", f.cacheStatus);
  return c.json(resolveBody(f, rq, c.env));
});

/** Jupiter searches in flight at once for one batch (one search per distinct item). */
export const BATCH_CONCURRENCY = 3;

/**
 * Up to 8 /v1/resolve lookups in one request (one hit on the rate limiter). Each item is judged
 * and resolved exactly like /v1/resolve; one bad or failed item never fails the batch.
 * Privacy: items are never logged.
 */
app.get("/v1/resolve/batch", async (c) => {
  const { q: items } = parseOr400(resolveBatchQuerySchema, c.req.query());
  const ctx = cacheCtx(c);
  const parsed = items.map((raw) => (raw.length >= 1 && raw.length <= 64 ? parseResolveQuery(raw) : null));

  const unique = new Map<string, ResolveQuery>();
  for (const rq of parsed) if (rq && !unique.has(resolveKey(rq))) unique.set(resolveKey(rq), rq);
  type Outcome = { ok: true; f: ResolveFetch } | { ok: false; err: unknown };
  const keys = [...unique.keys()];
  const outcomes = await mapLimit(keys, BATCH_CONCURRENCY, async (k): Promise<Outcome> => {
    try {
      return { ok: true, f: await fetchResolveTokens(ctx, "resolve_batch", unique.get(k)!) };
    } catch (err) {
      return { ok: false, err };
    }
  });
  const byKey = new Map(keys.map((k, i) => [k, outcomes[i]]));
  const evidence = outcomes.flatMap((o) => o.ok && !o.f.partial ? o.f.tokens.filter((t) => t.isVerified === true) : []);
  const missing = new Set<string>();
  for (const [key, o] of byKey) {
    if (!o.ok) continue;
    const symbol = symbolToCheck(o.f, unique.get(key)!);
    if (symbol && !byKey.has("t:" + symbol)) missing.add(symbol);
  }
  // Automatic scans never fan out to additional upstream searches.
  const cached = await Promise.all([...missing].map((symbol) => cachedSearch(ctx, symbol)));
  for (const page of cached) if (page) evidence.push(...page.filter((t) => t.isVerified === true));

  const itemError = (err: unknown) => {
    const known = knownErrorResponse(err);
    if (known) return known.body.error;
    console.error(JSON.stringify({ msg: "unhandled", route: "/v1/resolve/batch", name: (err as Error)?.name }));
    return errorBody("INTERNAL", "Internal error").error;
  };
  const errorOf = new Map<string, ReturnType<typeof itemError>>();
  for (const [k, o] of byKey) if (!o.ok) errorOf.set(k, itemError(o.err));

  const results = items.map((raw, i) => {
    const rq = parsed[i];
    if (!rq) return { q: raw, result: null, error: errorBody("BAD_REQUEST", BAD_RESOLVE_Q).error };
    const o = byKey.get(resolveKey(rq))!;
    return o.ok
      ? { q: raw, result: resolveBody(o.f, rq, c.env, evidence), error: null }
      : { q: raw, result: null, error: errorOf.get(resolveKey(rq))! };
  });

  const statuses = outcomes.flatMap((o) => (o.ok ? [o.f.cacheStatus] : []));
  if (statuses.length) c.header("x-scouter-cache", combineStatus(...statuses));
  return c.json({ results, mode: modeOf(c.env) });
});

interface CandleResult {
  candles: number[][];
  statuses: CacheStatus[];
  /** Fresh daily candles (ascending) when already fetched by the chart request, reused for 1w/1mo change. */
  dailyPage0?: number[][];
}

const DAILY: OhlcvSpec = { timeframe: "day", aggregate: 1 };

/**
 * 1w/1mo candles, aggregated from daily ones: page 0 (no before_timestamp, the normal OHLCV TTL)
 * and, in analyst mode, the older pages it needs, all in parallel. Null when page 0 fails.
 */
async function longCandles(
  ctx: CacheCtx,
  route: string,
  pool: string,
  mint: string,
  tf: LongTimeframe,
  createdAtSec: number | null,
  nowSec: number,
): Promise<CandleResult | null> {
  const befores = planHistoryPages(tf, modeOf(ctx.env), createdAtSec, nowSec, CANDLE_LIMIT);
  const [page0, history] = await Promise.all([
    getPoolOhlcv(ctx, route, pool, DAILY, mint, DAILY_PAGE_LIMIT).catch(() => null),
    befores.length ? getDailyHistory(ctx, route, pool, mint, befores) : Promise.resolve(null),
  ]);
  if (!page0) return null;
  const page0Candles = parseCandles(page0.value);
  const daily = mergePages([page0Candles, history?.value ?? []]);
  return {
    candles: aggregateCandles(daily, tf, createdAtSec, CANDLE_LIMIT),
    statuses: history ? [page0.status, history.status] : [page0.status],
    dailyPage0: page0.status !== "STALE" ? page0Candles : undefined,
  };
}

app.get("/v1/token/:mint", async (c) => {
  const mint = parseOr400(mintParamSchema, c.req.param("mint"));
  const { tf = "1h" } = parseOr400(tokenQuerySchema, c.req.query());
  const env = c.env;
  const mode = modeOf(env);
  const ctx = cacheCtx(c);
  const route = "token";

  const tokenP = getCgToken(ctx, route, mint).catch((e) => {
    if (e instanceof UpstreamError && e.status === 404) {
      throw new ApiError(404, "NOT_FOUND", "Token not found on CoinGecko onchain (GeckoTerminal)");
    }
    throw e;
  });
  const infoP = getCgInfo(ctx, route, mint).catch(() => null);
  const pinned = PINNED_POOLS[mint];
  const pinnedP = pinned ? getCgPool(ctx, route, pinned).catch(() => null) : Promise.resolve(null);
  const metaP = getTokenMeta(ctx, route, mint);
  const holdersP = mode === "analyst" ? getTopHolders(ctx, route, mint).catch(() => null) : Promise.resolve(null);
  const tradersP = mode === "analyst" ? getTopTraders(ctx, route, mint).catch(() => null) : Promise.resolve(null);
  const extensionsP = metaP.then((m) =>
    m.isToken2022 === true ? getMintExtensions(ctx, route, mint) : null,
  );

  // Candles depend only on the pool. A slow info, holders, traders or metadata lookup can overlap them.
  const [tokRes, pinnedRes] = await Promise.all([tokenP, pinnedP]);
  const tok = (tokRes.value as any)?.data?.attributes ?? {};
  const topPool =
    (pinnedRes ? poolFromResource((pinnedRes.value as any)?.data, mint) : null) ?? pickTopPool(tokRes.value, mint);

  const nowSec = Math.floor(Date.now() / 1000);
  const createdAtSec = isoToSec(topPool?.createdAt);
  const priceUsd = toNum(tok.price_usd);
  const candlesP: Promise<CandleResult | null> = !topPool
    ? Promise.resolve(null)
    : isLongTimeframe(tf)
      ? longCandles(ctx, route, topPool.address, mint, tf, createdAtSec, nowSec)
      : tf === "1d"
        ? getPoolOhlcv(ctx, route, topPool.address, DAILY, mint, DAILY_PAGE_LIMIT).then(
            (r) => {
              const parsed = parseCandles(r.value);
              return {
                candles: parsed.slice(-CANDLE_LIMIT),
                statuses: [r.status],
                dailyPage0: r.status !== "STALE" ? parsed : undefined,
              };
            },
            () => null,
          )
        : getPoolOhlcv(ctx, route, topPool.address, TF_MAP[tf], mint, CANDLE_LIMIT).then(
            (r) => ({ candles: parseCandles(r.value), statuses: [r.status] }),
            () => null,
          );
  // Intraday timeframes fetch daily page 0 in parallel for 1w/1mo price change (sharing the same
  // cache key as 1d/1w/1mo charts), skipped when the pool is too young (< 6d) or price is missing.
  const poolHasWeek = createdAtSec === null || nowSec - createdAtSec >= 6 * DAY_SEC;
  const needsDailyChange =
    topPool !== null &&
    tf !== "1d" &&
    !isLongTimeframe(tf) &&
    poolHasWeek &&
    priceUsd !== null &&
    priceUsd > 0;
  const dailyChangeP = needsDailyChange
    ? getPoolOhlcv(ctx, route, topPool.address, DAILY, mint, DAILY_PAGE_LIMIT).catch(() => null)
    : Promise.resolve(null);
  // Pool price changes describe the pool's base token; when our token is the quote side
  // (typical for SOL/USDC), fall back to simple token_price for h24 and leave m5/h1/h6 null.
  const priceP =
    topPool && topPool.tokenIsBase ? Promise.resolve(null) : getPrices(ctx, route, [mint]).catch(() => null);
  const [ohlcvRes, dailyChangeRes, priceRes, infoRes, meta, topRes, tradersRes, extensions] = await Promise.all([
    candlesP,
    dailyChangeP,
    priceP,
    infoP,
    metaP,
    holdersP,
    tradersP,
    extensionsP,
  ]);
  const info = (infoRes?.value as any)?.data?.attributes ?? {};
  const dailyForChange =
    ohlcvRes?.dailyPage0 ??
    (dailyChangeRes && dailyChangeRes.status !== "STALE" ? parseCandles(dailyChangeRes.value) : []);
  const w1 = periodChangePct(dailyForChange, priceUsd, 7, nowSec, createdAtSec);
  const mo1 = periodChangePct(dailyForChange, priceUsd, 30, nowSec, createdAtSec);

  const change = topPool?.tokenIsBase
    ? { ...topPool.priceChange, w1, mo1 }
    : { m5: null, h1: null, h6: null, h24: priceRes?.value[mint]?.change24h ?? null, w1, mo1 };

  const holders = parseHolders(infoRes?.value);
  const mintAuthority = parseAuthority(info.mint_authority);
  const freezeAuthority = parseAuthority(info.freeze_authority);
  const gtScore = toNum(info.gt_score);
  const isCanonical = canonicalByMint(mint) !== undefined;
  const liquidityUsd = topPool?.reserveUsd ?? null;
  const poolRefs = (tokRes.value as any)?.data?.relationships?.top_pools?.data;
  const poolUnavailable = !topPool && (!Array.isArray(poolRefs) || poolRefs.length > 0 || !!pinned);
  const poolAgeHours = hoursSince(topPool?.createdAt ?? null);
  const txns24h = topPool?.txns24h ?? null;

  const cacheStatus = combineStatus(
    ...[tokRes, infoRes, priceRes, topRes, tradersRes, pinnedRes].filter(Boolean).map((r) => r!.status),
    ...(ohlcvRes?.statuses ?? []),
  );
  c.header("x-scouter-cache", cacheStatus);

  return c.json({
    mint,
    symbol: typeof tok.symbol === "string" ? tok.symbol : null,
    name: typeof tok.name === "string" ? tok.name : null,
    image: typeof tok.image_url === "string" && tok.image_url !== "missing.png" ? tok.image_url : null,
    decimals: toNum(tok.decimals),
    coingeckoCoinId: typeof tok.coingecko_coin_id === "string" ? tok.coingecko_coin_id : null,
    priceUsd,
    change,
    volume24hUsd: toNum(tok.volume_usd?.h24),
    liquidityUsd,
    poolUnavailable,
    fdvUsd: toNum(tok.fdv_usd),
    marketCapUsd: toNum(tok.market_cap_usd),
    gtScore,
    mintAuthority,
    freezeAuthority,
    isToken2022: meta.isToken2022,
    extensions,
    txns24h,
    holders: { count: holders.count, top10Pct: holders.top10Pct, distribution: holders.distribution },
    topPool: topPool
      ? { address: topPool.address, dex: topPool.dex, name: topPool.name, createdAt: topPool.createdAt }
      : null,
    timeframe: tf,
    // tf codes to offer, in display order; 1w/1mo only with enough top-pool history
    timeframes: availableTimeframes(mode, createdAtSec, nowSec),
    candles: ohlcvRes?.candles ?? [],
    topHolders: mode === "analyst" && topRes ? parseTopHolders(topRes.value) : null,
    topTraders: mode === "analyst" && tradersRes ? parseTopTraders(tradersRes.value) : null,
    isCanonical,
    isVerified: meta.isVerified,
    scouterCheck: scouterCheck({
      poolUnavailable,
      isCanonical,
      isVerified: meta.isVerified,
      mintAuthority,
      freezeAuthority,
      liquidityUsd,
      hasPool: topPool !== null,
      top10Pct: holders.top10Pct,
      holderCount: holders.count,
      gtScore,
      poolAgeHours,
      infoAvailable: infoRes !== null,
      extensions,
      txns24h,
    }),
    stale: cacheStatus === "STALE",
    mode,
    attribution: ATTRIBUTION,
  });
});

app.get("/v1/prices", async (c) => {
  const { mints } = parseOr400(pricesQuerySchema, c.req.query());
  const r = await getPrices(cacheCtx(c), "prices", mints);
  c.header("x-scouter-cache", r.status);
  const prices: Record<string, { usd: number | null; change24h: number | null }> = {};
  for (const m of mints) prices[m] = r.value[m] ?? { usd: null, change24h: null };
  return c.json({ prices, stale: r.status === "STALE", mode: modeOf(c.env), attribution: ATTRIBUTION });
});

/**
 * "Your bag": the wallet's Solana holdings + P&L (CoinGecko onchain wallet endpoints, Analyst+).
 * Privacy: the address is never logged, echoed in the body or put in an error message.
 */
app.get("/v1/wallet/:addr", async (c) => {
  const addr = parseOr400(walletParamSchema, c.req.param("addr"));
  const { mints } = parseOr400(walletQuerySchema, c.req.query());
  const mode = modeOf(c.env);
  const okCacheControl = `private, max-age=${cgTtl(c.env).wallet}`; // success only; errors stay uncached

  if (mode !== "analyst") {
    c.header("cache-control", okCacheControl);
    // Wallet endpoints are Analyst+ only; GeckoTerminal's public API has none. The app hides the row.
    return c.json({
      available: false,
      tokens: [],
      totalValueUsd: null,
      totalHoldings: null,
      truncated: false,
      pnlAvailable: false,
      asOf: null,
      stale: false,
      mode,
      attribution: ATTRIBUTION,
    });
  }

  const ctx = cacheCtx(c);
  const want = mints ? new Set(mints) : null;
  const scan = await scanWallet(ctx, "wallet", addr, want);
  const held = want ? scan.holdings.filter((h) => want.has(h.mint)) : scan.holdings;

  // Balances carry no logo. For a filtered request (the HUD's one token), reuse the cached
  // /v1/token lookup; it never fails the response.
  const images = new Map<string, string | null>();
  if (want) {
    await Promise.all(
      held.map(async (h) => {
        const r = await withTimeout(getCgToken(ctx, "wallet", h.mint), 2500, null);
        const img = (r?.value as any)?.data?.attributes?.image_url;
        images.set(h.mint, typeof img === "string" && img !== "missing.png" ? img : null);
      }),
    );
  }

  const cacheStatus = combineStatus(...scan.statuses);
  c.header("x-scouter-cache", cacheStatus);
  c.header("cache-control", cacheStatus === "STALE" ? "no-store" : okCacheControl);
  return c.json({
    available: true,
    tokens: held.map((h) => toWalletToken(h, scan.stats?.[h.mint], images.get(h.mint) ?? null)),
    totalValueUsd: scan.first.totalValueUsd,
    totalHoldings: scan.first.totalHoldings,
    truncated: scan.truncated,
    pnlAvailable: scan.stats !== null,
    asOf: scan.first.asOf ?? new Date(scan.first.fetchedAt).toISOString(),
    stale: cacheStatus === "STALE",
    mode,
    attribution: ATTRIBUTION,
  });
});

/**
 * Seeker identity: Seeker Genesis Token (Token-2022 SGT) + primary `.skr` domain.
 * Privacy: the address is never logged, echoed in the body or put in an error message.
 */
app.get("/v1/identity/:addr", async (c) => {
  const addr = parseOr400(walletParamSchema, c.req.param("addr"));
  parseOr400(z.object({}).strict(), c.req.query());
  const r = await getWalletIdentity(cacheCtx(c), "identity", addr);
  c.header("x-scouter-cache", r.status);
  c.header("cache-control", r.partial || r.status === "STALE" ? "no-store" : `private, max-age=${IDENTITY_TTL_SEC}`);
  return c.json({
    hasSgt: r.value.hasSgt,
    skrDomain: r.value.skrDomain,
    partial: r.partial,
    stale: r.status === "STALE",
    mode: modeOf(c.env),
  });
});

/** Decimals without spending Jupiter quota: canonical table, then cached CG token. */
async function decimalsOf(ctx: CacheCtx, mint: string): Promise<number | null> {
  const canon = canonicalByMint(mint);
  if (canon) return canon.decimals;
  try {
    const r = await getCgToken(ctx, "swap_order", mint);
    if (r.status === "STALE") return null;
    return toNum((r.value as any)?.data?.attributes?.decimals);
  } catch {
    return null;
  }
}

function withTimeout<T>(p: Promise<T>, ms: number, fallback: T): Promise<T> {
  return new Promise<T>((resolve) => {
    const timer = setTimeout(() => resolve(fallback), ms);
    const done = (value: T) => {
      clearTimeout(timer);
      resolve(value);
    };
    p.then(done, () => done(fallback));
  });
}

app.get("/v1/swap/order", async (c) => {
  const q = parseOr400(orderQuerySchema, c.req.query());
  const ctx = cacheCtx(c);
  c.header("cache-control", "no-store");

  const query: Record<string, string> = { inputMint: q.inputMint, outputMint: q.outputMint, amount: q.amount };
  if (q.taker) query.taker = q.taker;

  const orderP = jupGet(c.env, "swap_order", "/swap/v2/order", query);
  // Fair-price inputs run in parallel and can never fail the order.
  const fairInputsP = withTimeout(
    Promise.all([
      getPrices(ctx, "swap_order", [q.inputMint, q.outputMint]),
      decimalsOf(ctx, q.inputMint),
      decimalsOf(ctx, q.outputMint),
    ]),
    3000,
    null,
  );
  const order = await orderP;

  if (order.status !== 200 || typeof order.body !== "object" || order.body === null || Array.isArray(order.body)) {
    const msg = (order.body as any)?.error ?? (order.body as any)?.message ?? `Jupiter returned ${order.status}`;
    throw new ApiError(400, "UPSTREAM_JUPITER_REJECTED", String(msg).slice(0, 300), order.body);
  }
  const body = order.body as Record<string, unknown>;

  const fairInputs = await fairInputsP;
  let fairPrice = null;
  // Stale (stale-if-error) prices must not be compared with a live quote.
  if (fairInputs && fairInputs[0].status !== "STALE") {
    const [prices, inDec, outDec] = fairInputs;
    const fp = computeFairPrice({
      inAmount: body.inAmount,
      outAmount: body.outAmount,
      inDecimals: inDec,
      outDecimals: outDec,
      cgInputUsd: prices.value[q.inputMint]?.usd ?? null,
      cgOutputUsd: prices.value[q.outputMint]?.usd ?? null,
    });
    if (fp) fairPrice = { ...fp, mode: modeOf(c.env), attribution: ATTRIBUTION };
  }
  // Jupiter's JSON stays at top level, unchanged (incl. its own `mode` field). We only add fairPrice.
  return c.json({ ...body, fairPrice });
});

/** Enforce the byte limit before buffering the request, including bodies without Content-Length. */
async function executeText(request: Request): Promise<string> {
  const reader = request.body?.getReader();
  if (!reader) return "";
  const bytes = new Uint8Array(EXECUTE_MAX_BODY_BYTES);
  let used = 0;
  try {
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      if (used + value.byteLength > bytes.length) {
        void reader.cancel().catch(() => {});
        throw new ApiError(413, "PAYLOAD_TOO_LARGE", "Body too large");
      }
      bytes.set(value, used);
      used += value.byteLength;
    }
  } finally {
    reader.releaseLock();
  }
  return new TextDecoder().decode(bytes.subarray(0, used));
}

app.post("/v1/swap/execute", async (c) => {
  c.header("cache-control", "no-store");
  parseOr400(z.object({}).strict(), c.req.query());
  const len = Number(c.req.header("content-length") ?? "0");
  if (len > EXECUTE_MAX_BODY_BYTES) throw new ApiError(413, "PAYLOAD_TOO_LARGE", "Body too large");
  const text = await executeText(c.req.raw);
  let json: unknown;
  try {
    json = JSON.parse(text);
  } catch {
    throw new ApiError(400, "BAD_REQUEST", "Body must be JSON {signedTransaction, requestId}");
  }
  const body = parseOr400(executeBodySchema, json);
  const r = await jupPost(c.env, "swap_execute", "/swap/v2/execute", {
    signedTransaction: body.signedTransaction,
    requestId: body.requestId,
  });
  if (r.status !== 200) {
    const msg = (r.body as any)?.error ?? (r.body as any)?.message ?? `Jupiter returned ${r.status}`;
    throw new ApiError(400, "UPSTREAM_JUPITER_REJECTED", String(msg).slice(0, 300), r.body);
  }
  return c.json(r.body as Record<string, unknown>);
});

export default app;
export { app };
