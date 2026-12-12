import { cached, type CacheCtx, type CacheStatus } from "./cache";
import { cgTtl, toNum } from "./services";
import { cgGet, UPSTREAM_TIMEOUT_MS } from "./upstream";

/**
 * Parsing for CoinGecko onchain wallet endpoints (Analyst+):
 *   GET /onchain/wallets/{addr}/balances?networks=solana   (≤100 rows/page, value_usd desc, null prices last)
 *   GET /onchain/wallets/{addr}/pnl?networks=solana        (≤300 token_stats/page)
 * Shapes verified live on 2026-12-10 (UTC); see test/fixtures/cg_wallet_*.json.
 */

/** Balances report native SOL under the system program id; everything else in Scouter uses the wSOL mint. */
export const NATIVE_SOL = "11111111111111111111111111111111";
export const WSOL_MINT = "So11111111111111111111111111111111111111112";

export const BAL_PER_PAGE = 100;
export const PNL_PER_PAGE = 300;
/** Pages scanned at most when a requested mint is not on the first page. */
export const MAX_BAL_PAGES = 3;
export const MAX_PNL_PAGES = 2;

export interface Holding {
  mint: string;
  symbol: string | null;
  name: string | null;
  decimals: number | null;
  amount: number | null; // UI units
  priceUsd: number | null;
  valueUsd: number | null;
  change24h: number | null;
}

export interface BalancesPage {
  holdings: Holding[];
  rows: number; // raw rows on this page (before merging native + wSOL)
  totalValueUsd: number | null;
  totalHoldings: number | null;
  asOf: string | null; // upstream networks[solana].last_updated_at
  fetchedAt: number; // ms, when the Worker fetched it
}

export interface PnlStat {
  realizedUsd: number | null;
  avgBuyPriceUsd: number | null;
}

export interface PnlPage {
  stats: Record<string, PnlStat>; // by mint
  rows: number;
}

const str = (v: unknown): string | null => (typeof v === "string" && v !== "" ? v : null);
const normMint = (a: string): string => (a === NATIVE_SOL ? WSOL_MINT : a);

/** UI amount from `balance`, else from `balance_raw` / 10^decimals (docs: balance may be null). */
function uiAmount(b: any): number | null {
  const direct = toNum(b?.balance);
  if (direct !== null) return direct;
  const dec = toNum(b?.decimals);
  if (typeof b?.balance_raw !== "string" || !/^\d+$/.test(b.balance_raw) || dec === null || dec < 0) return null;
  const n = Number(b.balance_raw) / 10 ** dec;
  return Number.isFinite(n) ? n : null;
}

const addOrNull = (a: number | null, b: number | null): number | null =>
  a === null && b === null ? null : (a ?? 0) + (b ?? 0);

/** Adds `h` into `byMint`; a second row for the same mint (native SOL + a wSOL account) is summed. */
function mergeHolding(byMint: Map<string, Holding>, h: Holding, preferMeta: boolean): void {
  const prev = byMint.get(h.mint);
  if (!prev) {
    byMint.set(h.mint, { ...h });
    return;
  }
  prev.amount = addOrNull(prev.amount, h.amount);
  prev.valueUsd = addOrNull(prev.valueUsd, h.valueUsd);
  prev.priceUsd ??= h.priceUsd;
  prev.change24h ??= h.change24h;
  prev.decimals ??= h.decimals;
  if (preferMeta) {
    prev.symbol = h.symbol ?? prev.symbol;
    prev.name = h.name ?? prev.name;
  }
}

export function mergeHoldings(lists: Holding[][]): Holding[] {
  const byMint = new Map<string, Holding>();
  for (const l of lists) for (const h of l) mergeHolding(byMint, h, false);
  return [...byMint.values()];
}

export function parseBalances(raw: unknown, fetchedAt = Date.now()): BalancesPage {
  const a = (raw as any)?.data?.attributes ?? {};
  const arr: any[] = Array.isArray(a.balances) ? a.balances : [];
  const byMint = new Map<string, Holding>();
  for (const b of arr) {
    if (!b || typeof b.address !== "string") continue;
    if (typeof b.network === "string" && b.network !== "solana") continue;
    const h: Holding = {
      mint: normMint(b.address),
      symbol: str(b.symbol),
      name: str(b.name),
      decimals: toNum(b.decimals),
      amount: uiAmount(b),
      priceUsd: toNum(b.price_usd),
      valueUsd: toNum(b.value_usd),
      change24h: toNum(b.h24_price_change_percentage),
    };
    mergeHolding(byMint, h, b.token_type === "native");
  }
  const nets: any[] = Array.isArray(a.networks) ? a.networks : [];
  const sol = nets.find((n) => n?.network === "solana") ?? nets[0];
  return {
    holdings: [...byMint.values()],
    rows: arr.length,
    totalValueUsd: toNum(a.total_value_usd),
    totalHoldings: toNum(a.total_holdings),
    asOf: str(sol?.last_updated_at),
    fetchedAt,
  };
}

export function parsePnl(raw: unknown): PnlPage {
  const arr: any[] = (raw as any)?.data?.attributes?.token_stats;
  const stats: Record<string, PnlStat> = {};
  if (!Array.isArray(arr)) return { stats, rows: 0 };
  for (const t of arr) {
    if (!t || typeof t.address !== "string") continue;
    if (typeof t.network === "string" && t.network !== "solana") continue;
    const avg = toNum(t.average_buy_price_usd);
    stats[normMint(t.address)] = {
      realizedUsd: toNum(t.realized_pnl_usd),
      avgBuyPriceUsd: avg !== null && avg > 0 ? avg : null,
    };
  }
  return { stats, rows: arr.length };
}

export interface WalletToken extends Holding {
  image: string | null;
  /** (priceUsd − avgBuyPriceUsd) × amount. Derived by Scouter for the amount held now. */
  unrealizedPnlUsd: number | null;
  /** Upstream realized P&L over the wallet's whole trade history for this token. */
  realizedPnlUsd: number | null;
  avgBuyPriceUsd: number | null;
  /** (priceUsd / avgBuyPriceUsd − 1) × 100. Same basis as unrealizedPnlUsd. */
  pnlPct: number | null;
}

/**
 * Upstream `unrealized_pnl_usd` describes the net *traded* position (buys − sells), not the
 * balance: it is null whenever sells ≥ buys and can be −$234M on a 0.01 SOL balance for a wallet
 * that moved SOL out by transfer. So unrealized $ and % are derived from the held amount instead.
 */
export function toWalletToken(h: Holding, stat: PnlStat | undefined, image: string | null = null): WalletToken {
  const avg = stat?.avgBuyPriceUsd ?? null;
  const canDerive = avg !== null && h.priceUsd !== null;
  return {
    ...h,
    image,
    unrealizedPnlUsd: canDerive && h.amount !== null ? (h.priceUsd! - avg!) * h.amount : null,
    realizedPnlUsd: stat?.realizedUsd ?? null,
    avgBuyPriceUsd: avg,
    pnlPct: canDerive ? (h.priceUsd! / avg! - 1) * 100 : null,
  };
}

// ---------------------------------------------------------------- upstream (analyst only)

/** Keyed by address + page, never by the `mints` filter: filtering happens after the cache. */
export function getWalletBalances(ctx: CacheCtx, route: string, addr: string, page: number) {
  return cached(ctx, `analyst:wallet_bal:${addr}:${page}`, cgTtl(ctx.env).wallet, async () =>
    parseBalances(
      await cgGet(ctx.env, route, `/wallets/${addr}/balances`, {
        networks: "solana",
        per_page: String(BAL_PER_PAGE),
        page: String(page),
      }),
    ),
  );
}

export function getWalletPnl(ctx: CacheCtx, route: string, addr: string, page: number) {
  return cached(ctx, `analyst:wallet_pnl:${addr}:${page}`, cgTtl(ctx.env).wallet, async () =>
    parsePnl(
      await cgGet(ctx.env, route, `/wallets/${addr}/pnl`, {
        networks: "solana",
        per_page: String(PNL_PER_PAGE),
        page: String(page),
      }),
    ),
  );
}

export interface WalletScan {
  first: BalancesPage;
  holdings: Holding[];
  stats: Record<string, PnlStat> | null; // null = PnL call failed
  truncated: boolean; // more holdings exist upstream than were scanned (and, with a filter, a mint is still missing)
  statuses: CacheStatus[];
}

/**
 * Page 1 of balances and PnL in parallel. With a `want` filter, later pages are fetched only
 * while a wanted mint is missing and the previous page was full. A balances failure on page 1
 * throws (→ 502); PnL failures and later-page failures degrade.
 */
export async function scanWallet(ctx: CacheCtx, route: string, addr: string, want: Set<string> | null): Promise<WalletScan> {
  // Reserve time for optional logos (2.5s) and delivery within the app's 30s request timeout.
  const pageDeadline = Date.now() + 25_000;
  const pnlP = getWalletPnl(ctx, route, addr, 1).catch(() => null);
  const statuses: CacheStatus[] = [];
  const pages: BalancesPage[] = [];
  const missing = () => {
    const have = new Set(pages.flatMap((p) => p.holdings.map((h) => h.mint)));
    return [...(want ?? [])].filter((m) => !have.has(m));
  };
  let lastFull = false;
  let pageFailed = false;
  for (let page = 1; page <= MAX_BAL_PAGES; page++) {
    let r;
    try {
      r = await getWalletBalances(ctx, route, addr, page);
    } catch (e) {
      if (page === 1) throw e;
      pageFailed = true;
      break;
    }
    statuses.push(r.status);
    pages.push(r.value);
    lastFull = r.value.rows >= BAL_PER_PAGE;
    if (!want || !lastFull || missing().length === 0) break;
  }
  const holdings = mergeHoldings(pages.map((p) => p.holdings));
  const truncated = (lastFull || pageFailed) && (want ? missing().length > 0 : true);

  let stats: Record<string, PnlStat> | null = null;
  const pnl1 = await pnlP;
  if (pnl1) {
    statuses.push(pnl1.status);
    stats = { ...pnl1.value.stats };
    let rows = pnl1.value.rows;
    for (let page = 2; page <= MAX_PNL_PAGES && want && rows >= PNL_PER_PAGE; page++) {
      const needed = holdings.some((h) => want.has(h.mint) && !stats![h.mint]);
      if (!needed || Date.now() + UPSTREAM_TIMEOUT_MS > pageDeadline) break;
      const r = await getWalletPnl(ctx, route, addr, page).catch(() => null);
      if (!r) break;
      statuses.push(r.status);
      Object.assign(stats, r.value.stats);
      rows = r.value.rows;
    }
  }
  return { first: pages[0], holdings, stats, truncated, statuses };
}

/** Removes the wallet address from a request path before it is logged. */
export function redactPath(path: string): string {
  return path.replace(/^\/v1\/(wallet|identity)\/[^/?#]*/, "/v1/$1/:addr");
}
