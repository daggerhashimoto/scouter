// Each pair of headline lines is set separately. Keep each caption short for phone screens.
const postSize = [1600,900]
const telegramPostSize = [1200,1200]
const topTenShare = '100%'
const scouter = {
  topTenShare,
  name: 'Scouter',
  standard: [
    ['01-screenshot','Screenshot review','WIF and BONK selected from the four tickers in a screenshot'],
    ['02-comparison','Compare mints','Two SKR results with different mint addresses, liquidity and holder counts'],
    ['03-token','Token details','WIF price, mint address, top pool and share held by the ten largest holders'],
    ['04-checks','Holder distribution','Mint and freeze authorities, top pool liquidity and the share held by the largest wallets'],
    ['05-chart','Chart and quote','SKR candlestick chart and a Jupiter quote for a SOL to SKR swap'],
    ['06-quick','Quick Scout','Home screen with the Quick Scout tile instructions expanded'],
    ['07-spotted','Price history','Spotted shows the price change since the first check of SKR and WIF'],
    ['08-practice','Practice swap','Sandbox receipt for a simulated SOL to SKR swap']
  ],
  // The unversioned listing and Seeker artwork below are the 0.5.9 archive.
  subtitle: 'Check Solana tokens in Telegram and your X feed',
  description: [
    'Spot a ticker in your X feed or a Telegram chat? Tap the floating Scouter pill — or toggle it from Android Quick Settings — to check the token without switching apps. When several tokens appear together, pick the one you want by address.',
    'Inspect top-pool liquidity, 24h buy/sell flow, Token-2022 mint extensions (transfer fees, permanent delegates, transfer hooks), top holders, and Smart Money top traders powered by CoinGecko API. Scrub interactive candlestick charts and spot thin liquidity or possible copycats before deciding.',
    'Compare a Jupiter quote against fresh CoinGecko spot prices. On Solana Seeker, connect directly inside the sheet, verify your Seeker Genesis Token and .skr identity, and approve swaps with Seed Vault — then open the transaction on Solscan or share your receipt.',
    'Try a simulated swap in Sandbox without a wallet, revisit tokens in Spotted to track "% since spotted", and enable background ±10% price alerts on any token you watch.',
    'You control scanning. Allow display over other apps for the pill and enable the accessibility service (full scanner build) to detect tokens. Scouter matches text on your phone and sends matched tickers and Solana addresses for lookup. Its checks cannot guarantee a token is safe.'
  ],
  changes: 'v0.5.9: Full-screen animated Seeker setup walkthrough (including Android 16 file-install unlock guide), 1w and 1mo price changes in a single clean row, dimmed and blurred mainnet swap confirmation, plus interactive candlestick charts, Smart Money top traders, 24h order flow, Token-2022 extension checks, live CoinGecko wallet portfolio, Quick Settings pill tile, and ±10% price alerts.',
  shots: {
    scan: {src:'x-verified',line1:'Spot tokens',line2:'in your X feed.',width:914,top:397,light:0,alt:'Scouter opens the TSLAx check over an xStocks post on X, showing $368.15, $1.95M top pool liquidity and 67% top 10 holders.'},
    picker: {src:'telegram-picker',line1:'Same ticker.',line2:'Different tokens.',width:870,top:395,light:1,alt:'Over Bonk Inu Telegram chat, Scouter lists three $BONK tokens with the same ticker and name — one Verified (DezX...B263) and two Copycats (E1KA...pump, 3q5s...Xyzk).'},
    liquidity: {src:'telegram-danger',line1:'Spot fake tokens',line2:'in Telegram.',width:879,top:399,light:2,alt:'Over Bonk Inu Telegram chat, Scouter flags a $BONK copycat (E1KA...pump) with just $3.3K in its top liquidity pool and 100% held by a single wallet.'},
    quote: {src:'x-quote',line1:'Trade spotted tokens',line2:'on Jupiter.',width:654,top:361,light:3,alt:'A proposed SOL to TSLAx swap over X with 1h/6h/1w/1mo changes, interactive OHLCV candlesticks, CoinGecko fair-price check and Seed Vault button.'},
    details: {src:'x-details',line1:'Smart money',line2:'and holder data.',width:654,top:361,light:4,alt:'CoinGecko Analyst Details for TSLAx showing Token-2022 Permanent delegate, GT Score 79/100, 24h order flow, top holders bar, Smart Money top traders and Watch ±10%.'},
    receipt: {src:'tslax-receipt',line1:'Share your',line2:'swap receipt.',width:654,top:361,light:5,alt:'A completed SOL to TSLAx mainnet swap on Solana showing 0.00027007 TSLAx received, Solscan link, Share and Back to X.'},
    spotted: {src:'spotted',line1:'Track tokens',line2:'and price alerts.',width:855,top:397,light:6,alt:'Spotted lists checked tokens across X and Telegram with price change since first check and active ±10% price alerts.'},
    sandbox: {src:'sandbox-copycat',line1:'Practice without',line2:'a wallet.',width:874,top:398,light:7,alt:'In wallet-free Sandbox mode, Scouter compares an unverified SEEKER COIN mint against verified Seeker ($SKR) side by side.'}
  },
  order: ['scan','picker','liquidity','quote','details','receipt','spotted','sandbox'],
  campaign: { 'square-feature':[1200,1200], 'link-preview':[1200,630], 'profile-header':[1500,500], 'presentation':[1920,1080] },
  folders: {twitter:'06-twitter',telegram:'07-telegram'},
  twitter: {
    'twitter-profile': {
      size:[400,400], label:'Profile picture',
      alt:'The white Scouter iris with a mint center on a dark background.'
    },
    'twitter-banner': {
      size:[1500,500], label:'X feed banner',
      alt:'Scouter. Trade from your X feed. A tilted Seeker shows the TSLAx token check over a post on X.'
    },
    'twitter-banner-logo': {
      size:[1500,500], label:'Logo banner',
      tagline:'Trade Solana tokens as you scroll.',
      alt:'Scouter. Trade Solana tokens as you scroll. Violet and mint light curves frame the logo.'
    },
    'twitter-scan': {
      size:postSize, label:'Token scanner',
      line1:'Check tokens', line2:'in your feed.', sub:'Tap the Scouter pill in X or Telegram.',
      alt:'Check tokens in your feed. A Scouter overlay shows the price, mint address, liquidity and top holders of TSLAx over a post on X.'
    },
    'twitter-copycat': {
      size:postSize, label:'Copycat demo',
      line1:'Can you spot', line2:'the copycat?', sub:'Try the Sandbox demo without a wallet.',
      alt:'Can you spot the copycat? Scouter shows a verified TSLAx token alongside the Sandbox side-by-side comparison of verified Seeker ($SKR) vs an unverified lookalike.'
    },
    'twitter-holders': {
      size:postSize, label:'Top holders',
      line1:'Who holds', line2:'the supply?', sub:'We checked a fake $BONK in Telegram.',
      alt:`Who holds the supply? In this snapshot of a $BONK copycat (E1KA...pump) checked in Telegram, a single top holder accounted for ${topTenShare} of the supply. Powered by CoinGecko API https://www.coingecko.com/en/api`
    },
    'twitter-receipt': {
      size:postSize, label:'Swap receipt',
      line1:'Swap without', line2:'leaving X.', sub:'Sign with Seed Vault on Solana Seeker.',
      alt:'Swap without leaving X. A Scouter receipt shows 0.00027007 TSLAx received on Solana, with options to share the receipt or return to X.'
    }
  },
  telegram: {
    'telegram-profile': {
      size:[1024,1024], label:'Channel picture',
      alt:'The white Scouter iris with a mint center on a dark background.'
    },
    'telegram-welcome': {
      size:[1280,720], label:'Pinned welcome',
      line1:'Check tokens', line2:'in Telegram.', src:'telegram-picker',
      alt:'Check tokens in Telegram. Scouter separates verified $Bonk from two same-ticker $BONK copycats over Bonk Inu chat on a Solana Seeker.',
      caption:'Welcome to Scouter. Spot a Solana token in a Telegram chat? Tap the floating pill on Android to compare mints, flag same-ticker copycats, inspect liquidity and Smart Money top traders, and review a Jupiter quote without leaving the chat.'
    },
    'telegram-picker': {
      size:telegramPostSize, label:'Token picker',
      line1:'Same ticker.', line2:'Different tokens.', src:'telegram-picker', light:1,
      alt:'Same ticker. Different tokens. Scouter shows three $BONK tokens over Telegram — one Verified (DezX...B263) and two flagged Copycat (E1KA...pump, 3q5s...Xyzk).',
      caption:'Three tokens in this Telegram message share the $BONK ticker, name, and icon — but only DezX...B263 is verified. Scouter flags the two copycat mints before you open a swap.'
    },
    'telegram-liquidity': {
      size:telegramPostSize, label:'Liquidity',
      line1:'How deep is', line2:'the pool?', src:'telegram-danger', light:4,
      alt:'How deep is the pool? Scouter flagged a $BONK copycat (E1KA...pump) with just $3.3K in its top pool and 100% held by a single wallet.',
      caption:'Scouter flagged this $BONK copycat (E1KA...pump) right over Telegram: not the verified $BONK, just $3.3K in its top pool, and 100% held by 1 wallet. Swipe to review or compare mints. Powered by CoinGecko API https://www.coingecko.com/en/api'
    },
    'telegram-spotted': {
      size:telegramPostSize, label:'Spotted',
      line1:'Track tokens', line2:'in Spotted.', src:'spotted', light:6,
      alt:'Track tokens in Spotted. Entries show $TSLAx with an active ±10% price alert alongside verified $Bonk.',
      caption:'What happened to that token you saw in X or Telegram earlier? Open Spotted to track % change since your first check and toggle ±10% background price alerts. Powered by CoinGecko API https://www.coingecko.com/en/api'
    }
  }
}
// Group the Seeker originals by the flow on the phone, independent of store order.
scouter.originals = [
  {src:'home',label:'Seeker Home',alt:'Scouter 0.5.9 Home on Solana Seeker showing Seeker SGT badge, .skr domain, live CoinGecko Solana portfolio and active scanner.'},
  {src:'x-pill',label:'X pill',alt:'The floating Scouter pill highlights TSLAx and two more matches beside an xStocks post on X.'},
  {src:'x-picker',label:'X picker',alt:'Scouter lists TSLAx, NVDAx and AAPLx over the same X post.'},
  {...scouter.shots.scan,label:'TSLAx check'},
  {...scouter.shots.quote,label:'TSLAx quote'},
  {...scouter.shots.details,label:'TSLAx details'},
  {src:'confirm-swap',label:'Confirm swap',alt:'Dimmed and blurred mainnet swap confirmation modal showing CoinGecko fair-price check, Jupiter route, .skr wallet and Sign with Seed Vault.'},
  {...scouter.shots.receipt,label:'TSLAx receipt'},
  {...scouter.shots.picker,label:'Telegram picker'},
  {...scouter.shots.liquidity,label:'Risk warning'},
  {...scouter.shots.spotted,label:'Spotted'},
  {...scouter.shots.sandbox,label:'Sandbox'}
]
if (typeof module !== 'undefined') module.exports = scouter
