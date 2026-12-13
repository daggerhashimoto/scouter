import { cached, type CacheCtx } from "./cache";
import { TOKEN_2022_PROGRAM } from "./canonical";

/**
 * Solana Token-2022 mint extension inspection via JSON-RPC `getAccountInfo` (`jsonParsed`).
 * Detects the Solana equivalents of honeypots and hidden transfer taxes:
 *   - `transferFeeConfig` (hidden % tax on buys/sells/transfers)
 *   - `permanentDelegate` (issuer can burn or seize tokens from any holder's wallet)
 *   - `transferHook`      (custom program executes on every transfer and can block sells)
 *   - `defaultAccountState` ("frozen" freezes newly created token accounts by default)
 *
 * Only runs when `SOLANA_RPC_URL` is configured and the token is known to use Token-2022.
 * Never throws to callers; RPC issues degrade to `null`.
 */

export const EXTENSIONS_TTL_SEC = 300;
const EXTENSIONS_TIMEOUT_MS = 2500;

export interface MintExtensions {
  transferFeeBps: number | null;
  permanentDelegate: boolean;
  transferHook: boolean;
  defaultFrozen: boolean;
}

export function parseMintExtensions(rpcBody: unknown): MintExtensions | null {
  const value = (rpcBody as any)?.result?.value;
  if (!value || typeof value !== "object") return null;
  if (value.owner !== TOKEN_2022_PROGRAM) return null;
  const exts = value.data?.parsed?.info?.extensions;
  if (!Array.isArray(exts)) {
    return { transferFeeBps: null, permanentDelegate: false, transferHook: false, defaultFrozen: false };
  }

  let transferFeeBps: number | null = null;
  let permanentDelegate = false;
  let transferHook = false;
  let defaultFrozen = false;

  for (const item of exts) {
    if (!item || typeof item !== "object") continue;
    const ext = item.extension;
    const state = item.state;
    if (!state || typeof state !== "object") continue;

    if (ext === "transferFeeConfig") {
      const bps =
        state.newerTransferFee?.transferFeeBasisPoints ??
        state.olderTransferFee?.transferFeeBasisPoints;
      if (typeof bps === "number" && Number.isFinite(bps) && bps >= 0) {
        transferFeeBps = Math.round(bps);
      }
    } else if (ext === "permanentDelegate") {
      if (typeof state.delegate === "string" && state.delegate.trim() !== "") {
        permanentDelegate = true;
      }
    } else if (ext === "transferHook") {
      if (typeof state.programId === "string" && state.programId.trim() !== "") {
        transferHook = true;
      }
    } else if (ext === "defaultAccountState") {
      if (typeof state.accountState === "string" && state.accountState.toLowerCase() === "frozen") {
        defaultFrozen = true;
      }
    }
  }

  return { transferFeeBps, permanentDelegate, transferHook, defaultFrozen };
}

export async function getMintExtensions(ctx: CacheCtx, route: string, mint: string): Promise<MintExtensions | null> {
  const rpcUrl = ctx.env.SOLANA_RPC_URL?.trim();
  if (!rpcUrl) return null;
  try {
    const res = await cached(ctx, `sol:ext:v1:${mint}`, EXTENSIONS_TTL_SEC, async () => {
      const r = await fetch(rpcUrl, {
        method: "POST",
        headers: { "content-type": "application/json", accept: "application/json" },
        body: JSON.stringify({
          jsonrpc: "2.0",
          id: 1,
          method: "getAccountInfo",
          params: [mint, { encoding: "jsonParsed", commitment: "confirmed" }],
        }),
        signal: AbortSignal.timeout(EXTENSIONS_TIMEOUT_MS),
      });
      if (!r.ok) {
        await r.body?.cancel().catch(() => {});
        console.warn(JSON.stringify({ msg: "upstream_error", route, upstream: "solana", status: r.status }));
        throw new Error(`solana rpc ${r.status}`);
      }
      const body = await r.json();
      if ((body as any)?.error) throw new Error("solana rpc error");
      return parseMintExtensions(body);
    });
    return res.value;
  } catch {
    return null;
  }
}
