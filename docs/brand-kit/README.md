# Scouter brand kit

[![Scouter store banner](01-store/banner.png)](01-store/banner.png)

[App icon](01-store/icon.png) · [Logo SVG](03-brand/scouter.svg) · [Iris SVG](03-brand/scouter-mark.svg) · [Campaign artwork](04-campaign/)

Open [index.html](index.html) locally in a browser to compare the two listings. The sample header illustrates the store’s back button and icon overlap. The exported banner contains only the artwork.

## Choose one listing

| Folder | Use with | Content |
| --- | --- | --- |
| [Standard](01-store/) · [copy](01-store/listing.txt) | Default `store` APK. Copy a ticker or Solana address and tap the floating pill. | Seven previews, icon, banner and listing copy |
| [Scanner](02-scanner/) · [copy](02-scanner/listing.txt) | `scanner` APK with the optional accessibility service for Telegram and X. | Eight previews including the multi-token picker, icon, banner and scanner copy |

<p>
  <a href="01-store/previews/01-overlay.png"><img src="01-store/previews/01-overlay.png" width="24%" alt="Token overlay on X"></a>
  <a href="01-store/previews/02-liquidity.png"><img src="01-store/previews/02-liquidity.png" width="24%" alt="Thin liquidity warning"></a>
  <a href="01-store/previews/04-quote.png"><img src="01-store/previews/04-quote.png" width="24%" alt="Jupiter quote"></a>
  <a href="01-store/previews/05-receipt.png"><img src="01-store/previews/05-receipt.png" width="24%" alt="JUP swap receipt"></a>
</p>

Upload `icon.png`, `banner.png` and the numbered PNGs from the chosen `previews` folder in order. Paste the matching fields from `listing.txt`. Both builds use the application ID `trade.scouter.app`. Verify it against the release APK before creating the app entry.

The [official listing guidelines](https://docs.solanamobile.com/dapp-store/listing-page-guidelines) specify an opaque 512 × 512 icon, a 1200 × 600 banner and four to eight previews of equal size. The previews here are 1080 × 1920 portrait PNGs. Each is under the 3 MB limit. The app name fits 25 characters and both subtitles fit 50. Only use the campaign artwork outside the preview gallery.

## Before submitting

- Compare the selected set with the signed APK, particularly the scanner behavior and launcher icon. Screens were captured on a Solana Seeker running the 0.5.2 scanner build. The standard set shows shared screens and omits automatic multi-token discovery.
- Review the release notes and support and contact emails. Confirm that the public website, terms of use and privacy policy each open over HTTPS. The kit includes no signed APK, account credentials or legal documents.
- Follow [Submit a New App](https://docs.solanamobile.com/dapp-store/submit-new-app) in the [Publisher Portal](https://publish.solanamobile.com/). The portal handles publisher verification, wallet approval and the final listing preview.

## Brand artwork

| Asset | Use |
| --- | --- |
| [Scouter logo](03-brand/scouter.svg) | Primary logo for the landing page, Android app and store. Use [the light-background version](03-brand/scouter-on-light.svg) on pale surfaces. |
| [Iris mark](03-brand/scouter-mark.svg) | Use the iris by itself for small placements. Use the opaque 512 px icon from the listing folder for the store. The [1024 px master](03-brand/icon.png) is also available. |
| [Square feature](04-campaign/square-feature.png) | 1200 × 1200 social post or feature artwork |
| [Link preview](04-campaign/link-preview.png) | 1200 × 630 website or Open Graph image |
| [Profile header](04-campaign/profile-header.png) | 1500 × 500 wide social header |
| [Presentation](04-campaign/presentation.png) | 1920 × 1080 deck cover or video title card |

Use SVG for scaling and PNG for upload forms. The flat marks and wordmarks have transparent backgrounds. Use the on-light artwork on pale surfaces, the on-dark version on dark surfaces, and single ink for monochrome print. Preserve proportions and leave clear space equal to at least half the symbol height around a logo.

| Color | Hex | Use |
| --- | --- | --- |
| Obsidian | `#090B0E` | Main background |
| Surface | `#11151B` | Dark panels |
| Mint | `#14F195` | Trading controls and chart accents |
| Deep green | `#00855A` | Mark on light |
| White | `#F8F8FE` | High contrast type |
| Iris | `#86F6E3` | Iris center on dark backgrounds |

Use Inter SemiBold for headlines, Medium for labels and Regular for body text. The web font subsets and their [SIL Open Font License](05-source/fonts/Inter-OFL.txt) are included. Keep the supplied wordmark outlines intact.

## What the captures show

The [original Seeker captures](05-source/seeker/) retain their native 1200 × 2670 dimensions. Android demo mode sets the status bar to 9:41. Captions, lighting and device frames sit outside the app UI. Some compositions extend the phone past the lower edge to keep details readable. The TSLAx screen shows a quote. The completed JUP swap is a separate user-approved transaction. The copycat in Sandbox is a planted exercise. Risk labels reflect Scouter’s assessment of the displayed mint at capture time. Data by CoinGecko API.

## Edit and reproduce

The PNG files and local gallery are ready to use without installing software. Editable vector masters are in `03-brand`. The layouts, copy and native captures are in `05-source`. Edit `content.js` for captions, order and listing text, `design.css` for typography and placement, and `artboard.js` for the light curves and rings.

For a fresh export, use Node.js with Playwright and Chromium installed. This kit was rendered with Node 22 and Playwright 1.65.2. From the kit folder run the following commands.

```sh
node 05-source/export.cjs
node 05-source/verify.cjs
```

Verification rewrites the two text sheets and checks preview counts, order, PNG type, dimensions, opacity, byte limits and text lengths. Archive files are distributed separately. Each upload uses individual images.
