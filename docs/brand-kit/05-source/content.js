// Each pair of headline lines is set separately. Keep each caption short for phone screens.
const scouter = {
  name: 'Scouter',
  store: {
    subtitle: 'Check and swap Solana tokens without leaving chat',
    description: [
      'Copy a Solana token address or $TICKER, then tap the floating Scouter pill. Check the token and get a swap quote while the original chat or post stays on screen.',
      'Look beyond the ticker. Compare the mint address, top pool liquidity and top ten holders’ share of supply. Scouter flags thin liquidity and possible copycats so you can review the details before deciding.',
      'Check a Jupiter quote against CoinGecko market data. On Seeker, approve a swap in your wallet with Seed Vault. Open the transaction on Solscan or share the receipt in your chat.',
      'Try a paper trade in the Sandbox without connecting a wallet. Revisit tokens in Spotted to see how prices have moved since you checked them.',
      'The floating pill needs permission to display over other apps. Scouter’s checks are indicators. They cannot guarantee a token is safe.'
    ],
    changes: 'Check copied tokens over a chat, review liquidity and holder concentration, and preview a Jupiter swap. Try the Sandbox without a wallet or revisit past checks in Spotted.'
  },
  scanner: {
    subtitle: 'Check Solana tokens as you scroll Telegram and X',
    intro: 'Enable Scouter’s optional Android accessibility scanner to spot tickers and Solana addresses as you scroll Telegram and X. Tap the floating pill to compare matches without leaving the post.',
    permissions: 'The floating pill needs permission to display over other apps. The optional scanner matches text on your phone and sends matched tickers and Solana addresses for lookup. Scouter’s checks cannot guarantee a token is safe.',
    changes: 'Spot tickers and Solana addresses in Telegram and X with the optional scanner. Compare matching tokens, review risk indicators and request a Jupiter quote from the same screen.'
  },
  shots: {
    overlay: {src:'x-verified', line1:'Check a token',line2:'without leaving X.',width:914,top:397,light:0,alt:'Scouter displays TSLAx price, liquidity and the top ten holders’ share over an xStocks post on X.'},
    scan: {src:'x-verified',line1:'Spot tokens',line2:'as you scroll.',width:914,top:397,light:0,alt:'The Android scanner opens the TSLAx check over an xStocks post on X.'},
    picker: {src:'telegram-picker',line1:'Two tokens.',line2:'One ticker.',width:910,top:395,light:1,alt:'The scanner finds two BAGWORKER entries in a public Telegram post. Their addresses differ.'},
    liquidity: {src:'telegram-danger',line1:'Spot thin liquidity',line2:'in Telegram.',width:911,top:399,light:2,alt:'Scouter flags a BAGWORKER mint with just $3.2K in its top liquidity pool.'},
    holders: {src:'telegram-details',line1:'How much do',line2:'the top 10 hold?',width:763,top:374,light:3,alt:'The Details panel shows a 73.2% share for the ten largest holders of the flagged token.'},
    quote: {src:'x-quote',line1:'A Jupiter quote',line2:'for TSLAx.',width:654,top:361,light:4,alt:'A proposed SOL to TSLAx swap with a price chart, estimated output, price impact and Seed Vault button.'},
    receipt: {src:'jup-receipt',line1:'Share a JUP',line2:'swap receipt.',width:654,top:361,light:5,alt:'A separate completed SOL to JUP swap on Solana. The receipt offers Solscan, Share and Back to chat.'},
    spotted: {src:'spotted',line1:'Track tokens',line2:'you checked.',width:855,top:397,light:6,alt:'Spotted lists tokens and the price change since each was first checked.'},
    sandbox: {src:'sandbox-copycat',line1:'Practice without',line2:'a wallet.',width:874,top:398,light:7,alt:'In a wallet-free Sandbox exercise, Scouter flags a deliberately planted TSLAx copycat.'}
  },
  order: {
    store:['overlay','liquidity','holders','quote','receipt','spotted','sandbox'],
    scanner:['scan','picker','liquidity','holders','quote','receipt','spotted','sandbox']
  },
  folders: {store:'01-store',scanner:'02-scanner'},
  campaign: { 'square-feature':[1200,1200], 'link-preview':[1200,630], 'profile-header':[1500,500], 'presentation':[1920,1080] }
}
scouter.scanner.description=[scouter.scanner.intro, ...scouter.store.description.slice(1,-1), scouter.scanner.permissions]
if (typeof module !== 'undefined') module.exports = scouter
