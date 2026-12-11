export type ErrorCode =
  | "BAD_REQUEST"
  | "NOT_FOUND"
  | "RATE_LIMITED"
  | "PAYLOAD_TOO_LARGE"
  | "UPSTREAM_COINGECKO"
  | "UPSTREAM_JUPITER"
  | "UPSTREAM_JUPITER_REJECTED"
  | "UPSTREAM_SOLANA"
  | "UPSTREAM_TIMEOUT"
  | "CONFIG"
  | "INTERNAL";

export class ApiError extends Error {
  constructor(
    public status: number,
    public code: ErrorCode,
    message: string,
    public details?: unknown,
  ) {
    super(message);
  }
}

export function errorBody(code: ErrorCode, message: string, details?: unknown) {
  return details === undefined
    ? { error: { code, message } }
    : { error: { code, message, details } };
}

/** Thrown by upstream helpers; carries the upstream HTTP status (0 = network/timeout). */
export class UpstreamError extends Error {
  constructor(
    public upstream: "coingecko" | "jupiter" | "solana",
    public status: number,
    public body?: unknown,
  ) {
    super(`${upstream} upstream error ${status}`);
  }
}

/**
 * HTTP status + error body for a known error, or null for anything else (an INTERNAL bug).
 * Shared by the global error handler and the per-item errors of /v1/resolve/batch.
 */
export function knownErrorResponse(err: unknown): { status: number; body: ReturnType<typeof errorBody> } | null {
  if (err instanceof ApiError) return { status: err.status, body: errorBody(err.code, err.message, err.details) };
  if (err instanceof UpstreamError) {
    const code: ErrorCode =
      err.upstream === "coingecko"
        ? "UPSTREAM_COINGECKO"
        : err.upstream === "jupiter"
          ? "UPSTREAM_JUPITER"
          : "UPSTREAM_SOLANA";
    const msg =
      err.status === 0
        ? `${err.upstream} did not respond in time`
        : err.status === 429
          ? `${err.upstream} rate limit reached, retry shortly`
          : `${err.upstream} returned ${err.status}`;
    return { status: 502, body: errorBody(err.status === 0 ? "UPSTREAM_TIMEOUT" : code, msg) };
  }
  return null;
}
