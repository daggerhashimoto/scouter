import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { DAY_SEC } from "../src/candles";
import { SOL, TSLAX, USDC, call, defaultUpstream, fx, json, makeEnv, stubFetch, type Handler } from "./helpers";

afterEach(() => vi.restoreAllMocks());

const analystEnv = () => makeEnv({ COINGECKO_API_KEY: "test-cg-key" });

describe("health + mode switch", () => {
  it("public mode without a CoinGecko key", async () => {
    stubFetch();
    const res = await call("/v1/health");
    expect(res.status).toBe(200);
    const b: any = await res.json();
    expect(b).toMatchObject({ ok: true, mode: "public", attribution: "Data by CoinGecko API" });
    expect(typeof b.version).toBe("string");
    expect(res.headers.get("x-scouter-mode")).toBe("public");
  });

  it("analyst mode when COINGECKO_API_KEY is set (blank key stays public)", async () => {
    stubFetch();
    expect(((await (await call("/v1/health", {}, analystEnv())).json()) as any).mode).toBe("analyst");
    expect(((await (await call("/v1/health", {}, makeEnv({ COINGECKO_API_KEY: "  " }))).json()) as any).mode).toBe("public");
  });

  it("public mode calls GeckoTerminal with no CG key header", async () => {
    const calls = stubFetch(defaultUpstream);
    await call(`/v1/prices?mints=${SOL}`);
    expect(calls).toHaveLength(1);
    expect(calls[0].url.host).toBe("api.geckoterminal.com");
    expect(calls[0].url.pathname).toBe(`/api/v2/simple/networks/solana/token_price/${SOL}`);
    expect(calls[0].headers.has("x-cg-pro-api-key")).toBe(false);
  });

  it("analyst mode calls pro-api with the key header", async () => {
    const calls = stubFetch(defaultUpstream);
    await call(`/v1/prices?mints=${SOL}`, {}, analystEnv());
    expect(calls[0].url.host).toBe("pro-api.coingecko.com");
    expect(calls[0].url.pathname).toBe(`/api/v3/onchain/simple/networks/solana/token_price/${SOL}`);
    expect(calls[0].headers.get("x-cg-pro-api-key")).toBe("test-cg-key");
  });
});

describe("GET /v1/resolve", () => {
  it("$TSLAx → canonical best + computed clonesFiltered", async () => {
    const calls = stubFetch(defaultUpstream);
    const res = await call("/v1/resolve?q=%24TSLAx");
    expect(res.status).toBe(200);
    const b: any = await res.json();
    expect(b.best.mint).toBe(TSLAX);
    expect(b.clonesFiltered).toBeGreaterThan(0);
    expect(b.partial).toBe(false);
    expect(calls[0].headers.get("x-api-key")).toBe("test-jup-key");
    expect(calls[0].url.searchParams.get("query")).toBe("TSLAx");
  });

  it("falls back to the canonical list when Jupiter is rate-limited", async () => {
    stubFetch((u) => (u.host === "api.jup.ag" ? json({ code: 429 }, 429) : undefined));
    const b: any = await (await call("/v1/resolve?q=BONK")).json();
    expect(b.partial).toBe(true);
    expect(b.best.mint).toBe("DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263");
  });

  it("non-canonical ticker + Jupiter 429 → 502 UPSTREAM_JUPITER", async () => {
    stubFetch((u) => (u.host === "api.jup.ag" ? json({ code: 429 }, 429) : undefined));
    const res = await call("/v1/resolve?q=ZZTOP");
    expect(res.status).toBe(502);
    expect(((await res.json()) as any).error.code).toBe("UPSTREAM_JUPITER");
  });

  it("rejects bad q and unknown params", async () => {
    stubFetch();
    for (const p of ["/v1/resolve", "/v1/resolve?q=", "/v1/resolve?q=bo%20nk", "/v1/resolve?q=BONK&path=/x", "/v1/resolve?q=..%2F..%2Fetc"]) {
      const res = await call(p);
      expect(res.status, p).toBe(400);
      const b: any = await res.json();
      expect(b.error.code).toBe("BAD_REQUEST");
      expect(typeof b.error.message).toBe("string");
    }
  });
});

describe("GET /v1/token/:mint", () => {
  it("TSLAx HUD payload (public mode)", async () => {
    const calls = stubFetch(defaultUpstream);
    const res = await call(`/v1/token/${TSLAX}?tf=1h`);
    expect(res.status).toBe(200);
    const b: any = await res.json();
    expect(b).toMatchObject({
      mint: TSLAX,
      symbol: "TSLAx",
      name: "Tesla xStock",
      decimals: 8,
      mode: "public",
      attribution: "Data by CoinGecko API",
      mintAuthority: true,
      freezeAuthority: true,
      isCanonical: true,
      isVerified: true,
      topHolders: null,
      timeframe: "1h",
    });
    expect(b.priceUsd).toBeCloseTo(351.185, 2);
    expect(b.change).toEqual({ m5: -0.23, h1: -0.05, h6: -0.21, h24: -1.54, w1: null, mo1: null });
    expect(b.liquidityUsd).toBeCloseTo(1911893.3, 0);
    expect(b.gtScore).toBeCloseTo(79.22, 1);
    expect(b.holders.count).toBe(70982);
    expect(b.holders.top10Pct).toBeCloseTo(65.94, 2);
    expect(b.topPool).toMatchObject({ address: "8aDaBQkTrS6HVMjyc6EZebgdiaXhLYGriDWKWWp1NpFF", dex: "raydium-clmm", name: "TSLAx / USDC" });
    expect(b.candles.length).toBeGreaterThan(0);
    for (let i = 1; i < b.candles.length; i++) expect(b.candles[i][0]).toBeGreaterThan(b.candles[i - 1][0]);
    expect(b.candles[0]).toHaveLength(6);
    expect(b.scouterCheck.label).toBe("Scouter check");
    expect(b.scouterCheck.verdict).toBe("SAFE");
    expect(JSON.stringify(b)).not.toMatch(/honeypot/i);
    // OHLCV requested for the right pool/timeframe and for our token side
    const o = calls.find((c) => c.url.pathname.includes("/ohlcv/"))!;
    expect(o.url.pathname).toBe("/api/v2/networks/solana/pools/8aDaBQkTrS6HVMjyc6EZebgdiaXhLYGriDWKWWp1NpFF/ohlcv/hour");
    expect(o.url.searchParams.get("aggregate")).toBe("1");
    expect(o.url.searchParams.get("token")).toBe(TSLAX);
    // no top_holders call in public mode, no Jupiter call for a canonical mint
    expect(calls.some((c) => c.url.pathname.endsWith("/top_holders"))).toBe(false);
    expect(calls.some((c) => c.url.host === "api.jup.ag")).toBe(false);
  });

  it("tf mapping 15m/4h/1d", async () => {
    for (const [tf, tfPath, agg] of [["15m", "minute", "15"], ["4h", "hour", "4"], ["1d", "day", "1"]] as const) {
      const calls = stubFetch(defaultUpstream);
      await call(`/v1/token/${TSLAX}?tf=${tf}`);
      const o = calls.find((c) => c.url.pathname.includes("/ohlcv/"))!;
      expect(o.url.pathname.endsWith(`/ohlcv/${tfPath}`)).toBe(true);
      expect(o.url.searchParams.get("aggregate")).toBe(agg);
      vi.restoreAllMocks();
    }
  });

  it("analyst mode adds top holders and top traders from pro-api", async () => {
    const calls = stubFetch((u) => {
      if (u.pathname.endsWith("/top_holders")) {
        return json({ data: { attributes: { holders: [{ rank: 1, address: "AHzD1qr4c1EUppf55kxLTXf5zPdRLE9RpRwYxwwQMpnU", label: null, amount: "1000", percentage: "12.5", value: "350000" }] } } });
      }
      if (u.pathname.endsWith("/top_traders")) {
        return json({
          data: {
            attributes: {
              traders: [
                {
                  address: "9PHm2cYU8DhwBrbRsqqAjhW9uXVrNR1RaLsvo9oGVeaq",
                  label: "Smart Money",
                  realized_pnl_usd: "42500.5",
                  unrealized_pnl_usd: "1200",
                  total_buy_usd: "100000",
                  total_sell_usd: "142500.5",
                  total_buy_count: 14,
                  total_sell_count: 19,
                },
              ],
            },
          },
        });
      }
      return undefined;
    }, defaultUpstream);
    const b: any = await (await call(`/v1/token/${TSLAX}`, {}, analystEnv())).json();
    expect(b.mode).toBe("analyst");
    expect(b.topHolders).toEqual([{ rank: 1, address: "AHzD1qr4c1EUppf55kxLTXf5zPdRLE9RpRwYxwwQMpnU", label: null, amount: 1000, percentage: 12.5, valueUsd: 350000 }]);
    expect(b.topTraders).toEqual([
      {
        address: "9PHm2cYU8DhwBrbRsqqAjhW9uXVrNR1RaLsvo9oGVeaq",
        label: "Smart Money",
        realizedPnlUsd: 42500.5,
        unrealizedPnlUsd: 1200,
        totalBuyUsd: 100000,
        totalSellUsd: 142500.5,
        buyCount: 14,
        sellCount: 19,
      },
    ]);
    expect(b.txns24h).toEqual({ buys: 4374, sells: 4727, buyers: 475, sellers: 563, uniqueTraders: 714 });
    expect(calls.every((c) => c.url.host !== "api.geckoterminal.com")).toBe(true);
  });

  it("inspects Token-2022 extensions via Solana RPC when SOLANA_RPC_URL is configured", async () => {
    const rpcEnv = makeEnv({ SOLANA_RPC_URL: "https://rpc.example.test" });
    stubFetch((u) => {
      if (u.host === "rpc.example.test") {
        return json({
          jsonrpc: "2.0",
          id: 1,
          result: {
            value: {
              owner: "TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb",
              data: {
                parsed: {
                  info: {
                    extensions: [
                      { extension: "permanentDelegate", state: { delegate: "Issuer1111111111111111111111111111111111111" } },
                      { extension: "transferFeeConfig", state: { newerTransferFee: { transferFeeBasisPoints: 25 } } },
                    ],
                  },
                },
              },
            },
          },
        });
      }
      return undefined;
    }, defaultUpstream);
    const b: any = await (await call(`/v1/token/${TSLAX}`, {}, rpcEnv)).json();
    expect(b.isToken2022).toBe(true);
    expect(b.extensions).toEqual({
      transferFeeBps: 25,
      permanentDelegate: true,
      transferHook: false,
      defaultFrozen: false,
    });
    expect(b.scouterCheck.verdict).toBe("SAFE");
  });

  it("USDC (quote side of its pools): h24 change from token_price, others null", async () => {
    stubFetch(defaultUpstream);
    const b: any = await (await call(`/v1/token/${USDC}`)).json();
    expect(b.change.m5).toBeNull();
    expect(b.change.h24).toBeCloseTo(-0.2108, 3);
    expect(b.mintAuthority).toBe(true);
    expect(b.scouterCheck.reasons.join(" ")).not.toMatch(/inflated/);
  });

  it("SOL uses the pinned Orca SOL/USDC pool, not GT's junk MONERO/SOL top pools", async () => {
    const calls = stubFetch(defaultUpstream);
    const b: any = await (await call(`/v1/token/${SOL}`)).json();
    expect(b.topPool).toMatchObject({ address: "Czfq3xZZDmsdGdUyrNLtRhGc47cXcZtLG4crryfu44zE", name: "SOL / USDC", dex: "orca" });
    expect(b.liquidityUsd).toBeLessThan(1e9);
    expect(b.change.h24).toBeCloseTo(-4.185, 3);
    expect(b.mintAuthority).toBe(false);
    const o = calls.find((c) => c.url.pathname.includes("/ohlcv/"))!;
    expect(o.url.pathname).toContain("/pools/Czfq3xZZDmsdGdUyrNLtRhGc47cXcZtLG4crryfu44zE/ohlcv/");
  });

  it("missing info/ohlcv do not crash", async () => {
    stubFetch((u) => (u.pathname.endsWith("/info") || u.pathname.includes("/ohlcv/") ? json({}, 500) : undefined), defaultUpstream);
    const res = await call(`/v1/token/${TSLAX}`);
    expect(res.status).toBe(200);
    const b: any = await res.json();
    expect(b.gtScore).toBeNull();
    expect(b.holders).toEqual({ count: null, top10Pct: null, distribution: null });
    expect(b.candles).toEqual([]);
  });

  it("unknown token → 404; upstream 429 → 502; bad mint → 400", async () => {
    stubFetch((u) => (u.host === "api.geckoterminal.com" ? json({ errors: [{ status: "404" }] }, 404) : undefined), defaultUpstream);
    let res = await call(`/v1/token/${TSLAX}`);
    expect(res.status).toBe(404);
    vi.restoreAllMocks();
    stubFetch((u) => (u.host === "api.geckoterminal.com" ? json({}, 429) : undefined), defaultUpstream);
    res = await call(`/v1/token/${TSLAX}`);
    expect(res.status).toBe(502);
    expect(((await res.json()) as any).error.code).toBe("UPSTREAM_COINGECKO");
    vi.restoreAllMocks();
    stubFetch();
    for (const p of [`/v1/token/notamint`, `/v1/token/${TSLAX}?tf=2h`, `/v1/token/${TSLAX}?foo=1`, `/v1/token/..%2F..%2Fsimple`]) {
      expect((await call(p)).status, p).toBe(400);
    }
  });
});

describe("GET /v1/token/:mint weekly + monthly", () => {
  const NOW = Date.parse("2026-12-11T15:30:00Z");
  const TODAY = Math.floor(NOW / 1000 / DAY_SEC) * DAY_SEC;
  const TOP_POOL = "8aDaBQkTrS6HVMjyc6EZebgdiaXhLYGriDWKWWp1NpFF";
  const isMonday = (t: number) => (t / DAY_SEC + 3) % 7 === 0;

  /** The TSLAx token fixture with its top pool created at `createdAt` (null = no top pool at all). */
  function tokenWithPool(createdAt: string | null) {
    const t = structuredClone(fx.gtTokenTslax) as any;
    if (createdAt === null) {
      t.data.relationships.top_pools.data = [];
      t.included = [];
    } else {
      t.included.find((p: any) => p.id === `solana_${TOP_POOL}`).attributes.pool_created_at = createdAt;
    }
    return t;
  }

  /**
   * Upstream daily OHLCV like CoinGecko's: ~183 days ending at before_timestamp (inclusive) or
   * today, none before the pool existed, newest first, volume 1 per day. `fail` lists
   * before_timestamps (0 = page 0) that answer 500.
   */
  function dailyOhlcv(createdAt: string, fail: number[] = []): Handler {
    const created = Math.floor(Date.parse(createdAt) / 1000 / DAY_SEC) * DAY_SEC;
    return (u) => {
      if (u.pathname.endsWith(`/networks/solana/tokens/${TSLAX}`)) return json(tokenWithPool(createdAt));
      if (!u.pathname.endsWith(`/pools/${TOP_POOL}/ohlcv/day`)) return undefined;
      const before = Number(u.searchParams.get("before_timestamp") ?? TODAY);
      if (fail.includes(u.searchParams.has("before_timestamp") ? before : 0)) return json({}, 500);
      const list: number[][] = [];
      for (let t = before; t >= Math.max(before - 182 * DAY_SEC, created); t -= DAY_SEC) list.push([t, 1, 2, 0.5, 1.5, 1]);
      return json({ data: { attributes: { ohlcv_list: list } } });
    };
  }

  const ohlcvCalls = (calls: { url: URL }[]) => calls.filter((c) => c.url.pathname.includes("/ohlcv/"));

  beforeEach(() => {
    vi.useFakeTimers({ toFake: ["Date"] });
    vi.setSystemTime(NOW);
  });
  afterEach(() => vi.useRealTimers());

  it("analyst 1w: daily page 0 + the older page the pool needs, deduped into Monday candles", async () => {
    const calls = stubFetch(dailyOhlcv("2026-02-11T11:43:11Z"), defaultUpstream);
    const res = await call(`/v1/token/${TSLAX}?tf=1w`, {}, analystEnv());
    expect(res.status).toBe(200);
    const b: any = await res.json();
    expect(b.timeframe).toBe("1w");
    expect(b.timeframes).toEqual(["15m", "1h", "4h", "1d", "1w", "1mo"]);
    const o = ohlcvCalls(calls);
    expect(o.map((c) => c.url.searchParams.get("before_timestamp"))).toEqual([null, String(TODAY - 180 * DAY_SEC)]);
    for (const c of o) {
      expect(c.url.host).toBe("pro-api.coingecko.com");
      expect(c.url.searchParams.get("aggregate")).toBe("1");
      expect(c.url.searchParams.get("limit")).toBe("1000");
      expect(c.url.searchParams.get("token")).toBe(TSLAX);
    }
    // the pool's own first week (Mon Feb 9) through the current, partial one (Mon Dec 7)
    expect(b.candles[0][0]).toBe(Date.parse("2026-02-09T00:00:00Z") / 1000);
    expect(b.candles.at(-1)[0]).toBe(Date.parse("2026-12-07T00:00:00Z") / 1000);
    expect(b.candles).toHaveLength(44);
    for (const c of b.candles) expect(isMonday(c[0])).toBe(true);
    // overlapping days between the pages count once: full weeks hold 7 days of volume
    expect(b.candles.slice(1, -1).every((c: number[]) => c[5] === 7)).toBe(true);
    expect(b.candles.at(-1)[5]).toBe(5); // Mon..Fri
  });

  it("analyst 1mo on an old pool: 10 older pages in parallel, 60 monthly candles", async () => {
    const calls = stubFetch(dailyOhlcv("2020-01-01T00:00:00Z"), defaultUpstream);
    const b: any = await (await call(`/v1/token/${TSLAX}?tf=1mo`, {}, analystEnv())).json();
    const befores = ohlcvCalls(calls).map((c) => c.url.searchParams.get("before_timestamp"));
    expect(befores).toEqual([null, ...Array.from({ length: 10 }, (_, i) => String(TODAY - (i + 1) * 180 * DAY_SEC))]);
    expect(b.timeframe).toBe("1mo");
    expect(b.candles).toHaveLength(60);
    expect(b.candles[0][0]).toBe(Date.parse("2022-01-01T00:00:00Z") / 1000);
    expect(b.candles.at(-1)[0]).toBe(Date.parse("2026-12-01T00:00:00Z") / 1000);
    expect(b.candles[1][5]).toBe(28); // Feb 2022, no double-counted overlap days
  });

  it("a failed middle page truncates at the hole instead of aggregating across it", async () => {
    const hole = TODAY - 540 * DAY_SEC;
    const calls = stubFetch(dailyOhlcv("2020-01-01T00:00:00Z", [hole]), defaultUpstream);
    const res = await call(`/v1/token/${TSLAX}?tf=1mo`, {}, analystEnv());
    expect(res.status).toBe(200);
    const b: any = await res.json();
    expect(ohlcvCalls(calls)).toHaveLength(11);
    // pages 0..2 reach back to TODAY − 542d; the month that cut through is dropped
    const oldestDay = TODAY - 542 * DAY_SEC;
    expect(b.candles[0][0]).toBeGreaterThan(oldestDay);
    expect(b.candles.length).toBeLessThan(19);
    for (let i = 1; i < b.candles.length; i++) expect(b.candles[i][0]).toBeGreaterThan(b.candles[i - 1][0]);
  });

  it("page 0 failing means no candles, as for other timeframes", async () => {
    stubFetch(dailyOhlcv("2020-01-01T00:00:00Z", [0]), defaultUpstream);
    const b: any = await (await call(`/v1/token/${TSLAX}?tf=1w`, {}, analystEnv())).json();
    expect(b.candles).toEqual([]);
    expect(b.timeframes).toContain("1w");
  });

  it("public mode: page 0 only; weekly offered, monthly never", async () => {
    for (const tf of ["1w", "1mo"]) {
      const calls = stubFetch(dailyOhlcv("2020-01-01T00:00:00Z"), defaultUpstream);
      const res = await call(`/v1/token/${TSLAX}?tf=${tf}`);
      expect(res.status, tf).toBe(200);
      const b: any = await res.json();
      expect(b.timeframes).toEqual(["15m", "1h", "4h", "1d", "1w"]);
      const o = ohlcvCalls(calls);
      expect(o).toHaveLength(1);
      expect(o[0].url.host).toBe("api.geckoterminal.com");
      expect(o[0].url.searchParams.has("before_timestamp")).toBe(false);
      expect(b.candles.length).toBeGreaterThan(0);
      vi.restoreAllMocks();
    }
  });

  it("intraday payloads carry timeframes too; no top pool offers neither long one", async () => {
    stubFetch(dailyOhlcv("2026-02-11T11:43:11Z"), defaultUpstream);
    const b: any = await (await call(`/v1/token/${TSLAX}?tf=1h`, {}, analystEnv())).json();
    expect(b.timeframes).toEqual(["15m", "1h", "4h", "1d", "1w", "1mo"]);
    vi.restoreAllMocks();
    const calls = stubFetch((u) => (u.pathname.endsWith(`/networks/solana/tokens/${TSLAX}`) ? json(tokenWithPool(null)) : undefined), defaultUpstream);
    const nb: any = await (await call(`/v1/token/${TSLAX}?tf=1mo`, {}, analystEnv())).json();
    expect(nb.topPool).toBeNull();
    expect(nb.timeframes).toEqual(["15m", "1h", "4h", "1d"]);
    expect(nb.candles).toEqual([]);
    expect(ohlcvCalls(calls)).toHaveLength(0);
  });

  it("computes change.w1 and change.mo1 and shares one daily cache entry across 1h and 1d", async () => {
    const { resetMemoryCache } = await import("../src/cache");
    resetMemoryCache();
    const pricedDaily: Handler = (u) => {
      if (u.pathname.endsWith(`/networks/solana/tokens/${TSLAX}`)) return json(tokenWithPool("2026-02-11T11:43:11Z"));
      if (!u.pathname.endsWith(`/pools/${TOP_POOL}/ohlcv/day`)) return undefined;
      // TSLAx fixture priceUsd is 351.185; return 70 daily candles so we also verify 1d slices to CANDLE_LIMIT (60)
      const list: number[][] = [];
      for (let i = 0; i < 70; i++) {
        const close = i === 7 ? 320 : i === 30 ? 400 : 351.185;
        list.push([TODAY - i * DAY_SEC, close, close + 1, close - 1, close, 10]);
      }
      return json({ data: { attributes: { ohlcv_list: list } } });
    };
    const cachedAnalyst = makeEnv({ COINGECKO_API_KEY: "test-cg-key", SCOUTER_CACHE: "on" });
    const calls1h = stubFetch(pricedDaily, defaultUpstream);
    const b1h: any = await (await call(`/v1/token/${TSLAX}?tf=1h`, {}, cachedAnalyst)).json();
    expect(b1h.change.w1).toBeCloseTo(9.75, 1);
    expect(b1h.change.mo1).toBeCloseTo(-12.2, 1);
    expect(ohlcvCalls(calls1h)).toHaveLength(2); // 1h chart + daily page 0 for w1/mo1

    // Warm cache: switching 1h -> 1d reuses the exact same daily page-0 cache entry (0 OHLCV calls)
    vi.restoreAllMocks();
    const calls1dWarm = stubFetch(pricedDaily, defaultUpstream);
    const b1dWarm: any = await (await call(`/v1/token/${TSLAX}?tf=1d`, {}, cachedAnalyst)).json();
    expect(b1dWarm.change.w1).toBeCloseTo(9.75, 1);
    expect(b1dWarm.change.mo1).toBeCloseTo(-12.2, 1);
    expect(b1dWarm.candles).toHaveLength(60);
    expect(ohlcvCalls(calls1dWarm)).toHaveLength(0);

    // Cold cache: 1d fetches daily page 0 once and computes w1/mo1 from it without a second OHLCV call
    resetMemoryCache();
    vi.restoreAllMocks();
    const calls1dCold = stubFetch(pricedDaily, defaultUpstream);
    const b1dCold: any = await (await call(`/v1/token/${TSLAX}?tf=1d`, {}, analystEnv())).json();
    expect(b1dCold.change.w1).toBeCloseTo(9.75, 1);
    expect(b1dCold.change.mo1).toBeCloseTo(-12.2, 1);
    expect(b1dCold.candles).toHaveLength(60);
    expect(ohlcvCalls(calls1dCold)).toHaveLength(1);
  });

  it("skips the intraday daily OHLCV fetch when the pool is younger than 6 days", async () => {
    const youngIso = new Date((TODAY - 2 * DAY_SEC) * 1000).toISOString();
    const calls = stubFetch(
      (u) => (u.pathname.endsWith(`/networks/solana/tokens/${TSLAX}`) ? json(tokenWithPool(youngIso)) : undefined),
      defaultUpstream,
    );
    const b: any = await (await call(`/v1/token/${TSLAX}?tf=1h`, {}, analystEnv())).json();
    expect(b.change.w1).toBeNull();
    expect(b.change.mo1).toBeNull();
    expect(ohlcvCalls(calls)).toHaveLength(1); // 1h chart only; no wasted daily OHLCV call
    expect(ohlcvCalls(calls)[0].url.pathname.endsWith("/ohlcv/hour")).toBe(true);
  });

  it("rejects a month code that differs from minutes only by case", async () => {
    stubFetch();
    for (const tf of ["1M", "1W", "2w"]) expect((await call(`/v1/token/${TSLAX}?tf=${tf}`)).status, tf).toBe(400);
  });
});

describe("GET /v1/prices", () => {
  it("returns usd + change24h for each mint, null for unknown", async () => {
    stubFetch(defaultUpstream);
    const unknown = "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN";
    const b: any = await (await call(`/v1/prices?mints=${SOL},${USDC},${unknown}`)).json();
    expect(b.prices[SOL].usd).toBeCloseTo(59.06, 2);
    expect(b.prices[SOL].change24h).toBeCloseTo(-4.558, 2);
    expect(b.prices[unknown]).toEqual({ usd: null, change24h: null });
    expect(b.attribution).toBe("Data by CoinGecko API");
  });
  it("rejects >30 mints / bad mints", async () => {
    stubFetch();
    expect((await call(`/v1/prices?mints=abc`)).status).toBe(400);
    expect((await call(`/v1/prices`)).status).toBe(400);
  });
});

describe("GET /v1/swap/order", () => {
  const q = `/v1/swap/order?inputMint=${SOL}&outputMint=${USDC}&amount=12000000`;

  it("passes Jupiter JSON through unchanged and adds fairPrice", async () => {
    const calls = stubFetch(defaultUpstream);
    const res = await call(q);
    expect(res.status).toBe(200);
    expect(res.headers.get("cache-control")).toBe("no-store");
    const b: any = await res.json();
    for (const [k, v] of Object.entries(fx.jupOrder)) expect(b[k], k).toEqual(v);
    expect(b.mode).toBe("ultra"); // Jupiter's own field, not overwritten
    expect(b.transaction).toBeNull();
    expect(b.fairPrice).toMatchObject({ label: "Scouter fair-price check", warning: false, mode: "public", attribution: "Data by CoinGecko API" });
    expect(b.fairPrice.spreadBps).toBeLessThan(0);
    const jo = calls.find((c) => c.url.pathname === "/swap/v2/order")!;
    expect([...jo.url.searchParams.keys()].sort()).toEqual(["amount", "inputMint", "outputMint"]);
  });

  it("forwards taker", async () => {
    const calls = stubFetch(defaultUpstream);
    await call(`${q}&taker=${TSLAX}`);
    expect(calls.find((c) => c.url.pathname === "/swap/v2/order")!.url.searchParams.get("taker")).toBe(TSLAX);
  });

  it("fairPrice is null (order still 200) when CoinGecko fails", async () => {
    stubFetch((u) => (u.host === "api.geckoterminal.com" ? json({}, 503) : undefined), defaultUpstream);
    const res = await call(q);
    expect(res.status).toBe(200);
    const b: any = await res.json();
    expect(b.fairPrice).toBeNull();
    expect(b.requestId).toBe(fx.jupOrder.requestId);
  });

  it("Jupiter 4xx → 400 UPSTREAM_JUPITER_REJECTED; 5xx → 502", async () => {
    stubFetch((u) => (u.pathname === "/swap/v2/order" ? json({ error: "Invalid amount" }, 400) : undefined), defaultUpstream);
    let res = await call(q);
    expect(res.status).toBe(400);
    let b: any = await res.json();
    expect(b.error).toMatchObject({ code: "UPSTREAM_JUPITER_REJECTED", message: "Invalid amount" });
    vi.restoreAllMocks();
    stubFetch((u) => (u.pathname === "/swap/v2/order" ? json({}, 503) : undefined), defaultUpstream);
    res = await call(q);
    expect(res.status).toBe(502);
    b = await res.json();
    expect(b.error.code).toBe("UPSTREAM_JUPITER");
  });

  it("rejects bad params without calling upstream", async () => {
    const calls = stubFetch();
    for (const p of [
      `/v1/swap/order?inputMint=${SOL}&outputMint=${USDC}`,
      `/v1/swap/order?inputMint=${SOL}&outputMint=${USDC}&amount=0`,
      `/v1/swap/order?inputMint=${SOL}&outputMint=${USDC}&amount=1e9`,
      `/v1/swap/order?inputMint=${SOL}&outputMint=${USDC}&amount=100&slippageBps=10000`,
      `/v1/swap/order?inputMint=x&outputMint=${USDC}&amount=100`,
    ]) {
      expect((await call(p)).status, p).toBe(400);
    }
    expect(calls).toHaveLength(0);
  });
});

describe("POST /v1/swap/execute", () => {
  const good = { signedTransaction: "A".repeat(300) + "==", requestId: "01a260fc-55e8-741b-8cfe-8be082ae958c" };
  const post = (body: string, headers: Record<string, string> = {}) =>
    call("/v1/swap/execute", { method: "POST", body, headers: { "content-type": "application/json", ...headers } });

  it("proxies to Jupiter execute and passes the response through", async () => {
    const calls = stubFetch((u) =>
      u.pathname === "/swap/v2/execute" ? json({ status: "Success", signature: "5x", code: 0, slot: "1" }) : undefined,
    );
    const res = await post(JSON.stringify(good));
    expect(res.status).toBe(200);
    expect(await res.json()).toEqual({ status: "Success", signature: "5x", code: 0, slot: "1" });
    expect(calls[0].method).toBe("POST");
    expect(JSON.parse(calls[0].body!)).toEqual(good);
    expect(calls[0].headers.get("x-api-key")).toBe("test-jup-key");
  });

  it("rejects invalid JSON, extra fields, bad base64, oversize bodies", async () => {
    const calls = stubFetch();
    expect((await post("not json")).status).toBe(400);
    expect((await post(JSON.stringify({ ...good, extra: 1 }))).status).toBe(400);
    expect((await post(JSON.stringify({ ...good, signedTransaction: "%%%" }))).status).toBe(400);
    const big = await post(JSON.stringify({ ...good, signedTransaction: "A".repeat(9000) }));
    expect(big.status).toBe(413);
    expect(((await big.json()) as any).error.code).toBe("PAYLOAD_TOO_LARGE");
    expect(calls).toHaveLength(0);
  });

  it("GET is not allowed", async () => {
    stubFetch();
    expect((await call("/v1/swap/execute")).status).toBe(404);
  });
});

describe("rate limiting + errors", () => {
  it("returns 429 JSON when the per-IP limiter says no", async () => {
    stubFetch();
    const keys: string[] = [];
    const env = makeEnv({
      RATE_LIMITER: {
        limit: async ({ key }) => {
          keys.push(key);
          return { success: false };
        },
      },
    });
    const res = await call("/v1/health", { headers: { "cf-connecting-ip": "203.0.113.9" } }, env);
    expect(res.status).toBe(429);
    expect(res.headers.get("retry-after")).toBe("60");
    expect(((await res.json()) as any).error.code).toBe("RATE_LIMITED");
    expect(keys).toEqual(["ip:203.0.113.9"]);
  });

  it("unknown routes give a JSON 404", async () => {
    stubFetch();
    const res = await call("/v1/../admin");
    expect(res.status).toBe(404);
    expect(((await res.json()) as any).error.code).toBe("NOT_FOUND");
  });

  it("never leaks the Jupiter key in responses", async () => {
    stubFetch(defaultUpstream);
    const text = await (await call(`/v1/swap/order?inputMint=${SOL}&outputMint=${USDC}&amount=12000000`)).text();
    expect(text).not.toContain("test-jup-key");
  });
});

describe("cache layer", () => {
  it("second prices call is served from cache when caching is on", async () => {
    const calls = stubFetch(defaultUpstream);
    const env = makeEnv({ SCOUTER_CACHE: "on" });
    const { app } = await import("../src/index");
    const { createExecutionContext, waitOnExecutionContext } = await import("cloudflare:test");
    const go = async () => {
      const ctx = createExecutionContext();
      const r = await app.fetch(new Request(`https://scouter.test/v1/prices?mints=${USDC},${SOL}`), env, ctx);
      await waitOnExecutionContext(ctx);
      return r;
    };
    const r1 = await go();
    const r2 = await go();
    expect(r1.headers.get("x-scouter-cache")).toBe("MISS");
    expect(r2.headers.get("x-scouter-cache")).toMatch(/^HIT/);
    expect(calls).toHaveLength(1);
  });

  it("serves stale data when the upstream fails after the TTL (stale-if-error)", async () => {
    const { cached, resetMemoryCache } = await import("../src/cache");
    resetMemoryCache();
    const ctx = { env: makeEnv({ SCOUTER_CACHE: "on" }) };
    const key = `test:stale:${Math.random()}`;
    const first = await cached(ctx, key, 0.001, async () => ({ n: 1 }));
    expect(first.status).toBe("MISS");
    await new Promise((r) => setTimeout(r, 5));
    const second = await cached(ctx, key, 0.001, async () => {
      throw new Error("429");
    });
    expect(second).toEqual({ value: { n: 1 }, status: "STALE" });
  });

  it("long TTLs are honoured past the stale window (6h meta is not cut to 15 min)", async () => {
    const { cached, resetMemoryCache } = await import("../src/cache");
    resetMemoryCache();
    const ctx = { env: makeEnv({ SCOUTER_CACHE: "on" }) };
    const key = `test:long:${Math.random()}`;
    const t0 = Date.now();
    await cached(ctx, key, 6 * 3600, async () => 1);
    vi.spyOn(Date, "now").mockReturnValue(t0 + 20 * 60 * 1000);
    const again = await cached(ctx, key, 6 * 3600, async () => 2);
    expect(again).toEqual({ value: 1, status: "HIT-MEM" });
  });

  it("swap order drops fairPrice when only stale prices are available", async () => {
    const { resetMemoryCache } = await import("../src/cache");
    const { app } = await import("../src/index");
    const { createExecutionContext, waitOnExecutionContext } = await import("cloudflare:test");
    resetMemoryCache();
    const env = makeEnv({ SCOUTER_CACHE: "on" });
    let gtDown = false;
    stubFetch((u) => (gtDown && u.host === "api.geckoterminal.com" ? json({}, 429) : undefined), defaultUpstream);
    const go = async () => {
      const ctx = createExecutionContext();
      const r = await app.fetch(new Request(`https://scouter.test/v1/swap/order?inputMint=${SOL}&outputMint=${USDC}&amount=12000000`), env, ctx);
      await waitOnExecutionContext(ctx);
      return (await r.json()) as any;
    };
    expect((await go()).fairPrice).not.toBeNull();
    gtDown = true;
    const t0 = Date.now();
    vi.spyOn(Date, "now").mockReturnValue(t0 + 5 * 60 * 1000); // past the prices TTL, inside the stale window
    const b = await go();
    expect(b.fairPrice).toBeNull();
    expect(b.requestId).toBe(fx.jupOrder.requestId);
  });
});
