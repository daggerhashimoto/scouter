/**
 * "Scouter check": Scouter's own verdict built from CoinGecko (GeckoTerminal) and Jupiter
 * inputs. It is NOT a CoinGecko field and must always be labelled "Scouter check".
 *
 * Rules (first matching level wins; all triggered reasons are listed, DANGER reasons first):
 *
 * Trusted = canonical (Scouter's hardcoded list) OR Jupiter isVerified === true.
 * Authority flags only count against tokens that are NOT trusted: USDC, xStocks and other
 * issuer-managed tokens legitimately keep mint/freeze authority.
 *
 * DANGER if any of:
 *   - not trusted AND mint authority present        (supply can be inflated)
 *   - not trusted AND freeze authority present      (holders can be frozen)
 *   - top-pool liquidity < $10k
 *   - no liquidity pool found at all
 * CAUTION if any of:
 *   - pool information could not be loaded
 *   - not trusted AND the token-info call (authorities, holders, GT score) failed: we cannot
 *     vouch for it, so never SAFE (addition beyond the original brief)
 *   - not trusted AND top 10 holders own > 50% of supply (for trusted tokens it is an info note)
 *   - GeckoTerminal GT score < 40
 *   - top-pool liquidity < $100k
 *   - top pool created < 24h ago
 * SAFE otherwise.
 *
 * Missing inputs (null) never trigger a rule; they are simply skipped.
 * Informational notes (e.g. "issuer keeps mint authority") are appended after risk reasons.
 */

export type Verdict = "SAFE" | "CAUTION" | "DANGER";

export interface CheckInput {
  isCanonical: boolean;
  isVerified: boolean | null;
  mintAuthority: boolean | null;
  freezeAuthority: boolean | null;
  liquidityUsd: number | null;
  hasPool: boolean;
  poolUnavailable?: boolean;
  top10Pct: number | null;
  holderCount?: number | null;
  gtScore: number | null;
  poolAgeHours: number | null;
  /** false when the CoinGecko token-info call failed (authorities/holders/GT score unknown) */
  infoAvailable: boolean;
}

export interface ScouterCheck {
  verdict: Verdict;
  reasons: string[];
  label: "Scouter check";
}

export const LIQ_DANGER_USD = 10_000;
export const LIQ_CAUTION_USD = 100_000;
export const TOP10_CAUTION_PCT = 50;
export const GT_SCORE_CAUTION = 40;
export const POOL_AGE_CAUTION_H = 24;

export function fmtUsd(n: number): string {
  if (n >= 1e9) return `$${(n / 1e9).toFixed(2)}B`;
  if (n >= 1e6) return `$${(n / 1e6).toFixed(2)}M`;
  if (n >= 1e3) return `$${(n / 1e3).toFixed(1)}k`;
  return `$${n.toFixed(0)}`;
}

export function scouterCheck(i: CheckInput): ScouterCheck {
  const trusted = i.isCanonical || i.isVerified === true;
  const danger: string[] = [];
  const caution: string[] = [];
  const info: string[] = [];

  if (!trusted && i.mintAuthority === true) {
    danger.push("Mint authority is active on an unverified token: supply can be inflated");
  }
  if (!trusted && i.freezeAuthority === true) {
    danger.push("Freeze authority is active on an unverified token: your tokens could be frozen");
  }
  if (i.poolUnavailable) {
    caution.push("Couldn’t load pool data");
  } else if (!i.hasPool) {
    danger.push("No liquidity pool found");
  } else if (i.liquidityUsd !== null && i.liquidityUsd < LIQ_DANGER_USD) {
    danger.push(`Very thin liquidity: ${fmtUsd(i.liquidityUsd)} in the top pool`);
  } else if (i.liquidityUsd !== null && i.liquidityUsd < LIQ_CAUTION_USD) {
    caution.push(`Low liquidity: ${fmtUsd(i.liquidityUsd)} in the top pool`);
  }
  if (!trusted && !i.infoAvailable) {
    caution.push("Safety data unavailable (authorities, holders): treat as unchecked");
  }
  if (i.top10Pct !== null && i.top10Pct > TOP10_CAUTION_PCT) {
    // For trusted tokens the top holders are usually exchanges, stake pools or the issuer's
    // custody, so concentration is shown as information rather than lowering the verdict.
    const n = i.holderCount && i.holderCount > 0 ? Math.min(10, i.holderCount) : 10;
    (trusted ? info : caution).push(`Top ${n} ${n === 1 ? "holder owns" : "holders own"} ${i.top10Pct.toFixed(1)}% of supply`);
  }
  if (i.gtScore !== null && i.gtScore < GT_SCORE_CAUTION) {
    caution.push(`Low GeckoTerminal score: ${Math.round(i.gtScore)}/100`);
  }
  if (i.poolAgeHours !== null && i.poolAgeHours < POOL_AGE_CAUTION_H) {
    caution.push(`Top pool is new: created ${Math.max(0, Math.floor(i.poolAgeHours))}h ago`);
  }

  if (i.isCanonical) info.push("On Scouter's canonical token list");
  else if (i.isVerified === true) info.push("Verified on Jupiter");
  else info.push("Not verified on Jupiter");
  if (trusted && (i.mintAuthority === true || i.freezeAuthority === true)) {
    info.push("Issuer keeps mint/freeze authority (normal for stablecoins and tokenized stocks)");
  }
  if (i.mintAuthority === false && i.freezeAuthority === false) {
    info.push("Mint and freeze authority are revoked");
  }

  const verdict: Verdict = danger.length ? "DANGER" : caution.length ? "CAUTION" : "SAFE";
  return { verdict, reasons: [...danger, ...caution, ...info], label: "Scouter check" };
}
