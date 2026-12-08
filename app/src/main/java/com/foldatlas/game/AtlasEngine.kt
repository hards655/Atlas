package com.foldatlas.game

import kotlin.math.*
import kotlin.random.Random
import java.util.PriorityQueue

data class Cell(val x:Int,val y:Int) {
    operator fun plus(p:Cell)=Cell(x+p.x,y+p.y)
    operator fun times(n:Int)=Cell(x*n,y*n)
    fun distance(p:Cell)=abs(x-p.x)+abs(y-p.y)
}
data class Vec(val x:Double,val y:Double) {
    fun distance(p:Vec)=hypot(x-p.x,y-p.y)
}
fun Cell.center()=Vec(x+.5,y+.5)
private val DIR=listOf(Cell(1,0),Cell(-1,0),Cell(0,1),Cell(0,-1))
data class Guard(val a:Cell,val b:Cell,val speed:Double,val rest:Double=.65,val offset:Double=0.0,val waypoints:List<Vec> = listOf(a.center(),b.center()),val loop:Boolean=false) {
    private val points=if(loop)waypoints+waypoints.first() else waypoints
    private val lengths=points.zipWithNext{u,v->u.distance(v)}
    private val total=lengths.sum()
    fun at(t:Double):Vec {
        if(total<=0)return points.first()
        val travel=total/speed;val cycle=if(loop)travel+rest else 2*(travel+rest)
        val phase=(t+offset)%cycle
        var distance=if(loop)min(phase,travel)*speed else when{phase<travel->phase*speed;phase<travel+rest->total;phase<2*travel+rest->total-(phase-travel-rest)*speed;else->0.0}
        for(k in lengths.indices){val n=lengths[k];if(distance<=n+1e-8||k==lengths.lastIndex){val f=if(n>0)(distance/n).coerceIn(0.0,1.0)else 0.0;val u=points[k];val v=points[k+1];return Vec(u.x+(v.x-u.x)*f,u.y+(v.y-u.y)*f)};distance-=n}
        return points.last()
    }
    fun cells():List<Cell> = points.zipWithNext{u,v->
        val n=max(abs(v.x-u.x),abs(v.y-u.y)).roundToInt().coerceAtLeast(1)
        (0..n).map{Cell((u.x+(v.x-u.x)*it/n-.5).roundToInt(),(u.y+(v.y-u.y)*it/n-.5).roundToInt())}
    }.flatten().distinct()

}
data class Level(val number:Int,val rows:List<String>,val family:String,val par:Int,val guards:List<Guard> = emptyList(),val laserPeriod:Double=3.2,val depth:Int=0,val gates:Int=0,val rooms:Int=0) {
    val w=rows.maxOf{it.length};val h=rows.size
    fun tile(p:Cell)=rows.getOrNull(p.y)?.getOrNull(p.x)?:'#'
    private val cellCache=mutableMapOf<String,List<Cell>>()
    fun cells(chars:String):List<Cell> = cellCache.getOrPut(chars){rows.flatMapIndexed{y,row->row.mapIndexedNotNull{x,c->if(c in chars)Cell(x,y) else null}}}
    val spawn get()=cells("S").single()
}
object ReferenceCampaign {
    fun read(text:String,progress:(Int)->Unit={}):List<Level>{
        val levels=text.lineSequence().filter{it.isNotEmpty()}.map{line->
            val a=line.split('\t',limit=9)
            check(a.size==9){"Bad campaign row"}
            val guards=if(a[8].isBlank())emptyList()else a[8].split('|').map{row->
                val v=row.split(';');val pts=v[4].split(':').map{p->val xy=p.split(',');Vec(xy[0].toDouble()+.5,xy[1].toDouble()+.5)}
                val first=pts.first();val last=pts.last()
                Guard(Cell(floor(first.x).toInt(),floor(first.y).toInt()),Cell(floor(last.x).toInt(),floor(last.y).toInt()),v[0].toDouble(),v[1].toDouble(),v[2].toDouble(),pts,v[3]=="1")
            }
            Level(a[0].toInt(),a[7].split("/~"),a[1],a[2].toInt(),guards,a[3].toDouble(),a[5].toInt(),a[6].toInt(),a[4].toInt()).also{progress(it.number)}
        }.toList()
        check(levels.size==1000&&levels.withIndex().all{it.value.number==it.index+1}&&levels.map{it.rows.joinToString("\n")}.toSet().size==1000)
        return levels
    }
}
enum class GameMode { CAMPAIGN, TRIAL, SURVIVAL, ZEN, DARKNESS }
object AtlasGenerator {
    val families=listOf("mirror","maze","patrol","portal","key","prism","laser","rooms","hybrid","braid")
    private fun authored(i:Int,raw:String,par:Int,family:String,guards:List<Guard> = emptyList(),period:Double=3.0)=Level(i+1,raw.trim().lines(),family,par,guards,period)
    private fun guard(x:Int,y:Int,a:Int,b:Int,s:Double,offset:Double=0.0)=Guard(Cell(x,y),Cell(a,b),s,.65,offset)
    val tutorials=listOf(
        authored(0,"##########\n#S..#...*#\n#...#....#\n#.*.|..+.#\n#...#....#\n#...#..X.#\n##########",25,"mirror"),
        authored(1,"#############\n#S..\\...#..+#\n#.......#...#\n#.......#.oC#\n#...oC..|...#\n#.....X.#...#\n#.*.....#./.#\n#############",40,"prism"),
        authored(2,"##############\n#S...........#\n#.####..####.#\n#.#*......*#.#\n#.#..####..#.#\n#.#........#.#\n#.####..####.#\n#......+....*#\n##############",55,"patrol",listOf(guard(1,2,1,3,1.65),guard(3,5,10,5,1.8,.41),guard(9,4,10,4,1.5,.82))),
        authored(3,"#############\n#S..#*..#..*#\n#...#.2.#...#\n#.1.#...#.3.#\n#...#####...#\n#...#*..#...#\n#.X.#.3.#.2.#\n#..+#..1#...#\n#############",50,"portal",listOf(guard(9,4,9,5,1.4))),
        authored(4,"##############\n#S..#....#..*#\n#...#.##.#...#\n#.K.|.##.D.X.#\n#...#....#...#\n#.X.#.**.#...#\n#...#....#.+*#\n##############",55,"key",listOf(guard(5,1,6,1,1.6))),
        authored(5,"###############\n#S...L.*.#...*#\n#....L...#.##.#\n#....L...l....#\n#..+.L...#.##.#\n#....L...#*..X#\n###############",55,"laser",listOf(guard(10,1,12,1,1.4)),2.8),
        authored(6,"##############\n#S...#.....\\.#\n#....#....#..#\n#.1..#.oC.#..#\n#....#..X.#oC#\n###-##....#..#\n#..\\.Co/..|..#\n#*....#..1#+.#\n##############",75,"prism",listOf(guard(12,2,12,3,1.6))),
        authored(7,"###############\n#S..#.....#..*#\n#...L.###.#.#.#\n#.K.#.#*#.D...#\n#####l#.#l#####\n#.....#.#.....#\n#.oC..L.L...*.#\n#+\\....#..#..X#\n###############",95,"laser",listOf(guard(9,5,13,5,1.85),guard(1,2,1,3,1.5,.41)),2.6),
        authored(8,"################\n#S...#.....#...#\n#.1..|.oC..D.*.#\n#....#.....#...#\n##-###.\\.#######\n#....#.....l...#\n#.K..L..X..#.2.#\n#.oC/#.....|...#\n#..+.#..2.*#.1*#\n################",110,"hybrid",listOf(guard(6,5,7,5,1.5),guard(12,3,14,3,1.4,.41)))
    )
    fun level(index:Int,attempt:Int=0):Level {
        if(index<9)return tutorials[index]
        val ch=index/50
        val r=Random((index+1)*73856093 xor ((attempt+1)*19349663))
        val family=families[(index+ch*3)%families.size]
        val nx=when {ch<2->3;ch<8->4;ch<17->5;else->if(attempt%3==0)6 else 5}
        val ny=when {ch<2->2;ch<6->3;ch<12->4;else->5}
        val w=nx*4+1;val h=ny*4+1;val n=nx*ny
        val g=Array(h){CharArray(w){'#'}}
        val centers=List(n){Cell(2+4*(it%nx),2+4*(it/nx))}
        fun put(p:Cell,c:Char){g[p.y][p.x]=c}
        fun tile(p:Cell)=g.getOrNull(p.y)?.getOrNull(p.x)?:'#'
        fun neighbors(k:Int)=buildList {if(k%nx>0)add(k-1);if(k%nx<nx-1)add(k+1);if(k>=nx)add(k-nx);if(k<n-nx)add(k+nx)}
        fun key(a:Int,b:Int)=min(a,b)*n+max(a,b)
        val root=listOf(0,nx-1,n-nx,n-1).random(r)
        val adj=List(n){mutableListOf<Int>()}
        val visited=mutableSetOf(root);val stack=mutableListOf(root);val edges=mutableListOf<Pair<Int,Int>>()
        fun link(a:Int,b:Int){adj[a].add(b);adj[b].add(a);edges.add(a to b)}
        while(visited.size<n){
            // DFS for deep chains; mixed growing-tree topology for branched chambers.
            val a=if(attempt%4==1&&r.nextDouble()<.38)stack.random(r) else stack.last()
            val b=neighbors(a).filter{it !in visited}.randomOrNull(r)
            if(b==null){stack.remove(a);continue}
            visited.add(b);link(a,b);stack.add(b)
        }
        fun distances(start:Int):IntArray{
            val d=IntArray(n){-1};val q=ArrayDeque<Int>();q.add(start);d[start]=0
            while(q.isNotEmpty()){val a=q.removeFirst();for(b in adj[a])if(d[b]<0){d[b]=d[a]+1;q.add(b)}}
            return d
        }
        val dist=distances(root);val far=(0 until n).maxBy{dist[it]}
        val spine=mutableListOf<Pair<Int,Int>>();var a=far
        while(a!=root){val b=adj[a].first{dist[it]==dist[a]-1};spine.add(b to a);a=b};spine.reverse()
        val gateCount=min(spine.size,when{ch<1->1;ch<3->2;ch<6->3;ch<10->4;ch<14->5;ch<17->6;else->7})
        val gateKinds=mutableListOf(when(family){"mirror"->'M';"portal"->'T';"key"->'D';"laser","patrol"->'L';"prism"->'M';else->'M'})
        val choices=if(ch<3)listOf('M','T','L','D') else listOf('M','T','L','D','P')
        while(gateKinds.size<gateCount){val possible=choices.filter{(it!='D'||'D' !in gateKinds)&&(it!='T'||gateKinds.count{c->c=='T'}<3)};gateKinds.add(possible.random(r))}
        if(ch>=5&&gateCount>=4){gateKinds[0]='M';gateKinds[1]='T';gateKinds[2]='L';gateKinds[3]=if(attempt%2==0)'P' else 'D'
            // Only one locked-door gate and no more than three distinct portal pairs.
            var doors=0;var ports=0
            for(j in gateKinds.indices){if(gateKinds[j]=='D'&&++doors>1)gateKinds[j]='M';if(gateKinds[j]=='T'&&++ports>3)gateKinds[j]='L'}
        }
        val gates=linkedMapOf<Int,Char>()
        for(j in 0 until gateCount){val e=spine[((j+1)*spine.size/(gateCount+1)).coerceAtMost(spine.lastIndex)];gates[key(e.first,e.second)]=gateKinds[j]}
        // Every gate lies on the spanning tree. Extra edges only connect regions separated by no gate.
        val component=IntArray(n){-1};var componentId=0
        for(k in 0 until n)if(component[k]<0){val q=ArrayDeque<Int>();q.add(k);component[k]=componentId;while(q.isNotEmpty()){val u=q.removeFirst();for(v in adj[u])if(component[v]<0&&key(u,v) !in gates){component[v]=componentId;q.add(v)}};componentId++}
        val extras=if(family=="braid")n/4 else if(family=="rooms")n/5 else if(family=="maze")0 else n/12
        val candidates=(0 until n).flatMap{k->neighbors(k).filter{it>k&&it !in adj[k]&&component[it]==component[k]}.map{k to it}}.shuffled(r)
        candidates.take(extras).forEach{link(it.first,it.second)}
        for((k,c) in centers.withIndex()){val open=family !in listOf("maze","braid")||k==root||r.nextDouble()<.15
            for(dy in -1..1)for(dx in -1..1)if(open||dx==0||dy==0)put(c+Cell(dx,dy),'.')}
        fun corners(k:Int)=listOf(Cell(-1,-1),Cell(1,-1),Cell(-1,1),Cell(1,1)).shuffled(r).map{centers[k]+it}.filter{tile(it) in ".#"}
        val tags=if(ch<3)listOf('1','5','2') else listOf('1','4','5','6','2','3').shuffled(r)
        var port=0;var laser=0
        for((u,v) in edges){val A=centers[u];val B=centers[v];val middle=Cell((A.x+B.x)/2,(A.y+B.y)/2)
            when(gates[key(u,v)]){
                'M'->put(middle,if(A.x==B.x)'-' else '|')
                'D'->put(middle,'D')
                'L'->put(middle,if(laser++%2==0)'L' else 'l')
                'P'->put(middle,'P')
                'T'->{val p=corners(u).first();val z=corners(v).first();val tag=tags[port++];put(p,tag);put(z,tag)}
                else->{put(middle,'.');if(family=="rooms"&&r.nextBoolean()){val d=if(A.x==B.x)Cell(1,0) else Cell(0,1);put(middle+d,'.');put(middle+d*(-1),'.')}}
            }
        }
        put(centers[root],'S')
        if('D' in gates.values){val keyRoom=(0 until n).filter{component[it]==component[root]&&it!=root}.maxByOrNull{dist[it]};val p=keyRoom?.let{centers[it]}?:corners(root).first();put(p,'K')}
        val count=min(n-1,2+ch/2+(if(family=="hybrid")1 else 0))
        val selected=mutableListOf(far)
        val allDist=List(n){distances(it)}
        val options=(0 until n).filter{it!=root&&it!=far}.shuffled(r).toMutableList()
        while(selected.size<count&&options.isNotEmpty()){val k=options.maxBy{v->dist[v]*2+selected.minOf{allDist[it][v]}*3+if(adj[v].size==1)3 else 0};selected.add(k);options.remove(k)}
        val prismGoal=min(count,when{family=="prism"->2+ch/5;ch>=12->4;ch>=7->2;ch>=3->1;else->0})
        var prism=0
        val protected=mutableSetOf<Cell>()
        for(k in selected){val center=centers[k];val p=if(tile(center)=='.')center else corners(k).firstOrNull()?:continue
            if(prism<prismGoal){val rune=corners(k).filter{it!=p}.maxByOrNull{it.distance(p)}
                if(rune!=null){put(rune,'C');put(p,'o');protected.add(rune);protected.add(p);for(d in DIR){val q=rune+d;if(q.distance(p)<=rune.distance(p)&&tile(q)=='.')protected.add(q)};prism++;continue}}
            put(p,'*');protected.add(p)
        }
        val guards=mutableListOf<Guard>();val guardCells=mutableSetOf<Cell>()
        val maxGuards=if(family=="patrol")min(4,1+ch/5) else if(ch>=4)min(3,ch/6) else 0
        for(k in (0 until n).filter{it!=root}.shuffled(r)){if(guards.size>=maxGuards)break
            val c=centers[k]
            for(d in DIR.shuffled(r)){
                val linked=adj[k].any{centers[it]==c+d*4};if(linked)continue
                val side=Cell(d.y,d.x);val lane=listOf(c+d+side*(-1),c+d,c+d+side)
                if(lane.any{tile(it) !in ".#"||it in protected||it in guardCells})continue
                // Patrols stay in a side alcove; never block a required connector.
                lane.forEach{put(it,'.');guardCells.add(it)}
                guards.add(Guard(lane.first(),lane.last(),min(1.8,1.05+ch*.035),max(.35,.65-ch*.012),guards.size*.61));break
            }
        }
        val slots=centers.flatMap{c->listOf(Cell(-1,-1),Cell(1,-1),Cell(-1,1),Cell(1,1)).map{c+it}}.filter{tile(it) in ".#"&&it !in protected&&it !in guardCells&&it.distance(centers[root])>2}.shuffled(r).toMutableList()
        val props=buildList{
            add('+');if(ch>=1||index%3==0)add('X');add('+')
            if(ch>=2)add('F');if(ch>=3){add('P');add('A')};if(ch>=5)add('G');if(ch>=6)add('B');if(ch>=8)add('V')
            if(ch>=10){add('X');add('P');add('+');add('F')};if(ch>=14){add('G');add('B');add('V');add('X')};if(ch>=17){add('P');add('F');add('G');add('X')}
        }
        for(c in props){if(slots.isEmpty())break;put(slots.removeAt(slots.lastIndex),c)}
        // Never put collapsing floors, drains, or permanent spikes on obligatory graph connectors.
        // Pressure/laser gates are instead bounded-duration crossings with safe landing cells.
        return Level(index+1,g.map{it.concatToString()},family, max(40,ceil((n*3.8+spine.size*3+gateCount*7+count*5)).toInt()),guards,max(2.3,3.5-ch*.05),spine.size,gates.size,n)
    }
    fun campaign(progress:(Int)->Unit={}):List<Level>{
        val seen=mutableSetOf<String>();return List(1000){i->var attempt=0;var d=level(i,attempt);while(d.rows.joinToString("\n") in seen){d=level(i,++attempt);check(attempt<64)}
            seen.add(d.rows.joinToString("\n"));progress(i+1);d}
    }
}

data class Move(val from:Cell,val aim:Cell,val end:Cell,val path:List<Cell>,val mirror:Cell?=null,val angle:Int=0,val timed:Boolean=false,val portal:Boolean=false,val cost:Int=1)
data class Route(val moves:List<Move>,val cost:Int,val purpose:String="move") {
    val distance get()=moves.sumOf{it.from.distance(it.aim)}
}
class Engine(val level:Level,val mode:GameMode=GameMode.CAMPAIGN) {
    companion object {const val SPEED=5.2;const val R=.19;const val CHARGE=3.0}
    var x=level.spawn.x+.5;var y=level.spawn.y+.5;var vx=0.0;var vy=0.0
    var goal:Cell?=null;private var waiting:Move?=null;private var waitTime=0.0
    var time=0.0;var charge=0.0;var inv=0.0;var score=0;var lives=if(mode==GameMode.SURVIVAL)1 else 3
    var won=false;var lost=false;var key=false;var respawn=level.spawn
    var event="";private set
    var lastDamage="";private set
    var damageAt:Vec?=null;private set
    val targets=level.cells("*o").toMutableSet()
    val bonuses=level.cells("+").toMutableSet()
    val keys=level.cells("K").toMutableSet()
    val mirrors=level.cells("/\\-|").associateWith{when(level.tile(it)){'-'->0;'|'->90;'\\'->45;else->135}}.toMutableMap()
    val barriers=mutableSetOf<Cell>();val cracked=mutableSetOf<Cell>();val broken=mutableSetOf<Cell>()
    val portals=level.cells("123456789").groupBy{level.tile(it)}.values.filter{it.size==2}.flatMap{listOf(it[0] to it[1],it[1] to it[0])}.toMap()
    val specials=level.cells("CPFVAGB");val traps=level.cells("X");val lasers=level.cells("Ll")
    private val guardCells=level.guards.flatMap{it.cells()}.toSet()
    val explored=mutableSetOf<Cell>()
    private var portalLock:Cell?=null;private var mirrorContact:Cell?=null
    var hint:Route?=null;private set
    var hintEnabled=false;private set
    val position get()=Vec(x,y)
    val cell get()=Cell(floor(x).toInt(),floor(y).toInt())
    val moving get()=abs(vx)+abs(vy)>1e-7||waiting!=null
    val waitingForSafe get()=waiting!=null
    fun solid(p:Cell)=level.tile(p)=='#'||level.tile(p)=='D'&&!key
    private fun stop(){vx=0.0;vy=0.0;goal=null;waiting=null}
    fun brake(){stop();refreshHint()}
    fun rotate(p:Cell,delta:Int=45){if(p in mirrors){mirrors[p]=(mirrors.getValue(p)+delta+180)%180;event="mirror";refreshHint()}}
    fun toggleBarrier(p:Cell){if(p in barriers){barriers.remove(p);refreshHint();return};if(barriers.size<3&&level.tile(p)=='.'&&p.center().distance(position)>.72){barriers.add(p);refreshHint()}}
    fun laserOn(p:Cell,t:Double=time):Boolean{val period=level.laserPeriod;return (t+if(level.tile(p)=='l')period/2 else 0.0)%period<period/2}
    fun pulseOn(p:Cell,t:Double=time)=(t+p.x*.17+p.y*.13)%3.2<1.45
    private fun laserHorizontal(p:Cell)=level.tile(p+Cell(-1,0))=='#'&&level.tile(p+Cell(1,0))=='#'
    private fun danger(pos:Vec,t:Double,margin:Double=0.0):String?{
        if(mode==GameMode.ZEN)return null
        if(traps.any{it.center().distance(pos)<R+.30+margin})return "trap"
        if(specials.any{(level.tile(it)=='P'&&pulseOn(it,t)||it in broken)&&it.center().distance(pos)<R+.27+margin})return "trap"
        if(level.guards.any{it.at(t).distance(pos)<R+.26+margin})return "guard"
        for(p in lasers)if(laserOn(p,t)){
            val hit=if(laserHorizontal(p))floor(pos.x).toInt()==p.x&&abs(pos.y-p.y-.5)<R+.05+margin else floor(pos.y).toInt()==p.y&&abs(pos.x-p.x-.5)<R+.05+margin
            if(hit)return "laser"
        }
        return null
    }
    private fun safeTravel(p:Cell):Boolean{
        val z=p.center();val len=position.distance(z);val duration=len/SPEED;val n=max(1,ceil(duration/.012).toInt())
        var elapsed=0.0
        for(j in 0..n){val f=j.toDouble()/n;val q=Vec(x+(z.x-x)*f,y+(z.y-y)*f);// Check a full time interval on both sides of each predicted point.
            // The waiting step may launch within the current physics tick, not the next one.
            // Guard/laser transitions must remain safe despite sub-step rounding and frost.
            for(delta in listOf(-.065,0.0,.065))if(danger(q,max(0.0,time+elapsed+delta),.055)!=null)return false
            elapsed+=duration/n*(if(level.tile(Cell(floor(q.x).toInt(),floor(q.y).toInt()))=='F')1/.48 else 1.0)}
        return true
    }
    private fun launch(p:Cell){waiting=null;val z=p.center();val d=position.distance(z);if(d<.04){stop();return};vx=(z.x-x)/d*SPEED;vy=(z.y-y)/d*SPEED;goal=p;event="aim"}
    fun tap(p:Cell,barrierMode:Boolean=false){
        if(won||lost)return
        if(barrierMode){toggleBarrier(p);return}
        if(p in mirrors){rotate(p);return}
        if(solid(p))return
        val e=hint?.moves?.firstOrNull()
        if(e?.aim==p&&!safeTravel(p)){stop();waiting=e;waitTime=time;event="wait"}else launch(p)
    }
    fun requestHint():Route?{stop();hintEnabled=true;return refreshHint()}
    fun hideHint(){hintEnabled=false;hint=null}
    private fun refreshHint():Route?{if(hintEnabled&&!won&&!lost)hint=suggest();return hint}
    private fun reflect(nx:Double,ny:Double){val d=vx*nx+vy*ny;if(d<0){vx-=2*d*nx;vy-=2*d*ny;goal=null}}
    private fun hitWall(px:Double,py:Double):Boolean{
        for(cy in floor(py-R).toInt()..floor(py+R).toInt())for(cx in floor(px-R).toInt()..floor(px+R).toInt())if(solid(Cell(cx,cy))){val dx=px-px.coerceIn(cx.toDouble(),cx+1.0);val dy=py-py.coerceIn(cy.toDouble(),cy+1.0);if(dx*dx+dy*dy<R*R)return true};return false
    }
    private fun mirrorHit():Boolean{
        val p=cell;val angle=mirrors[p]?:run{mirrorContact=null;return false};if(mirrorContact!=null&&mirrorContact!=p)mirrorContact=null
        if(mirrorContact==p)return false
        val sp=hypot(vx,vy);if(sp<.001)return false
        val c=p.center();val ux=vx/sp;val uy=vy/sp;val wx=c.x-x;val wy=c.y-y
        val a=angle*PI/180;val tx=cos(a);val ty=sin(a)
        val lateral=abs(wx*uy-wy*ux);val ahead=wx*ux+wy*uy
        var hit=false
        if(lateral<.16){if(ahead<=.03){val along=vx*tx+vy*ty;val nx=2*along*tx-vx;val ny=2*along*ty-vy;if(abs(nx-vx)+abs(ny-vy)>.1*sp){x=c.x;y=c.y;vx=nx;vy=ny;goal=null;hit=true}else mirrorContact=p}}
        else{val rx=x-c.x;val ry=y-c.y;val t=(rx*tx+ry*ty).coerceIn(-.43,.43);if(hypot(rx-t*tx,ry-t*ty)<R+.045){var nx=-ty;var ny=tx;if(vx*nx+vy*ny>0){nx=-nx;ny=-ny};if(vx*nx+vy*ny<-.08*sp){reflect(nx,ny);hit=true}else mirrorContact=p}}
        if(hit){mirrorContact=p;charge=CHARGE;event="mirror"};return hit
    }
    private fun hurt(){lives--;event="hurt";stop();if(lives<=0){lost=true;return};x=respawn.x+.5;y=respawn.y+.5;charge=0.0;inv=1.6;portalLock=null;mirrorContact=null;refreshHint()}
    fun step(dt:Double) {
        if(won||lost)return
        val wasMoving=moving
        time+=dt;charge=max(0.0,charge-dt);inv=max(0.0,inv-dt)
        if(mode==GameMode.TRIAL&&time>=level.par){lost=true;event="lose";stop();return}
        waiting?.let{if(time-waitTime>18){waiting=null;event="blocked"}else if(safeTravel(it.aim))launch(it.aim)}
        val dest=goal
        if(dest!=null){val z=dest.center();val d=position.distance(z);if(d>.000001){vx=(z.x-x)/d*SPEED;vy=(z.y-y)/d*SPEED}}
        else if(moving&&waiting==null){val decay=exp(-.5*dt);vx*=decay;vy*=decay;if(hypot(vx,vy)<.5)stop()}
        if(abs(vx)+abs(vy)>0){
            val slow=if(level.tile(cell)=='F').48 else 1.0;var dx=vx*dt*slow;var dy=vy*dt*slow;var arriving=false;var bounced=false
            goal?.let{val p=it.center();if(position.distance(p)<=hypot(dx,dy)){dx=p.x-x;dy=p.y-y;arriving=true}}
            if(hitWall(x+dx,y)){vx=-vx;goal=null;bounced=true}else x+=dx
            if(hitWall(x,y+dy)){vy=-vy;goal=null;bounced=true}else y+=dy
            for(p in barriers){val c=p.center();val d=position.distance(c);val min=R+.27;if(d<min){val nx=if(d>1e-6)(x-c.x)/d else 1.0;val ny=if(d>1e-6)(y-c.y)/d else 0.0;val px=c.x+nx*(min+.002);val py=c.y+ny*(min+.002);if(!hitWall(px,py)){x=px;y=py};reflect(nx,ny);bounced=true}}
            if(mirrorHit())bounced=true
            if(arriving&&!bounced&&goal!=null)stop()
            if(bounced&&event!="mirror")event="wall"
        }
        if(portalLock?.center()?.distance(position)?.let{it>.55}==true)portalLock=null
        if(portalLock==null){for((p,z) in portals){if(p.center().distance(position)<.28){x=z.x+.5;y=z.y+.5;goal=null;portalLock=z;mirrorContact=null
            when(level.tile(p)){'4'->charge=CHARGE;'5'->stop();'6'->{val old=vx;vx=-vy;vy=old}}
            if(dest==p)stop()
            event="portal";break}}}
        for(p in specials){val c=p.center();val d=position.distance(c);val inside=cell==p
            when(level.tile(p)){
                'G'->if(goal==null&&waiting==null&&hypot(vx,vy)>=.5&&d in .001..2.35){val pull=(1-d/2.35)*6.4*dt;vx+=(c.x-x)/d*pull;vy+=(c.y-y)/d*pull}
                'B'->if(inside&&p !in broken)cracked.add(p) else if(p in cracked){cracked.remove(p);broken.add(p)}
                'C'->if(d<.38)charge=CHARGE
                'V'->if(d<.38&&mode!=GameMode.ZEN)charge=0.0
                'A'->if(d<.38)respawn=p
            }
        }
        if(goal==null&&waiting==null&&hypot(vx,vy)<.5){vx=0.0;vy=0.0}
        val picked=targets.filter{it.center().distance(position)<R+.24&&(level.tile(it)!='o'||charge>0)}
        for(p in picked){targets.remove(p);score+=if(level.tile(p)=='o')800 else 500;event="star"}
        val b=bonuses.filter{it.center().distance(position)<R+.24};bonuses.removeAll(b.toSet());score+=b.size*150
        val k=keys.filter{it.center().distance(position)<R+.26};if(k.isNotEmpty()){keys.removeAll(k.toSet());key=true;event="key"}
        if(targets.isEmpty()){won=true;score+=lives*200+max(0,((level.par-time)*15).roundToInt());event="win";stop();return}
        if(inv<=0){val reason=danger(position,time);if(reason!=null){lastDamage=reason;damageAt=position;hurt();return}}
        if(mode==GameMode.DARKNESS){for(dy in -4..4)for(dx in -4..4)if(dx*dx+dy*dy<=16)explored.add(cell+Cell(dx,dy))}
        if((wasMoving&&!moving)||picked.isNotEmpty()||k.isNotEmpty())refreshHint()
    }
    fun stars()=if(!won)0 else if(lives==(if(mode==GameMode.SURVIVAL)1 else 3)&&time<=level.par)3 else if(lives>=max(1,(if(mode==GameMode.SURVIVAL)1 else 3)-1)||time<=level.par)2 else 1
    private fun walk(p:Cell)=!solid(p)&&p !in barriers&&(mode==GameMode.ZEN||level.tile(p)!='X')&&p !in broken
    private fun timed(p:Cell)=mode!=GameMode.ZEN&&(p in lasers||p in guardCells||level.tile(p)=='P'||level.tile(p)=='B')
    private fun edges(start:Cell,allowTimed:Boolean):List<Move>{
        val out=mutableListOf<Move>()
        for(d in DIR){
            var p=start+d
            if(!walk(p))continue
            val path=mutableListOf(p);val mirror=p.takeIf{it in mirrors};var cost=1
            if(mirror!=null){p+=d;if(!walk(p)||p in mirrors)continue;path.add(p);cost=5}
            if(path.any{timed(it)}){
                if(!allowTimed)continue
                var ok=true
                while(timed(p)){p+=d;if(!walk(p)||p in mirrors||p in portals){ok=false;break};path.add(p)}
                if(!ok)continue;cost+=15+path.size
            }
            val portal=portals[p];val end=portal?:p
            if(portal!=null){if(!walk(end)||timed(end)||path.any{timed(it)})continue;path.add(end);cost+=7}
            if(path.any{level.tile(it) in "GV"})cost+=3
            if(end!=start)out.add(Move(start,p,end,path,mirror,if(d.x==0)90 else 0,path.any{timed(it)},portal!=null,cost))
        }
        return out
    }
    private class Graph(val root:Cell,val dist:Map<Cell,Int>,val prev:Map<Cell,Move>){
        fun route(end:Cell):Route?{val cost=dist[end]?:return null;val moves=mutableListOf<Move>();var p=end;while(p!=root){val m=prev[p]?:return null;moves.add(m);p=m.from};return Route(moves.asReversed(),cost)}
    }
    private fun graph(root:Cell,allowTimed:Boolean,chargedOnly:Boolean=false):Graph{
        val d=hashMapOf(root to 0);val prev=hashMapOf<Cell,Move>();val q=PriorityQueue<Pair<Cell,Int>>(compareBy{it.second});q.add(root to 0)
        while(q.isNotEmpty()){val (p,c)=q.poll();if(d[p]!=c)continue;for(e in edges(p,allowTimed)){if(chargedOnly&&(e.timed||e.portal||e.mirror!=null||e.path.any{level.tile(it) in "VF"}))continue;val v=c+e.cost;if(v<(d[e.end]?:Int.MAX_VALUE)){d[e.end]=v;prev[e.end]=e;q.add(e.end to v)}}};return Graph(root,d,prev)
    }
    private fun chargeOK(r:Route?)=r!=null&&r.moves.all{!it.timed&&!it.portal&&it.mirror==null&&it.path.none{p->level.tile(p) in "VF"}}&&r.distance/SPEED<2.55
    fun suggest():Route?{
        if(won||lost)return null
        for(allow in listOf(false,true)){
            val g=graph(cell,allow);val options=mutableListOf<Route>();val sourceGraphs=hashMapOf<Cell,Graph>()
            fun source(p:Cell)=sourceGraphs.getOrPut(p){graph(p,false,true)}
            fun add(r:Route?,purpose:String,extra:Int=0){if(r!=null&&r.moves.isNotEmpty())options.add(r.copy(cost=r.cost+extra,purpose=purpose))}
            for(p in targets){
                val r=g.route(p)
                if(level.tile(p)=='*'){add(r,"move");continue}
                val charged=source(cell).route(p)
                if(chargeOK(charged)&&charge>(charged?.distance?:0)/SPEED+.16){add(charged,"move",-1);continue}
                for(c in specials.filter{level.tile(it)=='C'}){
                    val a=g.route(c)?:continue;val b=source(c).route(p)
                    if(chargeOK(b)&&b!=null)add(Route(a.moves+b.moves,a.cost+b.cost),"charge")
                }
                for((entry,exit) in portals.filterKeys{level.tile(it)=='4'}){
                    val a=g.route(exit)?:continue;if(a.moves.lastOrNull()?.aim!=entry)continue;val b=source(exit).route(p)
                    if(chargeOK(b)&&b!=null)add(Route(a.moves+b.moves,a.cost+b.cost),"charge")
                }
            }
            if(!key)for(k in keys)add(g.route(k),"key",1)
            val best=options.minByOrNull{it.cost}
            if(best!=null)return compress(best)
        }
        return null
    }
    private fun compress(r:Route):Route{
        val e=r.moves.firstOrNull()?:return r
        if(e.mirror!=null||e.timed||e.portal||e.path.size!=1)return r
        val d=Cell(e.aim.x-e.from.x,e.aim.y-e.from.y);if(abs(d.x)+abs(d.y)!=1)return r
        var n=1;var last=e.aim
        while(n<min(7,r.moves.size)&&level.tile(last)=='.'){
            val f=r.moves[n];if(f.mirror!=null||f.timed||f.portal||f.path.size!=1||f.from!=last||f.aim!=last+d)break
            last=f.aim;n++
        }
        if(n==1)return r
        return r.copy(moves=listOf(e.copy(aim=last,end=last,path=r.moves.take(n).flatMap{it.path}))+r.moves.drop(n))
    }
    fun consumeEvent():String{val e=event;event="";return e}
}
