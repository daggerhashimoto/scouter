// Open artboard.html#scan at 1080 x 1920 or run export.cjs for all artwork.
const main=document.querySelector('main')
const key=location.hash.slice(1)||'scan'
const shot=scouter.shots[key]
const image=(src,cls='')=>'<img class="'+cls+'" src="'+src+'" alt="">'
const app=(name,cls)=>image('../03-brand/'+name+'.svg',cls)
const phone=(name,width,top)=>'<div class="handset '+(width<700?'whole':'')+'" style="'+(width?'width:'+width+'px;top:'+top+'px':'')+'">'+image('../02-seeker/'+name+'.png')+'</div>'

// Several thin curves meet along the brightest edge. The spectrum runs from violet into mint.
function light(w,h,variant=0){
  const wide=w>h
  const paths=[
    [-.13,.62,.78,.29],[.07,.55,.50,.08],[.08,.65,.52,-.01],[-.11,.50,.81,.12],
    [.01,.66,.40,-.15],[-.04,.42,.63,.05],[.1,.76,.43,-.12],[.12,.53,.68,.08]
  ]
  const point=paths[variant]
  const scale=wide?.46:1
  const x=n=>Math.round(w*n)
  const y=n=>Math.round(h*(wide?.76+n*scale:.332+n*.42))
  const curve=t=>'M '+x(-.14)+' '+y(point[0]+t*.9)+' C '+x(.16)+' '+y(point[1]-.62*t)+' '+x(.78)+' '+y(point[2]+t*.42)+' '+x(1.14)+' '+y(point[3]-t)
  const thin=Array.from({length:42},(_,i)=>'<path d="'+curve(.00022*i*i)+'" opacity="'+(.15*Math.exp(-i/14)).toFixed(3)+'" stroke-width="1.1"/>').join('')
  return '<svg class="beam" xmlns="http://www.w3.org/2000/svg" viewBox="0 0 '+w+' '+h+'"><defs><linearGradient id="spectrum"><stop stop-color="#7039eb"/><stop offset=".19" stop-color="#ae94ff"/><stop offset=".49" stop-color="#79baff"/><stop offset=".79" stop-color="#67ffed"/><stop offset="1" stop-color="#15ed90"/></linearGradient></defs><g fill="none" stroke="url(#spectrum)">'+
    [[242,.27,106],[86,.4,49],[27,.63,18],[9,.9,6],[3,1,0]].map(([width,opacity,blur])=>'<path d="'+curve(0)+'" opacity="'+opacity+'" stroke-width="'+width+'" style="filter:blur('+blur+'px)"/>').join('')+thin+'<path d="'+curve(0)+'" stroke="#e8ffff" opacity=".88" stroke-width="1.6"/></g></svg>'
}
if(shot){
  main.className='preview'
  main.innerHTML=light(1080,1920,shot.light)+'<h1>'+shot.line1+'<span>'+shot.line2+'</span></h1>'+phone(shot.src,shot.width,shot.top)
}else if(key==='standard-banner'||key==='banner'||key==='profile-header'){
  main.className='banner '+key
  const line=key==='standard-banner'?'Check the mint before you swap.':'Trade without switching apps.'
  main.innerHTML=light(innerWidth,innerHeight,4)+app('scouter','name')+'<p>'+line+'</p>'
}else if(key in scouter.campaign||key==='twitter-banner'||key==='telegram-welcome'){
  const cover=scouter.telegram[key]||{line1:'Trade from',line2:'your X feed.',src:'x-verified'}
  main.className='campaign '+key
  main.innerHTML=light(innerWidth,innerHeight,2)+app('scouter','logo')+
    `<h1>${cover.line1}<br><span>${cover.line2}</span></h1>`+phone(cover.src)
}else if(key==='twitter-profile'||key==='telegram-profile'){
  main.className='social-profile'
  main.innerHTML=trails(true)+app('scouter-mark','iris')
}else if(key in scouter.twitter){
  main.className='twitter '+key
  main.innerHTML=twitterArtwork(key,scouter.twitter[key])
}else if(key in scouter.telegram){
  main.className='telegram-post '+key
  main.innerHTML=telegramArtwork(key,scouter.telegram[key])
}else{
  main.className='vector'
  main.innerHTML=image('../03-brand/'+key+'.svg')
}
