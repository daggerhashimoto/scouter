import { modeOf, type Env } from "./env";
import { UpstreamError } from "./errors";

/**
 * Upstream clients. Only fixed path templates are ever built here; callers pass
 * already-validated mints/pools. No user-supplied path or query key is forwarded.
 */

export const GT_BASE = "https://api.geckoterminal.com/api/v2";
export const CG_PRO_ONCHAIN_BASE = "https://pro-api.coingecko.com/api/v3/onchain";
export const JUP_BASE = "https://api.jup.ag";

export const UPSTREAM_TIMEOUT_MS = 8000;

export function cgBase(env: Env): string {
  return modeOf(env) === "analyst" ? CG_PRO_ONCHAIN_BASE : GT_BASE;
}

function logUpstream(route: string, upstream: string, status: number): void {
  // status + route only: never URLs with keys, never bodies
  console.warn(JSON.stringify({ msg: "upstream_error", route, upstream, status }));
}

async function readJson(res: Response, upstream: "coingecko" | "jupiter", route: string): Promise<unknown> {
  let text: string;
  try {
    text = await res.text();
  } catch {
    logUpstream(route, upstream, 0);
    throw new UpstreamError(upstream, 0);
  }
  try {
    const body = JSON.parse(text);
    if (body && typeof body === "object") return body;
  } catch {
    // A non-JSON error page must not become a successful cached response.
  }
  if (!res.ok) return null;
  logUpstream(route, upstream, 502);
  throw new UpstreamError(upstream, 502);
}

async function doFetch(
  upstream: "coingecko" | "jupiter",
  route: string,
  url: string,
  init: RequestInit,
): Promise<Response> {
  try {
    return await fetch(url, { ...init, signal: AbortSignal.timeout(UPSTREAM_TIMEOUT_MS) });
  } catch {
    logUpstream(route, upstream, 0);
    throw new UpstreamError(upstream, 0);
  }
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

/** Validate the part that distinguishes a real empty answer from an upstream error envelope. */
function validResource(path: string, body: unknown): boolean {
  if (!isRecord(body) || !isRecord(body.data) || !isRecord(body.data.attributes)) return false;
  const attrs = body.data.attributes;
  if (path.includes("/token_price/")) return isRecord(attrs.token_prices);
  if (path.includes("/ohlcv/")) return Array.isArray(attrs.ohlcv_list);
  if (path.endsWith("/top_holders")) return Array.isArray(attrs.holders);
  if (path.endsWith("/top_traders")) return Array.isArray(attrs.traders);
  if (path.startsWith("/wallets/")) {
    const account = path.split("/")[2];
    if (attrs.wallet_address != null && attrs.wallet_address !== account) return false;
    return path.endsWith("/balances") ? Array.isArray(attrs.balances) : Array.isArray(attrs.token_stats);
  }
  // A sparse info resource can omit its address. Never accept an explicit mismatch.
  const address = path.split("/")[4];
  if (path.endsWith("/info") && attrs.address == null) return true;
  return attrs.address === address || (attrs.address == null && body.data.id === `solana_${address}`);
}

/** GET a CoinGecko onchain / GeckoTerminal path (path starts with "/networks/..." or "/simple/..."). */
export async function cgGet(env: Env, route: string, path: string, query?: Record<string, string>): Promise<unknown> {
  const url = new URL(cgBase(env) + path);
  for (const [k, v] of Object.entries(query ?? {})) url.searchParams.set(k, v);
  const headers: Record<string, string> = { accept: "application/json" };
  if (modeOf(env) === "analyst") headers["x-cg-pro-api-key"] = env.COINGECKO_API_KEY!.trim();
  const res = await doFetch("coingecko", route, url.toString(), { headers });
  if (!res.ok) {
    logUpstream(route, "coingecko", res.status);
    // drain body without keeping it
    await res.body?.cancel().catch(() => {});
    throw new UpstreamError("coingecko", res.status);
  }
  const body = await readJson(res, "coingecko", route);
  if (!validResource(path, body)) {
    logUpstream(route, "coingecko", 502);
    throw new UpstreamError("coingecko", 502);
  }
  return body;
}

function jupHeaders(env: Env): Record<string, string> {
  const h: Record<string, string> = { accept: "application/json" };
  if (env.JUPITER_API_KEY) h["x-api-key"] = env.JUPITER_API_KEY;
  return h;
}

export interface JupResult {
  status: number;
  body: unknown;
}

/** GET a Jupiter path. Returns 2xx and 4xx (except 429) bodies; throws on 429/5xx/network. */
export async function jupGet(env: Env, route: string, path: string, query: Record<string, string>): Promise<JupResult> {
  const url = new URL(JUP_BASE + path);
  for (const [k, v] of Object.entries(query)) url.searchParams.set(k, v);
  const res = await doFetch("jupiter", route, url.toString(), { headers: jupHeaders(env) });
  return handleJup(route, res);
}

export async function jupPost(env: Env, route: string, path: string, body: unknown): Promise<JupResult> {
  const res = await doFetch("jupiter", route, JUP_BASE + path, {
    method: "POST",
    redirect: "manual",
    headers: { ...jupHeaders(env), "content-type": "application/json" },
    body: JSON.stringify(body),
  });
  return handleJup(route, res);
}

async function handleJup(route: string, res: Response): Promise<JupResult> {
  if ((res.status >= 300 && res.status < 400) || res.status === 408 || res.status === 429 || res.status >= 500) {
    logUpstream(route, "jupiter", res.status);
    await res.body?.cancel().catch(() => {});
    throw new UpstreamError("jupiter", res.status);
  }
  const body = await readJson(res, "jupiter", route);
  if (res.ok && route.startsWith("swap_") && Array.isArray(body)) throw new UpstreamError("jupiter", 502);
  if (!res.ok) logUpstream(route, "jupiter", res.status);
  return { status: res.status, body };
}
