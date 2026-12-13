# Scouter dApp Domain Verification Assets (`scouter.trade`)

Mobile Wallet Adapter (MWA) and Solana Seeker Seed Vault verify the app's identity (`DappIdentity("Scouter", "https://scouter.trade", "favicon.ico")`) against two static files served from `https://scouter.trade`:

1. `https://scouter.trade/.well-known/assetlinks.json` (must return `content-type: application/json`, **not** SPA HTML)
2. `https://scouter.trade/favicon.ico` (must return `image/x-icon`, **not** SPA HTML)

## Deploy to `scouter-landing`

Copy both files into the root of `scouter-landing` (deployed alongside `index.html` by `.github/workflows/deploy.yml`):

```sh
mkdir -p ~/Documents/scouter-landing/.well-known
cp docs/dapp-domain/.well-known/assetlinks.json ~/Documents/scouter-landing/.well-known/assetlinks.json
cp docs/dapp-domain/favicon.ico ~/Documents/scouter-landing/favicon.ico
```

After deploying, verify both URLs return real assets instead of HTML:

```sh
curl -sI https://scouter.trade/.well-known/assetlinks.json | head -n 5
curl -s https://scouter.trade/.well-known/assetlinks.json
curl -sI https://scouter.trade/favicon.ico | head -n 5
```

Certificate SHA-256 fingerprint (`android/keystore/scouter-release.jks`):
`B6:3F:CE:D1:1E:4E:E7:5E:49:F1:A6:DA:EF:8F:0D:6A:F9:0E:A3:33:8B:D9:86:A3:A8:C4:DB:31:CC:78:EE:23`
