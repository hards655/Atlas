/* Fold Atlas v12 — fair routes and accurate hints. Original v11 art/audio/UI retained. */
(function(){
'use strict';
const safeChars='S.*oCK+FVA',dirs=[[1,0],[-1,0],[0,1],[0,-1]],isDigit=c=>/^[1-9]$/.test(c||''),isMirror=c=>'/\\-|'.includes(c||'!'),id=(x,y)=>x+','+y,xy=k=>k.split(',').map(Number);
const audit={repaired:0,carved:0,relocated:0,removed:0,patrolMoved:0,patrolRemoved:0,chargeAdded:0};
function rows(def){return def.map.trim().split('\n').map(r=>r.split(''))}
function points(g,chars){const a=[];for(let y=1;y<g.length-1;y++)for(let x=1;x<g[y].length-1;x++)if(chars.includes(g[y][x]))a.push([x,y]);return a}
function footprint(s){const p=s.path.concat(s.loop?[s.path[0]]:[]),out=new Set();for(let i=1;i<p.length;i++){const [x,y]=p[i-1],[u,v]=p[i],n=Math.max(Math.abs(u-x),Math.abs(v-y),1);for(let k=0;k<=n;k++)out.add(id(Math.round(x+(u-x)*k/n),Math.round(y+(v-y)*k/n)))}return out}
function shortest(g,start,allow,goal){
 const root=id(...start),q=[root],d=new Map([[root,0]]),prev=new Map();let cursor=0;
 // Small boards; Dijkstra by sorted frontier. Prefer existing walkable floor, then minimal repairs.
 while(cursor<q.length){let best=cursor;for(let j=cursor+1;j<q.length;j++)if(d.get(q[j])<d.get(q[best]))best=j;[q[cursor],q[best]]=[q[best],q[cursor]];const k=q[cursor++],[x,y]=xy(k);if(goal&&k===goal)break;
  for(const [dx,dy] of dirs){const a=x+dx,b=y+dy;if(a<=0||b<=0||b>=g.length-1||a>=g[b].length-1)continue;const n=id(a,b),cost=allow(g[b][a],a,b);if(!Number.isFinite(cost))continue;const v=d.get(k)+cost,old=d.get(n);if(old===undefined||v<old){d.set(n,v);prev.set(n,k);if(old===undefined)q.push(n)}}
 }return {d,prev,root};
}
function trace(tree,key){if(!tree.d.has(key))return null;const out=[];for(let k=key;k!==undefined;k=tree.prev.get(k)){out.push(k);if(k===tree.root)break}return out.reverse()}
function patrols(def,g,reserved,generated=false){
 const taken=new Set(),out=[];let serial=0;const spawn=points(g,'S')[0],objectives=points(g,'*oCKA');
 const canUse=(cells)=>{if(!generated)return cells.every(k=>!reserved.has(k));const block=new Set([...taken,...cells]);const q=[spawn],seen=new Set([id(...spawn)]);for(let j=0;j<q.length;j++){const [x,y]=q[j];for(const [dx,dy] of dirs){const a=x+dx,b=y+dy,k=id(a,b);if(!g[b]?.[a]||!safeChars.includes(g[b][a])||block.has(k)||seen.has(k))continue;seen.add(k);q.push([a,b])}}return objectives.every(p=>seen.has(id(...p)))};
 for(const old of def.sentinels||[]){
  const f=footprint(old);
  const valid=[...f].every(k=>{const [x,y]=xy(k);return !taken.has(k)&&g[y]?.[x]==='.'})&&canUse([...f]);
  if(valid){for(const k of f)taken.add(k);out.push({...old,speed:Math.min(old.speed,1.85),rest:.55,offset:serial++*.41});continue}
  const choices=[];for(const [x,y] of points(g,'.')){if((!generated&&reserved.has(id(x,y)))||taken.has(id(x,y)))continue;for(const [dx,dy] of [[1,0],[0,1]]){const a=x+dx,b=y+dy,k=id(a,b);if(g[b]?.[a]==='.'&&(generated||!reserved.has(k))&&!taken.has(k))choices.push([[x,y],[a,b]])}}
  // Stay close to original patrol where possible, away from mandatory routes.
  choices.sort((a,b)=>{const dist=p=>Math.abs(p[0][0]-old.path[0][0])+Math.abs(p[0][1]-old.path[0][1]);return dist(a)-dist(b)});
  const chosen=choices.find(path=>canUse(path.map(p=>id(...p))));if(chosen){const path=chosen;path.forEach(p=>taken.add(id(...p)));out.push({path,speed:Math.min(old.speed,1.65),rest:.65,offset:serial++*.41});audit.patrolMoved++}else{let cells=points(g,'.').filter(p=>!taken.has(id(...p))&&canUse([id(...p)]));if(!cells.length&&generated){cells=points(g,'#').filter(([x,y])=>dirs.some(([a,b])=>safeChars.includes(g[y+b]?.[x+a]||'!')));if(cells.length){const [x,y]=cells[0];g[y][x]='.';audit.carved++}}if(cells.length){const [x,y]=cells[0];taken.add(id(x,y));out.push({path:[[x-.12,y],[x+.12,y]],speed:.6,rest:.65,offset:serial++*.41});audit.patrolMoved++}else audit.patrolRemoved++}
 }def.sentinels=out;
}
function addCharge(g,def){
 // The authored prism tutorials retain mirrors; an adjacent recharge rune is an additional, reliable route.
 const prisms=points(g,'o');for(const [x,y] of prisms){if(dirs.some(([a,b])=>g[y+b]?.[x+a]==='C'))continue;
  const adj=dirs.map(([a,b])=>[x+a,y+b]).filter(([a,b])=>g[b]?.[a]==='.');
  if(adj.length){const [a,b]=adj[0];g[b][a]='C';audit.chargeAdded++;if(!def.intro.includes('charge'))def.intro.push('charge')}
 }
}
function repairGenerated(def,i){
 const g=rows(def),spawn=points(g,'S')[0],original=def.map,protectedCells=new Set([id(...spawn)]);
 // Mandatory route: never requires a trap, timed tile, mirror or teleport. Those mechanics remain as optional shortcuts.
 const tree=shortest(g,spawn,(c)=>safeChars.includes(c)?1:c==='#'?1320:c==='D'?1040:isDigit(c)?1170:isMirror(c)?1100:1000);
 for(const [x,y] of points(g,'*oCKA')){const p=trace(tree,id(x,y));if(!p)throw Error('Unreachable objective '+(i+1));p.forEach(k=>protectedCells.add(k))}
 for(const k of protectedCells){const [x,y]=xy(k),c=g[y][x];if(safeChars.includes(c))continue;
  if(c==='#'){g[y][x]='.';audit.carved++;continue}
  // Relocate rather than delete an obstacle. Never overwrite collectibles or another mechanism.
  let spare=points(g,'.').filter(p=>!protectedCells.has(id(...p)));if(!spare.length){spare=points(g,'#').filter(([a,b])=>!protectedCells.has(id(a,b))&&dirs.some(([dx,dy])=>safeChars.includes(g[b+dy]?.[a+dx]||'!')));if(spare.length)audit.carved++}
  spare.sort((a,b)=>Math.abs(a[0]-x)+Math.abs(a[1]-y)-Math.abs(b[0]-x)-Math.abs(b[1]-y));
  if(spare.length){const [a,b]=spare[0];g[b][a]=c;audit.relocated++}else if(isDigit(c)){for(const [a,b] of points(g,c))g[b][a]='.';audit.removed++}else audit.removed++;
  g[y][x]='.';
 }
 addCharge(g,def);
 // Preserve the original adjacent charging approach, including newly added runes.
 for(const [x,y] of points(g,'C')){const p=trace(shortest(g,spawn,c=>safeChars.includes(c)?1:Infinity),id(x,y));if(p)p.forEach(k=>protectedCells.add(k))}
 patrols(def,g,protectedCells,true);
 def.map=g.map(r=>r.join('')).join('\n');
 if(original!==def.map)audit.repaired++;
 // Retain meaningful mode/codex entries, even where a mechanism had to move.
 const check=shortest(g,spawn,c=>safeChars.includes(c)?1:Infinity);
 if(points(g,'*oCKA').some(p=>!check.d.has(id(...p))))throw Error('Atlas safe route '+(i+1));
}
function repairAuthored(def,i){
 const g=rows(def);
 addCharge(g,def);
 // Keep authored doors, mirrors, portal connections, and laser puzzles; move patrols into side spaces.
 // Reserve all shortest topological routes, including paired portals, from spawn to each objective.
 const start=points(g,'S')[0],portals=points(g,'123456789'),reserved=new Set([id(...start)]),seen=new Set(reserved),prev=new Map(),q=[id(...start)];
 for(let j=0;j<q.length;j++){const k=q[j],[x,y]=xy(k),n=dirs.map(([a,b])=>[x+a,y+b]);if(isDigit(g[y][x]))n.push(...portals.filter(([a,b])=>g[b][a]===g[y][x]));for(const [a,b] of n){const c=g[b]?.[a],p=id(a,b);if(!c||c==='#'||c==='X'||seen.has(p))continue;seen.add(p);prev.set(p,k);q.push(p)}}
 for(const p of points(g,'*oCKA'))for(let k=id(...p);k&&seen.has(k);k=prev.get(k))reserved.add(k);
 patrols(def,g,reserved);def.map=g.map(r=>r.join('')).join('\n');
}
for(let i=0;i<LEVELS.length;i++)i<9?repairAuthored(LEVELS[i],i):repairGenerated(LEVELS[i],i);
globalThis.ATLAS_V12_AUDIT=Object.freeze({...audit});

// Rest at each endpoint; deterministic offsets prevent multiple guards moving in lockstep.
const oldParse=parseLevel;
parseLevel=function(def){const L=oldParse(def);L.sentinels.forEach((s,i)=>{s.rest=def.sentinels[i].rest||.55;s.offset=def.sentinels[i].offset||0});return L};
moveSentinels=function(time){for(const s of game.L.sentinels){if(!(s.total>0))continue;const travel=s.total/s.speed,rest=s.rest||.55,cycle=s.loop?travel+rest:2*(travel+rest),t=((time+s.offset)%cycle+cycle)%cycle;let d,dir=1;if(s.loop)d=Math.min(t,travel)*s.speed;else if(t<travel)d=t*s.speed;else if(t<travel+rest)d=s.total;else if(t<2*travel+rest){d=s.total-(t-travel-rest)*s.speed;dir=-1}else{d=0;dir=-1}for(const sg of s.segs){if(d<=sg.len+1e-8){const f=clamp(d/sg.len,0,1);s.x=sg.a.x+(sg.b.x-sg.a.x)*f;s.y=sg.a.y+(sg.b.y-sg.a.y)*f;s.dx=(sg.b.x-sg.a.x)/sg.len*dir;s.dy=(sg.b.y-sg.a.y)/sg.len*dir;break}d-=sg.len}}};

// A directed click keeps its exact destination; gravity still curves free flight after a bounce.
// Explicitly targeting a portal arrives at the paired exit; passing through one in flight retains momentum.
const oldStep=step;
step=function(dt){const b=game.ball,goal=b.goal,lock=game.portalLock;
 if(goal){const dx=goal.x-b.x,dy=goal.y-b.y,n=Math.hypot(dx,dy);if(n>.00001){b.vx=dx/n*SPEED;b.vy=dy/n*SPEED}}
 const targetGate=goal&&game.L.portals.find(p=>Math.abs(goal.x-p.x-.5)<.001&&Math.abs(goal.y-p.y-.5)<.001);
 oldStep(dt);
 // Gravity must not re-launch an orb after a completed move or the damping stop.
 // The original pull still bends a moving, unsteered orb.
 if(!b.goal&&Math.hypot(b.vx,b.vy)<.5){b.vx=0;b.vy=0;}
 if(targetGate&&game.portalLock&&game.portalLock!==lock&&Math.abs(b.x-targetGate.tx-.5)<.03&&Math.abs(b.y-targetGate.ty-.5)<.03){stopBall();if(game.hint)game.hint=findPath()}
};

// Portal-aware route graph. A portal entrance is never a normal walkable node.
// Mirrors are crossed in one straight launch, after alignment. Timed hazards are only used as fallback.
function routes(L,b,barriers,allowTimed){
 const block=new Set(barriers.map(p=>id(p.x,p.y))),traps=new Set(L.traps.map(p=>id(p.x,p.y))),special=new Map(L.specials.map(p=>[id(p.x,p.y),p])),mirrors=new Map(L.mirrors.map(p=>[id(p.x,p.y),p])),ports=new Map(L.portals.map(p=>[id(p.x,p.y),p])),lasers=new Set(L.lasers.map(p=>id(p.x,p.y))),guards=new Set();
 for(const s of L.sentinels)for(const seg of s.segs){const a=[Math.floor(seg.a.x),Math.floor(seg.a.y)],z=[Math.floor(seg.b.x),Math.floor(seg.b.y)],n=Math.max(Math.abs(a[0]-z[0]),Math.abs(a[1]-z[1]),1);for(let i=0;i<=n;i++)guards.add(id(Math.round(a[0]+(z[0]-a[0])*i/n),Math.round(a[1]+(z[1]-a[1])*i/n)))}
 const start=id(Math.floor(b.x),Math.floor(b.y)),q=[start],d=new Map([[start,0]]),prev=new Map();
 const pass=(x,y)=>{const k=id(x,y),s=special.get(k);return x>0&&y>0&&x<L.W-1&&y<L.H-1&&!L.solid.has(k)&&!block.has(k)&&(!traps.has(k)||game.runMode==='zen')&&!(s?.type==='B'&&s.state===2)};
 const timed=k=>lasers.has(k)||special.get(k)?.type==='P'||guards.has(k)||special.get(k)?.type==='B';
 for(let j=0;j<q.length;j++){let best=j;for(let z=j+1;z<q.length;z++)if(d.get(q[z])<d.get(q[best]))best=z;[q[j],q[best]]=[q[best],q[j]];const k=q[j],[x,y]=xy(k);
  for(const [dx,dy] of dirs){let a=x+dx,c=y+dy;if(!pass(a,c))continue;let entry=id(a,c),m=mirrors.get(entry),path=[entry],kind='move',cost=1,angle;
   if(m){angle=dy?90:0;a+=dx;c+=dy;if(!pass(a,c)||mirrors.has(id(a,c)))continue;path.push(id(a,c));cost=12;kind='mirror'}
   if(path.some(timed)&&allowTimed){while(timed(id(a,c))){a+=dx;c+=dy;if(!pass(a,c)||mirrors.has(id(a,c))||ports.has(id(a,c))){a=-1;break}path.push(id(a,c))}if(a<0)continue;cost+=path.length;kind='timed'}
   let end=id(a,c),p=ports.get(end);
   if(p){end=id(p.tx,p.ty);if(!pass(p.tx,p.ty))continue;path.push(end);cost+=15;kind='portal'}
   if(path.some(timed)){if(!allowTimed||p)continue;cost+=12;kind=m?'mirrorTimed':'timed'}
   // Gravity and drain cells are less desirable but remain usable.
   if(path.some(k=>['G','V'].includes(special.get(k)?.type)))cost+=3;
   if(end===k)continue;const v=d.get(k)+cost,old=d.get(end);if(old===undefined||v<old){d.set(end,v);prev.set(end,{from:k,path,kind,angle,mirror:m&&entry,aim:p?id(p.x,p.y):id(a,c)});if(old===undefined)q.push(end)}
  }
 }
 const route=end=>{if(!d.has(end))return null;let edges=[];for(let k=end;k!==start;){const e=prev.get(k);if(!e)return null;edges.unshift(e);k=e.from}return {cost:d.get(end),edges,path:[start,...edges.flatMap(e=>e.path)]}};
 return {route,guards};
}
const words={
 waiting:['Waiting for a safe crossing…','Очікування безпечного проходу…','Ожидание безопасного прохода…','等待安全通行…'],
 move:['Follow the highlighted route.','Рухайтеся виділеним маршрутом.','Следуйте выделенному маршруту.','沿高亮路线移动。'],
 charge:['First recharge at the blue rune, then collect the prism.','Спочатку зарядіться на синій руні, потім зберіть призму.','Сначала зарядитесь на синей руне, затем соберите призму.','先在蓝色符文充能，再收集棱镜。'],
 portal:['Aim at the portal entrance; continue from its paired exit.','Цільтесь у вхід порталу; продовжуйте від парного виходу.','Цельтесь во вход портала; продолжайте от парного выхода.','瞄准传送门入口，从配对出口继续。'],
 horizontal:['Rotate the marked mirror horizontal, then aim beyond it.','Поверніть позначене дзеркало горизонтально й цільтесь за нього.','Поверните отмеченное зеркало горизонтально и цельтесь за него.','将标记的镜子转为水平，再瞄准其后方。'],
 vertical:['Rotate the marked mirror vertical, then aim beyond it.','Поверніть позначене дзеркало вертикально й цільтесь за нього.','Поверните отмеченное зеркало вертикально и цельтесь за него.','将标记的镜子转为垂直，再瞄准其后方。'],
 timed:['Tap the highlighted landing cell to cross when it is safe.','Натисніть виділену клітину за пасткою; сфера дочекається безпечного проходу.','Нажмите выделенную клетку за ловушкой: сфера дождётся безопасного прохода.','点击高亮的落点，光球会等待安全通行。'],
 key:['Collect the key to open the gates.','Зберіть ключ, щоб відкрити брами.','Соберите ключ, чтобы открыть врата.','收集钥匙以打开大门。'],
 blocked:['No safe route from here. Remove your barriers or restart the chamber.','Звідси немає безпечного шляху. Приберіть бар’єри або перезапустіть зал.','Отсюда нет безопасного пути. Уберите барьеры или перезапустите зал.','此处没有安全路线。移除障碍物或重启关卡。']
};
function phrase(k){return words[k]?.[({en:0,uk:1,ru:2,zh:3})[lang]??0]||words.move[0]}
findPath=function(){
 const g=game,L=g.L,b=g.ball;g.hintPlan=null;
 const remaining=L.targets.filter(t=>!t.got),charges=L.specials.filter(p=>p.type==='C');
 for(const timed of [false,true]){
  const graph=routes(L,b,g.barriers,timed),options=[];
  function add(r,type,extra=0){if(r)options.push({...r,type,rank:r.cost+extra})}
  for(const t of remaining){const k=id(t.x,t.y),r=graph.route(k);if(!t.prism)add(r,'move');else if(r&&b.charge>r.cost/SPEED+.25&&!r.path.some(k=>L.specials.some(p=>p.type==='V'&&id(p.x,p.y)===k)))add(r,'move')}
  for(const c of charges){if(!remaining.some(t=>t.prism&&Math.abs(t.x-c.x)+Math.abs(t.y-c.y)===1))continue;const r=graph.route(id(c.x,c.y));if(r){const t=remaining.find(t=>t.prism&&Math.abs(t.x-c.x)+Math.abs(t.y-c.y)===1);const end=id(t.x,t.y),from=id(c.x,c.y);const edge={from,path:[end],kind:'move',aim:end};add({...r,cost:r.cost+1,path:[...r.path,end],edges:[...r.edges,edge]},'charge',.2)}}
  if(L.doors.some(d=>!d.open))for(const key of L.keys.filter(k=>!k.got))add(graph.route(id(key.x,key.y)),'key',.5);
  // Charge portal or mirror route is an alternative when a rune is not reachable.
  if(!options.length&&remaining.some(t=>t.prism)){for(const p of L.portals.filter(p=>p.type==='charge')){const r=graph.route(id(p.tx,p.ty));if(r&&r.edges.length)add(r,'charge',2)}}
  options.sort((a,b)=>a.rank-b.rank);const best=options.find(o=>o.edges.length);
  if(best){g.hintPlan=best;return best.path.map(k=>{const [x,y]=xy(k);return{x:x+.5,y:y+.5}})}
 }return null;
};
hint=function(){if(game.status!=='playing')return;stopBall();game.hint=findPath();if(!game.hint){toast(phrase('blocked'));return}setMode('aim');const p=game.hintPlan,e=p?.edges[0];let k=p?.type||'move';if(e?.kind==='mirror'||e?.kind==='mirrorTimed')k=e.angle===90?'vertical':'horizontal';else if(e?.kind==='portal')k='portal';else if(e?.kind==='timed')k='timed';toast(phrase(k))};

// Hint-assisted crossings wait for a real safe window only after the player taps the suggested destination.
function guardAt(s,time){const travel=s.total/s.speed,rest=s.rest||.55,cycle=s.loop?travel+rest:2*(travel+rest),t=((time+s.offset)%cycle+cycle)%cycle;let d;if(s.loop)d=Math.min(t,travel)*s.speed;else if(t<travel)d=t*s.speed;else if(t<travel+rest)d=s.total;else if(t<2*travel+rest)d=s.total-(t-travel-rest)*s.speed;else d=0;for(const sg of s.segs){if(d<=sg.len+1e-8){const f=clamp(d/sg.len,0,1);return{x:sg.a.x+(sg.b.x-sg.a.x)*f,y:sg.a.y+(sg.b.y-sg.a.y)*f}}d-=sg.len}return{x:s.x,y:s.y}}
function safeTravel(x,y){const g=game,b=g.ball,L=g.L;if(g.runMode==='zen')return true;const dx=x-b.x,dy=y-b.y,len=Math.hypot(dx,dy),dur=len/SPEED;if(len<.001)return true;let elapsed=0;for(let f=0;f<=1.00001;f+=1/Math.max(1,Math.ceil(dur/.012))){const px=b.x+dx*f,py=b.y+dy*f,p={x:px,y:py},time=g.time+elapsed;
 if(L.lasers.some(l=>{const P=g.def.laserPeriod||3,h=P/2,t=(time+(l.phase?h:0))%P;return (t<h+.025||t>P-.025)&&(l.orient==='v'?Math.floor(py)===l.y&&Math.abs(px-l.x-.5)<R+.07:Math.floor(px)===l.x&&Math.abs(py-l.y-.5)<R+.07)}))return false;
 if(L.specials.some(q=>(q.type==='P'&&((time+q.x*.17+q.y*.13)%3.2)<1.5||q.type==='B'&&q.state===2)&&dist(p,{x:q.x+.5,y:q.y+.5})<R+.29))return false;
 if(L.traps.some(q=>dist(p,{x:q.x+.5,y:q.y+.5})<R+.31))return false;
 if(L.sentinels.some(s=>dist(p,guardAt(s,time))<R+.29))return false;
 elapsed+=(dur/Math.max(1,Math.ceil(dur/.012)))/(L.specials.some(q=>q.type==='F'&&Math.floor(px)===q.x&&Math.floor(py)===q.y)?.48:1)
 }return true}
const oldAim=aim,oldStop=stopBall;
stopBall=function(){if(game)game.waitingMove=null;return oldStop()};
aim=function(x,y){const g=game,e=g.hint&&g.hintPlan?.edges[0];g.waitingMove=null;if(e&&['timed','mirrorTimed'].includes(e.kind)&&e.aim===id(Math.floor(x),Math.floor(y))&&!safeTravel(x,y)){oldStop();g.waitingMove={x,y,since:g.time};toast(phrase('waiting'));return}return oldAim(x,y)};
const timedStep=step;
step=function(dt){const g=game,w=g.waitingMove;if(w){if(g.time-w.since>8){g.waitingMove=null;toast(phrase('blocked'))}else if(safeTravel(w.x,w.y)){g.waitingMove=null;oldAim(w.x,w.y)}}timedStep(dt)};


if(typeof rotate==='function'){const oldRotate=rotate;rotate=function(delta){const wasHint=!!game.hint;oldRotate(delta);if(wasHint)game.hint=findPath()}}
if(typeof render==='function'){const oldRender=render;render=function(){oldRender();const e=game.hint&&game.hintPlan?.edges[0];if(!e||game.status!=='playing')return;const [x,y]=xy(e.aim);ctx.save();ctx.setTransform(scale,0,0,scale,0,0);ctx.globalAlpha=.9;ctx.strokeStyle='#fff1af';ctx.lineWidth=.045;ctx.beginPath();ctx.arc(x+.5,y+.5,.36+.035*Math.sin(T*5),0,Math.PI*2);ctx.stroke();if(e.mirror){const [a,b]=xy(e.mirror);ctx.strokeStyle='#86eaff';ctx.strokeRect(a+.14,b+.14,.72,.72)}ctx.restore()}}
if(typeof TUTORIALS!=='undefined'){const extra=[' Charge runes also restore energy for nearby prisms.',' Руни заряду також відновлюють енергію для сусідніх призм.',' Руны заряда также восстанавливают энергию для соседних призм.',' 充能符文也能为附近的棱镜恢复能量。'];for(const i of [1,6,7,8])if(Array.isArray(TUTORIALS[i]))TUTORIALS[i]=TUTORIALS[i].map((s,j)=>s+extra[j])}
globalThis.ATLAS_V12={routes,repairGenerated,safeTravel,audit:globalThis.ATLAS_V12_AUDIT};
})();