export type ErrorCode =
  | "BAD_REQUEST"
  | "NOT_FOUND"
  | "RATE_LIMITED"
  | "PAYLOAD_TOO_LARGE"
  | "UPSTREAM_COINGECKO"
  | "UPSTREAM_JUPITER"
  | "UPSTREAM_JUPITER_REJECTED"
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
    public upstream: "coingecko" | "jupiter",
    public status: number,
    public body?: unknown,
  ) {
    super(`${upstream} upstream error ${status}`);
  }
}
