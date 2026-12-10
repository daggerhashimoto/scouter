import { afterEach, describe, expect, it, vi } from "vitest";
import { SOL, USDC, call, defaultUpstream, json, makeEnv, stubFetch, type Handler } from "./helpers";
import {
  NATIVE_SOL,
  WSOL_MINT,
  parseBalances,
  parsePnl,
  redactPath,
  toWalletToken,
  type Holding,
} from "../src/wallet";

import balLitterbox from "./fixtures/cg_wallet_balances_litterbox.json";
import pnlLitterbox from "./fixtures/cg_wallet_pnl_litterbox.json";
import balTrader from "./fixtures/cg_wallet_balances_trader.json";
import pnlTrader from "./fixtures/cg_wallet_pnl_trader.json";

afterEach(() => vi.restoreAllMocks());

/** Jupiter's Litterbox (buyback) wallet, linked from Jupiter's docs. Holds JUP; no swaps → empty PnL. */
const LITTERBOX = "6tZT9AUcQn4iHMH79YZEXSy55kDLQ4VbA3PMtfLVNsFX";
/** Unlabelled high-frequency trader from CoinGecko's public JUP top_traders list; used for PnL shapes. */
const TRADER = "BTRmtKFCu7QSVNHQJiHbn5xVurtPJv6zuDZZmQAYCivf";
const JUP = "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN";
const BONK = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263";
const FRESH = "9xQeWvG816bUx9EPjHmaT23yvVM2ZWbrrpZb9PusVFin"; // any valid address with no history

const analystEnv = () => makeEnv({ COINGECKO_API_KEY: "test-cg-key" });

const emptyBalances = (addr: string) => ({
  data: {
    id: addr,
    type: "wallet_balance",
    attributes: {
      wallet_address: addr,
      total_value_usd: "0.0",
      total_holdings: 0,
      networks: [{ network: "solana", value_usd: "0.0", holdings: 0, last_updated_at: "2026-12-10T22:35:05Z" }],
      balances: [],
    },
  },
});
const emptyPnl = (addr: string) => ({
  data: {
    id: addr,
    type: "wallet_pnl",
    attributes: { wallet_address: addr, total_realized_pnl_usd: 0, total_unrealized_pnl_usd: 0, total_tokens: 0, networks: [], token_stats: [] },
  },
});

/** Routes /onchain/wallets/{addr}/{balances|pnl} to fixtures by address. */
const walletUpstream: Handler = (u) => {
  const m = /^\/api\/v3\/onchain\/wallets\/([^/]+)\/(balances|pnl)$/.exec(u.pathname);
  if (u.host !== "pro-api.coingecko.com" || !m) return undefined;
  const [, addr, kind] = m;
  if (addr === LITTERBOX) return json(kind === "balances" ? balLitterbox : pnlLitterbox);
  if (addr === TRADER) return json(kind === "balances" ? balTrader : pnlTrader);
  return json(kind === "balances" ? emptyBalances(addr) : emptyPnl(addr));
};

const isWallet = (u: URL, kind: "balances" | "pnl") => u.pathname.endsWith(`/${kind}`) && u.pathname.includes("/wallets/");

// ---------------------------------------------------------------- parsing

describe("wallet parsing", () => {
  it("balances: UI amounts, numbers from strings, native SOL → wSOL mint, nulls kept", () => {
    const p = parseBalances(balLitterbox, 123);
    expect(p.totalHoldings).toBe(82);
    expect(p.totalValueUsd).toBeCloseTo(39490500.11, 2);
    expect(p.asOf).toBe("2026-12-10T22:31:44Z");
    expect(p.fetchedAt).toBe(123);
    expect(p.rows).toBe(5);
    const jup = p.holdings.find((h) => h.mint === JUP)!;
    expect(jup).toMatchObject({ symbol: "JUP", name: "Jupiter", decimals: 6 });
    expect(jup.amount).toBeCloseTo(201464325.257765, 6);
    expect(jup.priceUsd).toBeCloseTo(0.1960071738, 10);
    expect(jup.valueUsd).toBeCloseTo(39488453.0153, 3);
    expect(p.holdings.some((h) => h.mint === NATIVE_SOL)).toBe(false);
    const sol = p.holdings.find((h) => h.mint === WSOL_MINT)!;
    expect(sol).toMatchObject({ symbol: "SOL", decimals: 9 });
    expect(sol.amount).toBeCloseTo(1.018536793, 9);
    const unpriced = p.holdings.find((h) => h.priceUsd === null)!;
    expect(unpriced).toMatchObject({ symbol: null, name: null, priceUsd: null, valueUsd: null, change24h: null });
    expect(unpriced.amount).toBe(1);
  });

  it("balances: falls back to balance_raw/decimals; merges native SOL with a wSOL account", () => {
    const p = parseBalances({
      data: {
        attributes: {
          balances: [
            { network: "solana", address: NATIVE_SOL, token_type: "native", symbol: "SOL", name: "Solana", decimals: 9, balance_raw: "1500000000", balance: null, price_usd: "100", value_usd: "150" },
            { network: "solana", address: WSOL_MINT, token_type: "spl", symbol: "WSOL", name: "Wrapped SOL", decimals: 9, balance_raw: "500000000", balance: "0.5", price_usd: "100", value_usd: "50" },
            { network: "solana", address: USDC, token_type: "spl", decimals: 6, balance_raw: "12x", balance: null },
            { network: "eth", address: "0xabc", token_type: "erc20", balance: "1" },
            null,
          ],
        },
      },
    });
    expect(p.holdings).toHaveLength(2);
    const sol = p.holdings[0];
    expect(sol).toMatchObject({ mint: WSOL_MINT, symbol: "SOL", name: "Solana", amount: 2, valueUsd: 200, priceUsd: 100 });
    expect(p.holdings[1]).toMatchObject({ mint: USDC, amount: null, symbol: null });
    expect(p.totalValueUsd).toBeNull();
    expect(p.asOf).toBeNull();
  });

  it("balances: garbage input never throws", () => {
    for (const raw of [null, undefined, "x", {}, { data: { attributes: { balances: "nope" } } }]) {
      expect(parseBalances(raw).holdings).toEqual([]);
    }
  });

  it("pnl: per-token avg buy + realized, SOL keyed by wSOL mint, empty for transfer-only wallets", () => {
    const p = parsePnl(pnlTrader);
    expect(p.rows).toBe(7);
    expect(p.stats[JUP].avgBuyPriceUsd).toBeCloseTo(1.1012003328, 9);
    expect(p.stats[JUP].realizedUsd).toBeCloseTo(183134958.39, 1);
    expect(p.stats[WSOL_MINT].avgBuyPriceUsd).toBeCloseTo(127.655922, 5);
    expect(parsePnl(pnlLitterbox)).toEqual({ stats: {}, rows: 0 });
    expect(parsePnl(null)).toEqual({ stats: {}, rows: 0 });
  });

  it("derives unrealized $ and % from the held amount, not upstream's net-traded figure", () => {
    const bal = parseBalances(balTrader).holdings;
    const stats = parsePnl(pnlTrader).stats;
    const sol = toWalletToken(bal.find((h) => h.mint === WSOL_MINT)!, stats[WSOL_MINT]);
    // upstream says unrealized −$234,940,091 for this token; the wallet holds 0.0109 SOL
    expect(sol.unrealizedPnlUsd!).toBeCloseTo((58.8484041808 - 127.6559223) * 0.010925333, 4);
    expect(sol.pnlPct!).toBeCloseTo((58.8484041808 / 127.6559223 - 1) * 100, 3);
    expect(sol.realizedPnlUsd!).toBeCloseTo(14446720.42, 1);
    // upstream unrealized_pnl_usd is null for JUP (sold more than bought): still derived
    const jup = toWalletToken(bal.find((h) => h.mint === JUP)!, stats[JUP]);
    expect(jup.unrealizedPnlUsd).not.toBeNull();
    expect(Math.sign(jup.unrealizedPnlUsd!)).toBe(Math.sign(jup.pnlPct!));
  });

  it("missing and partial P&L → nulls", () => {
    const h: Holding = { mint: JUP, symbol: "JUP", name: "Jupiter", decimals: 6, amount: 10, priceUsd: 0.2, valueUsd: 2, change24h: null };
    const nulls = { unrealizedPnlUsd: null, realizedPnlUsd: null, avgBuyPriceUsd: null, pnlPct: null };
    expect(toWalletToken(h, undefined)).toMatchObject({ ...nulls, image: null });
    // realized known, no average buy price (e.g. upstream "0")
    const noAvg = parsePnl({ data: { attributes: { token_stats: [{ address: JUP, realized_pnl_usd: "5", average_buy_price_usd: "0" }] } } }).stats[JUP];
    expect(toWalletToken(h, noAvg)).toMatchObject({ ...nulls, realizedPnlUsd: 5 });
    // avg buy known, price unknown
    expect(toWalletToken({ ...h, priceUsd: null }, { realizedUsd: null, avgBuyPriceUsd: 0.1 })).toMatchObject({ ...nulls, avgBuyPriceUsd: 0.1 });
    // amount unknown: % still known, $ not
    const noAmt = toWalletToken({ ...h, amount: null }, { realizedUsd: 1, avgBuyPriceUsd: 0.1 });
    expect(noAmt.unrealizedPnlUsd).toBeNull();
    expect(noAmt.pnlPct).toBeCloseTo(100, 6);
  });

  it("redactPath strips the address", () => {
    expect(redactPath(`/v1/wallet/${TRADER}`)).toBe("/v1/wallet/:addr");
    expect(redactPath(`/v1/wallet/${TRADER}/x`)).toBe("/v1/wallet/:addr/x");
    expect(redactPath(`/v1/token/${JUP}`)).toBe(`/v1/token/${JUP}`);
  });
});

// ---------------------------------------------------------------- route

describe("GET /v1/wallet/:addr", () => {
  it("public mode: 200, available:false, no upstream call", async () => {
    const calls = stubFetch();
    const res = await call(`/v1/wallet/${LITTERBOX}`);
    expect(res.status).toBe(200);
    expect(res.headers.get("cache-control")).toBe("private, max-age=60");
    expect(await res.json()).toEqual({
      available: false,
      tokens: [],
      totalValueUsd: null,
      totalHoldings: null,
      truncated: false,
      pnlAvailable: false,
      asOf: null,
      stale: false,
      mode: "public",
      attribution: "Data by CoinGecko API",
    });
    expect(calls).toHaveLength(0);
  });

  it("analyst: full bag, upstream params, no P&L for a transfer-only wallet", async () => {
    const calls = stubFetch(walletUpstream);
    const res = await call(`/v1/wallet/${LITTERBOX}`, {}, analystEnv());
    expect(res.status).toBe(200);
    expect(res.headers.get("cache-control")).toBe("private, max-age=30");
    const b: any = await res.json();
    expect(b).toMatchObject({ available: true, totalHoldings: 82, truncated: false, pnlAvailable: true, asOf: "2026-12-10T22:31:44Z", stale: false, mode: "analyst", attribution: "Data by CoinGecko API" });
    expect(b.tokens.map((t: any) => t.symbol)).toEqual(["JUP", "SHACK", "SOL", "USDC", null]);
    expect(b.tokens[0]).toMatchObject({ mint: JUP, name: "Jupiter", image: null, unrealizedPnlUsd: null, realizedPnlUsd: null, avgBuyPriceUsd: null, pnlPct: null });
    expect(b.tokens[2].mint).toBe(SOL);
    expect(JSON.stringify(b)).not.toContain(LITTERBOX); // address is not echoed

    expect(calls).toHaveLength(2);
    const bal = calls.find((c) => isWallet(c.url, "balances"))!;
    expect(bal.url.pathname).toBe(`/api/v3/onchain/wallets/${LITTERBOX}/balances`);
    expect(Object.fromEntries(bal.url.searchParams)).toEqual({ networks: "solana", per_page: "100", page: "1" });
    expect(bal.headers.get("x-cg-pro-api-key")).toBe("test-cg-key");
    const pnl = calls.find((c) => isWallet(c.url, "pnl"))!;
    expect(Object.fromEntries(pnl.url.searchParams)).toEqual({ networks: "solana", per_page: "300", page: "1" });
  });

  it("?mints filter: only those tokens, SOL via the wSOL mint, P&L + image attached", async () => {
    const calls = stubFetch(walletUpstream, defaultUpstream);
    const res = await call(`/v1/wallet/${TRADER}?mints=${SOL},${JUP}`, {}, analystEnv());
    expect(res.status).toBe(200);
    const b: any = await res.json();
    expect(b.tokens.map((t: any) => t.mint)).toEqual([SOL, JUP]); // upstream order (value desc)
    const sol = b.tokens[0];
    expect(sol.amount).toBeCloseTo(0.010925333, 9);
    expect(sol.valueUsd).toBeCloseTo(0.6429, 4);
    expect(sol.avgBuyPriceUsd).toBeCloseTo(127.6559, 4);
    expect(sol.pnlPct).toBeCloseTo(-53.9, 1);
    expect(sol.image).toMatch(/^https:\/\//); // from the cached CG token lookup
    expect(b.tokens[1].image).toBeNull(); // token lookup failed → null, response still 200
    // image lookups only for held, requested tokens; filter is applied after one upstream page each
    expect(calls.filter((c) => isWallet(c.url, "balances"))).toHaveLength(1);
  });

  it("?mints with a token the wallet does not hold → empty tokens, not truncated", async () => {
    stubFetch(walletUpstream, defaultUpstream);
    const b: any = await (await call(`/v1/wallet/${LITTERBOX}?mints=${BONK}`, {}, analystEnv())).json();
    expect(b).toMatchObject({ available: true, tokens: [], truncated: false });
  });

  it("fresh wallet (never used) → 200 with empty tokens", async () => {
    stubFetch(walletUpstream);
    const b: any = await (await call(`/v1/wallet/${FRESH}`, {}, analystEnv())).json();
    expect(b).toMatchObject({ available: true, tokens: [], totalHoldings: 0, totalValueUsd: 0, pnlAvailable: true, truncated: false });
  });

  it("pages further only while a requested mint is missing and the page was full (cap 3)", async () => {
    const fullPage = (page: number) => ({
      data: {
        attributes: {
          total_holdings: 1000,
          networks: [{ network: "solana", last_updated_at: "2026-12-10T22:00:00Z" }],
          balances: Array.from({ length: 100 }, (_, i) => ({
            network: "solana",
            address: `${page}${i}`.padEnd(32, "x"),
            symbol: "SPAM",
            balance: "1",
          })),
        },
      },
    });
    let calls = stubFetch((u) => {
      if (isWallet(u, "balances")) return json(fullPage(Number(u.searchParams.get("page"))));
      if (isWallet(u, "pnl")) return json(emptyPnl(TRADER));
      return undefined;
    });
    let b: any = await (await call(`/v1/wallet/${TRADER}?mints=${BONK}`, {}, analystEnv())).json();
    expect(calls.filter((c) => isWallet(c.url, "balances")).map((c) => c.url.searchParams.get("page"))).toEqual(["1", "2", "3"]);
    expect(b).toMatchObject({ tokens: [], truncated: true });
    vi.restoreAllMocks();

    // no filter: first page only, flagged truncated
    calls = stubFetch((u) => {
      if (isWallet(u, "balances")) return json(fullPage(1));
      if (isWallet(u, "pnl")) return json(emptyPnl(TRADER));
      return undefined;
    });
    b = await (await call(`/v1/wallet/${TRADER}`, {}, analystEnv())).json();
    expect(calls.filter((c) => isWallet(c.url, "balances"))).toHaveLength(1);
    expect(b.tokens).toHaveLength(100);
    expect(b.truncated).toBe(true);
  });

  it("P&L upstream failure degrades: balances still returned, pnlAvailable false", async () => {
    stubFetch((u) => (isWallet(u, "pnl") ? json({}, 500) : undefined), walletUpstream);
    const res = await call(`/v1/wallet/${TRADER}?mints=${JUP}`, {}, analystEnv());
    expect(res.status).toBe(200);
    const b: any = await res.json();
    expect(b.pnlAvailable).toBe(false);
    expect(b.tokens[0]).toMatchObject({ mint: JUP, unrealizedPnlUsd: null, realizedPnlUsd: null, avgBuyPriceUsd: null, pnlPct: null });
  });

  it("balances upstream errors map to 502 and never leak the address (body or logs)", async () => {
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
    const error = vi.spyOn(console, "error").mockImplementation(() => {});
    const log = vi.spyOn(console, "log").mockImplementation(() => {});
    const cases: [Handler, string][] = [
      [(u) => (isWallet(u, "balances") ? json({}, 429) : undefined), "UPSTREAM_COINGECKO"],
      [(u) => (isWallet(u, "balances") ? json({ status: { error_code: 500 } }, 500) : undefined), "UPSTREAM_COINGECKO"],
      [(u) => (isWallet(u, "balances") ? json({ status: { error_message: `Invalid address ${TRADER}` } }, 400) : undefined), "UPSTREAM_COINGECKO"],
      [(u) => {
        if (isWallet(u, "balances")) throw new TypeError(`network down for ${TRADER}`);
        return undefined;
      }, "UPSTREAM_TIMEOUT"],
    ];
    for (const [h, code] of cases) {
      stubFetch(h, walletUpstream);
      const res = await call(`/v1/wallet/${TRADER}`, {}, analystEnv());
      expect(res.status, code).toBe(502);
      const text = await res.text();
      expect(JSON.parse(text).error.code).toBe(code);
      expect(text).not.toContain(TRADER);
      expect(res.headers.get("cache-control")).toBeNull(); // errors are never cacheable
      vi.mocked(globalThis.fetch).mockRestore();
    }
    const logged = [...warn.mock.calls, ...error.mock.calls, ...log.mock.calls].flat().map(String).join("\n");
    expect(logged).toContain("upstream_error"); // logging did happen
    expect(logged).not.toContain(TRADER);
  });

  it("validation: bad address, bad/too many mints, unknown params → 400 without upstream calls or echo", async () => {
    const calls = stubFetch();
    const eleven = [
      SOL, USDC, JUP, BONK, LITTERBOX, TRADER, FRESH, NATIVE_SOL,
      "EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm",
      "Es9vMFrzaCERmJfrF4H2FYD4KCoNkY11McCe8BenwNYB",
      "BZLbGTNCSFfoth2GYDtwr7e4imWzpR5jqcUuGEwr646K",
    ].join(",");
    expect((await call(`/v1/wallet/${TRADER}?mints=${eleven.split(",").slice(0, 10).join(",")}`)).status).toBe(200); // 10 is fine
    for (const p of [
      `/v1/wallet/notanaddress`,
      `/v1/wallet/${TRADER}0`,
      `/v1/wallet/0x4b3f1048c55faa0c0873e249e541139360501f2a`,
      `/v1/wallet/..%2F..%2Fsimple`,
      `/v1/wallet/${TRADER}?mints=abc`,
      `/v1/wallet/${TRADER}?mints=`,
      `/v1/wallet/${TRADER}?mints=${eleven}`,
      `/v1/wallet/${TRADER}?networks=eth`,
    ]) {
      const res = await call(p, {}, analystEnv());
      expect(res.status, p).toBe(400);
      const b: any = await res.json();
      expect(b.error.code, p).toBe("BAD_REQUEST");
      expect(b.error.message, p).not.toContain("notanaddress");
      expect(b.error.message, p).not.toContain(TRADER);
    }
    expect(calls).toHaveLength(0);
  });

  it("caches per address (not per mints filter) for 30 s in analyst mode", async () => {
    const { resetMemoryCache } = await import("../src/cache");
    const { app } = await import("../src/index");
    const { createExecutionContext, waitOnExecutionContext } = await import("cloudflare:test");
    resetMemoryCache();
    const env = makeEnv({ COINGECKO_API_KEY: "test-cg-key", SCOUTER_CACHE: "on" });
    const calls = stubFetch(walletUpstream, defaultUpstream);
    const go = async (path: string) => {
      const ctx = createExecutionContext();
      const r = await app.fetch(new Request(`https://scouter.test${path}`), env, ctx);
      await waitOnExecutionContext(ctx);
      return r;
    };
    const r1 = await go(`/v1/wallet/${LITTERBOX}?mints=${JUP}`);
    const r2 = await go(`/v1/wallet/${LITTERBOX}`);
    expect(r1.headers.get("x-scouter-cache")).toBe("MISS");
    expect(r2.headers.get("x-scouter-cache")).toMatch(/^HIT/);
    expect(calls.filter((c) => c.url.pathname.includes("/wallets/"))).toHaveLength(2); // 1 balances + 1 pnl
    // a different wallet is a different key
    await go(`/v1/wallet/${TRADER}`);
    expect(calls.filter((c) => c.url.pathname.includes("/wallets/"))).toHaveLength(4);
  });
});
