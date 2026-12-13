import { afterEach, describe, expect, it, vi } from "vitest";
import { normSymbol } from "../src/canonical";
import { mintPairs } from "./fixtures/mintPairs";
import { BATCH_CONCURRENCY } from "../src/index";
import type { JupToken } from "../src/resolve";
import { TSLAX, USDC, call, defaultUpstream, fx, json, makeEnv, stubFetch } from "./helpers";

afterEach(() => vi.restoreAllMocks());

const JUP = "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN";
const WIF = "EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm";
/** An unverified "TSLAx" clone from the Jupiter fixture. */
const CLONE = (fx.jupTslax as JupToken[]).find((t) => t.isVerified !== true && normSymbol(t.symbol) === "tslax")!.id;

const batch = (q: string, env = makeEnv()) => call(`/v1/resolve/batch?q=${encodeURIComponent(q)}`, {}, env);
const jupCalls = (calls: { url: URL }[]) => calls.filter((c) => c.url.host === "api.jup.ag");

describe("GET /v1/resolve/batch", () => {
  it.each(mintPairs)("keeps $verified.symbol identity consistent in either order without extra scans", async ({ verified, posted }) => {
    const calls = stubFetch((url) => {
      const q = url.searchParams.get("query");
      if (q === posted.id) return json([posted]);
      if (q?.toLowerCase() === verified.symbol.toLowerCase()) return json([verified, posted]);
    });
    for (const text of [`${posted.id},${verified.symbol}`, `${verified.symbol},${posted.id}`]) {
      const { results }: any = await (await batch(text)).json();
      const mint = results.find((r: any) => r.q === posted.id).result;
      expect(mint.best).toMatchObject({ mint: posted.id, scouterCheck: "COPYCAT" });
      expect(mint.candidates).toEqual([mint.best]);
      expect(mint.clonesFiltered).toBe(0);
      const ticker = results.find((r: any) => r.q === verified.symbol).result;
      expect(ticker.best.mint).toBe(verified.id);
      expect(ticker.candidates.find((c: any) => c.mint === posted.id).scouterCheck).toBe("COPYCAT");
    }
    expect(jupCalls(calls)).toHaveLength(4);
    const single: any = await (await call(`/v1/resolve?q=${posted.id}`)).json();
    expect(single.best).toMatchObject({ mint: posted.id, scouterCheck: "COPYCAT" });
    expect(jupCalls(calls).length).toBeLessThanOrEqual(6);
  });

  it("each result equals the /v1/resolve body for that item, in request order", async () => {
    stubFetch(defaultUpstream);
    const items = ["$WIF", "$TSLAx", CLONE, "JUP"];
    const res = await batch(items.join(","));
    expect(res.status).toBe(200);
    expect(res.headers.get("x-scouter-mode")).toBe("public");
    expect(res.headers.get("x-scouter-cache")).toBe("BYPASS");
    const b: any = await res.json();
    expect(b.mode).toBe("public");
    expect(b.results.map((r: any) => r.q)).toEqual(items);
    for (const [i, q] of items.entries()) {
      const single = await (await call(`/v1/resolve?q=${encodeURIComponent(q)}`)).json();
      expect(b.results[i], q).toEqual({ q, result: single, error: null });
    }
    expect(b.results[1].result.best.mint).toBe(TSLAX);
    expect(b.results[2].result.best).toMatchObject({ mint: CLONE, scouterCheck: "COPYCAT" });
  });

  it("keeps request order when upstream answers out of order", async () => {
    // The first item answers last.
    stubFetch(
      (u) =>
        u.host === "api.jup.ag" && u.searchParams.get("query") === "WIF"
          ? new Promise<Response>((r) => setTimeout(() => r(json(fx.jupWif)), 30))
          : undefined,
      defaultUpstream,
    );
    const b: any = await (await batch("$WIF,BONK,JUP")).json();
    expect(b.results.map((r: any) => r.result.best.mint)).toEqual([WIF, "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263", JUP]);
  });

  it("resolves duplicates once (ticker case and $ ignored), keeping each item's own query", async () => {
    const calls = stubFetch(defaultUpstream);
    const b: any = await (await batch(`$JUP,JUP,$jup,${USDC},${USDC},$WIF`)).json();
    expect(jupCalls(calls)).toHaveLength(3);
    expect(b.results).toHaveLength(6);
    expect(b.results.map((r: any) => r.result.query.value)).toEqual(["JUP", "JUP", "jup", USDC, USDC, "WIF"]);
    expect(b.results[2].result.best.mint).toBe(JUP);
    expect(b.results[4].result.best.mint).toBe(USDC);
  });

  it("mixes tickers, mints and invalid items; bad items get a per-item BAD_REQUEST", async () => {
    const calls = stubFetch(defaultUpstream);
    const res = await batch(`$TSLAx,bo nk,${CLONE},,..%2Fetc,${"A".repeat(70)},${USDC}`);
    expect(res.status).toBe(200);
    const b: any = await res.json();
    expect(b.results).toHaveLength(7);
    const [tslax, space, clone, empty, junk, long, usdc] = b.results;
    expect(tslax.result.query).toEqual({ kind: "ticker", value: "TSLAx" });
    expect(tslax.result.best.scouterCheck).toBe("VERIFIED");
    expect(clone.result.query).toEqual({ kind: "mint", value: CLONE });
    expect(clone.result.best.scouterCheck).toBe("COPYCAT");
    expect(usdc.result.best.mint).toBe(USDC);
    for (const bad of [space, empty, junk, long]) {
      expect(bad.result).toBeNull();
      expect(bad.error.code).toBe("BAD_REQUEST");
      expect(bad.error.message).toMatch(/mint address or a ticker/);
    }
    expect(empty.q).toBe("");
    expect(jupCalls(calls)).toHaveLength(3); // invalid items never reach upstream
  });

  it("isolates one item's upstream failure; canonical tickers still fall back", async () => {
    stubFetch((u) => {
      const q = u.searchParams.get("query");
      if (u.host === "api.jup.ag" && (q === "ZZTOP" || q === "BONK")) return json({ code: 429 }, 429);
      if (u.host === "api.jup.ag" && q === "NOPE") return json({}, 503);
      return undefined;
    }, defaultUpstream);
    const res = await batch("$JUP,$ZZTOP,BONK,NOPE");
    expect(res.status).toBe(200);
    const [jup, zz, bonk, nope] = ((await res.json()) as any).results;
    expect(jup.result.best.mint).toBe(JUP);
    expect(jup.result.partial).toBe(false);
    expect(zz).toEqual({ q: "$ZZTOP", result: null, error: { code: "UPSTREAM_JUPITER", message: "jupiter rate limit reached, retry shortly" } });
    expect(bonk.result.partial).toBe(true);
    expect(bonk.result.best.mint).toBe("DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263");
    expect(nope.error).toEqual({ code: "UPSTREAM_JUPITER", message: "jupiter returned 503" });
  });

  it("caps upstream concurrency", async () => {
    let inFlight = 0;
    let peak = 0;
    stubFetch(async (u) => {
      inFlight++;
      peak = Math.max(peak, inFlight);
      await new Promise((r) => setTimeout(r, 10));
      inFlight--;
      return json([{ id: TSLAX, symbol: u.searchParams.get("query") }]);
    });
    const res = await batch("A1,A2,A3,A4,A5,A6,A7,A8");
    expect(((await res.json()) as any).results).toHaveLength(8);
    expect(peak).toBe(BATCH_CONCURRENCY);
  });

  it("rejects the request as a whole: missing/empty q, over 8 items, unknown params", async () => {
    const calls = stubFetch();
    const nine = Array.from({ length: 9 }, (_, i) => `T${i}`).join(",");
    for (const p of [
      "/v1/resolve/batch",
      "/v1/resolve/batch?q=",
      `/v1/resolve/batch?q=${nine}`,
      `/v1/resolve/batch?q=$JUP,$JUP,$JUP,$JUP,$JUP,$JUP,$JUP,$JUP,$JUP`,
      "/v1/resolve/batch?q=BONK&foo=1",
      `/v1/resolve/batch?q=${"A".repeat(600)}`,
    ]) {
      const res = await call(p);
      expect(res.status, p).toBe(400);
      expect(((await res.json()) as any).error.code, p).toBe("BAD_REQUEST");
    }
    expect(calls).toHaveLength(0);
  });

  it("accepts exactly 8 items", async () => {
    stubFetch(defaultUpstream);
    const res = await batch("$JUP,BONK,$WIF,USDC,$TSLAx,SOL,NVDAx,AAPLx");
    expect(res.status).toBe(200);
    expect(((await res.json()) as any).results).toHaveLength(8);
  });

  it("counts as one request against the per-IP limiter", async () => {
    stubFetch(defaultUpstream);
    const keys: string[] = [];
    const env = makeEnv({
      RATE_LIMITER: {
        limit: async ({ key }) => {
          keys.push(key);
          return { success: true };
        },
      },
    });
    const res = await call("/v1/resolve/batch?q=%24JUP,BONK,%24WIF", { headers: { "cf-connecting-ip": "203.0.113.9" } }, env);
    expect(res.status).toBe(200);
    expect(keys).toEqual(["ip:203.0.113.9"]);
  });
});
