// Each pair of headline lines is set separately. Keep each caption short for phone screens.
const postSize = [1600,900]
const telegramPostSize = [1200,1200]
const topTenShare = '85.6%'
const scouter = {
  topTenShare,
  name: 'Scouter',
  subtitle: 'Check Solana tokens in Telegram and your X feed',
  description: [
    'Spot a ticker in your X feed or a Telegram chat? Tap the floating Scouter pill to check the token without switching apps. When several tokens appear together, pick the one you want by address.',
    'Compare the top pool’s liquidity and the share of supply held by the ten largest wallets. Scouter flags thin liquidity and possible copycats so you can review the details before deciding.',
    'Compare a Jupiter quote with CoinGecko market data. On Seeker, approve the swap with Seed Vault, then open the transaction on Solscan or share your receipt.',
    'Try a paper trade in Sandbox without a wallet. Revisit tokens in Spotted to see how prices have moved since you checked them.',
    'You control scanning. Allow display over other apps for the pill and enable the accessibility service to detect tokens. Scouter matches text on your phone and sends matched tickers and Solana addresses for lookup. Its checks cannot guarantee a token is safe.'
  ],
  changes: 'Spot tokens in your X feed and Telegram chats. Compare matching addresses, check liquidity and review a Jupiter quote without switching apps.',
  shots: {
    scan: {src:'x-verified',line1:'Spot tokens',line2:'in your X feed.',width:914,top:397,light:0,alt:'Scouter opens the TSLAx check over an xStocks post on X.'},
    picker: {src:'telegram-picker',line1:'Two tokens.',line2:'One ticker.',width:870,top:395,light:1,alt:'Scouter finds two BAGWORKER entries in a public Telegram post. Their addresses differ.'},
    liquidity: {src:'telegram-danger',line1:'Spot thin liquidity',line2:'in Telegram.',width:879,top:399,light:2,alt:'Scouter flags a BAGWORKER mint with just $3.2K in its top liquidity pool.'},
    holders: {src:'telegram-details',line1:'How much do',line2:'the top 10 hold?',width:657,top:361,light:3,alt:`The Details panel shows that the ten largest holders account for ${topTenShare} of the flagged token’s supply.`},
    quote: {src:'x-quote',line1:'A Jupiter quote',line2:'for TSLAx.',width:654,top:361,light:4,alt:'A proposed SOL to TSLAx swap with a price chart, estimated output, price impact and Seed Vault button.'},
    receipt: {src:'nvdax-receipt',line1:'Share your',line2:'swap receipt.',width:654,top:361,light:5,alt:'A separate completed SOL to NVDAx swap on Solana. The receipt shows the transaction and sharing options over an X post.'},
    spotted: {src:'spotted',line1:'Track tokens',line2:'you checked.',width:855,top:397,light:6,alt:'Spotted lists tokens and the price change since each was first checked.'},
    sandbox: {src:'sandbox-copycat',line1:'Practice without',line2:'a wallet.',width:874,top:398,light:7,alt:'In a wallet-free Sandbox exercise, Scouter flags a deliberately planted TSLAx copycat.'}
  },
  order: ['scan','picker','liquidity','holders','quote','receipt','spotted','sandbox'],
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
      alt:'Check tokens in your feed. A Scouter overlay shows the price, liquidity and top holders of TSLAx over a post on X.'
    },
    'twitter-copycat': {
      size:postSize, label:'Copycat demo',
      line1:'Can you spot', line2:'the copycat?', sub:'Try the Sandbox demo without a wallet.',
      alt:'Can you spot the copycat? Scouter shows a verified TSLAx token alongside a planted Sandbox copycat with the same ticker.'
    },
    'twitter-holders': {
      size:postSize, label:'Top holders',
      line1:'Who holds', line2:'the supply?', sub:'We checked BAGWORKER in Telegram.',
      alt:`Who holds the supply? In this snapshot of a BAGWORKER token found in Telegram, the ten largest holders accounted for ${topTenShare} of the supply. Data by CoinGecko API.`
    },
    'twitter-receipt': {
      size:postSize, label:'Swap receipt',
      line1:'Swap without', line2:'leaving X.', sub:'Sign with Seed Vault on Solana Seeker.',
      alt:'Swap without leaving X. A Scouter receipt shows 0.00077353 NVDAx received on Solana, with options to share the receipt or return to X.'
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
      alt:'Check tokens in Telegram. Scouter lists three tokens over a group chat on a Solana Seeker.',
      caption:'Welcome to Scouter. Spot a Solana token in a Telegram chat? Tap the floating pill on Android to check liquidity, see how much the top 10 holders own and review a Jupiter quote without leaving the chat.'
    },
    'telegram-picker': {
      size:telegramPostSize, label:'Token picker',
      line1:'Same ticker.', line2:'Different tokens.', src:'telegram-picker', light:1,
      alt:'Same ticker. Different tokens. Scouter shows two BAGWORKER matches among three tokens from a Telegram chat.',
      caption:'Two tokens in this Telegram chat share the BAGWORKER ticker. Open the Scouter picker and compare the token address with the one in the message.'
    },
    'telegram-liquidity': {
      size:telegramPostSize, label:'Liquidity',
      line1:'How deep is', line2:'the pool?', src:'telegram-danger', light:4,
      alt:'How deep is the pool? Scouter flagged very thin liquidity on a BAGWORKER token with $3.2K in its top pool at capture time.',
      caption:'Scouter flagged thin liquidity on this BAGWORKER token. Its top pool held just $3.2K when we checked. Swipe to review, then open Details to see the pool and holder concentration. Data by CoinGecko API.'
    },
    'telegram-spotted': {
      size:telegramPostSize, label:'Spotted',
      line1:'Track tokens', line2:'in Spotted.', src:'spotted', light:6,
      alt:'Track tokens in Spotted. Two Telegram entries show the change in price since BAGWORKER and TSLAx were first checked.',
      caption:'What happened to that token you saw in Telegram yesterday? Open Spotted to compare its price when you first checked it with its latest price. Data by CoinGecko API.'
    }
  }
}
// Group the Seeker originals by the flow on the phone, independent of store order.
scouter.originals = [
  {src:'x-pill',label:'X pill',alt:'The floating Scouter pill highlights TSLAx beside an xStocks post on X.'},
  {src:'x-picker',label:'X picker',alt:'Scouter lists TSLAx, NVDAx and AAPLx over the same X post.'},
  {...scouter.shots.scan,label:'TSLAx check'},
  {...scouter.shots.quote,label:'TSLAx quote'},
  {...scouter.shots.receipt,label:'NVDAx receipt'},
  {...scouter.shots.picker,label:'Telegram picker'},
  {...scouter.shots.liquidity,label:'Risk warning'},
  {...scouter.shots.holders,label:'Top holders'},
  {...scouter.shots.spotted,label:'Spotted'},
  {...scouter.shots.sandbox,label:'Sandbox'}
]
if (typeof module !== 'undefined') module.exports = scouter
