// This tool runs only on the build machine. The APK contains data and PNGs, not HTML/JS.
const fs=require('node:fs'),path=require('node:path'),crypto=require('node:crypto'),{chromium}=require('playwright-core'),{pathToFileURL}=require('node:url');
const dest=path.resolve(__dirname,'../app/build/generated/nativeAssets'),source=path.resolve(__dirname,'../dist/Fold_Atlas_v14_Loading.html');
(async()=>{
 const executablePath=['/usr/bin/google-chrome','/usr/bin/chromium','/usr/bin/chromium-browser'].find(x=>fs.existsSync(x));if(!executablePath)throw Error('Chrome missing');
 const browser=await chromium.launch({executablePath,headless:true,args:['--no-sandbox','--disable-dev-shm-usage']});
 try{
 const page=await browser.newPage({viewport:{width:390,height:844},deviceScaleFactor:1});
 await page.goto(pathToFileURL(source).href);await page.waitForFunction(()=>document.getElementById('atlasLoader').hidden,{},{timeout:60000});
 // Store actual level maps instead of replacing the campaign with another generator.
 const campaign=await page.evaluate(()=>LEVELS.map((d,i)=>({number:i+1,rows:d.map.trim().split('\n'),family:d.atlas13?.family||['mirror','prism','patrol','portal','key','laser','prism','laser','hybrid'][i],par:d.par,guards:d.sentinels||[],period:d.laserPeriod||3,rooms:d.atlas13?.rooms||0,depth:d.atlas13?.depth||0,gates:d.atlas13?.gates?.length||0})));
 if(campaign.length!==1000||new Set(campaign.map(d=>d.rows.join('\n'))).size!==1000)throw Error('Campaign mismatch');
 // Compact TSV has no Android-only parser requirements, and can be replayed on the JVM.
 const tsv=campaign.map(d=>[d.number,d.family,d.par,d.period,d.rooms,d.depth,d.gates,d.rows.join('/~'),d.guards.map(g=>[g.speed,g.rest||.55,g.offset||0,g.loop?1:0,g.path.map(p=>p.join(',')).join(':')].join(';')).join('|')].join('\t')).join('\n')+'\n';
 fs.writeFileSync(path.join(dest,'reference-campaign.tsv'),tsv);
 const dict=await page.evaluate(()=>({names:LEVELS.map((d,i)=>['en','uk','ru','zh'].map(l=>{const old=lang;lang=l;const n=levelName(i);lang=old;return n})),tips:LEVELS.map((d,i)=>d.intro)}));
 fs.writeFileSync(path.join(dest,'reference-levels.json'),JSON.stringify(dict));
 // Lossless static artwork: take the exact original canvas pixels for each map and deduplicate tiles.
 // Native Canvas reconstructs the board from these textures; nothing executes in a browser on Android.
 const boardIndex=[];let totalTiles=0,totalUnique=0;
 for(let ch=0;ch<20;ch++){
 const out=await page.evaluate(ch=>{
   const S=40,columns=32,perPage=1024,tiles=[],lookup=new Map(),maps=[];
   const oldGame=game,oldScale=scale,oldW=board.width,oldH=board.height;
   const hash=buf=>{let a=2166136261,b=5381;for(let j=0;j<buf.length;j++){a=Math.imul(a^buf[j],16777619);b=(Math.imul(b,33)^buf[j])|0}return a+':'+b};
   const eq=(a,b)=>{for(let i=0;i<a.length;i++)if(a[i]!==b[i])return false;return true};
   for(let i=ch*50;i<ch*50+50;i++){
    setTheme(i);const L=parseLevel(LEVELS[i]);game={idx:i,L,theme:THEME};scale=S;board.width=L.W*S;board.height=L.H*S;buildStatic();
    const full=sctx.getImageData(0,0,stat.width,stat.height).data,stride=stat.width*4,indices=[];
    for(let y=0;y<L.H;y++)for(let x=0;x<L.W;x++){
      const raw=new Uint8ClampedArray(S*S*4);
      for(let j=0;j<S;j++){const a=(y*S+j)*stride+x*S*4;raw.set(full.subarray(a,a+S*4),j*S*4)}
      const key=hash(raw),same=lookup.get(key)||[];let n=same.find(k=>eq(raw,tiles[k]));
      if(n===undefined){n=tiles.length;tiles.push(raw);same.push(n);lookup.set(key,same)}
      indices.push(n);
    }
    // Reassemble and compare every pixel to the original image.
    for(let y=0;y<L.H;y++)for(let x=0;x<L.W;x++){
      const raw=tiles[indices[y*L.W+x]];
      for(let j=0;j<S;j++){const a=(y*S+j)*stride+x*S*4;for(let k=0;k<S*4;k++)if(raw[j*S*4+k]!==full[a+k])throw Error('Pixel mismatch level '+(i+1))}
    }
    maps.push({w:L.W,h:L.H,tiles:indices});
   }
   const sheets=[];
   for(let start=0;start<tiles.length;start+=perPage){
     const count=Math.min(perPage,tiles.length-start),cv=document.createElement('canvas');cv.width=columns*S;cv.height=Math.ceil(count/columns)*S;
     const c=cv.getContext('2d');for(let j=0;j<count;j++)c.putImageData(new ImageData(tiles[start+j],S,S),(j%columns)*S,Math.floor(j/columns)*S);
     sheets.push(cv.toDataURL('image/png'));
   }
   game=oldGame;scale=oldScale;board.width=oldW;board.height=oldH;return {maps,sheets,unique:tiles.length,count:maps.reduce((n,m)=>n+m.tiles.length,0)};
 },ch);
 out.sheets.forEach((uri,n)=>fs.writeFileSync(path.join(dest,'ref-exact-'+ch+'-'+n+'.png'),Buffer.from(uri.split(',')[1],'base64')));
 boardIndex.push(...out.maps);totalTiles+=out.count;totalUnique+=out.unique;console.log('Exact static pixels chapter',ch+1,':',out.unique,'unique of',out.count);
 }
 fs.writeFileSync(path.join(dest,'reference-boards.json'),JSON.stringify({unit:40,columns:32,perPage:1024,maps:boardIndex}));
 console.log('1000 static boards pixel-verified at 40 px/tile; deduplicated',totalTiles,'tiles to',totalUnique);

 // Real HTML layout coordinates in portrait and landscape, with actual locale-dependent button widths.
 const layouts={};
 for(const [kind,width,height] of [['p',390,844],['l',1280,720]]){
 await page.setViewportSize({width,height});
 for(const [li,language] of ['en','uk','ru','zh'].entries()){
 await page.evaluate(language=>{lang=language;save.lang=language;save.mode='campaign';save.unlockAll=true;applyLanguage();startLevel(11,true);closeCard();document.getElementById('toast').classList.remove('show')},language);
 const rects=await page.evaluate(()=>{
  const box=e=>{const r=e.getBoundingClientRect();return [r.x,r.y,r.width,r.height]};
  const out={};for(const id of ['stage','board','plate','hudChapter','hudName','gameSettings','pauseBtn','score','targets','timer','lives','par','mobileMission','restartGame','aimMode','barrierMode','rotL','rotR','stopBtn','hintBtn','toast'])out[id]=box(document.getElementById(id));
  for(const [i,e] of [...document.querySelectorAll('.stat')].entries()){out['stat'+i]=box(e);out['small'+i]=box(e.querySelector('small'))}
  for(const k of ['.hudLeft','.hudLogo','.dock','.seg','.mission','.sideLore'])out[k]=box(document.querySelector(k));
  return out;
 });
 layouts[kind+li]=rects;
 }
 }
 fs.writeFileSync(path.join(dest,'reference-layouts.json'),JSON.stringify(layouts));
 // Use the actual rendered title panel, not an approximation. Exact initial state for each language/theme.
 // Crop only the panel, with the original background composited beneath it; native controls use measured hit rectangles.
 await page.setViewportSize({width:390,height:1050});
 const title={};
 for(let ch=0;ch<20;ch++)for(const [li,language] of ['en','uk','ru','zh'].entries()){
  const data=await page.evaluate(({ch,language})=>{
   lang=language;save.lang=language;save.last=ch*50;save.mode='campaign';save.unlockAll=false;save.sound=true;save.music=true;save.best=Array(1000).fill(null);applyLanguage();closeCard();show('title');
   // Match original CSS width and panel height; no artificial fixed-size UI.
   const panel=document.querySelector('.titlePanel'),pr=panel.getBoundingClientRect();
   const controls=[...panel.querySelectorAll('button')].filter(e=>!e.hidden&&e.getBoundingClientRect().width).map(e=>{const r=e.getBoundingClientRect();return {id:e.id||'mode:'+e.dataset.mode,rect:[r.x-pr.x,r.y-pr.y,r.width,r.height]}});
   return {w:pr.width,h:pr.height,controls};
  },{ch,language});
  await page.waitForTimeout(35);
  const name='ref-title-'+ch+'-'+li;
  await page.locator('.titlePanel').screenshot({path:path.join(dest,name+'.png'),animations:'disabled'});
  title[name]=data;
 }
 fs.writeFileSync(path.join(dest,'reference-title.json'),JSON.stringify(title));
 // Independent visual reference screenshots (not packaged as fake gameplay).
 await page.setViewportSize({width:390,height:844});await page.evaluate(()=>{lang='en';save.lang='en';save.last=0;save.mode='campaign';save.unlockAll=false;applyLanguage();show('title')});
 fs.mkdirSync('dist/reference',{recursive:true});await page.screenshot({path:'dist/reference/title-390x844.png',animations:'disabled'});
 await page.evaluate(()=>{save.unlockAll=true;startLevel(11,true);document.getElementById('toast').classList.remove('show')});await page.screenshot({path:'dist/reference/chamber12-390x844.png',animations:'disabled'});
 }finally{await browser.close()}
 const manifest={};for(const name of fs.readdirSync(dest).sort())if(name!=='integrity.json')manifest[name]=crypto.createHash('sha256').update(fs.readFileSync(path.join(dest,name))).digest('hex');
 fs.writeFileSync(path.join(dest,'integrity.json'),JSON.stringify(manifest));console.log('Reference campaign + actual HTML layouts and title panels exported.');
})().catch(e=>{console.error(e);process.exitCode=1});
