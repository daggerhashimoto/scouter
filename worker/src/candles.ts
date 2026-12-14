import type { Mode } from "./env";
import type { Timeframe } from "./validate";

/**
 * Weekly and monthly candles. CoinGecko's pool OHLCV only allows aggregate=1 for timeframe=day,
 * so the Worker builds them from daily candles. One call returns about 6 months of days; older
 * pages need before_timestamp (inclusive, seen live on 2026-12-11), and only Analyst+ keys may
 * page back past 180 days (to September 2021). Everything here is pure; services.ts fetches.
 */

export const DAY_SEC = 86_400;

/** Step between page end times. One page holds ~183 days, so neighbours overlap by a few days. */
export const PAGE_STEP_DAYS = 180;

/** Days per daily-OHLCV call; the upstream returns at most ~183 of them. */
export const DAILY_PAGE_LIMIT = 1000;

/** Older pages beyond page 0, at most: 10 covers 60 months (1mo's full window). */
export const MAX_HISTORY_PAGES = 10;

/** Analyst+ OHLCV history starts here (CoinGecko docs); the public API keeps 180 days. */
export const ANALYST_HISTORY_START_SEC = Date.UTC(2021, 8, 1) / 1000;
export const PUBLIC_HISTORY_DAYS = 180;

/** Long timeframes are offered once the history covers this much. */
export const WEEKLY_MIN_DAYS = 10 * 7;
export const MONTHLY_MIN_DAYS = 274; // 9 months of 30.44 days

/** Tabs in display order. 5m stays accepted on the wire for old clients but is never offered. */
export const BASE_TIMEFRAMES = ["15m", "1h", "4h", "1d"] as const;

export type LongTimeframe = "1w" | "1mo";
export const isLongTimeframe = (tf: Timeframe): tf is LongTimeframe => tf === "1w" || tf === "1mo";

export function dayStart(sec: number): number {
  return Math.floor(sec / DAY_SEC) * DAY_SEC;
}

/** Monday 00:00 UTC of t's ISO week. 1970-01-01 was a Thursday. */
export function weekStart(sec: number): number {
  const day = Math.floor(sec / DAY_SEC);
  return (day - ((day + 3) % 7)) * DAY_SEC;
}

/** The 1st of t's calendar month, 00:00 UTC. */
export function monthStart(sec: number): number {
  const d = new Date(sec * 1000);
  return Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), 1) / 1000;
}

export function bucketStart(tf: LongTimeframe, sec: number): number {
  return tf === "1w" ? weekStart(sec) : monthStart(sec);
}

export function isoToSec(iso: string | null | undefined): number | null {
  if (!iso) return null;
  const ms = Date.parse(iso);
  return Number.isFinite(ms) ? Math.floor(ms / 1000) : null;
}

/** Earliest time the mode can fetch OHLCV for this pool. */
export function historyStart(mode: Mode, createdAtSec: number | null, nowSec: number): number {
  const floor = mode === "analyst" ? ANALYST_HISTORY_START_SEC : dayStart(nowSec) - PUBLIC_HISTORY_DAYS * DAY_SEC;
  return createdAtSec === null ? floor : Math.max(floor, createdAtSec);
}

/**
 * The tf codes the app should offer, in display order. Long timeframes need a known pool age:
 * 1w from 10 weeks of history, 1mo from 9 months (so never in public mode).
 */
export function availableTimeframes(mode: Mode, createdAtSec: number | null, nowSec: number): string[] {
  const out: string[] = [...BASE_TIMEFRAMES];
  if (createdAtSec === null) return out;
  const span = nowSec - historyStart(mode, createdAtSec, nowSec);
  if (span >= WEEKLY_MIN_DAYS * DAY_SEC) out.push("1w");
  if (span >= MONTHLY_MIN_DAYS * DAY_SEC) out.push("1mo");
  return out;
}

/**
 * before_timestamp of each page older than page 0 (which goes without one), newest first:
 * page k = dayStart(now) − k·180d. A page is requested only while its window ends after the
 * oldest day needed: the start of the 60th bucket back, the pool's creation and the mode's floor.
 * Public mode never pages.
 */
export function planHistoryPages(
  tf: LongTimeframe,
  mode: Mode,
  createdAtSec: number | null,
  nowSec: number,
  limit = 60,
): number[] {
  if (mode !== "analyst") return [];
  const oldestBucket = tf === "1w" ? weekStart(nowSec) - (limit - 1) * 7 * DAY_SEC : monthsBack(monthStart(nowSec), limit - 1);
  const lowerBound = Math.max(oldestBucket, historyStart(mode, createdAtSec, nowSec));
  const today = dayStart(nowSec);
  const out: number[] = [];
  for (let k = 1; k <= MAX_HISTORY_PAGES; k++) {
    const before = today - k * PAGE_STEP_DAYS * DAY_SEC;
    if (before <= lowerBound) break;
    out.push(before);
  }
  return out;
}

function monthsBack(monthStartSec: number, n: number): number {
  const d = new Date(monthStartSec * 1000);
  return Date.UTC(d.getUTCFullYear(), d.getUTCMonth() - n, 1) / 1000;
}

/**
 * Pages (newest first, null = failed) → ascending daily candles. Stops at the first failed page,
 * so candles never span a hole. Overlapping days are deduped by timestamp; the newer page wins.
 */
export function mergePages(pages: (number[][] | null)[]): number[][] {
  const end = pages.findIndex((p) => p === null);
  const kept = (end === -1 ? pages : pages.slice(0, end)) as number[][][];
  const byT = new Map<number, number[]>();
  for (let i = kept.length - 1; i >= 0; i--) for (const row of kept[i]) byT.set(row[0], row);
  return [...byT.values()].sort((a, b) => a[0] - b[0]);
}

/**
 * Daily [t,o,h,l,c,v] → weekly (ISO weeks, Monday 00:00 UTC) or calendar-month UTC candles,
 * t = bucket start: open of the first day, max high, min low, close of the last day, summed volume.
 * Days without swaps are simply absent. The newest bucket is the current, partial one.
 * The oldest bucket is dropped when the pool already existed at its start but the fetched days
 * begin later (the page window cut it, so its open would be wrong); a pool's own first bucket is
 * kept. At most [limit] candles, newest kept.
 */
export function aggregateCandles(
  daily: number[][],
  tf: LongTimeframe,
  createdAtSec: number | null,
  limit = 60,
): number[][] {
  const rows = [...daily].filter((r) => r.length >= 6).sort((a, b) => a[0] - b[0]);
  const out: number[][] = [];
  let firstDay = 0;
  for (const [t, o, h, l, c, v] of rows) {
    const b = bucketStart(tf, t);
    const cur = out[out.length - 1];
    if (cur && cur[0] === b) {
      cur[2] = Math.max(cur[2], h);
      cur[3] = Math.min(cur[3], l);
      cur[4] = c;
      cur[5] += v;
    } else {
      if (!out.length) firstDay = t;
      out.push([b, o, h, l, c, v]);
    }
  }
  const cutByWindow = out.length > 1 && firstDay > out[0][0] && (createdAtSec === null || createdAtSec < out[0][0]);
  return (cutByWindow ? out.slice(1) : out).slice(-limit);
}

/** Max tolerance (in days) when looking back for a reference daily candle on quiet/low-volume pools. */
const PERIOD_CHANGE_GAP_DAYS = 3;

/**
 * Percentage price change over the last [daysAgo] days using daily OHLCV candles `[t, o, h, l, c, v]`.
 * Finds the most recent daily candle at or before `dayStart(nowSec) - daysAgo * DAY_SEC` within a
 * 3-day gap tolerance. Returns null when the pool is younger than the requested window, when no
 * valid reference candle exists, or when [currentPriceUsd] is missing/non-positive.
 */
export function periodChangePct(
  daily: number[][],
  currentPriceUsd: number | null,
  daysAgo: number,
  nowSec: number,
  createdAtSec: number | null = null,
): number | null {
  if (currentPriceUsd === null || !Number.isFinite(currentPriceUsd) || currentPriceUsd <= 0) return null;
  if (!Number.isFinite(daysAgo) || daysAgo <= 0 || daily.length === 0) return null;
  if (createdAtSec !== null && nowSec - createdAtSec < (daysAgo - 1) * DAY_SEC) return null;

  const target = dayStart(nowSec) - daysAgo * DAY_SEC;
  const minT = target - PERIOD_CHANGE_GAP_DAYS * DAY_SEC;
  let bestT = -Infinity;
  let refClose: number | null = null;
  for (const row of daily) {
    if (row.length < 5) continue;
    const t = row[0];
    const c = row[4];
    if (!Number.isFinite(t) || !Number.isFinite(c) || c <= 0) continue;
    if (t <= target && t >= minT && t > bestT) {
      bestT = t;
      refClose = c;
    }
  }
  if (refClose === null) return null;
  const pct = ((currentPriceUsd - refClose) / refClose) * 100;
  if (!Number.isFinite(pct)) return null;
  const rounded = Math.round(pct * 100) / 100;
  return rounded === 0 ? 0 : rounded;
}
