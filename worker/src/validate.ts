import { z } from "zod";

const B58_ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
const B58_MAP: Record<string, number> = Object.fromEntries(
  [...B58_ALPHABET].map((ch, i) => [ch, i]),
);

/** Decodes base58; returns null on any invalid character. */
export function base58Decode(s: string): Uint8Array | null {
  if (s.length === 0) return new Uint8Array(0);
  const bytes: number[] = [];
  for (const ch of s) {
    const v = B58_MAP[ch];
    if (v === undefined) return null;
    let carry = v;
    for (let i = 0; i < bytes.length; i++) {
      carry += bytes[i] * 58;
      bytes[i] = carry & 0xff;
      carry >>= 8;
    }
    while (carry > 0) {
      bytes.push(carry & 0xff);
      carry >>= 8;
    }
  }
  for (const ch of s) {
    if (ch !== "1") break;
    bytes.push(0);
  }
  return Uint8Array.from(bytes.reverse());
}

/** A Solana public key: base58, 32–44 chars, decodes to exactly 32 bytes. */
export function isSolanaAddress(s: string): boolean {
  if (s.length < 32 || s.length > 44) return false;
  const b = base58Decode(s);
  return b !== null && b.length === 32;
}

export const addressSchema = z
  .string()
  .refine(isSolanaAddress, { message: "must be a base58 Solana address (32 bytes)" });

/** Ticker: optional leading $, then 1–12 alphanumerics. Returns the bare ticker. */
export const TICKER_RE = /^\$?([A-Za-z0-9]{1,12})$/;

export type ResolveQuery =
  | { kind: "mint"; mint: string }
  | { kind: "ticker"; ticker: string };

export function parseResolveQuery(raw: string): ResolveQuery | null {
  const q = raw.trim();
  if (isSolanaAddress(q)) return { kind: "mint", mint: q };
  const m = TICKER_RE.exec(q);
  if (m) return { kind: "ticker", ticker: m[1] };
  return null;
}

export const resolveQuerySchema = z
  .object({ q: z.string().min(1).max(64) })
  .strict();

/**
 * /v1/resolve/batch: 1–8 comma-separated items, each judged per item by the /v1/resolve rules.
 * Items are split on "," without filtering, so item i always maps to result i (an empty item gets
 * its own error). The cap counts items as sent, duplicates included.
 */
export const MAX_BATCH_ITEMS = 8;
export const resolveBatchQuerySchema = z
  .object({
    q: z
      .string()
      .min(1)
      .max(MAX_BATCH_ITEMS * 65)
      .transform((s) => s.split(","))
      .pipe(z.array(z.string()).max(MAX_BATCH_ITEMS, { message: `at most ${MAX_BATCH_ITEMS} items` })),
  })
  .strict();

/** 1w and 1mo are built by the Worker from daily candles (candles.ts). Not "1M": it must not
 * differ from a minute code only by case. */
export const TIMEFRAMES = ["5m", "15m", "1h", "4h", "1d", "1w", "1mo"] as const;
export type Timeframe = (typeof TIMEFRAMES)[number];

export const tokenQuerySchema = z
  .object({ tf: z.enum(TIMEFRAMES).optional() })
  .strict();

/** Comma-separated mints, trimmed and de-duplicated, 1..max entries. */
function mintListSchema(max: number) {
  return z
    .string()
    .min(32)
    .max(45 * max)
    .transform((s) => [...new Set(s.split(",").map((x) => x.trim()).filter(Boolean))])
    .pipe(z.array(addressSchema).min(1).max(max));
}

export const MAX_PRICE_MINTS = 30;
export const pricesQuerySchema = z.object({ mints: mintListSchema(MAX_PRICE_MINTS) }).strict();

export const MAX_WALLET_MINTS = 10;
export const walletQuerySchema = z.object({ mints: mintListSchema(MAX_WALLET_MINTS).optional() }).strict();
export const walletParamSchema = addressSchema;

/** Base units: positive integer, no leading zeros, fits in u64. */
const U64_MAX = 18446744073709551615n;
export const amountSchema = z
  .string()
  .regex(/^[1-9][0-9]{0,19}$/, { message: "must be a positive integer in base units" })
  .refine((s) => /^\d{1,20}$/.test(s) && BigInt(s) <= U64_MAX, { message: "exceeds u64" });

export const orderQuerySchema = z
  .object({
    inputMint: addressSchema,
    outputMint: addressSchema,
    amount: amountSchema,
    taker: addressSchema.optional(),
  })
  .strict()
  .refine((o) => o.inputMint !== o.outputMint, { message: "inputMint and outputMint must differ" });

/** Max body bytes accepted by /v1/swap/execute. A v0 tx is ≤1232 bytes → ≤1644 base64 chars. */
export const EXECUTE_MAX_BODY_BYTES = 8 * 1024;
export const executeBodySchema = z
  .object({
    signedTransaction: z
      .string()
      .min(100)
      .max(4096)
      .regex(/^[A-Za-z0-9+/]+={0,2}$/, { message: "must be base64" }),
    requestId: z
      .string()
      .min(1)
      .max(128)
      .regex(/^[A-Za-z0-9_-]+$/, { message: "invalid requestId" }),
  })
  .strict();

export const mintParamSchema = addressSchema;
