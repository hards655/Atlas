const fs=require('node:fs'),path=require('node:path'),crypto=require('node:crypto');
const dir=path.join(__dirname,'v11'),parts=fs.readdirSync(dir).filter(p=>p.endsWith('.txt')).sort();
const bytes=Buffer.concat(parts.map(p=>fs.readFileSync(path.join(dir,p))));
if(crypto.createHash('sha256').update(bytes).digest('hex')!=='e875cd0d9a7087e6dadfc4f2e562fe9ba51e04dcf9d5d2d52230fe33e35b8b9e')throw Error('Original art archive checksum mismatch');
const s=bytes.toString('utf8'),dest=path.resolve(__dirname,'../app/build/generated/nativeAssets');
fs.rmSync(dest,{recursive:true,force:true});fs.mkdirSync(dest,{recursive:true});
function json(name){const m=s.match(new RegExp('const '+name+'=(.*?);\\s*\\n'));if(!m)throw Error('Missing '+name);return JSON.parse(m[1])}
function data(name,uri){const m=uri.match(/^data:[^;]+;base64,(.*)$/);if(!m)throw Error('Invalid asset '+name);fs.writeFileSync(path.join(dest,name),Buffer.from(m[1],'base64'))}
const theme=json('THEMES'),realms=json('REALMS'),hall=json('HALL_BACKGROUNDS'),art=json('ASSET_URI');
if(theme.length!==20||realms.length!==20||hall.length!==20)throw Error('Expected twenty original worlds');
fs.writeFileSync(path.join(dest,'worlds.json'),JSON.stringify({theme,realms}));
hall.forEach((u,i)=>data('hall'+i+'.jpg',u));
for(const name of ['star','prism','orb','ice','fire','water','leaf'])data(name+'.png',art[name]);
const logo=s.match(/<img class="brandMark" src="([^"]+)"/)?.[1],music=s.match(/const MUSIC_URI='([^']+)'/)?.[1];
data('logo.png',logo);data('ambient.mp3',music);
function wave(name,notes){const rate=22050,sec=Math.max(...notes.map(n=>n[1]+n[2]))+.04,n=Math.ceil(rate*sec),buf=Buffer.alloc(44+n*2);buf.write('RIFF');buf.writeUInt32LE(36+n*2,4);buf.write('WAVEfmt ',8);buf.writeUInt32LE(16,16);buf.writeUInt16LE(1,20);buf.writeUInt16LE(1,22);buf.writeUInt32LE(rate,24);buf.writeUInt32LE(rate*2,28);buf.writeUInt16LE(2,32);buf.writeUInt16LE(16,34);buf.write('data',36);buf.writeUInt32LE(n*2,40);
 for(let i=0;i<n;i++){let v=0;const t=i/rate;for(const [hz,dur,delay,vol=.16] of notes){const a=t-delay;if(a>=0&&a<dur)v+=Math.sin(2*Math.PI*hz*a)*Math.min(1,a/.012)*Math.exp(-5*a/dur)*vol}buf.writeInt16LE(Math.round(Math.max(-1,Math.min(1,v))*32767),44+i*2)}fs.writeFileSync(path.join(dest,name+'.wav'),buf)}
wave('aim',[[330,.08,0]]);wave('wall',[[150,.07,0]]);wave('mirror',[[880,.2,0],[1320,.26,.02,.1]]);wave('star',[[784,.22,0],[1175,.3,.07]]);wave('portal',[[420,.22,0],[1008,.28,.08]]);wave('key',[[523,.15,0],[784,.3,.09]]);wave('hurt',[[240,.4,0],[100,.25,.04]]);wave('win',[523,659,784,1046].map((f,i)=>[f,.5,i*.11,.12]));wave('lose',[392,330,262].map((f,i)=>[f,.5,i*.16,.12]));
const manifest={};for(const p of fs.readdirSync(dest).sort())manifest[p]=crypto.createHash('sha256').update(fs.readFileSync(path.join(dest,p))).digest('hex');
fs.writeFileSync(path.join(dest,'integrity.json'),JSON.stringify(manifest));console.log('Original art, 20 backgrounds, ambient audio and native effects:',Object.keys(manifest).length,'assets');
