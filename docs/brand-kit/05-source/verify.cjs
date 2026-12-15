// Generate the listing text and verify all store media, copy lengths and aspect ratios.
const fs = require('node:fs')
const path = require('node:path')
const assert = require('node:assert/strict')
const d = require('./content.js')
const root=path.resolve(__dirname,'..')
// The launcher, store and app lockup share the landing page's two iris paths and center.
const brand=name=>fs.readFileSync(path.join(root,'03-brand',name+'.svg'),'utf8')
const iris=brand('scouter-mark').match(/<path.*<circle[^>]+\/>/)[0]
for (const id of ['icon','scouter']) assert(brand(id).includes(iris),'Iris differs in '+id)
const android=path.resolve(root,'../../android/app/src/main/res/drawable')
if(fs.existsSync(android)){
  const drawable=id=>fs.readFileSync(path.join(android,id+'.xml'),'utf8')
  for(const id of ['ic_launcher_foreground','ic_launcher_monochrome','ic_scouter_notification','scouter_lockup']){
    const art=drawable(id)
    assert(art.includes(iris.match(/d="([^"]+)"/)[1]),'Iris path differs in '+id)
    assert(art.includes('android:rotation="180"'),'Missing lower iris in '+id)
  }
  for(const [,d] of brand('scouter').matchAll(/ d="([^"]+)"/g))assert(drawable('scouter_lockup').includes(d),'Wrong Android logo path')
}
const checkImage=(file,w,h,colorType=2)=>{
  const png=fs.readFileSync(path.join(root,file))
  assert.equal(png.subarray(0,8).toString('hex'),'89504e470d0a1a0a',file)
  assert.equal(png.readUInt32BE(16),w,file)
  assert.equal(png.readUInt32BE(20),h,file)
  assert.equal(png[25],colorType,'Unexpected PNG color type '+file)
  assert(!png.includes(Buffer.from('tRNS')),'Unexpected transparency '+file)
  assert(png.byteLength<=3000000,file)
  return png.byteLength
}
{
  const folder='01-store/standard-0.6.1'
  checkImage(folder+'/banner.png',1200,600)
  const dir=path.join(root,folder,'previews')
  const files=d.standard.map(([id])=>id+'.png')
  assert.equal(files.length,8)
  assert.deepEqual(fs.readdirSync(dir).filter(f=>!f.startsWith('.')).sort(),files)
  for(const file of files)checkImage(folder+'/previews/'+file,1080,1920)
  checkImage(folder+'/editors-choice.png',1200,1200)
  const editor=fs.readFileSync(path.join(root,folder,'editors-choice.txt'),'utf8')
  const headline=editor.match(/^Headline\n(.+)$/m)?.[1]
  const tag=editor.match(/^Tag\n(.+)$/m)?.[1]
  assert(headline && headline.length<=50,'Check the Editor’s Choice headline')
  assert(tag && tag.length<=12,'Check the Editor’s Choice tag')
  const listing=fs.readFileSync(path.join(root,folder,'listing.txt'),'utf8')
  const subtitle=listing.match(/^Subtitle\n(.+)$/m)?.[1]
  assert(subtitle && subtitle.length<=50,'Check the Standard subtitle')
  const gallery=fs.readFileSync(path.join(root,'index.html'),'utf8')
  assert(gallery.includes('<p>'+subtitle+'</p>'),'Stale Standard subtitle in gallery')
  console.log(folder,files.length+' Standard previews, banner and Editor’s Choice artwork verified')
}
{
  const folder='01-store'
  const {order}=d
  assert.deepEqual(Object.keys(d.shots).sort(),order.slice().sort())
  const originals=d.originals.map(shot=>shot.src+'.png')
  for(const id of order)assert(originals.includes(d.shots[id].src+'.png'),'Missing original for '+id)
  const captures=path.join(root,'02-seeker')
  assert.deepEqual(fs.readdirSync(captures).filter(f=>f.endsWith('.png')).sort(),originals.sort())
  for(const name of originals){
    const png=fs.readFileSync(path.join(captures,name))
    assert.equal(png.subarray(0,8).toString('hex'),'89504e470d0a1a0a',name)
    assert.equal(png.readUInt32BE(16),1200,name)
    assert.equal(png.readUInt32BE(20),2670,name)
  }
  console.log('02-seeker',originals.length+' original 1200 × 2670 screenshots')
  const dir=path.join(root,folder)
  assert(order.length>=4&&order.length<=8)
  const expected=order.map((id,i)=>String(i+1).padStart(2,'0')+'-'+id+'.png')
  assert.deepEqual(fs.readdirSync(path.join(dir,'previews')).filter(f=>!f.startsWith('.')).sort(),expected)
  const sizes=expected.map(name=>checkImage(folder+'/previews/'+name,1080,1920))
  checkImage(folder+'/icon.png',512,512)
  checkImage(folder+'/banner.png',1200,600)
  const {subtitle,description,changes}=d
  assert(d.name.length<=25&&subtitle.length<=50)
  const text=[
    'App name',d.name,'','Short description',subtitle,'','Long description',
    description.join('\n\n'),'','What’s new',changes,'','Package name','trade.scouter.app'
  ]
  fs.writeFileSync(path.join(dir,'listing.txt'),text.join('\n')+'\n')
  console.log(folder,expected.length+' previews, largest '+Math.max(...sizes)+' bytes, opaque RGB, subtitle '+subtitle.length+'/50, name '+d.name.length+'/25')
}
for(const [id,[w,h]] of Object.entries(d.campaign))checkImage('04-campaign/'+id+'.png',w,h)
for(const [channel,folder] of Object.entries(d.folders)){
  for(const [id,{size:[w,h]}] of Object.entries(d[channel]))checkImage(folder+'/'+id+'.png',w,h)
  console.log(folder,Object.keys(d[channel]).length+' images verified')
}
const captions=fs.readFileSync(path.join(root,d.folders.telegram,'captions.txt'),'utf8')
for(const [key,asset] of Object.entries(d.telegram)){
  if(asset.caption)assert(captions.includes(key+'.png\n'+asset.caption),'Stale caption for '+key)
}
console.log('Checked store fields, campaign artwork and social assets.')
