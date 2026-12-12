const byId=id=>document.getElementById(id)
const link=(file,label)=>'<a href="'+file+'" download>'+label+'</a>'
if (location.hostname==='127.0.0.1' && location.port==='4179') document.body.classList.add('served')
const art=(file,label,alt)=>'<figure><a href="'+file+'" target="_blank"><img loading="lazy" src="'+file+'" alt="'+alt+'"></a><figcaption>'+label+link(file,'PNG ↓')+'</figcaption></figure>'
function copyButton(text,label,show){
  const b=document.createElement('button')
  b.textContent=label
  b.addEventListener('click',async()=>{
    try{
      await navigator.clipboard.writeText(text)
      b.textContent='Copied'
      setTimeout(()=>b.textContent=label,1500)
    }catch{
      window.getSelection().selectAllChildren(show||b)
    }
  })
  return b
}
function render(build){
 const d=scouter[build],folder=scouter.folders[build],scan=build==='scanner',order=scouter.order[build]
 for(const b of document.querySelectorAll('[data-build]'))b.setAttribute('aria-pressed',String(b.dataset.build===build))
 byId('subtitle').textContent=d.subtitle
 byId('buildNote').textContent=scan?'Choose this set only for the scanner APK. It shows the optional accessibility scanner finding multiple tokens in Telegram and X.':'Use this set for the default store APK. Users copy a ticker or address, then tap the floating pill to check the token.'
 byId('getAssets').href='scouter-'+build+'.zip'
 byId('getAssets').textContent=scan?'Scanner files ↓':'Standard files ↓'
 byId('getCopy').href=folder+'/listing.txt'
 for(const type of ['icon','banner']){
   const file=folder+'/'+type+'.png'
   byId(type).href=file
   byId(type==='icon'?'heroIcon':'heroBanner').href=file
 }
 byId('count').textContent=order.length+' images · 1080 × 1920 · PNG'
 byId('shots').innerHTML=order.map((id,i)=>{
   const n=String(i+1).padStart(2,'0')
   const label=id[0].toUpperCase()+id.slice(1)
   return art(folder+'/previews/'+n+'-'+id+'.png',n+'  '+label,scouter.shots[id].alt)
 }).join('')
 const copy=byId('copy')
 copy.replaceChildren()
 for(const [title,value] of [['Short description',d.subtitle],['Long description',d.description.join('\n\n')],['What’s new',d.changes],['Package name','trade.scouter.app']]){
   const h=document.createElement('h3'),p=document.createElement('p')
   p.textContent=value
   h.textContent=title
   h.append(copyButton(value,'Copy',p))
   copy.append(h,p)
 }
}
document.querySelectorAll('[data-build]').forEach(b=>b.onclick=()=>render(b.dataset.build))
render('store')
const logos=[
 ['scouter','Primary logo'],['scouter-on-light','Logo on light',true],
 ['scouter-mark','Iris'],['scouter-mark-on-light','Iris on light',true],
 ['scouter-white','White'],['scouter-ink','Single ink',true]
]
byId('marks').innerHTML=logos.map(([id,label,white])=>{
  const file='03-brand/'+id
  return '<figure><div class="lockup '+(white?'light':'')+'"><img src="'+file+'.svg" alt="'+label+'"></div><figcaption><span>'+label+'</span>'+link(file+'.svg','SVG ↓')+' '+link(file+'.png','PNG ↓')+'</figcaption></figure>'
}).join('')
for(const [color,name] of [['#090B0E','Obsidian'],['#11151B','Surface'],['#86F6E3','Iris mint'],['#F8F8FE','White']]){
 const item=document.createElement('div')
 item.innerHTML='<i style="background:'+color+'"></i>'
 item.append(copyButton(color,name+'  '+color))
 byId('colors').append(item)
}
const titles={'square-feature':'Square feature','link-preview':'Link preview',presentation:'Presentation','profile-header':'Profile header'}
byId('art').innerHTML=Object.entries(titles).map(([id,name])=>art('04-campaign/'+id+'.png',name+' · '+scouter.campaign[id].join(' × '),'Scouter '+name)).join('')
