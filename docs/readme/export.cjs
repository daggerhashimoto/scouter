// With the brand kit's Playwright + Chromium installed, run node docs/readme/export.cjs.
const {chromium} = require('playwright')
const {join} = require('node:path')
const {pathToFileURL} = require('node:url')
const {originals} = require('../brand-kit/05-source/content.js')

async function render() {
  const browser = await chromium.launch()
  try {
    const page = await browser.newPage({deviceScaleFactor:2})
    const base = pathToFileURL(join(__dirname,'artboard.html')).href
    page.on('pageerror', error => { throw error })
    async function save(panel, width, height, file, shot='') {
      await page.setViewportSize({width, height})
      await page.goto(base + '?panel=' + panel + '&shot=' + shot + '#' + panel)
      await page.locator('#'+panel).waitFor({state:'visible'})
      await page.evaluate(async () => {
        await document.fonts.ready
        const images = document.querySelectorAll('main:not([hidden]) img')
        await Promise.all([...images].map(image => image.decode()))
      })
      await page.screenshot({path:join(__dirname,file),omitBackground:true,scale:shot?'css':'device'})
    }
    await save('hero',1200,614,'hero.png')
    await save('flow',1200,282,'../how-it-works.png')
    await save('architecture',1200,530,'../architecture.png')
    await save('flow',640,584,'flow-mobile.png')
    await save('architecture',640,918,'architecture-mobile.png')
    for (const {src} of originals) {
      // Keep the post and its pill together at native resolution before the picker opens.
      if (src==='x-pill') await save('detection',1200,460,src+'.png',src)
      else await save('phone',588,1274,src+'.png',src)
    }
  } finally {
    await browser.close()
  }
}
render().catch(error => {console.error(error);process.exitCode=1})
