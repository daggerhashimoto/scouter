import {
  address,
  getAddressEncoder,
  getBase64Decoder,
  getProgramDerivedAddress,
  getU16Encoder,
  getU32Encoder,
  getU64Encoder,
  getUtf8Encoder,
} from "@solana/kit";
import {
  ANS_PROGRAM_ADDRESS,
  NAME_HOUSE_PROGRAM_ADDRESS,
  SKR_PARENT,
  SKR_TLD_HOUSE,
  TLD_HOUSE_PROGRAM_ADDRESS,
  getSkrNameAddress,
} from "@solana-mobile/skr-domain";
import { SGT_GROUP_ADDRESS, TOKEN_2022_PROGRAM_ADDRESS } from "@solana-mobile/skr-genesis-token";
import { afterEach, describe, expect, it, vi } from "vitest";
import { redactPath } from "../src/wallet";
import { call, json, makeEnv, stubFetch, type Handler } from "./helpers";

afterEach(() => vi.restoreAllMocks());

const SEEKER = "6tZT9AUcQn4iHMH79YZEXSy55kDLQ4VbA3PMtfLVNsFX";
const OTHER = "BTRmtKFCu7QSVNHQJiHbn5xVurtPJv6zuDZZmQAYCivf";
const SGT_MINT = "9xQeWvG816bUx9EPjHmaT23yvVM2ZWbrrpZb9PusVFin";
const OTHER_MINT = "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN";
const TOKEN_ACCOUNT = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263";

const addrEnc = getAddressEncoder();
const u16Enc = getU16Encoder();
const u32Enc = getU32Encoder();
const u64Enc = getU64Encoder();
const utf8Enc = getUtf8Encoder();
const b64Dec = getBase64Decoder();

/** Builds raw bytes of a Token-2022 mint with MetadataPointer (18) + TokenGroupMember (23) extensions. */
function buildToken2022MintBytes(opts: { group: string; metadata: string; memberNumber?: bigint }): string {
  // 165-byte base mint + 1-byte account type (1=Mint) + TLV(18, len=64) + TLV(23, len=72)
  const buf = new Uint8Array(166 + 4 + 64 + 4 + 72);
  buf[165] = 1; // ACCOUNT_TYPE_MINT
  let off = 166;
  // MetadataPointer (type 18, len 64): authority(32) + metadataAddress(32)
  buf.set(u16Enc.encode(18), off);
  buf.set(u16Enc.encode(64), off + 2);
  buf.set(addrEnc.encode(address(opts.metadata)), off + 4 + 32);
  off += 4 + 64;
  // TokenGroupMember (type 23, len 72): mint(32) + group(32) + memberNumber(8)
  buf.set(u16Enc.encode(23), off);
  buf.set(u16Enc.encode(72), off + 2);
  buf.set(addrEnc.encode(address(opts.group)), off + 4 + 32);
  buf.set(u64Enc.encode(opts.memberNumber ?? 42n), off + 4 + 64);
  return b64Dec.decode(buf);
}

/** Builds raw bytes of a TLD House MainDomain account. */
function buildMainDomainBytes(nameAccount: string, tld: string, domain: string): string {
  const tldBytes = utf8Enc.encode(tld);
  const domBytes = utf8Enc.encode(domain);
  const buf = new Uint8Array(8 + 32 + 4 + tldBytes.length + 4 + domBytes.length);
  // Anchor discriminator of MainDomain
  buf.set([109, 239, 227, 199, 98, 226, 66, 175], 0);
  buf.set(addrEnc.encode(address(nameAccount)), 8);
  let off = 40;
  buf.set(u32Enc.encode(tldBytes.length), off);
  buf.set(tldBytes, off + 4);
  off += 4 + tldBytes.length;
  buf.set(u32Enc.encode(domBytes.length), off);
  buf.set(domBytes, off + 4);
  return b64Dec.decode(buf);
}

/** Builds raw bytes of a 200-byte AllDomains NameRecordHeader. */
function buildNameRecordBytes(opts: { owner: string; parent?: string; expiresAt?: bigint }): string {
  const buf = new Uint8Array(200);
  buf.set(addrEnc.encode(address(opts.parent ?? SKR_PARENT)), 8);
  buf.set(addrEnc.encode(address(opts.owner)), 40);
  buf.set(u64Enc.encode(opts.expiresAt ?? 0n), 104);
  return b64Dec.decode(buf);
}

async function mainDomainPda(wallet: string): Promise<string> {
  const [pda] = await getProgramDerivedAddress({
    programAddress: TLD_HOUSE_PROGRAM_ADDRESS,
    seeds: ["main_domain", addrEnc.encode(address(wallet))],
  });
  return pda;
}

async function nftRecordPda(nameAccount: string): Promise<string> {
  const [nameHouse] = await getProgramDerivedAddress({
    programAddress: NAME_HOUSE_PROGRAM_ADDRESS,
    seeds: ["name_house", addrEnc.encode(SKR_TLD_HOUSE)],
  });
  const [nftRecord] = await getProgramDerivedAddress({
    programAddress: NAME_HOUSE_PROGRAM_ADDRESS,
    seeds: ["nft_record", addrEnc.encode(nameHouse), addrEnc.encode(address(nameAccount))],
  });
  return nftRecord;
}

interface RpcMock {
  host?: string;
  tokenAccounts?: { pubkey: string; mint: string; amount: string }[];
  programAccounts?: { pubkey: string; data: string }[];
  accounts?: Record<string, { owner: string; data: string } | null>;
  onMethod?: (method: string, params: unknown[]) => Response | undefined;
}

function rpcResponse(id: unknown, result: unknown): Response {
  return json({ jsonrpc: "2.0", id, result });
}

function makeRpcHandler(cfg: RpcMock): Handler {
  const wantHost = cfg.host ?? "api.mainnet-beta.solana.com";
  return (url, init) => {
    if (url.host !== wantHost) return undefined;
    const req = JSON.parse(String(init?.body ?? "{}"));
    const { id, method, params } = req as { id: unknown; method: string; params: unknown[] };
    const override = cfg.onMethod?.(method, params);
    if (override) return override;

    if (method === "getTokenAccountsByOwner") {
      const value = (cfg.tokenAccounts ?? []).map((t) => ({
        pubkey: t.pubkey,
        account: {
          executable: false,
          lamports: 2039280,
          owner: TOKEN_2022_PROGRAM_ADDRESS,
          rentEpoch: 0,
          space: 165,
          data: {
            program: "spl-token-2022",
            space: 165,
            parsed: {
              type: "account",
              info: {
                mint: t.mint,
                owner: params[0],
                tokenAmount: { amount: t.amount, decimals: 0, uiAmount: Number(t.amount), uiAmountString: t.amount },
              },
            },
          },
        },
      }));
      return rpcResponse(id, { context: { slot: 1 }, value });
    }

    if (method === "getAccountInfo") {
      const pubkey = String(params[0]);
      const acc = cfg.accounts?.[pubkey] ?? null;
      return rpcResponse(id, {
        context: { slot: 1 },
        value: acc
          ? { executable: false, lamports: 1000, owner: acc.owner, rentEpoch: 0, space: 200, data: [acc.data, "base64"] }
          : null,
      });
    }

    if (method === "getProgramAccounts") {
      const value = (cfg.programAccounts ?? []).map((a) => ({
        pubkey: a.pubkey,
        account: { executable: false, lamports: 1000, owner: ANS_PROGRAM_ADDRESS, rentEpoch: 0, space: 8, data: [a.data, "base64"] },
      }));
      return rpcResponse(id, value);
    }

    if (method === "getMultipleAccounts") {
      const keys = (params[0] as string[]) ?? [];
      const value = keys.map((k) => {
        const acc = cfg.accounts?.[k] ?? null;
        return acc
          ? { executable: false, lamports: 1000, owner: acc.owner, rentEpoch: 0, space: 300, data: [acc.data, "base64"] }
          : null;
      });
      return rpcResponse(id, { context: { slot: 1 }, value });
    }

    return undefined;
  };
}

describe("GET /v1/identity/:addr", () => {
  it("Seeker wallet with SGT + primary .skr domain", async () => {
    const mainPda = await mainDomainPda(SEEKER);
    const namePda = await getSkrNameAddress("alice.skr");
    stubFetch(
      makeRpcHandler({
        tokenAccounts: [{ pubkey: TOKEN_ACCOUNT, mint: SGT_MINT, amount: "1" }],
        accounts: {
          [SGT_MINT]: {
            owner: TOKEN_2022_PROGRAM_ADDRESS,
            data: buildToken2022MintBytes({ group: SGT_GROUP_ADDRESS, metadata: SGT_GROUP_ADDRESS }),
          },
          [mainPda]: {
            owner: TLD_HOUSE_PROGRAM_ADDRESS,
            data: buildMainDomainBytes(namePda, ".skr", "alice"),
          },
          [namePda]: {
            owner: ANS_PROGRAM_ADDRESS,
            data: buildNameRecordBytes({ owner: SEEKER }),
          },
        },
      }),
    );

    const res = await call(`/v1/identity/${SEEKER}`);
    expect(res.status).toBe(200);
    expect(res.headers.get("cache-control")).toBe("private, max-age=600");
    const body = await res.json();
    expect(body).toEqual({
      hasSgt: true,
      skrDomain: "alice.skr",
      partial: false,
      stale: false,
      mode: "public",
    });
    expect(JSON.stringify(body)).not.toContain(SEEKER);
    expect(body).not.toHaveProperty("attribution");
  });

  it("plain wallet with no Token-2022 accounts and no MainDomain", async () => {
    stubFetch(makeRpcHandler({ tokenAccounts: [], accounts: {} }));
    const res = await call(`/v1/identity/${OTHER}`);
    expect(res.status).toBe(200);
    expect(await res.json()).toEqual({
      hasSgt: false,
      skrDomain: null,
      partial: false,
      stale: false,
      mode: "public",
    });
  });

  it("ignores empty SGT account and non-SGT Token-2022 mints", async () => {
    stubFetch(
      makeRpcHandler({
        tokenAccounts: [
          { pubkey: TOKEN_ACCOUNT, mint: SGT_MINT, amount: "0" },
          { pubkey: OTHER, mint: OTHER_MINT, amount: "5" },
        ],
        accounts: {
          [OTHER_MINT]: {
            owner: TOKEN_2022_PROGRAM_ADDRESS,
            data: buildToken2022MintBytes({ group: OTHER, metadata: OTHER }),
          },
        },
      }),
    );
    const body = await (await call(`/v1/identity/${SEEKER}`)).json();
    expect(body).toEqual({ hasSgt: false, skrDomain: null, partial: false, stale: false, mode: "public" });
  });

  it("returns skrDomain null when domain transferred, expired, or non-.skr TLD", async () => {
    const mainPda = await mainDomainPda(SEEKER);
    const namePda = await getSkrNameAddress("alice.skr");
    // Transferred to OTHER
    stubFetch(
      makeRpcHandler({
        accounts: {
          [mainPda]: { owner: TLD_HOUSE_PROGRAM_ADDRESS, data: buildMainDomainBytes(namePda, ".skr", "alice") },
          [namePda]: { owner: ANS_PROGRAM_ADDRESS, data: buildNameRecordBytes({ owner: OTHER }) },
        },
      }),
    );
    expect((await (await call(`/v1/identity/${SEEKER}`)).json() as any).skrDomain).toBeNull();
    vi.restoreAllMocks();

    // Expired
    stubFetch(
      makeRpcHandler({
        accounts: {
          [mainPda]: { owner: TLD_HOUSE_PROGRAM_ADDRESS, data: buildMainDomainBytes(namePda, ".skr", "alice") },
          [namePda]: { owner: ANS_PROGRAM_ADDRESS, data: buildNameRecordBytes({ owner: SEEKER, expiresAt: 1000n }) },
        },
      }),
    );
    expect((await (await call(`/v1/identity/${SEEKER}`)).json() as any).skrDomain).toBeNull();
    vi.restoreAllMocks();

    // Non-.skr TLD (.sol)
    stubFetch(
      makeRpcHandler({
        accounts: {
          [mainPda]: { owner: TLD_HOUSE_PROGRAM_ADDRESS, data: buildMainDomainBytes(namePda, ".sol", "alice") },
        },
      }),
    );
    expect((await (await call(`/v1/identity/${SEEKER}`)).json() as any).skrDomain).toBeNull();
  });

  it("treats NFT-wrapped .skr domain as null without failing SGT", async () => {
    const mainPda = await mainDomainPda(SEEKER);
    const namePda = await getSkrNameAddress("alice.skr");
    const wrappedOwner = await nftRecordPda(namePda);
    stubFetch(
      makeRpcHandler({
        tokenAccounts: [{ pubkey: TOKEN_ACCOUNT, mint: SGT_MINT, amount: "1" }],
        accounts: {
          [SGT_MINT]: {
            owner: TOKEN_2022_PROGRAM_ADDRESS,
            data: buildToken2022MintBytes({ group: SGT_GROUP_ADDRESS, metadata: SGT_GROUP_ADDRESS }),
          },
          [mainPda]: { owner: TLD_HOUSE_PROGRAM_ADDRESS, data: buildMainDomainBytes(namePda, ".skr", "alice") },
          [namePda]: { owner: ANS_PROGRAM_ADDRESS, data: buildNameRecordBytes({ owner: wrappedOwner }) },
        },
      }),
    );
    const res = await call(`/v1/identity/${SEEKER}`);
    expect(res.status).toBe(200);
    expect(res.headers.get("cache-control")).toBe("private, max-age=600");
    expect(await res.json()).toEqual({ hasSgt: true, skrDomain: null, partial: false, stale: false, mode: "public" });
  });

  it("keeps a failed owned-domain lookup partial instead of clearing saved identity", async () => {
    vi.spyOn(console, "warn").mockImplementation(() => {});
    stubFetch(makeRpcHandler({
      onMethod: (method) => method === "getProgramAccounts" ? json({ error: "unavailable" }, 503) : undefined,
    }));
    const res = await call(`/v1/identity/${SEEKER}`);
    expect(res.status).toBe(200);
    expect(res.headers.get("cache-control")).toBe("no-store");
    expect(await res.json()).toMatchObject({ hasSgt: false, skrDomain: null, partial: true });
  });

  it("partial RPC failure degrades gracefully without caching", async () => {
    vi.spyOn(console, "warn").mockImplementation(() => {});
    const mainPda = await mainDomainPda(SEEKER);
    const namePda = await getSkrNameAddress("alice.skr");
    stubFetch(
      makeRpcHandler({
        accounts: {
          [mainPda]: { owner: TLD_HOUSE_PROGRAM_ADDRESS, data: buildMainDomainBytes(namePda, ".skr", "alice") },
          [namePda]: { owner: ANS_PROGRAM_ADDRESS, data: buildNameRecordBytes({ owner: SEEKER }) },
        },
        onMethod: (m) => (m === "getTokenAccountsByOwner" ? json({ error: "rate limited" }, 429) : undefined),
      }),
    );

    const res = await call(`/v1/identity/${SEEKER}`);
    expect(res.status).toBe(200);
    expect(res.headers.get("cache-control")).toBe("no-store");
    expect(await res.json()).toEqual({ hasSgt: null, skrDomain: "alice.skr", partial: true, stale: false, mode: "public" });
  });

  it("total RPC failure maps to 502 UPSTREAM_SOLANA/UPSTREAM_TIMEOUT and never leaks address", async () => {
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
    const error = vi.spyOn(console, "error").mockImplementation(() => {});
    const log = vi.spyOn(console, "log").mockImplementation(() => {});

    stubFetch(makeRpcHandler({ onMethod: () => json({ error: `bad ${SEEKER}` }, 429) }));
    const r429 = await call(`/v1/identity/${SEEKER}`);
    expect(r429.status).toBe(502);
    expect(r429.headers.get("cache-control")).toBeNull();
    const t429 = await r429.text();
    expect(JSON.parse(t429).error.code).toBe("UPSTREAM_SOLANA");
    expect(t429).not.toContain(SEEKER);
    vi.mocked(globalThis.fetch).mockRestore();

    stubFetch(() => {
      throw new TypeError(`network down for ${SEEKER}`);
    });
    const rNet = await call(`/v1/identity/${SEEKER}`);
    expect(rNet.status).toBe(502);
    const tNet = await rNet.text();
    expect(JSON.parse(tNet).error.code).toBe("UPSTREAM_TIMEOUT");
    expect(tNet).not.toContain(SEEKER);

    const logged = [...warn.mock.calls, ...error.mock.calls, ...log.mock.calls].flat().map(String).join("\n");
    expect(logged).toContain("upstream_error");
    expect(logged).not.toContain(SEEKER);
  });

  it("validation: bad address or unknown query param → 400 without RPC calls", async () => {
    const calls = stubFetch();
    for (const p of [
      "/v1/identity/notanaddress",
      `/v1/identity/${SEEKER}0`,
      `/v1/identity/..%2F..%2Fhealth`,
      `/v1/identity/${SEEKER}?foo=bar`,
    ]) {
      const res = await call(p);
      expect(res.status, p).toBe(400);
      const b: any = await res.json();
      expect(b.error.code, p).toBe("BAD_REQUEST");
      expect(b.error.message, p).not.toContain("notanaddress");
      expect(b.error.message, p).not.toContain(SEEKER);
    }
    expect(calls).toHaveLength(0);
  });

  it("uses SOLANA_RPC_URL when configured and caches per address", async () => {
    const { resetMemoryCache } = await import("../src/cache");
    const { app } = await import("../src/index");
    const { createExecutionContext, waitOnExecutionContext } = await import("cloudflare:test");
    resetMemoryCache();

    const env = makeEnv({ SCOUTER_CACHE: "on", SOLANA_RPC_URL: "https://rpc.example.test" });
    const calls = stubFetch(makeRpcHandler({ host: "rpc.example.test", tokenAccounts: [], accounts: {} }));
    const go = async (path: string) => {
      const ctx = createExecutionContext();
      const r = await app.fetch(new Request(`https://scouter.test${path}`), env, ctx);
      await waitOnExecutionContext(ctx);
      return r;
    };

    const r1 = await go(`/v1/identity/${SEEKER}`);
    const r2 = await go(`/v1/identity/${SEEKER}`);
    expect(r1.headers.get("x-scouter-cache")).toBe("MISS");
    expect(r2.headers.get("x-scouter-cache")).toMatch(/^HIT/);
    const afterFirst = calls.length;
    expect(afterFirst).toBe(3); // 1 getTokenAccountsByOwner + 1 getAccountInfo (MainDomain null) + 1 getProgramAccounts fallback
    expect(calls.every((c) => c.url.host === "rpc.example.test")).toBe(true);

    // Different wallet gets its own cache key
    await go(`/v1/identity/${OTHER}`);
    expect(calls.length).toBe(6);
  });

  it("falls back to owned .skr domain via getSkrDomains when no MainDomain is set", async () => {
    const namePda = await getSkrNameAddress("seekerfan.skr");
    const hash = new Uint8Array(
      await crypto.subtle.digest("SHA-256", utf8Enc.encode("ALT Name Service" + namePda)),
    );
    const [reversePda] = await getProgramDerivedAddress({
      programAddress: ANS_PROGRAM_ADDRESS,
      seeds: [hash, addrEnc.encode(SKR_TLD_HOUSE), new Uint8Array(32)],
    });
    const reverseBytes = new Uint8Array(200 + 32);
    reverseBytes.set(utf8Enc.encode("seekerfan"), 200);
    const expiresZero = b64Dec.decode(new Uint8Array(8));

    stubFetch(
      makeRpcHandler({
        tokenAccounts: [{ pubkey: TOKEN_ACCOUNT, mint: SGT_MINT, amount: "1" }],
        programAccounts: [{ pubkey: namePda, data: expiresZero }],
        accounts: {
          [SGT_MINT]: {
            owner: TOKEN_2022_PROGRAM_ADDRESS,
            data: buildToken2022MintBytes({ group: SGT_GROUP_ADDRESS, metadata: SGT_GROUP_ADDRESS }),
          },
          [reversePda]: {
            owner: ANS_PROGRAM_ADDRESS,
            data: b64Dec.decode(reverseBytes),
          },
        },
      }),
    );

    const res = await call(`/v1/identity/${SEEKER}`);
    expect(res.status).toBe(200);
    expect(await res.json()).toEqual({
      hasSgt: true,
      skrDomain: "seekerfan.skr",
      partial: false,
      stale: false,
      mode: "public",
    });
  });

  it("redactPath strips /v1/identity addresses", () => {
    expect(redactPath(`/v1/identity/${SEEKER}`)).toBe("/v1/identity/:addr");
  });
});
