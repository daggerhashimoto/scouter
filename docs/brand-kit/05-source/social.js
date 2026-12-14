// Two opposing light trails frame the profile art. A single longer one runs behind the posts.
function trails(profile){
  const curve=profile
    ? t=>`M-120 ${394+300*t} C280 ${331-440*t} 125 ${80+335*t} 515 ${21-172*t} S800 -30 930 -150`
    : t=>`M-120 ${711+310*t} C430 ${1100-445*t} 805 ${753+320*t} 1050 ${532+27*t} S1450 ${255-450*t} 1750 ${268+500*t}`
  function ribbon(id,colors,transform=''){
    const strands=Array.from({length:64},(_,i)=>{
      const t=(i/63)**1.5
      return `<path d="${curve(t)}" opacity="${.55-.47*t}" stroke-width="${1.65-t}"/>`
    }).join('')
    const glow=[[175,72,.38],[48,22,.55],[10,5,.9]].map(([width,blur,opacity])=>
      `<path d="${curve(0)}" stroke-width="${width}" opacity="${opacity}" style="filter:blur(${blur}px)"/>`).join('')
    return `<linearGradient id="${id}" x2="1" y1="1" y2="0">
      <stop stop-color="${colors[0]}"/><stop offset=".48" stop-color="${colors[1]}"/><stop offset="1" stop-color="${colors[2]}"/>
    </linearGradient>
    <g fill="none" stroke="url(#${id})" transform="${transform}">
      ${glow}${strands}<path d="${curve(0)}" stroke="#edffff" stroke-width="1.8"/>
    </g>`
  }
  const paths=profile
    ? ribbon('dusk',['#6534ff','#a5acff','#47ddef'])+ribbon('dawn',['#17fbac','#67faf4','#7372ff'],'rotate(180 750 250)')
    : ribbon('spectrum',['#7741f6','#779fff','#4fffd6'])
  return `<svg class="beam" viewBox="0 0 ${profile?'1500 500':'1600 900'}" preserveAspectRatio="none">${paths}</svg>`
}

function twitterArtwork(key,asset){
  if(key==='twitter-banner-logo')return trails(true)+app('scouter','name')+'<p>'+asset.tagline+'</p>'

  let visual
  if(key==='twitter-scan')visual=phone('x-verified')
  if(key==='twitter-receipt')visual=phone('tslax-receipt')
  if(key==='twitter-copycat'){
    visual='<div class="hud verified">'+image('../02-seeker/x-verified.png')+'</div>'+
      '<div class="hud copycat">'+image('../02-seeker/sandbox-copycat.png')+'</div>'
  }
  if(key==='twitter-holders'){
    // Share of the $BONK copycat (E1KA...pump) supply held by the top holder at capture time.
    const share=scouter.topTenShare
    visual=`<div class="share" style="--share:${share}"><span>Top holder</span>
      <strong>${share}</strong><span>of supply</span></div><small>Snapshot · Powered by CoinGecko API</small>`
  }
  return trails(false)+app('scouter','logo')+
    `<h1>${asset.line1}<span>${asset.line2}</span></h1><p>${asset.sub}</p>`+visual
}

function telegramArtwork(key,asset){
  const panel=cls=>`<div class="hud ${cls}">${image('../02-seeker/'+asset.src+'.png')}</div>`
  const visual=key==='telegram-spotted'
    ? panel('tslax')+panel('bonk')+'<small>Powered by CoinGecko API</small>'
    : panel('overlay')
  return light(innerWidth,innerHeight,asset.light)+app('scouter','logo')+
    `<h1>${asset.line1}<span>${asset.line2}</span></h1>`+visual
}
