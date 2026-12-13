import { toNum, type OhlcvSpec } from "./services";
import type { LongTimeframe } from "./candles";
import type { Timeframe } from "./validate";

/**
 * Timeframe → GeckoTerminal OHLCV timeframe + aggregate (GT allows minute 1/5/15, hour 1/4/12, day 1).
 * 1w and 1mo have no upstream aggregate; they are built from daily candles (candles.ts).
 */
export const TF_MAP: Record<Exclude<Timeframe, LongTimeframe>, OhlcvSpec> = {
  "5m": { timeframe: "minute", aggregate: 5 },
  "15m": { timeframe: "minute", aggregate: 15 },
  "1h": { timeframe: "hour", aggregate: 1 },
  "4h": { timeframe: "hour", aggregate: 4 },
  "1d": { timeframe: "day", aggregate: 1 },
};

export const CANDLE_LIMIT = 60;

/** Quote assets that make a pool "major" for top-pool selection: SOL, USDC, USDT. */
export const MAJOR_QUOTES = new Set([
  "So11111111111111111111111111111111111111112",
  "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v",
  "Es9vMFrzaCERmJfrF4H2FYD4KCoNkY11McCe8BenwNYB",
]);

export interface TopPoolTxns {
  buys: number;
  sells: number;
  buyers: number | null;
  sellers: number | null;
  uniqueTraders: number | null;
}

export interface TopPool {
  address: string;
  dex: string | null;
  name: string | null;
  createdAt: string | null;
  reserveUsd: number | null;
  /** true when the token is the pool's base token (then pool price changes & txns apply to it) */
  tokenIsBase: boolean;
  priceChange: { m5: number | null; h1: number | null; h6: number | null; h24: number | null };
  txns24h: TopPoolTxns | null;
}

/** Strip the "solana_" prefix GT puts on relationship ids. */
function idOf(rel: unknown): string | null {
  const id = (rel as any)?.data?.id;
  if (typeof id !== "string") return null;
  return id.startsWith("solana_") ? id.slice("solana_".length) : id;
}

/**
 * Pick the top pool from tokens/{mint}?include=top_pools. Order follows GT's
 * relationships.top_pools order; prefer the first pool where the token is the base.
 */
export function pickTopPool(tokenRaw: unknown, mint: string): TopPool | null {
  const refs = (tokenRaw as any)?.data?.relationships?.top_pools?.data;
  const order: string[] = (Array.isArray(refs) ? refs : [])
    .map((d: any) => d?.id)
    .filter((x: unknown) => typeof x === "string");
  const included: any[] = Array.isArray((tokenRaw as any)?.included) ? (tokenRaw as any).included : [];
  const pools = included.filter((x) => x?.type === "pool");
  const byId = new Map(pools.map((p) => [p.id, p]));
  const ordered = order.length ? order.map((id) => byId.get(id)).filter(Boolean) : pools;
  if (!ordered.length) return null;
  // Prefer pools against a major quote (SOL/USDC/USDT): GT's top list can contain freshly
  // created junk pools with inflated reserves (seen live: "MONERO / SOL" as SOL's #1 pool).
  // Within those, prefer the pool where our token is the base (price changes then apply to it).
  const isBase = (x: any) => idOf(x?.relationships?.base_token) === mint;
  const other = (x: any) => (isBase(x) ? idOf(x?.relationships?.quote_token) : idOf(x?.relationships?.base_token));
  const major = ordered.filter((x: any) => {
    const o = other(x);
    return o !== null && o !== mint && MAJOR_QUOTES.has(o);
  });
  const p =
    major.find(isBase) ?? major[0] ?? ordered.find(isBase) ?? ordered[0];
  return poolFromResource(p, mint);
}

/**
 * Pools pinned for tokens whose GT top-pool list is dominated by junk pools with fake reserves
 * (seen live on 2026-12-10: SOL's top 3 were all "MONERO / SOL" with $0.9-1.9B "reserves";
 * USDC's top 3 claimed $0.9-5.9B). Orca SOL/USDC whirlpool, checked on GeckoTerminal.
 */
export const PINNED_POOLS: Record<string, string> = {
  So11111111111111111111111111111111111111112: "Czfq3xZZDmsdGdUyrNLtRhGc47cXcZtLG4crryfu44zE",
  EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v: "Czfq3xZZDmsdGdUyrNLtRhGc47cXcZtLG4crryfu44zE",
};

/** Build a TopPool from a GT JSON:API pool resource ({id, attributes, relationships}). */
export function poolFromResource(p: any, mint: string): TopPool | null {
  if (!p || typeof p !== "object") return null;
  const a = p.attributes ?? {};
  const tokenIsBase = idOf(p.relationships?.base_token) === mint;
  const pc = a.price_change_percentage ?? {};
  const t24 = a.transactions?.h24;
  const buys = toNum(t24?.buys);
  const sells = toNum(t24?.sells);
  const txns24h: TopPoolTxns | null =
    tokenIsBase && buys !== null && sells !== null && buys >= 0 && sells >= 0
      ? {
          buys: Math.round(buys),
          sells: Math.round(sells),
          buyers: toNum(t24?.buyers),
          sellers: toNum(t24?.sellers),
          uniqueTraders: toNum(t24?.unique_traders),
        }
      : null;
  return {
    address: typeof a.address === "string" ? a.address : String(p.id ?? "").replace(/^solana_/, ""),
    dex: idOf(p.relationships?.dex),
    name: typeof a.name === "string" ? a.name : null,
    createdAt: typeof a.pool_created_at === "string" ? a.pool_created_at : null,
    reserveUsd: toNum(a.reserve_in_usd),
    tokenIsBase,
    priceChange: {
      m5: toNum(pc.m5),
      h1: toNum(pc.h1),
      h6: toNum(pc.h6),
      h24: toNum(pc.h24),
    },
    txns24h,
  };
}

/** GT/CG authority fields come as "yes"/"no" strings; also accept booleans, null and raw addresses. */
export function parseAuthority(v: unknown): boolean | null {
  if (v === true || v === false) return v;
  if (v === null || v === undefined) return null;
  if (typeof v === "string") {
    const s = v.trim().toLowerCase();
    if (s === "yes" || s === "true") return true;
    if (s === "no" || s === "false" || s === "none" || s === "") return false;
    if (s === "unknown") return null;
    if (s.length >= 32) return true; // an authority address
  }
  return null;
}

export interface Holders {
  count: number | null;
  top10Pct: number | null;
  distribution: Record<string, number> | null;
  lastUpdated: string | null;
}

export function parseHolders(infoRaw: unknown): Holders {
  const h = (infoRaw as any)?.data?.attributes?.holders;
  if (!h || typeof h !== "object") return { count: null, top10Pct: null, distribution: null, lastUpdated: null };
  const dp = h.distribution_percentage;
  let distribution: Record<string, number> | null = null;
  if (dp && typeof dp === "object") {
    distribution = {};
    for (const [k, v] of Object.entries(dp)) {
      const n = toNum(v);
      if (n !== null) distribution[k] = n;
    }
  }
  return {
    count: toNum(h.count),
    top10Pct: distribution?.top_10 ?? null,
    distribution,
    lastUpdated: typeof h.last_updated === "string" ? h.last_updated : null,
  };
}

/** OHLCV list → ascending [[t,o,h,l,c,v]] with numeric values. */
export function parseCandles(ohlcvRaw: unknown): number[][] {
  const list = (ohlcvRaw as any)?.data?.attributes?.ohlcv_list;
  if (!Array.isArray(list)) return [];
  return list
    .filter((r: unknown) => Array.isArray(r) && r.length >= 6)
    .map((r: unknown[]) => r.slice(0, 6).map(toNum))
    .filter((r: Array<number | null>): r is number[] => r.every((x) => x !== null && x >= 0))
    .sort((a: number[], b: number[]) => a[0] - b[0]);
}

export interface TopHolder {
  rank: number | null;
  address: string;
  label: string | null;
  amount: number | null;
  percentage: number | null;
  valueUsd: number | null;
}

/**
 * Analyst-only top_holders. Shape not verifiable from this network; parsed defensively from
 * data.attributes.holders[] (fields rank/address/label/amount/percentage/value).
 */
export function parseTopHolders(raw: unknown): TopHolder[] | null {
  const arr = (raw as any)?.data?.attributes?.holders;
  if (!Array.isArray(arr)) return null;
  return arr
    .filter((h: any) => h && typeof h.address === "string")
    .map((h: any) => ({
      rank: toNum(h.rank),
      address: h.address,
      label: typeof h.label === "string" ? h.label : null,
      amount: toNum(h.amount),
      percentage: toNum(h.percentage),
      valueUsd: toNum(h.value ?? h.value_usd),
    }));
}

export interface TopTrader {
  address: string;
  label: string | null;
  realizedPnlUsd: number | null;
  unrealizedPnlUsd: number | null;
  totalBuyUsd: number | null;
  totalSellUsd: number | null;
  buyCount: number | null;
  sellCount: number | null;
}

/** Analyst-only top_traders: up to 5 top realized-P&L wallets for this token. */
export function parseTopTraders(raw: unknown): TopTrader[] | null {
  const arr = (raw as any)?.data?.attributes?.traders;
  if (!Array.isArray(arr)) return null;
  return arr
    .filter((t: any) => t && typeof t.address === "string")
    .slice(0, 5)
    .map((t: any) => {
      const labelRaw = typeof t.label === "string" && t.label.trim() !== ""
        ? t.label.trim()
        : typeof t.name === "string" && t.name.trim() !== ""
          ? t.name.trim()
          : null;
      return {
        address: t.address,
        label: labelRaw,
        realizedPnlUsd: toNum(t.realized_pnl_usd),
        unrealizedPnlUsd: toNum(t.unrealized_pnl_usd),
        totalBuyUsd: toNum(t.total_buy_usd),
        totalSellUsd: toNum(t.total_sell_usd),
        buyCount: toNum(t.total_buy_count),
        sellCount: toNum(t.total_sell_count),
      };
    });
}

export function hoursSince(iso: string | null, now = Date.now()): number | null {
  if (!iso) return null;
  const t = Date.parse(iso);
  if (!Number.isFinite(t)) return null;
  return (now - t) / 3_600_000;
}
