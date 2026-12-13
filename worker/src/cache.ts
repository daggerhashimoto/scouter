import type { Env } from "./env";

/**
 * Two cache layers for upstream JSON:
 *  1. per-isolate in-memory Map (works everywhere, incl. workers.dev)
 *  2. Cache API (caches.default), shared per Cloudflare data center
 * Only successful upstream results are cached. Keys must include the mode
 * (public/analyst) when the data differs between modes.
 *
 * Entries are fresh for `ttlSec`. After that they are kept STALE_MAX_SEC longer and
 * served only if the upstream call fails (stale-if-error), e.g. when GeckoTerminal's
 * public tier returns 429.
 */

type Stored = { v: unknown; t: number }; // value + fetched-at (ms)
const MEM = new Map<string, Stored>();
const IN_FLIGHT = new Map<string, Promise<unknown>>();
const MEM_MAX = 500;
export const STALE_MAX_SEC = 15 * 60;

export type CacheStatus = "HIT-MEM" | "HIT-EDGE" | "MISS" | "STALE" | "BYPASS";

export function resetMemoryCache(): void {
  MEM.clear();
  IN_FLIGHT.clear();
}

const keepSec = (ttlSec: number) => ttlSec + STALE_MAX_SEC;

function memGet(key: string, ttlSec: number): Stored | undefined {
  const e = MEM.get(key);
  if (!e) return undefined;
  if (Date.now() - e.t > keepSec(ttlSec) * 1000) {
    MEM.delete(key);
    return undefined;
  }
  // LRU touch so hot keys (SOL, USDC, popular tokens) stay resident.
  MEM.delete(key);
  MEM.set(key, e);
  return e;
}

function memSet(key: string, s: Stored): void {
  MEM.delete(key);
  if (MEM.size >= MEM_MAX) {
    const first = MEM.keys().next().value; // oldest insertion
    if (first !== undefined) MEM.delete(first);
  }
  MEM.set(key, s);
}

function edgeKey(key: string): Request {
  return new Request(`https://cache.scouter.internal/${encodeURIComponent(key)}`);
}

async function edgeGet(key: string, ttlSec: number): Promise<Stored | undefined> {
  try {
    const res = await caches.default.match(edgeKey(key));
    if (!res) return undefined;
    const s = (await res.json()) as Stored;
    return s && typeof s.t === "number" && Date.now() - s.t <= keepSec(ttlSec) * 1000 ? s : undefined;
  } catch {
    return undefined;
  }
}

async function edgeSet(key: string, s: Stored, ttlSec: number): Promise<void> {
  try {
    await caches.default.put(
      edgeKey(key),
      new Response(JSON.stringify(s), {
        headers: { "content-type": "application/json", "cache-control": `public, max-age=${Math.ceil(keepSec(ttlSec))}` },
      }),
    );
  } catch {
    // cache is best effort
  }
}

export interface CacheCtx {
  env: Env;
  waitUntil?: (p: Promise<unknown>) => void;
}

const isFresh = (s: Stored, ttlSec: number) => {
  const age = Date.now() - s.t;
  return age >= 0 && age < ttlSec * 1000;
};

/** Read evidence without causing a provider request or extending its lifetime. */
export async function freshOnly<T>(ctx: CacheCtx, key: string, ttlSec: number): Promise<T | undefined> {
  if (ctx.env.SCOUTER_CACHE === "off") return;
  const local = memGet(key, ttlSec);
  if (local && isFresh(local, ttlSec)) return local.v as T;
  const edge = await edgeGet(key, ttlSec);
  if (edge && isFresh(edge, ttlSec)) {
    memSet(key, edge);
    return edge.v as T;
  }
}

/** Fetch-through cache. Returns the value and where it came from. */
export async function cached<T>(
  ctx: CacheCtx,
  key: string,
  ttlSec: number,
  load: () => Promise<T>,
  cacheable: (value: T) => boolean = () => true,
): Promise<{ value: T; status: CacheStatus }> {
  if (ctx.env.SCOUTER_CACHE === "off" || ttlSec <= 0) {
    return { value: await load(), status: "BYPASS" };
  }
  const m = memGet(key, ttlSec);
  if (m && isFresh(m, ttlSec)) return { value: m.v as T, status: "HIT-MEM" };
  // Coalesce concurrent cold fetches synchronously (before awaiting edgeGet) so bursts share 1 upstream call.
  const existing = IN_FLIGHT.get(key) as Promise<{ value: T; status: CacheStatus }> | undefined;
  if (existing) {
    const res = await existing;
    return { value: res.value, status: res.status === "STALE" ? "STALE" : "HIT-MEM" };
  }
  const pending = (async (): Promise<{ value: T; status: CacheStatus }> => {
    const e = await edgeGet(key, ttlSec);
    if (e && isFresh(e, ttlSec)) {
      memSet(key, e);
      return { value: e.v as T, status: "HIT-EDGE" };
    }
    const stale = [m, e].filter((x): x is Stored => !!x).sort((a, b) => b.t - a.t)[0];
    let value: T;
    try {
      value = await load();
    } catch (err) {
      if (stale && isFresh(stale, keepSec(ttlSec))) return { value: stale.v as T, status: "STALE" };
      throw err;
    }
    if (!cacheable(value)) return { value, status: "MISS" };
    const s: Stored = { v: value, t: Date.now() };
    memSet(key, s);
    const p = edgeSet(key, s, ttlSec);
    if (ctx.waitUntil) ctx.waitUntil(p);
    else await p;
    return { value, status: "MISS" };
  })();
  IN_FLIGHT.set(key, pending);
  try {
    return await pending;
  } finally {
    if (IN_FLIGHT.get(key) === pending) IN_FLIGHT.delete(key);
  }
}

/** Merge several statuses into one header value (worst wins). */
export function combineStatus(...s: CacheStatus[]): CacheStatus {
  for (const k of ["BYPASS", "STALE", "MISS", "HIT-EDGE"] as const) if (s.includes(k)) return k;
  return "HIT-MEM";
}
