export interface RateLimiter {
  limit(options: { key: string }): Promise<{ success: boolean }>;
}

export interface Env {
  /** Required secret. Jupiter API key (header x-api-key). */
  JUPITER_API_KEY?: string;
  /** Optional secret. When set, CoinGecko Pro (Analyst) onchain API is used; otherwise public GeckoTerminal. */
  COINGECKO_API_KEY?: string;
  VERSION?: string;
  SOLANA_RPC_URL?: string;
  /** "off" disables both cache layers (used by tests). */
  SCOUTER_CACHE?: string;
  RATE_LIMITER?: RateLimiter;
}

export type Mode = "analyst" | "public";

export const ATTRIBUTION = "Data by CoinGecko API";

/** Mode switches purely on presence of a non-empty CoinGecko key. */
export function modeOf(env: Env): Mode {
  return env.COINGECKO_API_KEY && env.COINGECKO_API_KEY.trim() !== "" ? "analyst" : "public";
}

export type AppEnv = { Bindings: Env };
