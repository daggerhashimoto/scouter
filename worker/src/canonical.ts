/**
 * Hardcoded canonical tokens. Every mint below was checked against Jupiter
 * tokens/v2/search on 2026-12-10 (isVerified: true, exact mint match).
 * `ticker` is the normalized lookup key (case-insensitive, no leading $).
 */
export interface CanonicalToken {
  ticker: string;
  mint: string;
  symbol: string;
  name: string;
  decimals: number;
  tokenProgram: string;
}

export const TOKEN_PROGRAM = "TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA";
export const TOKEN_2022_PROGRAM = "TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb";

export const SOL_MINT = "So11111111111111111111111111111111111111112";
export const USDC_MINT = "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v";
export const USDT_MINT = "Es9vMFrzaCERmJfrF4H2FYD4KCoNkY11McCe8BenwNYB";

export const CANONICAL: readonly CanonicalToken[] = [
  { ticker: "sol", mint: SOL_MINT, symbol: "SOL", name: "Wrapped SOL", decimals: 9, tokenProgram: TOKEN_PROGRAM },
  { ticker: "usdc", mint: USDC_MINT, symbol: "USDC", name: "USD Coin", decimals: 6, tokenProgram: TOKEN_PROGRAM },
  { ticker: "usdt", mint: USDT_MINT, symbol: "USDT", name: "Tether USD", decimals: 6, tokenProgram: TOKEN_PROGRAM },
  { ticker: "jup", mint: "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN", symbol: "JUP", name: "Jupiter", decimals: 6, tokenProgram: TOKEN_PROGRAM },
  { ticker: "bonk", mint: "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263", symbol: "Bonk", name: "Bonk", decimals: 5, tokenProgram: TOKEN_PROGRAM },
  { ticker: "wif", mint: "EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm", symbol: "$WIF", name: "dogwifhat", decimals: 6, tokenProgram: TOKEN_PROGRAM },
  // Backed xStocks (Token-2022; they legitimately keep mint + freeze authority)
  { ticker: "nvdax", mint: "Xsc9qvGR1efVDFGLrVsmkzv3qi45LTBjeUKSPmx9qEh", symbol: "NVDAx", name: "NVIDIA xStock", decimals: 8, tokenProgram: TOKEN_2022_PROGRAM },
  { ticker: "tslax", mint: "XsDoVfqeBukxuZHWhdvWHBhgEHjGNst4MLodqsJHzoB", symbol: "TSLAx", name: "Tesla xStock", decimals: 8, tokenProgram: TOKEN_2022_PROGRAM },
  { ticker: "aaplx", mint: "XsbEhLAtcf6HdfpFZ5xEMdqW8nfAvcsP5bdudRLJzJp", symbol: "AAPLx", name: "Apple xStock", decimals: 8, tokenProgram: TOKEN_2022_PROGRAM },
  { ticker: "spyx", mint: "XsoCS1TfEyfFhfvj8EtZ528L3CaKBDBRqRapnBbDF2W", symbol: "SPYx", name: "SP500 xStock", decimals: 8, tokenProgram: TOKEN_2022_PROGRAM },
  { ticker: "mstrx", mint: "XsP7xzNPvEHS1m6qfanPUGjNmdnmsLKEoNAnHjdxxyZ", symbol: "MSTRx", name: "MicroStrategy xStock", decimals: 8, tokenProgram: TOKEN_2022_PROGRAM },
  { ticker: "coinx", mint: "Xs7ZdzSHLU9ftNJsii5fCeJhoRWSC32SQGzGQtePxNu", symbol: "COINx", name: "Coinbase xStock", decimals: 8, tokenProgram: TOKEN_2022_PROGRAM },
];

const BY_MINT = new Map(CANONICAL.map((t) => [t.mint, t]));
const BY_TICKER = new Map(CANONICAL.map((t) => [t.ticker, t]));

/** Normalize a symbol for comparison: trim, strip leading $, lowercase. */
export function normSymbol(s: string | null | undefined): string {
  return (s ?? "").trim().replace(/^\$+/, "").toLowerCase();
}

export function canonicalByMint(mint: string): CanonicalToken | undefined {
  return BY_MINT.get(mint);
}

export function canonicalByTicker(ticker: string): CanonicalToken | undefined {
  return BY_TICKER.get(normSymbol(ticker));
}

export function isCanonicalMint(mint: string): boolean {
  return BY_MINT.has(mint);
}
