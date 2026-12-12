import { cloudflareTest } from "@cloudflare/vitest-plugin";
import { defineConfig } from "vitest/config";

export default defineConfig({
  resolve: {
    // Match Wrangler's workerd resolution so @solana/* packages use their workerd/node entry
    // rather than their browser entry (which asserts globalThis.isSecureContext).
    conditions: ["workerd", "worker", "module", "node"],
    mainFields: ["module", "main"],
  },
  plugins: [
    cloudflareTest({
      wrangler: { configPath: "./wrangler.jsonc" },
      miniflare: {
        // Override anything loaded from .dev.vars so a real key can never reach test output.
        bindings: {
          JUPITER_API_KEY: "test-jup-key",
          SCOUTER_CACHE: "off",
          // Use the JS fallback for WebSocket masking. Workers cannot load native bufferutil.
          WS_NO_BUFFER_UTIL: "1",
        },
      },
    }),
  ],
});
