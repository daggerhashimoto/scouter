import { describe, expect, it } from "vitest";
import { hoursSince, parseAuthority, parseHolders, pickTopPool } from "../src/hud";
import { scouterCheck, type CheckInput } from "../src/scouterCheck";
import { TSLAX, fx } from "./helpers";

const NOW = Date.parse("2026-12-10T18:00:00Z");

function tslaxInput(over: Partial<CheckInput> = {}): CheckInput {
  const info = (fx.gtInfoTslax as any).data.attributes;
  const pool = pickTopPool(fx.gtTokenTslax, TSLAX)!;
  return {
    isCanonical: true,
    isVerified: true,
    mintAuthority: parseAuthority(info.mint_authority),
    freezeAuthority: parseAuthority(info.freeze_authority),
    liquidityUsd: pool.reserveUsd,
    hasPool: true,
    top10Pct: parseHolders(fx.gtInfoTslax).top10Pct,
    gtScore: info.gt_score,
    poolAgeHours: hoursSince(pool.createdAt, NOW),
    infoAvailable: true,
    ...over,
  };
}

describe("Scouter check rules (fixtures)", () => {
  it("keeps known risks if the pool lookup fails", () => {
    const check = scouterCheck(tslaxInput({
      isCanonical: false, isVerified: false, mintAuthority: true, hasPool: false, poolUnavailable: true,
    }));
    expect(check.verdict).toBe("DANGER");
    expect(check.reasons[0]).toMatch(/Mint authority/);
    expect(check.reasons).toContain("Couldn’t load pool data");
    expect(check.reasons).not.toContain("No liquidity pool found");
  });

  it("TSLAx (canonical): authorities ignored; top-10 concentration is info only → SAFE", () => {
    const r = scouterCheck(tslaxInput());
    expect(r.label).toBe("Scouter check");
    expect(r.verdict).toBe("SAFE");
    expect(r.reasons.join(" ")).toMatch(/Top 10 holders own 65\.9%/);
    expect(r.reasons.join(" ")).not.toMatch(/inflated|frozen/);
    expect(r.reasons.join(" ")).toMatch(/Issuer keeps mint\/freeze authority/);
  });

  it("top-10 concentration > 50% lowers an unverified token to at least CAUTION", () => {
    const r = scouterCheck(
      tslaxInput({ isCanonical: false, isVerified: false, mintAuthority: false, freezeAuthority: false }),
    );
    expect(r.verdict).toBe("CAUTION");
    expect(r.reasons[0]).toMatch(/Top 10 holders own 65\.9%/);
  });

  it("same data on an unverified clone: DANGER for mint + freeze authority", () => {
    const r = scouterCheck(tslaxInput({ isCanonical: false, isVerified: false }));
    expect(r.verdict).toBe("DANGER");
    expect(r.reasons.some((x) => /Mint authority/.test(x))).toBe(true);
    expect(r.reasons.some((x) => /Freeze authority/.test(x))).toBe(true);
  });

  it("liquidity thresholds: <10k DANGER, <100k CAUTION", () => {
    expect(scouterCheck(tslaxInput({ top10Pct: 10, liquidityUsd: 3_060 })).verdict).toBe("DANGER");
    expect(scouterCheck(tslaxInput({ top10Pct: 10, liquidityUsd: 50_000 })).verdict).toBe("CAUTION");
    expect(scouterCheck(tslaxInput({ top10Pct: 10, liquidityUsd: 5e6 })).verdict).toBe("SAFE");
  });

  it("gt score, pool age and missing pool", () => {
    expect(scouterCheck(tslaxInput({ top10Pct: 10, gtScore: 20 })).reasons[0]).toMatch(/GeckoTerminal score: 20/);
    expect(scouterCheck(tslaxInput({ top10Pct: 10, poolAgeHours: 3 })).verdict).toBe("CAUTION");
    expect(scouterCheck(tslaxInput({ hasPool: false, liquidityUsd: null })).verdict).toBe("DANGER");
  });

  it("all-null inputs do not crash and do not invent risk", () => {
    const r = scouterCheck({
      isCanonical: false,
      isVerified: null,
      mintAuthority: null,
      freezeAuthority: null,
      liquidityUsd: null,
      hasPool: true,
      top10Pct: null,
      gtScore: null,
      poolAgeHours: null,
      infoAvailable: true,
    });
    expect(r.verdict).toBe("SAFE");
    expect(r.reasons).toContain("Not verified on Jupiter");
  });

  it("untrusted token with failed info call is never SAFE; trusted one is unaffected", () => {
    const base = { mintAuthority: null, freezeAuthority: null, top10Pct: null, gtScore: null, infoAvailable: false, liquidityUsd: 5e6 };
    const r = scouterCheck(tslaxInput({ ...base, isCanonical: false, isVerified: false }));
    expect(r.verdict).toBe("CAUTION");
    expect(r.reasons[0]).toMatch(/Safety data unavailable/);
    expect(scouterCheck(tslaxInput(base)).verdict).toBe("SAFE");
  });

  it("pickTopPool prefers a major-quote pool and otherwise falls back to GT order", () => {
    expect(pickTopPool(fx.gtTokenTslax, TSLAX)!.name).toBe("TSLAx / USDC");
    // SOL's live top pools were all junk MONERO/SOL; nothing major → first in GT order (route pins SOL instead)
    expect(pickTopPool(fx.gtTokenSol, "So11111111111111111111111111111111111111112")!.name).toBe("MONERO / SOL");
    expect(pickTopPool({ data: {} }, TSLAX)).toBeNull();
  });

  it("parseAuthority handles GT strings, booleans, addresses", () => {
    expect(parseAuthority("yes")).toBe(true);
    expect(parseAuthority("no")).toBe(false);
    expect(parseAuthority("unknown")).toBeNull();
    expect(parseAuthority(null)).toBeNull();
    expect(parseAuthority(false)).toBe(false);
    expect(parseAuthority("7pt9tkctJPK7PPNQJ77GKg8ZffSF6QxoMiCFYHxrtaCj")).toBe(true);
  });
});
