import { createExecutionContext, waitOnExecutionContext } from "cloudflare:test";
import { env as baseEnv } from "cloudflare:workers";
import { vi } from "vitest";
import { app } from "../src/index";
import { resetMemoryCache } from "../src/cache";
import type { Env } from "../src/env";

import gtTokenTslax from "./fixtures/gt_token_tslax.json";
import gtInfoTslax from "./fixtures/gt_info_tslax.json";
import gtOhlcvTslax from "./fixtures/gt_ohlcv_tslax.json";
import gtTokenUsdc from "./fixtures/gt_token_usdc.json";
import gtPrice from "./fixtures/gt_price.json";
import gtTokenSol from "./fixtures/gt_token_sol.json";
import gtPoolSolUsdc from "./fixtures/gt_pool_sol_usdc.json";
import jupOrder from "./fixtures/jup_order_sol_usdc.json";
import jupTslax from "./fixtures/jup_search_tslax.json";
import jupUsdc from "./fixtures/jup_search_usdc.json";
import jupJup from "./fixtures/jup_search_jup.json";
import jupBonk from "./fixtures/jup_search_bonk.json";
import jupWif from "./fixtures/jup_search_wif.json";

export const fx = {
  gtTokenTslax,
  gtInfoTslax,
  gtOhlcvTslax,
  gtTokenUsdc,
  gtPrice,
  gtTokenSol,
  gtPoolSolUsdc,
  jupOrder,
  jupTslax,
  jupUsdc,
  jupJup,
  jupBonk,
  jupWif,
};

export const TSLAX = "XsDoVfqeBukxuZHWhdvWHBhgEHjGNst4MLodqsJHzoB";
export const USDC = "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v";
export const SOL = "So11111111111111111111111111111111111111112";

export type Handler = (url: URL, init?: RequestInit) => Response | Promise<Response> | undefined;

export interface Recorded {
  url: URL;
  headers: Headers;
  method: string;
  body?: string;
}

export function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json" } });
}

/**
 * Stub global fetch. Handlers are tried in order; any unmatched URL throws so tests
 * can never silently hit the network.
 */
export function stubFetch(...handlers: Handler[]): Recorded[] {
  const calls: Recorded[] = [];
  vi.spyOn(globalThis, "fetch").mockImplementation(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = new URL(typeof input === "string" ? input : input instanceof URL ? input.href : input.url);
    calls.push({
      url,
      headers: new Headers(init?.headers),
      method: init?.method ?? "GET",
      body: typeof init?.body === "string" ? init.body : undefined,
    });
    for (const h of handlers) {
      const r = await h(url, init);
      if (r) return r;
    }
    throw new Error(`unexpected fetch in test: ${url.host}${url.pathname}`);
  });
  return calls;
}

/** Default upstream routes built from fixtures. */
export const defaultUpstream: Handler = (url) => {
  const p = url.pathname;
  if (url.host === "api.jup.ag" && p === "/tokens/v2/search") {
    const q = (url.searchParams.get("query") ?? "").toLowerCase();
    const map: Record<string, unknown> = {
      tslax: fx.jupTslax,
      usdc: fx.jupUsdc,
      jup: fx.jupJup,
      bonk: fx.jupBonk,
      wif: fx.jupWif,
    };
    if (map[q]) return json(map[q]);
    const all = [...fx.jupTslax, ...fx.jupUsdc, ...fx.jupJup, ...fx.jupBonk, ...fx.jupWif] as { id: string }[];
    const hit = all.find((t) => t.id.toLowerCase() === q);
    return json(hit ? [hit] : []);
  }
  if (url.host === "api.jup.ag" && p === "/swap/v2/order") return json(fx.jupOrder);
  if (url.host === "api.geckoterminal.com" || url.host === "pro-api.coingecko.com") {
    const rest = p.replace(/^\/api\/v2/, "").replace(/^\/api\/v3\/onchain/, "");
    if (rest === `/networks/solana/tokens/${TSLAX}`) return json(fx.gtTokenTslax);
    if (rest === `/networks/solana/tokens/${TSLAX}/info`) return json(fx.gtInfoTslax);
    if (rest === `/networks/solana/tokens/${USDC}`) return json(fx.gtTokenUsdc);
    if (rest === `/networks/solana/tokens/${SOL}`) return json(fx.gtTokenSol);
    if (rest === `/networks/solana/tokens/${SOL}/info`) return json({ data: { attributes: { gt_score: 89.6, mint_authority: "no", freeze_authority: "no" } } });
    if (rest === "/networks/solana/pools/Czfq3xZZDmsdGdUyrNLtRhGc47cXcZtLG4crryfu44zE") return json(fx.gtPoolSolUsdc);
    if (rest === `/networks/solana/tokens/${USDC}/info`) return json({ data: { attributes: { gt_score: 90, mint_authority: "yes", freeze_authority: "yes" } } });
    if (rest.startsWith("/networks/solana/pools/") && rest.includes("/ohlcv/")) return json(fx.gtOhlcvTslax);
    if (rest.startsWith("/simple/networks/solana/token_price/")) return json(fx.gtPrice);
    if (rest.endsWith("/top_traders")) return json({ data: { attributes: { traders: [] } } });
  }
  return undefined;
};

export function makeEnv(overrides: Partial<Env> = {}): Env {
  return {
    ...(baseEnv as unknown as Env),
    JUPITER_API_KEY: "test-jup-key",
    COINGECKO_API_KEY: undefined,
    SCOUTER_CACHE: "off",
    RATE_LIMITER: undefined,
    ...overrides,
  };
}

export async function call(path: string, init: RequestInit = {}, env: Env = makeEnv()): Promise<Response> {
  resetMemoryCache();
  const ctx = createExecutionContext();
  const res = await app.fetch(new Request(`https://scouter.test${path}`, init), env, ctx);
  await waitOnExecutionContext(ctx);
  return res;
}
