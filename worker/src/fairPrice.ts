/**
 * "Scouter fair-price check": compares Jupiter's quote to CoinGecko spot.
 *   quoteValueInUsd  = inAmount  / 10^inDecimals  * cgInputUsd
 *   quoteValueOutUsd = outAmount / 10^outDecimals * cgOutputUsd
 *   spreadBps = (quoteValueInUsd - quoteValueOutUsd) / quoteValueInUsd * 10_000
 * Positive spread = you receive less USD value than you give (quote worse than CG spot).
 * Negative spread = quote is better than CG spot. warning = spreadBps > 300.
 * 300 bps, not 100: two CoinGecko spot prices can each lag Jupiter's live route by ~0.5-1%,
 * so a healthy SOL -> BONK quote showed 140 bps on the device (2026-12-11).
 */

export const FAIR_PRICE_WARN_BPS = 300;

export interface FairPrice {
  cgInputUsd: number;
  cgOutputUsd: number;
  quoteValueInUsd: number;
  quoteValueOutUsd: number;
  spreadBps: number;
  warning: boolean;
  label: "Scouter fair-price check";
}

/** Convert an integer base-unit string to a float in UI units without losing magnitude. */
export function fromBaseUnits(amount: string, decimals: number): number {
  if (!Number.isInteger(decimals) || decimals < 0 || decimals > 255 || !/^\d{1,20}$/.test(amount)) return NaN;
  const s = amount.padStart(decimals + 1, "0");
  const whole = s.slice(0, s.length - decimals);
  const frac = decimals > 0 ? s.slice(s.length - decimals) : "";
  return Number(`${whole}.${frac || "0"}`);
}

function round(n: number, dp: number): number {
  const f = 10 ** dp;
  return Math.round(n * f) / f;
}

export function computeFairPrice(p: {
  inAmount: unknown;
  outAmount: unknown;
  inDecimals: number | null;
  outDecimals: number | null;
  cgInputUsd: number | null;
  cgOutputUsd: number | null;
}): FairPrice | null {
  if (typeof p.inAmount !== "string" || typeof p.outAmount !== "string") return null;
  if (p.inDecimals === null || p.outDecimals === null) return null;
  if (p.cgInputUsd === null || p.cgOutputUsd === null) return null;
  if (!(p.cgInputUsd > 0) || !(p.cgOutputUsd > 0)) return null;
  const inUi = fromBaseUnits(p.inAmount, p.inDecimals);
  const outUi = fromBaseUnits(p.outAmount, p.outDecimals);
  if (!Number.isFinite(inUi) || !Number.isFinite(outUi) || inUi <= 0 || outUi <= 0) return null;
  const vin = inUi * p.cgInputUsd;
  const vout = outUi * p.cgOutputUsd;
  const spreadBps = ((vin - vout) / vin) * 10_000;
  if (![vin, vout, spreadBps].every((value) => Number.isFinite(value * 1e6))) return null;
  return {
    cgInputUsd: p.cgInputUsd,
    cgOutputUsd: p.cgOutputUsd,
    quoteValueInUsd: round(vin, 6),
    quoteValueOutUsd: round(vout, 6),
    spreadBps: round(spreadBps, 2),
    // Compare the values before rounding. Subtracting 0.97 from 1 yields 300.0000000000003 bps.
    warning: vout * 10_000 < vin * (10_000 - FAIR_PRICE_WARN_BPS),
    label: "Scouter fair-price check",
  };
}
