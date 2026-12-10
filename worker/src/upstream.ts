import { modeOf, type Env } from "./env";
import { UpstreamError } from "./errors";

/**
 * Upstream clients. Only fixed path templates are ever built here; callers pass
 * already-validated mints/pools. No user-supplied path or query key is forwarded.
 */

export const GT_BASE = "https://api.geckoterminal.com/api/v2";
export const CG_PRO_ONCHAIN_BASE = "https://pro-api.coingecko.com/api/v3/onchain";
export const JUP_BASE = "https://api.jup.ag";

const TIMEOUT_MS = 8000;

export function cgBase(env: Env): string {
  return modeOf(env) === "analyst" ? CG_PRO_ONCHAIN_BASE : GT_BASE;
}

function logUpstream(route: string, upstream: string, status: number): void {
  // status + route only: never URLs with keys, never bodies
  console.warn(JSON.stringify({ msg: "upstream_error", route, upstream, status }));
}

async function readJson(res: Response): Promise<unknown> {
  const text = await res.text();
  if (!text) return null;
  try {
    return JSON.parse(text);
  } catch {
    return { raw: text.slice(0, 300) };
  }
}

async function doFetch(
  upstream: "coingecko" | "jupiter",
  route: string,
  url: string,
  init: RequestInit,
): Promise<Response> {
  try {
    return await fetch(url, { ...init, signal: AbortSignal.timeout(TIMEOUT_MS) });
  } catch {
    logUpstream(route, upstream, 0);
    throw new UpstreamError(upstream, 0);
  }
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
    await res.body?.cancel();
    throw new UpstreamError("coingecko", res.status);
  }
  return readJson(res);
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
    headers: { ...jupHeaders(env), "content-type": "application/json" },
    body: JSON.stringify(body),
  });
  return handleJup(route, res);
}

async function handleJup(route: string, res: Response): Promise<JupResult> {
  if (res.status === 429 || res.status >= 500) {
    logUpstream(route, "jupiter", res.status);
    await res.body?.cancel();
    throw new UpstreamError("jupiter", res.status);
  }
  const body = await readJson(res);
  if (!res.ok) logUpstream(route, "jupiter", res.status);
  return { status: res.status, body };
}
