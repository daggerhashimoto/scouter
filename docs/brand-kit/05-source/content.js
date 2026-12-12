// Each pair of headline lines is set separately. Keep each caption short for phone screens.
const scouter = {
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
    scan: {src:'x-verified',line1:'Spot tokens',line2:'in your X feed.',width:914,top:397,light:0,alt:'The Android scanner opens the TSLAx check over an xStocks post on X.'},
    picker: {src:'telegram-picker',line1:'Two tokens.',line2:'One ticker.',width:910,top:395,light:1,alt:'The scanner finds two BAGWORKER entries in a public Telegram post. Their addresses differ.'},
    liquidity: {src:'telegram-danger',line1:'Spot thin liquidity',line2:'in Telegram.',width:911,top:399,light:2,alt:'Scouter flags a BAGWORKER mint with just $3.2K in its top liquidity pool.'},
    holders: {src:'telegram-details',line1:'How much do',line2:'the top 10 hold?',width:763,top:374,light:3,alt:'The Details panel shows a 73.2% share for the ten largest holders of the flagged token.'},
    quote: {src:'x-quote',line1:'A Jupiter quote',line2:'for TSLAx.',width:654,top:361,light:4,alt:'A proposed SOL to TSLAx swap with a price chart, estimated output, price impact and Seed Vault button.'},
    receipt: {src:'jup-receipt',line1:'Share a JUP',line2:'swap receipt.',width:654,top:361,light:5,alt:'A separate completed SOL to JUP swap on Solana. The receipt shows the transaction and sharing options over an X post.'},
    spotted: {src:'spotted',line1:'Track tokens',line2:'you checked.',width:855,top:397,light:6,alt:'Spotted lists tokens and the price change since each was first checked.'},
    sandbox: {src:'sandbox-copycat',line1:'Practice without',line2:'a wallet.',width:874,top:398,light:7,alt:'In a wallet-free Sandbox exercise, Scouter flags a deliberately planted TSLAx copycat.'}
  },
  order: ['scan','picker','liquidity','holders','quote','receipt','spotted','sandbox'],
  campaign: { 'square-feature':[1200,1200], 'link-preview':[1200,630], 'profile-header':[1500,500], 'presentation':[1920,1080] }
}
if (typeof module !== 'undefined') module.exports = scouter
