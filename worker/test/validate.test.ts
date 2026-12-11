import { describe, expect, it } from "vitest";
import {
  base58Decode,
  executeBodySchema,
  isSolanaAddress,
  orderQuerySchema,
  parseResolveQuery,
  pricesQuerySchema,
  tokenQuerySchema,
} from "../src/validate";
import { SOL, TSLAX, USDC } from "./helpers";

const ALPHA = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
function b58(bytes: Uint8Array): string {
  let n = 0n;
  for (const b of bytes) n = n * 256n + BigInt(b);
  let out = "";
  while (n > 0n) {
    out = ALPHA[Number(n % 58n)] + out;
    n /= 58n;
  }
  for (const b of bytes) {
    if (b !== 0) break;
    out = "1" + out;
  }
  return out;
}

describe("base58 / address validation", () => {
  it("accepts real 32-byte mints", () => {
    for (const m of [SOL, USDC, TSLAX, "11111111111111111111111111111111"]) {
      expect(isSolanaAddress(m)).toBe(true);
      expect(base58Decode(m)!.length).toBe(32);
    }
  });
  it("rejects bad alphabet, wrong length and wrong byte count", () => {
    expect(isSolanaAddress("0OIl" + SOL.slice(4))).toBe(false); // 0 O I l are not base58
    expect(isSolanaAddress(SOL.slice(0, 31))).toBe(false);
    expect(isSolanaAddress(SOL + "1")).toBe(false);
    expect(isSolanaAddress("zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz")).toBe(false); // 44 chars but >32 bytes
    expect(isSolanaAddress("../../etc/passwd")).toBe(false);
  });
});

describe("resolve query parsing", () => {
  it("parses mints and tickers", () => {
    expect(parseResolveQuery(TSLAX)).toEqual({ kind: "mint", mint: TSLAX });
    expect(parseResolveQuery("$TSLAx")).toEqual({ kind: "ticker", ticker: "TSLAx" });
    expect(parseResolveQuery("BONK")).toEqual({ kind: "ticker", ticker: "BONK" });
  });
  it("rejects junk", () => {
    for (const q of ["", "$", "$$BONK", "TOOLONGTICKER1", "bo nk", "bonk!", "a/b", "?x=1"]) {
      expect(parseResolveQuery(q)).toBeNull();
    }
  });
});

describe("query schemas", () => {
  it("prices: dedupes, caps at 30, rejects bad mints and extra keys", () => {
    expect(pricesQuerySchema.parse({ mints: `${SOL},${USDC},${SOL}` }).mints).toEqual([SOL, USDC]);
    const addrs = Array.from({ length: 31 }, (_, i) => b58(Uint8Array.from({ length: 32 }, (_, j) => (i * 7 + j + 1) % 256)));
    for (const a of addrs) expect(isSolanaAddress(a)).toBe(true);
    expect(pricesQuerySchema.safeParse({ mints: addrs.slice(0, 30).join(",") }).success).toBe(true);
    expect(pricesQuerySchema.safeParse({ mints: addrs.join(",") }).success).toBe(false);
    expect(pricesQuerySchema.safeParse({ mints: `${SOL},nope` }).success).toBe(false);
    expect(pricesQuerySchema.safeParse({ mints: SOL, extra: "1" }).success).toBe(false);
  });
  it("order: requires valid mints, positive integer amount, no extra keys", () => {
    const ok = { inputMint: SOL, outputMint: USDC, amount: "12000000" };
    expect(orderQuerySchema.safeParse(ok).success).toBe(true);
    expect(orderQuerySchema.safeParse({ ...ok, taker: USDC }).success).toBe(true);
    expect(orderQuerySchema.safeParse({ ...ok, amount: "0" }).success).toBe(false);
    expect(orderQuerySchema.safeParse({ ...ok, amount: "1.5" }).success).toBe(false);
    expect(orderQuerySchema.safeParse({ ...ok, amount: "-1" }).success).toBe(false);
    expect(orderQuerySchema.safeParse({ ...ok, amount: "99999999999999999999" }).success).toBe(false); // > u64
    expect(orderQuerySchema.safeParse({ ...ok, outputMint: SOL }).success).toBe(false);
    expect(orderQuerySchema.safeParse({ ...ok, slippageBps: "5000" }).success).toBe(false);
    expect(orderQuerySchema.safeParse({ ...ok, taker: "x" }).success).toBe(false);
  });
  it("token tf: intraday, daily, 1w and 1mo; junk and case variants rejected", () => {
    for (const tf of ["5m", "15m", "1h", "4h", "1d", "1w", "1mo"]) expect(tokenQuerySchema.safeParse({ tf }).success, tf).toBe(true);
    expect(tokenQuerySchema.safeParse({}).success).toBe(true);
    for (const tf of ["1M", "1W", "1D", "2w", "1month", "1mo ", "7d", "", "1w,1mo"]) {
      expect(tokenQuerySchema.safeParse({ tf }).success, tf).toBe(false);
    }
  });
  it("execute body: base64 + requestId only", () => {
    const tx = "A".repeat(200);
    expect(executeBodySchema.safeParse({ signedTransaction: tx, requestId: "01a260fc-55e8-741b" }).success).toBe(true);
    expect(executeBodySchema.safeParse({ signedTransaction: "not base64!!", requestId: "x" }).success).toBe(false);
    expect(executeBodySchema.safeParse({ signedTransaction: tx, requestId: "x", extra: 1 }).success).toBe(false);
    expect(executeBodySchema.safeParse({ signedTransaction: "A".repeat(5000), requestId: "x" }).success).toBe(false);
    expect(executeBodySchema.safeParse({ signedTransaction: tx, requestId: "../x" }).success).toBe(false);
  });
});
