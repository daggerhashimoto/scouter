import { describe, expect, it } from "vitest";
import { computeFairPrice, fromBaseUnits } from "../src/fairPrice";
import { parseTokenPrices } from "../src/services";
import { SOL, USDC, fx } from "./helpers";

describe("fair-price math", () => {
  it("only warns above 300 bps even when display rounding and floating point disagree", () => {
    const compare = (outAmount: string) => computeFairPrice({
      inAmount: "1000000000", outAmount, inDecimals: 9, outDecimals: 6, cgInputUsd: 1, cgOutputUsd: 1,
    });
    expect(compare("970000")).toMatchObject({ warning: false, spreadBps: 300 });
    expect(compare("969999")).toMatchObject({ warning: true, spreadBps: 300.01 });
    expect(compare("1000000")).toMatchObject({ warning: false, spreadBps: 0 });
    expect(compare("1005000")).toMatchObject({ warning: false, spreadBps: -50 });
    expect(compare("995000")).toMatchObject({ warning: false, spreadBps: 50 });
  });
  it("base units", () => {
    expect(fromBaseUnits("12000000", 9)).toBeCloseTo(0.012, 12);
    expect(fromBaseUnits("711002", 6)).toBeCloseTo(0.711002, 12);
    expect(fromBaseUnits("5", 0)).toBe(5);
    expect(fromBaseUnits("1", 8)).toBeCloseTo(1e-8, 15);
  });

  it("fixture SOL->USDC quote is slightly better than CG spot (negative spread, no warning)", () => {
    const prices = parseTokenPrices(fx.gtPrice, [SOL, USDC]);
    const fp = computeFairPrice({
      inAmount: fx.jupOrder.inAmount,
      outAmount: fx.jupOrder.outAmount,
      inDecimals: 9,
      outDecimals: 6,
      cgInputUsd: prices[SOL].usd,
      cgOutputUsd: prices[USDC].usd,
    })!;
    expect(fp.label).toBe("Scouter fair-price check");
    expect(fp.quoteValueInUsd).toBeCloseTo(0.012 * 59.0605479258079, 5);
    expect(fp.quoteValueOutUsd).toBeCloseTo(0.711002 * 0.998378719409532, 5);
    expect(fp.spreadBps).toBeLessThan(0);
    expect(fp.spreadBps).toBeGreaterThan(-25);
    expect(fp.warning).toBe(false);
  });

  it("warns when the quote is > 300 bps worse than spot", () => {
    const fp = computeFairPrice({ inAmount: "1000000", outAmount: "960000", inDecimals: 6, outDecimals: 6, cgInputUsd: 1, cgOutputUsd: 1 })!;
    expect(fp.spreadBps).toBeCloseTo(400, 6);
    expect(fp.warning).toBe(true);
    // 140 bps: the healthy SOL -> BONK quote that used to trip the old 100 bps line
    const ok = computeFairPrice({ inAmount: "1000000", outAmount: "986000", inDecimals: 6, outDecimals: 6, cgInputUsd: 1, cgOutputUsd: 1 })!;
    expect(ok.warning).toBe(false);
  });

  it("returns null when any input is missing", () => {
    const base = { inAmount: "1", outAmount: "1", inDecimals: 6, outDecimals: 6, cgInputUsd: 1, cgOutputUsd: 1 };
    expect(computeFairPrice({ ...base, cgInputUsd: null })).toBeNull();
    expect(computeFairPrice({ ...base, outDecimals: null })).toBeNull();
    expect(computeFairPrice({ ...base, inAmount: undefined })).toBeNull();
    expect(computeFairPrice({ ...base, cgOutputUsd: 0 })).toBeNull();
  });
});
