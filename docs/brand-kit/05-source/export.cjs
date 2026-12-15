// Usage: node export.cjs [standard-banner|banner|scan|twitter|telegram|twitter-profile|...]. Requires Playwright and Chromium.
const {chromium}=require('playwright')
const fs=require('node:fs'), path=require('node:path'), {pathToFileURL}=require('node:url')
const d=require('./content.js')
const root=path.resolve(__dirname,'..')
const wanted=new Set(process.argv.slice(2))
const work=[]
const add=(key,w,h,targets,clear=false)=>{if(!wanted.size||wanted.has(key))work.push({key,w,h,targets,clear})}
d.order.forEach((key,i)=>{
  const filename=String(i+1).padStart(2,'0')+'-'+key+'.png'
  add(key,1080,1920,['01-store/previews/'+filename])
})
add('standard-banner',1200,600,['01-store/standard-0.6.0/banner.png'])
add('banner',1200,600,['01-store/banner.png'])
add('icon',512,512,['01-store/icon.png'])
for(const [key,[w,h]] of Object.entries(d.campaign))add(key,w,h,['04-campaign/'+key+'.png'])
for(const [channel,folder] of Object.entries(d.folders)){
  for(const [key,{size:[w,h]}] of Object.entries(d[channel])){
    if(wanted.has(channel))wanted.add(key)
    add(key,w,h,[folder+'/'+key+'.png'])
  }
}
{
  const dir='03-brand'
  for(const file of fs.readdirSync(path.join(root,dir)).filter(f=>f.endsWith('.svg'))){
    const id=file.slice(0,-4)
    const box=fs.readFileSync(path.join(root,dir,file),'utf8').match(/viewBox="([^"]+)"/)[1].split(' ').map(Number)
    let scale=box[2]===box[3]?1024/box[2]:4
    add(id,box[2]*scale,box[3]*scale,[dir+'/'+file.replace('.svg','.png')],id!=='icon')
  }
}
async function run(){
 const browser=await chromium.launch()
 try{
  const page=await browser.newPage({deviceScaleFactor:1})
  const errors=[]
  page.on('pageerror',e=>errors.push(e.message))
  for(const {key,w,h,targets,clear} of work){
    await page.setViewportSize({width:w,height:h})
    await page.goto(pathToFileURL(path.join(__dirname,'artboard.html')).href+'?width='+w+'&file='+key+'#'+key)
    const issues=await page.evaluate(async()=>{
      await document.fonts.ready
      await Promise.all(Array.from(document.images,img=>img.decode()))
      const heading=document.querySelector('h1')
      const overflow=heading&&heading.getBoundingClientRect().height>parseFloat(getComputedStyle(heading).fontSize)*2.2
      return overflow?'Title wraps onto a third line':null
    })
    if(issues||errors.length)throw Error([key,issues,...errors].join(' '))
    const png=await page.screenshot({type:'png',omitBackground:clear})
    if(png.readUInt32BE(16)!==w||png.readUInt32BE(20)!==h||(!clear&&png[25]!==2))throw Error('PNG dimensions or opacity error for '+key)
    if(targets[0].startsWith('01-store/')&&png.length>3000000)throw Error('Store image too large '+key)
    for(const out of targets){
      fs.mkdirSync(path.dirname(path.join(root,out)),{recursive:true})
      fs.writeFileSync(path.join(root,out),png)
    }
    console.log(key,w+'x'+h,Math.ceil(png.length/1000)+' kB')
  }
  if(work.some(({key})=>key in d.telegram)){
    const captions=Object.entries(d.telegram).filter(([,asset])=>asset.caption)
      .map(([key,asset])=>key+'.png\n'+asset.caption)
    fs.writeFileSync(path.join(root,d.folders.telegram,'captions.txt'),captions.join('\n\n')+'\n')
  }
 }finally{await browser.close()}
}
run().catch(e=>{console.error(e);process.exitCode=1})
