import { cloudflareTest } from "@cloudflare/vitest-plugin";
import { defineConfig } from "vitest/config";

export default defineConfig({
  plugins: [
    cloudflareTest({
      wrangler: { configPath: "./wrangler.jsonc" },
      miniflare: {
        // Override anything loaded from .dev.vars so a real key can never reach test output.
        bindings: { JUPITER_API_KEY: "test-jup-key", SCOUTER_CACHE: "off" },
      },
    }),
  ],
});
