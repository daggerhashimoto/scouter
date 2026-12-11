import { cached, type CacheCtx, type CacheStatus } from "./cache";
import { DAILY_PAGE_LIMIT, mergePages } from "./candles";
import { canonicalByMint } from "./canonical";
import { modeOf, type Env } from "./env";
import { parseCandles } from "./hud";
import type { JupToken } from "./resolve";
import { cgGet, jupGet } from "./upstream";
import { UpstreamError } from "./errors";

/** Cached upstream reads. Every key is prefixed with the mode when CoinGecko data is involved. */

/**
 * TTLs in seconds. CoinGecko TTLs depend on mode: GeckoTerminal's public tier starts
 * returning 429 after a handful of calls, so public mode caches longer.
 */
const CG_TTL = {
  analyst: { prices: 5, cgToken: 30, cgInfo: 120, ohlcv: 60, wallet: 30 },
  public: { prices: 20, cgToken: 60, cgInfo: 300, ohlcv: 120, wallet: 60 },
} as const;

export const TTL = {
  /** Daily OHLCV pages before today's: closed days don't change. */
  ohlcvHistory: 12 * 3600,
  topHolders: 120,
  jupSearch: 120,
  tokenMeta: 6 * 3600,
} as const;

export function cgTtl(env: Env) {
  return CG_TTL[modeOf(env)];
}

export interface PriceEntry {
  usd: number | null;
  change24h: number | null;
}

function toNum(v: unknown): number | null {
  if (typeof v === "number") return Number.isFinite(v) ? v : null;
  if (typeof v === "string" && v.trim() !== "") {
    const n = Number(v);
    return Number.isFinite(n) ? n : null;
  }
  return null;
}
export { toNum };

/** Parse simple/networks/solana/token_price into {mint: {usd, change24h}}. */
export function parseTokenPrices(raw: unknown, mints: string[]): Record<string, PriceEntry> {
  const attrs = (raw as any)?.data?.attributes ?? {};
  const prices = attrs.token_prices ?? {};
  const changes = attrs.h24_price_change_percentage ?? {};
  // Upstream may echo addresses in a different case; match case-insensitively as a fallback.
  const lower = (o: Record<string, unknown>) =>
    Object.fromEntries(Object.entries(o ?? {}).map(([k, v]) => [k.toLowerCase(), v]));
  const pl = lower(prices);
  const cl = lower(changes);
  const out: Record<string, PriceEntry> = {};
  for (const m of mints) {
    out[m] = {
      usd: toNum(prices[m] ?? pl[m.toLowerCase()]),
      change24h: toNum(changes[m] ?? cl[m.toLowerCase()]),
    };
  }
  return out;
}

export async function getPrices(
  ctx: CacheCtx,
  route: string,
  mints: string[],
): Promise<{ value: Record<string, PriceEntry>; status: CacheStatus }> {
  const sorted = [...new Set(mints)].sort();
  return cached(ctx, `${modeOf(ctx.env)}:prices:${sorted.join(",")}`, cgTtl(ctx.env).prices, async () => {
    const raw = await cgGet(ctx.env, route, `/simple/networks/solana/token_price/${sorted.join(",")}`, {
      include_24hr_price_change: "true",
    });
    return parseTokenPrices(raw, sorted);
  });
}

export function getCgToken(ctx: CacheCtx, route: string, mint: string) {
  return cached(ctx, `${modeOf(ctx.env)}:token:${mint}`, cgTtl(ctx.env).cgToken, () =>
    cgGet(ctx.env, route, `/networks/solana/tokens/${mint}`, { include: "top_pools" }),
  );
}

export function getCgPool(ctx: CacheCtx, route: string, pool: string) {
  return cached(ctx, `${modeOf(ctx.env)}:pool:${pool}`, cgTtl(ctx.env).cgToken, () =>
    cgGet(ctx.env, route, `/networks/solana/pools/${pool}`),
  );
}

export function getCgInfo(ctx: CacheCtx, route: string, mint: string) {
  return cached(ctx, `${modeOf(ctx.env)}:info:${mint}`, cgTtl(ctx.env).cgInfo, () =>
    cgGet(ctx.env, route, `/networks/solana/tokens/${mint}/info`),
  );
}

export interface OhlcvSpec {
  timeframe: "minute" | "hour" | "day";
  aggregate: number;
}

export function getPoolOhlcv(ctx: CacheCtx, route: string, pool: string, spec: OhlcvSpec, mint: string, limit = 60) {
  return cached(
    ctx,
    `${modeOf(ctx.env)}:ohlcv:${pool}:${spec.timeframe}:${spec.aggregate}:${mint}:${limit}`,
    cgTtl(ctx.env).ohlcv,
    () =>
      cgGet(ctx.env, route, `/networks/solana/pools/${pool}/ohlcv/${spec.timeframe}`, {
        aggregate: String(spec.aggregate),
        limit: String(limit),
        currency: "usd",
        token: mint,
      }),
  );
}

/**
 * Analyst-only. Daily candles of the pages before page 0 (one per before_timestamp, newest first),
 * fetched in parallel and merged ascending. They are cached as one long-lived entry, because every
 * Cache API call counts toward the Worker's 50-subrequest cap: one entry per page would put a cold
 * 1mo near it. If a page fails, only the pages newer than it are returned and nothing is cached.
 */
export async function getDailyHistory(
  ctx: CacheCtx,
  route: string,
  pool: string,
  mint: string,
  befores: number[],
): Promise<{ value: number[][]; status: CacheStatus }> {
  const key = `${modeOf(ctx.env)}:ohlcv_days:${pool}:${mint}:${befores[0]}:${befores.length}`;
  let partial: number[][] = [];
  try {
    return await cached(ctx, key, TTL.ohlcvHistory, async () => {
      const pages = await Promise.all(
        befores.map((before) =>
          cgGet(ctx.env, route, `/networks/solana/pools/${pool}/ohlcv/day`, {
            aggregate: "1",
            limit: String(DAILY_PAGE_LIMIT),
            currency: "usd",
            token: mint,
            before_timestamp: String(before),
          }).then(parseCandles, () => null),
        ),
      );
      const merged = mergePages(pages);
      if (pages.includes(null)) {
        partial = merged;
        throw new Error("ohlcv history page failed");
      }
      return merged;
    });
  } catch {
    return { value: partial, status: "MISS" };
  }
}

/** Analyst-only. Caller must check mode first. */
export function getTopHolders(ctx: CacheCtx, route: string, mint: string) {
  return cached(ctx, `analyst:top_holders:${mint}`, TTL.topHolders, () =>
    cgGet(ctx.env, route, `/networks/solana/tokens/${mint}/top_holders`),
  );
}

/** Jupiter tokens/v2/search. Cached because the Jupiter key allows ~10 requests per window. */
export function jupSearch(ctx: CacheCtx, route: string, query: string) {
  return cached(ctx, `jup:search:${query.toLowerCase()}`, TTL.jupSearch, async () => {
    const r = await jupGet(ctx.env, route, "/tokens/v2/search", { query });
    if (r.status !== 200 || !Array.isArray(r.body)) throw new UpstreamError("jupiter", r.status, r.body);
    return r.body as JupToken[];
  });
}

export interface TokenMeta {
  decimals: number | null;
  isVerified: boolean | null; // null = unknown (Jupiter unavailable)
  symbol: string | null;
}

/**
 * Decimals + Jupiter verification for a mint. Canonical table first (no network),
 * then a long-lived cache of Jupiter search-by-mint. Never throws.
 */
export async function getTokenMeta(ctx: CacheCtx, route: string, mint: string): Promise<TokenMeta> {
  const canon = canonicalByMint(mint);
  if (canon) return { decimals: canon.decimals, isVerified: true, symbol: canon.symbol };
  try {
    const { value } = await cached(ctx, `jup:meta:${mint}`, TTL.tokenMeta, async () => {
      const { value: list } = await jupSearch(ctx, route, mint);
      const t = list.find((x) => x.id === mint);
      return {
        decimals: typeof t?.decimals === "number" ? t.decimals : null,
        isVerified: t ? t.isVerified === true : false,
        symbol: t?.symbol ?? null,
      } satisfies TokenMeta;
    });
    return value;
  } catch {
    return { decimals: null, isVerified: null, symbol: null };
  }
}
