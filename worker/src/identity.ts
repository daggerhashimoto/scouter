import { address, createSolanaRpc } from "@solana/kit";
import { getPrimarySkrDomain, getSkrDomains } from "@solana-mobile/skr-domain";
import { hasSeekerGenesisToken } from "@solana-mobile/skr-genesis-token";
import { cached, type CacheCtx, type CacheStatus } from "./cache";
import type { Env } from "./env";
import { UpstreamError } from "./errors";

/**
 * Seeker identity lookup:
 *  - Seeker Genesis Token (Token-2022 SGT group) via @solana-mobile/skr-genesis-token
 *  - Primary ".skr" domain via @solana-mobile/skr-domain
 *
 * Privacy: the wallet address and resolved domain are never logged.
 */

export const DEFAULT_SOLANA_RPC_URL = "https://api.mainnet-beta.solana.com";
export const IDENTITY_TTL_SEC = 600;
const IDENTITY_TIMEOUT_MS = 8000;

export interface WalletIdentity {
  /** true = holds a Seeker Genesis Token, false = none, null = RPC failed while .skr succeeded. */
  hasSgt: boolean | null;
  /** Primary ".skr" domain (e.g. "alice.skr"), or null when absent / NFT-wrapped / RPC failed. */
  skrDomain: string | null;
}

export function solanaRpcUrl(env: Env): string {
  const url = env.SOLANA_RPC_URL?.trim();
  return url && url !== "" ? url : DEFAULT_SOLANA_RPC_URL;
}

/** NFT-wrapped .skr names are unsupported by @solana-mobile/skr-domain; treat as no primary domain. */
function isUnsupportedWrappedSkr(err: unknown): boolean {
  return err instanceof Error && err.message.includes("NFT-wrapped .skr names are not supported");
}

/** Extract an HTTP-like status from a @solana/kit RPC failure (0 = network/timeout). */
export function rpcErrorStatus(err: unknown): number {
  const ctx = (err as { context?: Record<string, unknown> } | null)?.context;
  if (typeof ctx?.statusCode === "number" && ctx.statusCode > 0) return ctx.statusCode;
  if (typeof ctx?.__code === "number") {
    return ctx.__code === -32005 ? 429 : 502;
  }
  const msg = err instanceof Error ? err.message : "";
  if (/\b429\b|too many requests/i.test(msg)) return 429;
  return 0;
}

function logSolanaUpstream(route: string, status: number): void {
  console.warn(JSON.stringify({ msg: "upstream_error", route, upstream: "solana", status }));
}

/**
 * Resolves the wallet's primary `.skr` domain, falling back to its owned `.skr` names
 * (many Seeker wallets own a Seeker ID `.skr` without having set a TLD House MainDomain).
 */
async function lookupSkrDomain(
  rpc: ReturnType<typeof createSolanaRpc>,
  owner: ReturnType<typeof address>,
  abortSignal: AbortSignal,
): Promise<string | null> {
  const primary = await getPrimarySkrDomain(rpc, owner, { abortSignal }).catch((e) => {
    if (isUnsupportedWrappedSkr(e)) return null;
    throw e;
  });
  if (primary) return primary;
  const owned = await getSkrDomains(rpc, owner, { abortSignal }).catch(() => []);
  return owned[0] ?? null;
}

/**
 * Fetches both SGT ownership and `.skr` domain in parallel, cached per address for 10 min.
 * If only one RPC call fails and no stale complete cache entry exists, degrades cleanly without
 * caching the partial answer. If both fail and no stale entry exists, throws UpstreamError (→ 502).
 */
export async function getWalletIdentity(
  ctx: CacheCtx,
  route: string,
  addr: string,
): Promise<{ value: WalletIdentity; status: CacheStatus; partial: boolean }> {
  let partial: WalletIdentity | null = null;
  try {
    const res = await cached(ctx, `identity:v2:${addr}`, IDENTITY_TTL_SEC, async (): Promise<WalletIdentity> => {
      const rpc = createSolanaRpc(solanaRpcUrl(ctx.env));
      const owner = address(addr);
      const signal = AbortSignal.timeout(IDENTITY_TIMEOUT_MS);

      const [sgtRes, skrRes] = await Promise.allSettled([
        hasSeekerGenesisToken(rpc, owner, { abortSignal: signal }),
        lookupSkrDomain(rpc, owner, signal),
      ]);

      if (sgtRes.status === "fulfilled" && skrRes.status === "fulfilled") {
        return { hasSgt: sgtRes.value, skrDomain: skrRes.value };
      }

      const firstErr = sgtRes.status === "rejected" ? sgtRes.reason : (skrRes as PromiseRejectedResult).reason;
      const status = rpcErrorStatus(firstErr);
      logSolanaUpstream(route, status);

      if (sgtRes.status === "fulfilled" || skrRes.status === "fulfilled") {
        partial = {
          hasSgt: sgtRes.status === "fulfilled" ? sgtRes.value : null,
          skrDomain: skrRes.status === "fulfilled" ? skrRes.value : null,
        };
      }
      throw new UpstreamError("solana", status);
    });
    return { ...res, partial: false };
  } catch (err) {
    if (partial !== null) return { value: partial, status: "MISS", partial: true };
    throw err;
  }
}
