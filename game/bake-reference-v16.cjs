// Build-time only: bake the ORIGINAL v14 canvas art and CSS into PNG texture atlases.
// Nothing in this script or the reference HTML is packaged in the Android app.
const fs=require('node:fs'),path=require('node:path'),crypto=require('node:crypto'),{chromium}=require('playwright-core'),{pathToFileURL}=require('node:url');
const dest=path.resolve(__dirname,'../app/build/generated/nativeAssets');
const source=path.resolve(__dirname,'../dist/Fold_Atlas_v14_Loading.html');
const write=(name,uri)=>fs.writeFileSync(path.join(dest,name),Buffer.from(uri.split(',')[1],'base64'));
(async()=>{
 const executablePath=['/usr/bin/google-chrome','/usr/bin/chromium','/usr/bin/chromium-browser'].find(x=>fs.existsSync(x));
 if(!executablePath)throw Error('Chrome missing');
 const b=await chromium.launch({executablePath,headless:true,args:['--no-sandbox','--disable-dev-shm-usage']});
 try{
 const p=await b.newPage({viewport:{width:640,height:720},deviceScaleFactor:1});
 await p.goto(pathToFileURL(source).href);
 await p.waitForFunction(()=>document.getElementById('atlasLoader')?.hidden===true,{},{timeout:60000});
 const dictionary=await p.evaluate(()=>({dict:DICT,names:NAMES,families:ATLAS_FAMILY_NAMES,tips:TUTORIALS,familyTips:ATLAS_FAMILY_TIPS,mechanics:introKeys}));
 fs.writeFileSync(path.join(dest,'reference-text.json'),JSON.stringify(dictionary));
 const iconNames=['play','map','back','next','redo','ccw','cw','pause','settings','compass','sound','mute','moon','lock'];
 const icons=await p.evaluate(async(names)=>{
  const cv=document.createElement('canvas');cv.width=names.length*48;cv.height=48;const c=cv.getContext('2d');
  for(let i=0;i<names.length;i++){const im=new Image();im.src='data:image/svg+xml;charset=utf-8,'+encodeURIComponent('<svg xmlns="http://www.w3.org/2000/svg" width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="#fff1ce" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">'+IC[names[i]]+'</svg>');await im.decode();c.drawImage(im,i*48,0,48,48)}
  return cv.toDataURL('image/png');
 },iconNames);write('ref-icons.png',icons);
 for(let ch=0;ch<20;ch++){
  const a=await p.evaluate(ch=>{
   setTheme(ch*50);const old=game;const s=64;
   const tileSheet=document.createElement('canvas');tileSheet.width=8*s;tileSheet.height=3*s;const tc=tileSheet.getContext('2d');
   for(let n=0;n<20;n++){
    const wall=n<16, x=wall?1:1+(n%2),y=1, walls=new Set();
    if(wall){walls.add(K(x,y));[[0,-1],[1,0],[0,1],[-1,0]].forEach(([dx,dy],j)=>{if(n&(1<<j))walls.add(K(x+dx,y+dy))})}
    else if(n>=18)walls.add(K(x,y-1));
    game={idx:ch*50+2,theme:THEME,L:{W:4,H:3,walls,spawn:{x:-10,y:-10}},time:0};
    scale=s;board.width=4*s;board.height=3*s;buildStatic();
    tc.drawImage(stat,x*s,y*s,s,s,(n%8)*s,Math.floor(n/8)*s,s,s);
   }
   scale=s;GS=s;visualCache.clear();
   const obj=document.createElement('canvas');const unit=160;obj.width=8*unit;obj.height=7*unit;const c=obj.getContext('2d');
   let n=0;function stamp(fn){c.save();c.setTransform(s,0,0,s,(n%8)*unit+unit/2,Math.floor(n/8)*unit+unit/2);GS=s;fn(c);c.restore();n++}
   stamp(c=>targetFrame(c,{x:-.5,y:-.5,prism:false},0,false));
   stamp(c=>targetFrame(c,{x:-.5,y:-.5,prism:true},0,false));
   stamp(c=>targetFrame(c,{x:-.5,y:-.5,prism:true},0,true));
   stamp(c=>orbFrame(c,{x:0,y:0,charge:0},0));stamp(c=>orbFrame(c,{x:0,y:0,charge:3},0));
   stamp(c=>originalRender.mirror(c,{x:-.5,y:-.5,va:0},0,false));
   for(let f=0;f<4;f++)stamp(c=>originalRender.trap(c,0,0,f*.23));
   stamp(c=>drawKey(c,0,0,0));stamp(c=>drawBonus(c,0,0,0));stamp(c=>drawBarrier(c,0,0));stamp(c=>drawSentinel(c,0,0,1,0,0));
   stamp(c=>drawDoor(c,{x:-.5,y:-.5,o:0}));
   for(const [type,state,active] of [['C',0,false],['P',0,true],['P',0,false],['F',0,false],['V',0,false],['A',0,false],['G',0,false],['B',0,false],['B',1,false],['B',2,false]])stamp(c=>originalRender.special(c,{x:-.5,y:-.5,type,state},0,active));
   for(let tag=1;tag<=6;tag++)for(let f=0;f<4;f++)stamp(c=>{originalRender.portal(c,0,0,f*1.3,PORTAL_COLORS[tag-1]);portalBadge(c,String(tag),({4:'charge',5:'brake',6:'turn'})[tag]||'normal')});
   game=old;return {tiles:tileSheet.toDataURL('image/png'),objects:obj.toDataURL('image/png')};
  },ch);
  write('ref-tiles'+ch+'.png',a.tiles);write('ref-objects'+ch+'.png',a.objects);
  const codex=await p.evaluate(ch=>{
   setTheme(ch*50);
   const sheet=document.createElement('canvas');sheet.width=5*96;sheet.height=4*96;
   const c=sheet.getContext('2d'),seen=new Set();
   if(introKeys.length!==20||new Set(introKeys).size!==20)throw Error('Expected all twenty original codex entries');
   for(const [i,name] of introKeys.entries()){
    const cv=document.createElement('canvas');drawMech(cv,name);
    const png=cv.toDataURL();if(seen.has(png))throw Error('Duplicate codex icon: '+name);seen.add(png);
    const rgba=cv.getContext('2d').getImageData(0,0,cv.width,cv.height).data;
    if(!rgba.some((v,i)=>i%4===3&&v>0))throw Error('Blank codex icon: '+name);
    c.drawImage(cv,i%5*96,Math.floor(i/5)*96,96,96);
   }
   return sheet.toDataURL('image/png');
  },ch);write('ref-codex'+ch+'.png',codex);
  // Render actual CSS controls onto transparent atlas; Kotlin uses these as nine-slice skins.
  await p.evaluate(ch=>{
   setTheme(ch*50);
   document.querySelectorAll('.screen,#sky,#overlay,#atlasLoader').forEach(e=>e.style.setProperty('display','none','important'));
   document.documentElement.style.setProperty('background','transparent','important');document.body.style.setProperty('background','transparent','important');
   document.getElementById('skinExport')?.remove();
   const root=document.createElement('div');root.id='skinExport';root.className='game';root.style.cssText='position:fixed;left:0;top:0;width:640px;height:600px;display:block!important;background:transparent;padding:0;z-index:99999';
   const css=document.createElement('style');css.textContent='#skinExport *{animation:none!important;transition:none!important}#skinExport .titlePanel:before,#skinExport .titlePanel:after,#skinExport .card:before,#skinExport .stat:before{content:none!important}';
   root.appendChild(css);
   const classes=['stat','tool','seg','iconBtn','btn','btn primary','btn ghost','titlePanel','card','chapter','node','btn modeButton','btn modeButton active','plate','toast','mapNav'];
   classes.forEach((cl,i)=>{const el=document.createElement('div');el.className=cl;el.style.cssText='position:absolute!important;left:'+((i%4)*160+8)+'px!important;top:'+(Math.floor(i/4)*112+8)+'px!important;width:144px!important;height:96px!important;min-width:0!important;min-height:0!important;max-width:none!important;max-height:none!important;padding:0!important;margin:0!important;transform:none!important;opacity:1!important;overflow:hidden!important;';if(cl==='iconBtn')el.style.borderRadius='50%';if(cl==='plate'){el.innerHTML='<i class="rivet a"></i><i class="rivet b"></i><i class="rivet c"></i><i class="rivet d"></i>'}root.appendChild(el)});
   document.body.appendChild(root);
  },ch);
  await p.screenshot({path:path.join(dest,'ref-skins'+ch+'.png'),omitBackground:true,clip:{x:0,y:0,width:640,height:448}});
  await p.evaluate(()=>document.getElementById('skinExport')?.remove());
  console.log('Baked original visual theme',ch+1,'/20');
 }
 }finally{await b.close()}
 const manifest={};for(const name of fs.readdirSync(dest).sort())if(name!=='integrity.json')manifest[name]=crypto.createHash('sha256').update(fs.readFileSync(path.join(dest,name))).digest('hex');
 fs.writeFileSync(path.join(dest,'integrity.json'),JSON.stringify(manifest));
})().catch(e=>{console.error(e);process.exitCode=1});
