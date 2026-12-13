import { describe, expect, it } from "vitest";
import { normSymbol } from "../src/canonical";
import { rankCandidates, type JupToken } from "../src/resolve";
import { TSLAX, USDC, fx } from "./helpers";

const tslax = fx.jupTslax as JupToken[];

describe("resolve ranking", () => {
  it("requires an explicit choice for a partial match or two verified variants", () => {
    const one = { id: "A", symbol: "$SKR", isVerified: true };
    const ticker = { kind: "ticker" as const, ticker: "skr" };
    expect(rankCandidates([{ ...one, symbol: "SKRD" }], ticker).best).toBeNull();
    expect(rankCandidates([one, { ...one, id: "a", symbol: "skr" }], ticker).best).toBeNull();
    expect(rankCandidates([one], ticker).best?.mint).toEqual("A");
  });

  it("TSLAx: canonical first, clones flagged and counted from data", () => {
    const r = rankCandidates(tslax, { kind: "ticker", ticker: "TSLAx" });
    expect(r.best?.mint).toBe(TSLAX);
    expect(r.best?.scouterCheck).toBe("VERIFIED");
    expect(r.best?.isCanonical).toBe(true);
    expect(r.best?.isToken2022).toBe(true);
    const expectedClones = tslax.filter((t) => normSymbol(t.symbol) === "tslax" && t.isVerified !== true).length;
    expect(expectedClones).toBeGreaterThan(0);
    expect(r.clonesFiltered).toBe(expectedClones);
    expect(r.candidates.filter((c) => c.scouterCheck === "COPYCAT").length).toBe(expectedClones);
  });

  it("a clone with absurd liquidity never outranks the canonical token", () => {
    const fake: JupToken = { id: "6zfd78M9dhxXL8P6TZuFrsT6HAs5BkucXEaVMRbapump", symbol: "TSLAX", name: "Tesla xStock", liquidity: 1e12, usdPrice: 351 };
    const r = rankCandidates([fake, ...tslax.filter((t) => t.id !== fake.id)], { kind: "ticker", ticker: "tslax" });
    expect(r.candidates[0].mint).toBe(TSLAX);
    const fakeOut = r.candidates.find((c) => c.mint === fake.id)!;
    expect(fakeOut.scouterCheck).toBe("COPYCAT");
    const idxCanon = r.candidates.findIndex((c) => c.mint === TSLAX);
    const idxFake = r.candidates.findIndex((c) => c.mint === fake.id);
    expect(idxCanon).toBeLessThan(idxFake);
  });

  it("USDC beats higher-liquidity verified lookalikes (jlUSDC)", () => {
    const r = rankCandidates(fx.jupUsdc as JupToken[], { kind: "ticker", ticker: "USDC" });
    expect(r.best?.mint).toBe(USDC);
    expect(r.best?.symbol).toBe("USDC");
  });

  it("JUP beats JupSOL/JupUSD/jlUSDC", () => {
    const r = rankCandidates(fx.jupJup as JupToken[], { kind: "ticker", ticker: "JUP" });
    expect(r.best?.mint).toBe("JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN");
  });

  it("matches Jupiter's 'Bonk' and '$WIF' symbols case-insensitively", () => {
    expect(rankCandidates(fx.jupBonk as JupToken[], { kind: "ticker", ticker: "BONK" }).best?.mint).toBe(
      "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
    );
    expect(rankCandidates(fx.jupWif as JupToken[], { kind: "ticker", ticker: "WIF" }).best?.mint).toBe(
      "EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm",
    );
  });

  it("injects the canonical token when Jupiter returns nothing", () => {
    const r = rankCandidates([], { kind: "ticker", ticker: "TSLAx" });
    expect(r.best?.mint).toBe(TSLAX);
    expect(r.clonesFiltered).toBe(0);
  });

  it("mint query of a clone: queried token first, marked COPYCAT", () => {
    const clone = tslax.find((t) => t.isVerified !== true && normSymbol(t.symbol) === "tslax")!;
    const r = rankCandidates([clone], { kind: "mint", mint: clone.id });
    expect(r.best?.mint).toBe(clone.id);
    expect(r.best?.scouterCheck).toBe("COPYCAT");
  });

  it("unknown unverified ticker is UNVERIFIED, not COPYCAT", () => {
    const t: JupToken = { id: "HSwBnbLRMeyxfYGwjwLegCYViHGjSDzkt3oZ4MhYpump", symbol: "ZZTOP", name: "zz", liquidity: 5 };
    const r = rankCandidates([t], { kind: "ticker", ticker: "ZZTOP" });
    expect(r.best?.scouterCheck).toBe("UNVERIFIED");
    expect(r.clonesFiltered).toBe(0);
  });
});
