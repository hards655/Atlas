const fs=require('node:fs'),path=require('node:path'),crypto=require('node:crypto'),vm=require('node:vm');
const root=path.resolve(__dirname,'..'),dir=path.join(__dirname,'v11'),parts=fs.readdirSync(dir).filter(p=>p.endsWith('.txt')).sort();
if(parts.length!==15)throw Error('Expected 15 original parts');
const bytes=Buffer.concat(parts.map(p=>fs.readFileSync(path.join(dir,p))));
if(crypto.createHash('sha256').update(bytes).digest('hex')!=='e875cd0d9a7087e6dadfc4f2e562fe9ba51e04dcf9d5d2d52230fe33e35b8b9e')throw Error('Original assets checksum mismatch');
const t=JSON.parse(fs.readFileSync(path.join(__dirname,'v13-content.json'),'utf8'));
let html=bytes.toString('utf8'),patch=fs.readFileSync(path.join(__dirname,'fair-play-v12.js'),'utf8');
function replace(pattern,value){if(!pattern.test(html))throw Error('Missing patch anchor '+pattern);html=html.replace(pattern,()=>value)}
replace(/^const levelName=.*;$/m,t.localization);
replace(/for\(let i=LEVELS\.length;i<1000;i\+\+\)LEVELS\.push\(makeLevel\(i\)\);/,"for(let i=LEVELS.length;i<1000;i++)LEVELS.push({chapter:Math.floor(i/50),par:60,intro:[],map:'',sentinels:[],generated:true});");
replace(/for\(let i=9;i<LEVELS\.length;i\+\+\)enrichPortals\(LEVELS\[i\],i\);/,'// v13 campaign');
replace(/function renderMap\(\)\{[\s\S]*?(?=\nfunction showCard)/,t.map);
replace(/^function showIntro\(\).*$/m,t.intro);
replace(/fitSky\(\);applyLanguage\(\);show\('title'\);requestAnimationFrame\(frame\);/,'// Deferred startup');
const repair='for(let i=0;i<LEVELS.length;i++)i<9?repairAuthored(LEVELS[i],i):repairGenerated(LEVELS[i],i);';
if(!patch.includes(repair))throw Error('Missing authored repair anchor');
patch=patch.replace(repair,'for(let i=0;i<9;i++)repairAuthored(LEVELS[i],i);');
const brand=html.match(/<img class="brandMark" src="[^"]+"[^>]*>/)?.[0];
if(!brand)throw Error('Missing logo');
replace(/<body>/,'<body class="atlas-loading">'+t.loader.replace('__BRAND__',brand.replace('class="brandMark"','class="atlasLoadMark"')));
replace(/<\/body><\/html>$/,'<script>\n'+patch+'\n</script><script>\n'+t.generator+'\n'+t.boot+'\n</script></body></html>');
const re=/<script(?:\s[^>]*)?>([\s\S]*?)<\/script>/g;
for(const m of html.matchAll(re))new vm.Script(m[1]);
const dest=path.join(root,'dist');fs.mkdirSync(dest,{recursive:true});
fs.writeFileSync(path.join(dest,'Fold_Atlas_v14_Loading.html'),html);
(async()=>{
 if(process.argv.includes('--plain'))return;
 const {minify}=require('terser');let out='',pos=0;
 for(const m of html.matchAll(re)){const r=await minify(m[1],{ecma:2020,compress:false,mangle:{toplevel:false},format:{comments:false,inline_script:true}});new vm.Script(r.code);out+=html.slice(pos,m.index)+'<script>'+r.code+'</script>';pos=m.index+m[0].length}
 out+=html.slice(pos);fs.writeFileSync(path.join(dest,'atlas-protected.html'),out);
 console.log('HTML bytes',Buffer.byteLength(html),'protected',Buffer.byteLength(out));
})().catch(e=>{console.error(e);process.exitCode=1});
