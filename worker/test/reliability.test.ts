import { afterEach, describe, expect, it, vi } from "vitest";
import { cached, resetMemoryCache, STALE_MAX_SEC } from "../src/cache";
import { fromBaseUnits } from "../src/fairPrice";
import { parseCandles } from "../src/hud";
import { getTokenMeta, jupSearch, parseTokenPrices } from "../src/services";
import { scanWallet } from "../src/wallet";
import { mintPairs } from "./fixtures/mintPairs";
import { call, defaultUpstream, fx, json, makeEnv, SOL, stubFetch, TSLAX, USDC } from "./helpers";

afterEach(() => {
  vi.restoreAllMocks();
  resetMemoryCache();
});

describe("concurrent token and quote work", () => {
  it("uses a fresh cached symbol for a later scan but never a stale match or another upstream search", async () => {
    const { verified, posted } = mintPairs[0];
    const env = makeEnv({ SCOUTER_CACHE: "on" });
    const start = Date.now();
    const clock = vi.spyOn(Date, "now").mockReturnValue(start);
    const calls = stubFetch((url) => json(url.searchParams.get("query") === posted.id ? [posted] : [verified]));
    await call("/v1/resolve?q=SKR", {}, env);
    const path = `/v1/resolve/batch?q=${posted.id}`;
    const getMint = async () => ((await (await call(path, {}, env)).json()) as any).results[0].result.best;
    expect(await getMint()).toMatchObject({ mint: posted.id, scouterCheck: "COPYCAT" });
    clock.mockReturnValue(start + 121_000);
    expect(await getMint()).toMatchObject({ mint: posted.id, scouterCheck: "UNVERIFIED" });
    expect(calls).toHaveLength(3);
  });

  it("preserves the exact mint and partial status when inspection is throttled", async () => {
    const { posted } = mintPairs[1];
    const calls = stubFetch((url) => url.searchParams.get("query") === posted.id ? json([posted]) : json({}, 429));
    const result = await call(`/v1/resolve?q=${posted.id}`);
    expect(await result.json()).toMatchObject({ partial: true, best: { mint: posted.id, scouterCheck: "UNVERIFIED" } });
    expect(calls).toHaveLength(2);
  });

  it("distinguishes no pools from absent pool metadata", async () => {
    let missing = false;
    stubFetch((u) => u.pathname.endsWith("/tokens/" + TSLAX)
      ? json({ data: { attributes: { address: TSLAX, symbol: "TSLAx" }, relationships: missing ? {} : { top_pools: { data: [] } } } })
      : undefined, defaultUpstream);
    const token = () => call(`/v1/token/${TSLAX}`);
    expect(await (await token()).json()).toMatchObject({ poolUnavailable: false, topPool: null });
    missing = true;
    expect(await (await token()).json()).toMatchObject({
      poolUnavailable: true, topPool: null,
      scouterCheck: { verdict: "CAUTION", reasons: expect.arrayContaining(["Couldn’t load pool data"]) },
    });
  });

  it("starts candles even while optional token info is pending", async () => {
    let unlock!: () => void;
    const info = new Promise<void>((resolve) => { unlock = resolve; });
    let infoPending = false;
    let overlapped = false;
    const timeout = setTimeout(unlock, 500);
    try {
      stubFetch((url) => {
        if (url.pathname.endsWith("/info")) {
          infoPending = true;
          return info.then(() => {
            infoPending = false;
            return json(fx.gtInfoTslax);
          });
        }
        if (url.pathname.includes("/ohlcv/")) {
          overlapped = infoPending;
          unlock();
        }
      }, defaultUpstream);
      const res = await call(`/v1/token/${TSLAX}`);
      expect(res.status).toBe(200);
      expect(overlapped).toBe(true);
      expect(await res.json()).toMatchObject({ mint: TSLAX, gtScore: expect.any(Number) });
    } finally {
      clearTimeout(timeout);
      unlock();
    }
  });

  it("returns a rejected order without waiting for fair-price data", async () => {
    let release!: () => void;
    const slow = new Promise<void>((resolve) => { release = resolve; });
    let finished = false;
    const timeout = setTimeout(release, 500);
    try {
      stubFetch((u) => u.pathname.includes("/token_price/")
        ? slow.then(() => { finished = true; return json(fx.gtPrice); })
        : json({ error: "no route" }, 400));
      const res = await call(`/v1/swap/order?inputMint=${SOL}&outputMint=${USDC}&amount=10`);
      expect(res.status).toBe(400);
      expect(finished).toBe(false);
    } finally {
      clearTimeout(timeout);
      release();
    }
  });
});

describe("upstream integrity", () => {
  it("looks up newly indexed mints after the short search TTL", async () => {
    const mint = SOL.replace("S", "T");
    let indexed = false;
    const ctx = { env: makeEnv({ SCOUTER_CACHE: "on" }) };
    const start = Date.now();
    stubFetch(() => json(indexed ? [{ id: mint, decimals: 9, isVerified: true }] : []));
    expect((await getTokenMeta(ctx, "token", mint)).isVerified).toBe(false);
    indexed = true;
    vi.spyOn(Date, "now").mockReturnValue(start + 121_000);
    expect((await getTokenMeta(ctx, "token", mint)).isVerified).toBe(true);
  });

  it.each([0, 7200])("budgets the second PnL page after slow balance pages (%i ms per page)", async (ms) => {
    let time = Date.now();
    vi.spyOn(Date, "now").mockImplementation(() => time);
    const calls = stubFetch((url) => {
      if (url.pathname.endsWith("/pnl")) {
        return json({ data: { attributes: { token_stats: Array(300).fill({ address: USDC }) } } });
      }
      time += ms;
      const last = url.searchParams.get("page") === "3";
      const balances = Array(last ? 1 : 100).fill({ address: last ? SOL : USDC, network: "solana", balance: "1" });
      return json({ data: { attributes: { balances } } });
    });
    const ctx = { env: makeEnv({ COINGECKO_API_KEY: "test" }) };
    const result = await scanWallet(ctx, "wallet", TSLAX, new Set([SOL]));
    expect(result.holdings.some((h) => h.mint === SOL)).toBe(true);
    expect(calls.filter((c) => c.url.pathname.endsWith("/pnl"))).toHaveLength(ms === 0 ? 2 : 1);
  });

  it("rejects the wrong mint instead of serving its data under the requested symbol", async () => {
    vi.spyOn(console, "warn").mockImplementation(() => {});
    stubFetch((u) => u.pathname.endsWith(TSLAX) ? json(fx.gtTokenSol) : undefined, defaultUpstream);
    expect((await call(`/v1/token/${TSLAX}`)).status).toBe(502);
  });

  it("drops malformed charts and rejects invalid precision without manufacturing zero prices", () => {
    const ok = [5, 1, 2, 0.5, 1, 30];
    const list = [[4, 2, "bad", 0.7, 1, 60], ok, [6, 2, 3, 1, -1, 40]];
    expect(parseCandles({ data: { attributes: { ohlcv_list: list } } })).toEqual([ok]);
    for (const decimals of [-1, 2.5, 256]) expect(fromBaseUnits("10", decimals)).toBeNaN();
  });

  it("keeps distinct base58 search keys and excludes case-only price matches", async () => {
    const other = TSLAX.replace("D", "d");
    const calls = stubFetch((url) => json([{ id: url.searchParams.get("query") }]));
    const ctx = { env: makeEnv({ SCOUTER_CACHE: "on" }) };
    for (const mint of [TSLAX, other]) {
      expect((await jupSearch(ctx, "resolve", mint)).value[0].id).toBe(mint);
    }
    expect(calls).toHaveLength(2);
    expect(parseTokenPrices(fx.gtPrice, [other])[other]).toEqual({ usd: null, change24h: null });
  });

  // Each case needs an independent edge-cache key even though call() resets the memory cache.
  it.each([
    ["", TSLAX],
    ["<html>offline</html>", USDC],
    ["null", SOL],
    ["{}", [TSLAX, USDC].join(",")],
    ['{"data":{"attributes":{}}}', [TSLAX, USDC, SOL].join(",")],
  ])(
    "does not cache a malformed price payload (%s)",
    async (bad, mints) => {
      vi.spyOn(console, "warn").mockImplementation(() => {});
      let first = true;
      const calls = stubFetch(() => {
        if (!first) return json(fx.gtPrice);
        first = false;
        return new Response(bad);
      });
      const env = makeEnv({ SCOUTER_CACHE: "on" });
      const path = `/v1/prices?mints=${mints}`;
      const res = await call(path, {}, env);
      expect(res.status).toBe(502);
      expect(await res.json()).toMatchObject({ error: { code: "UPSTREAM_COINGECKO" } });
      expect((await call(path, {}, env)).status).toBe(200);
      expect(calls).toHaveLength(2);
    },
  );

  it("never reports a missing balance payload as an empty wallet", async () => {
    vi.spyOn(console, "warn").mockImplementation(() => {});
    stubFetch(() => json({ data: { attributes: { token_stats: [] } } }));
    const res = await call(`/v1/wallet/${SOL}`, {}, makeEnv({ COINGECKO_API_KEY: "test" }));
    expect(res.status).toBe(502);
  });

  it("checks the stale deadline again after a slow refresh fails", async () => {
    const ctx = { env: makeEnv({ SCOUTER_CACHE: "on" }) };
    const key = `deadline:${Math.random()}`;
    const start = Date.now();
    const clock = vi.spyOn(Date, "now").mockReturnValue(start);
    await cached(ctx, key, 10, async () => 1);
    clock.mockReturnValue(start + 11_000);
    await expect(cached(ctx, key, 10, async () => {
      clock.mockReturnValue(start + (STALE_MAX_SEC + 11) * 1000);
      throw new Error("offline");
    })).rejects.toThrow("offline");
  });

  it("coalesces concurrent cold fetches for the same cache key (singleflight)", async () => {
    const ctx = { env: makeEnv({ SCOUTER_CACHE: "on" }) };
    const key = `singleflight:${Math.random()}`;
    let loads = 0;
    let release!: () => void;
    const gate = new Promise<void>((r) => { release = r; });
    const load = async () => {
      loads++;
      await gate;
      return { ok: true };
    };
    const p1 = cached(ctx, key, 60, load);
    const p2 = cached(ctx, key, 60, load);
    const p3 = cached(ctx, key, 60, load);
    release();
    const [r1, r2, r3] = await Promise.all([p1, p2, p3]);
    expect(loads).toBe(1);
    expect(r1.value).toEqual({ ok: true });
    expect(r2.value).toEqual({ ok: true });
    expect(r3.value).toEqual({ ok: true });
  });
});

describe("execute transport", () => {
  it.each([307, 408])("does not follow or report a %s upstream response as a rejection", async (status) => {
    vi.spyOn(console, "warn").mockImplementation(() => {});
    let redirect: string | undefined;
    const calls = stubFetch((_, init) => {
      redirect = init?.redirect;
      return new Response(null, { status });
    });
    const body = JSON.stringify({ requestId: "test", signedTransaction: "a".repeat(120) });
    const res = await call("/v1/swap/execute", { method: "POST", body });
    expect(res.status).toBe(502);
    expect(calls).toHaveLength(1);
    expect(redirect).toBe("manual");
  });

  it("counts bytes across chunks without Content-Length, before parsing JSON", async () => {
    const calls = stubFetch();
    const body = new ReadableStream<Uint8Array>({
      start(controller) {
        for (let i = 0; i < 3; i++) controller.enqueue(new TextEncoder().encode("€".repeat(1000)));
        controller.close();
      },
    });
    const res = await call("/v1/swap/execute", { method: "POST", body });
    expect(res.status).toBe(413);
    expect(calls).toHaveLength(0);
  });

  it("maps a broken success response to an upstream failure without a second submit", async () => {
    vi.spyOn(console, "warn").mockImplementation(() => {});
    const calls = stubFetch(() => new Response("not json"));
    const body = JSON.stringify({ requestId: "test", signedTransaction: "a".repeat(120) });
    const res = await call("/v1/swap/execute", { method: "POST", body });
    expect(res.status).toBe(502);
    expect(calls).toHaveLength(1);
  });
});
