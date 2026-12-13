import {
  CANONICAL,
  TOKEN_2022_PROGRAM,
  canonicalByMint,
  canonicalByTicker,
  normSymbol,
  type CanonicalToken,
} from "./canonical";
import type { ResolveQuery } from "./validate";

/** Subset of a Jupiter tokens/v2 search result we rely on. Absent fields are common on unverified tokens. */
export interface JupToken {
  id: string;
  symbol?: string;
  name?: string;
  icon?: string | null;
  decimals?: number;
  isVerified?: boolean | null;
  tokenProgram?: string;
  liquidity?: number | null;
  usdPrice?: number | null;
}

export type CandidateCheck = "VERIFIED" | "UNVERIFIED" | "COPYCAT";

export interface Candidate {
  mint: string;
  symbol: string;
  name: string;
  icon: string | null;
  decimals: number | null;
  isVerified: boolean;
  isCanonical: boolean;
  isToken2022: boolean;
  liquidityUsd: number | null;
  priceUsd: number | null;
  scouterCheck: CandidateCheck;
}

export interface ResolveResult {
  query: { kind: "mint" | "ticker"; value: string };
  candidates: Candidate[];
  best: Candidate | null;
  clonesFiltered: number;
}

function num(v: unknown): number | null {
  return typeof v === "number" && Number.isFinite(v) ? v : null;
}

function fromJup(t: JupToken): Omit<Candidate, "scouterCheck"> {
  const canon = canonicalByMint(t.id);
  return {
    mint: t.id,
    symbol: t.symbol ?? canon?.symbol ?? "",
    name: t.name ?? canon?.name ?? "",
    icon: t.icon ?? null,
    decimals: typeof t.decimals === "number" ? t.decimals : (canon?.decimals ?? null),
    // Jupiter omits isVerified (not null/false) on unverified tokens: only `true` counts.
    isVerified: t.isVerified === true,
    isCanonical: canon !== undefined,
    isToken2022: (t.tokenProgram ?? canon?.tokenProgram) === TOKEN_2022_PROGRAM,
    liquidityUsd: num(t.liquidity),
    priceUsd: num(t.usdPrice),
  };
}

function fromCanonical(c: CanonicalToken): Omit<Candidate, "scouterCheck"> {
  return {
    mint: c.mint,
    symbol: c.symbol,
    name: c.name,
    icon: null,
    decimals: c.decimals,
    isVerified: true,
    isCanonical: true,
    isToken2022: c.tokenProgram === TOKEN_2022_PROGRAM,
    liquidityUsd: null,
    priceUsd: null,
  };
}

/**
 * Ranking (lower tier first, then liquidity desc within a tier):
 *   mint query: the queried mint is always first.
 *   0  exact-symbol canonical
 *   1  exact-symbol Jupiter-verified
 *   2  exact-symbol unverified that is NOT a copycat (only possible when no trusted token has that symbol)
 *   3  other verified/canonical (different symbol, e.g. jlUSDC for "USDC")
 *   4  other unverified
 *   5  COPYCAT: unverified, non-canonical, same symbol as a trusted token
 * An unverified token can therefore never outrank a canonical/verified token with
 * the same symbol, whatever its liquidity.
 *
 * scouterCheck per candidate:
 *   VERIFIED   canonical (Scouter list) or Jupiter isVerified
 *   COPYCAT    not trusted, and its symbol (case-insensitive, $ stripped) equals the symbol of a
 *              trusted candidate in this result or of any canonical token
 *   UNVERIFIED otherwise
 * clonesFiltered = number of COPYCAT candidates (computed, never hardcoded).
 */
export function rankCandidates(tokens: JupToken[], q: ResolveQuery, evidence: JupToken[] = []): ResolveResult {
  const byMint = new Map<string, Omit<Candidate, "scouterCheck">>();
  for (const t of tokens) {
    if (t && typeof t.id === "string" && !byMint.has(t.id)) byMint.set(t.id, fromJup(t));
  }
  // Inject the canonical entry if Jupiter's page omitted it (or Jupiter failed).
  const canon = q.kind === "ticker" ? canonicalByTicker(q.ticker) : canonicalByMint(q.mint);
  if (canon && !byMint.has(canon.mint)) byMint.set(canon.mint, fromCanonical(canon));

  const base = [...byMint.values()];
  const trusted = (c: Omit<Candidate, "scouterCheck">) => c.isCanonical || c.isVerified;
  // Never copy a different query's candidates into this page. Share only exact identities.
  const verified = new Map<string, Set<string>>();
  const add = (symbol: string, mint: string) => {
    const key = normSymbol(symbol);
    if (!key || !mint) return;
    if (!verified.has(key)) verified.set(key, new Set());
    verified.get(key)!.add(mint);
  };
  for (const c of CANONICAL) add(c.symbol, c.mint);
  for (const c of base) if (trusted(c)) add(c.symbol, c.mint);
  for (const t of evidence) if (t.isVerified === true && t.symbol) add(t.symbol, t.id);

  const candidates: Candidate[] = base.map((c) => {
    const matches = verified.get(normSymbol(c.symbol));
    const isVerified = c.isVerified || (!c.isCanonical && !!matches?.has(c.mint));
    return {
      ...c, isVerified,
      scouterCheck: c.isCanonical || isVerified ? "VERIFIED" : matches?.size ? "COPYCAT" : "UNVERIFIED",
    };
  });

  const target = q.kind === "ticker" ? normSymbol(q.ticker) : null;
  const tier = (c: Candidate): number => {
    if (q.kind === "mint" && c.mint === q.mint) return -1;
    if (c.scouterCheck === "COPYCAT") return 5;
    const exact = target !== null && normSymbol(c.symbol) === target;
    if (exact && c.isCanonical) return 0;
    if (exact && c.isVerified) return 1;
    if (exact) return 2;
    if (trusted(c)) return 3;
    return 4;
  };
  candidates.sort((a, b) => tier(a) - tier(b) || (b.liquidityUsd ?? -1) - (a.liquidityUsd ?? -1));

  let best: Candidate | null = null;
  const top = candidates[0];
  if (top) {
    if (q.kind === "mint") best = top.mint === q.mint ? top : null;
    else if (tier(top) <= 2 && (verified.get(normSymbol(q.ticker))?.size ?? 0) < 2) best = top;
  }
  const clonesFiltered = candidates.filter((c) => c.scouterCheck === "COPYCAT" && c !== best).length;

  return {
    query: { kind: q.kind, value: q.kind === "mint" ? q.mint : q.ticker },
    candidates,
    best,
    clonesFiltered,
  };
}
