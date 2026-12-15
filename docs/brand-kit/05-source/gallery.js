const byId=id=>document.getElementById(id)
// The web build versions the gallery script. Offline files have no query string.
const version=new URL(document.currentScript.src).search
const link=(file,label)=>'<a href="'+file+version+'" download>'+label+'</a>'
if (location.hostname==='127.0.0.1' && location.port==='4179') document.body.classList.add('served')
const art=(file,label,alt)=>`<figure><a href="${file}${version}" target="_blank"><img loading="lazy" src="${file}${version}" alt="${alt}"></a><figcaption><span>${label}</span><a href="${file}${version}" aria-label="Download ${label} PNG" download>PNG ↓</a></figcaption></figure>`
function copyButton(text,label,show){
  const b=document.createElement('button')
  b.textContent=label
  b.addEventListener('click',async()=>{
    try{
      await navigator.clipboard.writeText(text)
      b.textContent='Copied'
      setTimeout(()=>b.textContent=label,1500)
    }catch{
      if(show)window.getSelection().selectAllChildren(show)
      else window.prompt('Copy this text',text)
    }
  })
  return b
}
byId('standard-shots').innerHTML=scouter.standard.map(([id,label,alt])=>
  art('01-store/standard-0.6.1/previews/'+id+'.png',id.slice(0,2)+'  '+label,alt)
).join('')

function renderArchive(){
 const {order}=scouter
 byId('subtitle').textContent=scouter.subtitle
 byId('count').textContent=order.length+' images · 1080 × 1920 · PNG'
 byId('shots').innerHTML=order.map((id,i)=>{
   const n=String(i+1).padStart(2,'0')
   const label=id[0].toUpperCase()+id.slice(1)
   return art('01-store/previews/'+n+'-'+id+'.png',n+'  '+label,scouter.shots[id].alt)
 }).join('')
 const copy=byId('copy')
 copy.replaceChildren()
 for(const [title,value] of [['Short description',scouter.subtitle],['Long description',scouter.description.join('\n\n')],['What’s new',scouter.changes],['Package name','trade.scouter.app']]){
   const h=document.createElement('h3'),p=document.createElement('p')
   p.textContent=value
   h.textContent=title
   h.append(copyButton(value,'Copy',p))
   copy.append(h,p)
 }
}
renderArchive()
byId('originals').innerHTML=scouter.originals.map(({src,label,alt})=>
  art('02-seeker/'+src+'.png',label,alt)
).join('')
function preview(file,{size:[w,h],alt}){
  return `<a href="${file}${version}" target="_blank"><img src="${file}${version}" width="${w}" height="${h}" alt="${alt}"></a>`
}
function addPost(container,file,post){
  container.insertAdjacentHTML('beforeend',art(file,post.label,post.alt))
  const caption=container.lastElementChild.querySelector('figcaption')
  const download=caption.querySelector('a')
  const label=post.caption?'Copy caption':'Copy alt text'
  const copy=copyButton(post.caption||post.alt,label)
  copy.setAttribute('aria-label',label+' for '+post.label)
  caption.insertBefore(copy,download)
}
function renderTwitter(){
  const file=id=>scouter.folders.twitter+'/'+id+'.png'
  const ids=['twitter-banner','twitter-banner-logo','twitter-profile']
  const toggle=byId('switch-banner')
  function showBanner(id){
    byId('profile-preview').innerHTML=preview(file(id),scouter.twitter[id])+
      preview(file('twitter-profile'),scouter.twitter['twitter-profile'])
    const next=id==='twitter-banner'?'twitter-banner-logo':'twitter-banner'
    toggle.textContent=next==='twitter-banner'?'Preview X feed banner':'Preview logo banner'
    toggle.onclick=()=>showBanner(next)
  }
  showBanner('twitter-banner')
  byId('profile-files').innerHTML=ids.map(id=>{
    const {label,size}=scouter.twitter[id]
    return link(file(id),`<span>${label}</span><small>${size.join(' × ')} · PNG</small> ↓`)
  }).join('')
  byId('post-size').textContent=postSize.join(' × ')+' · PNG'
  for(const [id,post] of Object.entries(scouter.twitter)){
    if(!ids.includes(id))addPost(byId('posts'),file(id),post)
  }
}
function renderTelegram(){
  const file=id=>scouter.folders.telegram+'/'+id+'.png'
  const picture=scouter.telegram['telegram-profile']
  const welcome=scouter.telegram['telegram-welcome']
  byId('channel-preview').innerHTML=preview(file('telegram-profile'),picture)
  byId('channel-file').innerHTML=link(file('telegram-profile'),picture.size.join(' × ')+' · PNG ↓')
  byId('telegram-cover').innerHTML=art(file('telegram-welcome'),welcome.label+' · '+welcome.size.join(' × '),welcome.alt)
  const text=byId('welcome')
  text.textContent=welcome.caption
  text.after(copyButton(welcome.caption,'Copy caption',text))
  byId('telegram-size').textContent=telegramPostSize.join(' × ')+' · PNG'
  for(const [id,post] of Object.entries(scouter.telegram)){
    if(post!==picture&&post!==welcome)addPost(byId('telegram-posts'),file(id),post)
  }
}
renderTwitter()
renderTelegram()
const logos=[
 ['scouter','Primary logo'],['scouter-on-light','Logo on light',true],
 ['scouter-mark','Iris'],['scouter-mark-on-light','Iris on light',true],
 ['scouter-white','White logo'],['scouter-ink','Ink logo',true],
 ['scouter-mark-white','White iris'],['scouter-mark-ink','Ink iris',true]
]
byId('marks').innerHTML=logos.map(([id,label,white])=>{
  const file='03-brand/'+id
  return '<figure><div class="lockup '+(white?'light':'')+'"><img src="'+file+'.svg'+version+'" alt="'+label+'"></div><figcaption><span>'+label+'</span>'+link(file+'.svg','SVG ↓')+' '+link(file+'.png','PNG ↓')+'</figcaption></figure>'
}).join('')
for(const [color,name] of [['#090B0E','Obsidian'],['#11151B','Surface'],['#86F6E3','Iris mint'],['#F8F8FE','White']]){
 const item=document.createElement('div')
 item.innerHTML='<i style="background:'+color+'"></i>'
 item.append(copyButton(color,name+'  '+color))
 byId('colors').append(item)
}
const titles={'square-feature':'Square feature','link-preview':'Link preview',presentation:'Presentation','profile-header':'Profile header'}
byId('art').innerHTML=Object.entries(titles).map(([id,name])=>art('04-campaign/'+id+'.png',name+' · '+scouter.campaign[id].join(' × '),'Scouter '+name)).join('')
