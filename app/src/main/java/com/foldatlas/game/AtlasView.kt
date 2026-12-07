package com.foldatlas.game

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.*

class AtlasView(context:Context):View(context){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val store=ProgressStore(context)
    private val art=WorldArt(context)
    private val audio=AtlasAudio(context,store)
    private var levels:List<Level> = emptyList()
    private var e:Engine?=null
    private var screen="loading";private var settingsBack="title"
    private var progress=0;private var loadingCount=0;private var errorMessage=""
    @Volatile private var disposed=false
    private var suspended=false;private var savedResult=false;private var barrierMode=false
    private var page=0;private var t=0.0;private var previous=0L;private var accumulator=0.0
    private var ui=1f;private var W=390f;private var H=800f
    private var boardX=0f;private var boardY=0f;private var tile=1f
    private var zoom=1f;private var panX=0f;private var panY=0f
    private var dragX=0f;private var dragY=0f;private var downX=0f;private var downY=0f;private var dragged=false
    private var boardBitmap:Bitmap?=null
    private var lastTrail=0.0;private var trail=ArrayDeque<Triple<Vec,Double,Boolean>>()
    private var lastEvent="";private var eventAt=0.0
    private data class Hit(val r:RectF,val action:()->Unit)
    private val hits=mutableListOf<Hit>()
    private val gold=Color.rgb(226,187,111);private val cream=Color.rgb(246,238,221);private val blue=Color.rgb(111,215,255)
    private val serif=Typeface.create("serif",Typeface.BOLD);private val sans=Typeface.create("sans-serif",Typeface.NORMAL)
    private val scaleDetector=ScaleGestureDetector(context,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(d:ScaleGestureDetector):Boolean{
            if(screen!="game")return false
            zoom=(zoom*d.scaleFactor).coerceIn(1f,2.7f);if(zoom<=1.01f){panX=0f;panY=0f};dragged=true;return true
        }
    })
    init{
        isFocusable=true;isClickable=true;setLayerType(LAYER_TYPE_HARDWARE,null)
        Thread{
            try{
                val campaign=AtlasGenerator.campaign{n->if(n%10==0||n==1000)post{if(!disposed){loadingCount=n;progress=(n*.085).toInt();invalidate()}}}
                art.load{p->post{if(!disposed){progress=85+p*14/100;invalidate()}}}
                audio.load()
                post{if(!disposed){levels=campaign;progress=100;page=store.last/50;screen="title";if(!suspended)audio.resume();invalidate()}}
            }catch(ex:Exception){post{if(!disposed){errorMessage=ex.message?:"Loading error";screen="error";invalidate()}}}
        }.start()
    }
    private fun l(en:String,uk:String,ru:String,zh:String)=listOf(en,uk,ru,zh)[store.lang]
    private fun mode(m:GameMode)=when(m){
        GameMode.CAMPAIGN->l("Chronicle","Хроніка","Хроника","编年史")
        GameMode.TRIAL->l("Time Trial","На час","На время","限时挑战")
        GameMode.SURVIVAL->l("One Life","Одне життя","Одна жизнь","一命挑战")
        GameMode.ZEN->l("Sanctuary","Святилище","Святилище","静心模式")
        GameMode.DARKNESS->l("Darkness","Темрява","Темнота","黑暗模式")
    }
    private fun family(s:String)=when(s){
        "mirror"->l("Mirror Gates","Дзеркальні брами","Зеркальные врата","镜门")
        "maze"->l("The Labyrinth","Лабіринт","Лабиринт","迷宫")
        "patrol"->l("Sentinel Watch","Варта","Дозор стражей","守卫巡逻")
        "portal"->l("Folded Halls","Складені зали","Сложенные залы","折叠殿堂")
        "key"->l("Locked Treasury","Скарбниця","Сокровищница","锁闭宝库")
        "prism"->l("Prism Resonance","Резонанс призм","Резонанс призм","棱镜共鸣")
        "laser"->l("Pulse Passage","Імпульсний прохід","Импульсный проход","脉冲通道")
        "rooms"->l("Great Halls","Великі зали","Великие залы","宏伟大厅")
        "hybrid"->l("Aether Trial","Випробування ефіру","Испытание эфира","以太试炼")
        else->l("Braided Paths","Звивисті шляхи","Извилистые пути","交错路径")
    }
    private fun fmt(v:Double):String{val n=max(0,v.toInt());return "%02d:%02d".format(n/60,n%60)}
    private fun alpha(c:Int,a:Int)=Color.argb(a.coerceIn(0,255),Color.red(c),Color.green(c),Color.blue(c))
    private fun theme(key:String,chapter:Int=currentChapter())=art.color(chapter,key)
    private fun currentChapter()=(e?.level?.number?.minus(1)?.div(50)?:page).coerceIn(0,19)
    private fun fill(c:Canvas,color:Int,l:Float,t:Float,r:Float,b:Float){paint.shader=null;paint.color=color;paint.style=Paint.Style.FILL;c.drawRect(l,t,r,b,paint)}
    private fun line(c:Canvas,x:Float,y:Float,a:Float,b:Float,color:Int,width:Float=1f){paint.shader=null;paint.color=color;paint.style=Paint.Style.STROKE;paint.strokeWidth=width;paint.strokeCap=Paint.Cap.ROUND;c.drawLine(x,y,a,b,paint);paint.style=Paint.Style.FILL}
    private fun circle(c:Canvas,x:Float,y:Float,r:Float,color:Int,stroke:Float=0f){paint.shader=null;paint.color=color;paint.style=if(stroke>0)Paint.Style.STROKE else Paint.Style.FILL;paint.strokeWidth=stroke;c.drawCircle(x,y,r,paint);paint.style=Paint.Style.FILL}
    private fun text(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int=cream,center:Boolean=true,bold:Boolean=false,maxWidth:Float=1000f){
        paint.shader=null;paint.style=Paint.Style.FILL;paint.color=color;paint.typeface=if(bold)serif else sans;paint.textAlign=if(center)Paint.Align.CENTER else Paint.Align.LEFT;paint.textSize=size
        if(paint.measureText(s)>maxWidth)paint.textSize=size*maxWidth/paint.measureText(s)
        c.drawText(s,x,y,paint)
    }
    private fun wrapped(c:Canvas,s:String,cx:Float,top:Float,w:Float,size:Float=14f,color:Int=cream):Float{
        paint.typeface=sans;paint.textSize=size
        val out=mutableListOf<String>();var a=""
        for(word in s.split(' ')){val next=if(a.isEmpty())word else "$a $word";if(paint.measureText(next)>w&&a.isNotEmpty()){out.add(a);a=word}else a=next}
        if(a.isNotEmpty())out.add(a)
        var y=top;for(row in out){text(c,row,cx,y,size,color,maxWidth=w);y+=size*1.45f};return y
    }
    private fun poly(c:Canvas,points:List<Pair<Float,Float>>,color:Int){
        paint.shader=null;paint.style=Paint.Style.FILL;paint.color=color
        val p=Path();points.forEachIndexed{i,v->if(i==0)p.moveTo(v.first,v.second)else p.lineTo(v.first,v.second)};p.close();c.drawPath(p,paint)
    }
    private fun panel(c:Canvas,r:RectF,color:Int=0xe5121b29.toInt(),edge:Int=alpha(gold,110),cut:Float=12f){
        val p=Path().apply{moveTo(r.left+cut,r.top);lineTo(r.right-cut,r.top);lineTo(r.right,r.top+cut);lineTo(r.right,r.bottom-cut);lineTo(r.right-cut,r.bottom);lineTo(r.left+cut,r.bottom);lineTo(r.left,r.bottom-cut);lineTo(r.left,r.top+cut);close()}
        paint.shader=null;paint.style=Paint.Style.FILL;paint.color=color;c.drawPath(p,paint)
        paint.style=Paint.Style.STROKE;paint.strokeWidth=1.1f;paint.color=edge;c.drawPath(p,paint);paint.style=Paint.Style.FILL
    }
    private fun button(c:Canvas,s:String,r:RectF,selected:Boolean=false,enabled:Boolean=true,action:()->Unit){
        panel(c,r,if(selected)0xe0413928.toInt() else 0xd7142133.toInt(),if(selected)gold else alpha(gold,if(enabled)115 else 38),7f)
        text(c,s,r.centerX(),r.centerY()+5,14f,if(enabled)if(selected)gold else cream else 0xff777f8c.toInt(),maxWidth=r.width()-12)
        if(enabled)hits.add(Hit(RectF(r),action))
    }
    private fun sprite(c:Canvas,name:String,x:Float,y:Float,size:Float,opacity:Int=255){
        val b=art.sprites[name]?:return
        paint.shader=null;paint.alpha=opacity;paint.style=Paint.Style.FILL;c.drawBitmap(b,null,RectF(x-size/2,y-size/2,x+size/2,y+size/2),paint);paint.alpha=255
    }
    private fun backdrop(c:Canvas,ch:Int){
        if(levels.isEmpty()){paint.shader=RadialGradient(W/2,H*.35f,max(W,H)*.7f,intArrayOf(0xff253b58.toInt(),0xff101925.toInt(),0xff070c16.toInt()),null,Shader.TileMode.CLAMP);c.drawRect(0f,0f,W,H,paint);paint.shader=null;return}
        val b=art.halls[ch.coerceIn(0,19)]
        val k=max(W/b.width,H/b.height);val bw=b.width*k;val bh=b.height*k
        paint.alpha=255;c.drawBitmap(b,null,RectF((W-bw)/2,(H-bh)/2,(W+bw)/2,(H+bh)/2),paint)
        paint.shader=LinearGradient(0f,0f,0f,H,intArrayOf(0xc408101b.toInt(),0x88101925.toInt(),0xe908101b.toInt()),null,Shader.TileMode.CLAMP);c.drawRect(0f,0f,W,H,paint);paint.shader=null
    }
    private fun logo(c:Canvas,cx:Float,y:Float,size:Float=56f){
        if(levels.isNotEmpty())sprite(c,"logo",cx,y-67,62f)
        text(c,"FOLD ATLAS",cx,y,size,gold,bold=true,maxWidth=min(W-30,500f))
        text(c,"T H E  A E T H E R  A R C H I V E",cx,y+25,10f,cream,maxWidth=W-30)
    }
    private fun portal(c:Canvas,x:Float,y:Float,r:Float,color:Int,phase:Double,vertical:Boolean=false){
        paint.shader=RadialGradient(x,y,r*1.2f,intArrayOf(alpha(color,75),alpha(color,16),0),null,Shader.TileMode.CLAMP);c.drawCircle(x,y,r*1.2f,paint);paint.shader=null
        c.save();c.translate(x,y);if(vertical)c.scale(.48f,1f);c.rotate((phase*45).toFloat())
        circle(c,0f,0f,r,color,r*.055f);circle(c,0f,0f,r*.72f,alpha(color,185),r*.04f)
        for(i in 0..5){val a=i*PI/3;line(c,(cos(a)*r*.78).toFloat(),(sin(a)*r*.78).toFloat(),(cos(a)*r*1.05).toFloat(),(sin(a)*r*1.05).toFloat(),color,r*.045f)}
        paint.style=Paint.Style.STROKE;paint.strokeWidth=r*.09f;paint.color=alpha(color,230);c.drawArc(RectF(-r*.9f,-r*.9f,r*.9f,r*.9f),0f,72f,false,paint);c.drawArc(RectF(-r*.9f,-r*.9f,r*.9f,r*.9f),180f,72f,false,paint);paint.style=Paint.Style.FILL;c.restore()
    }
    private fun orb(c:Canvas,x:Float,y:Float,r:Float,charged:Boolean,opacity:Int=255){
        val col=if(charged)0xff43bbff.toInt() else gold
        paint.shader=RadialGradient(x,y,r*3.2f,intArrayOf(alpha(col,150*opacity/255),alpha(col,35*opacity/255),0),null,Shader.TileMode.CLAMP);c.drawCircle(x,y,r*3.2f,paint);paint.shader=null
        if(!charged&&levels.isNotEmpty())sprite(c,"orb",x,y,r*3.05f,opacity)
        else{paint.shader=RadialGradient(x-r*.27f,y-r*.28f,r*1.5f,intArrayOf(alpha(Color.WHITE,opacity),alpha(0xff79e2ff.toInt(),opacity),alpha(0xff104fbc.toInt(),opacity)),null,Shader.TileMode.CLAMP);c.drawCircle(x,y,r,paint);paint.shader=null;circle(c,x,y,r,alpha(blue,opacity),r*.09f)}
    }
    private fun loading(c:Canvas){
        backdrop(c,0)
        val cy=H*.43f;val cx=W/2;logo(c,cx,cy-110,42f)
        val span=min(W*.34f,155f);val a=cx-span;val b=cx+span
        line(c,a,cy+12,b,cy+12,alpha(blue,80),1f)
        portal(c,a,cy+12,34f,blue,t,true);portal(c,b,cy+12,34f,gold,-t,true)
        val f=(1-cos(t*2.8))/2;val px=(a+(b-a)*f).toFloat();val dir=if(sin(t*2.8)>0)1 else -1
        for(i in 11 downTo 1)circle(c,px-i*4f*dir,cy+12,6f-i*.28f,alpha(blue,(12-i)*12))
        orb(c,px,cy+12,11f,true)
        val y=cy+75;for(i in 0..20)line(c,a+(b-a)*i/20,y-8,a+(b-a)*i/20,y+5,if(i<=progress/5)blue else alpha(cream,55),if(i%5==0)2f else 1f)
        line(c,a,y+6,a+(b-a)*progress/100f,y+6,blue,2f)
        text(c,if(progress<85)l("Folding chambers","Створюємо зали","Создаём залы","构建殿堂")+" · "+loadingCount+"/1000" else l("Preparing light & textures","Готуємо текстури","Готовим текстуры","准备光影与纹理"),cx,y+29,12f)
        text(c,"$progress%",cx,y+59,22f,blue,bold=true)
    }
    private fun title(c:Canvas){
        backdrop(c,store.last/50)
        val cx=W/2;val bw=min(340f,W-40);val top=(H*.29f).coerceAtLeast(120f)
        logo(c,cx,top,48f)
        text(c,mode(store.mode)+" · "+store.totalStars()+" / 3000",cx,top+57,13f,gold)
        val y=top+78;val next=if(store.practice)store.last else min(store.last,store.unlocked)
        button(c,l("Continue","Продовжити","Продолжить","继续")+" · "+(next+1),RectF(cx-bw/2,y,cx+bw/2,y+53),true){start(next)}
        button(c,l("Explore Atlas","Атлас","Атлас","图鉴"),RectF(cx-bw/2,y+65,cx+bw/2,y+112)){page=next/50;screen="atlas"}
        button(c,l("Settings","Налаштування","Настройки","设置"),RectF(cx-bw/2,y+124,cx+bw/2,y+171)){settingsBack="title";screen="settings"}
        text(c,"NATIVE EDITION  ·  1.0.15",cx,H-27,10f,alpha(cream,145))
        if(store.integrityWarning)wrapped(c,l("Local save integrity warning","Помилка цілісності збережень","Ошибка целостности сохранений","存档完整性警告"),cx,H-67,W-40,12f,gold)
    }
    private fun atlas(c:Canvas){
        backdrop(c,page);val cx=W/2;val bw=min(W-30,730f)
        text(c,art.realm(page,store.lang),cx,39f,25f,gold,bold=true,maxWidth=W-90)
        text(c,l("CHAPTER","РОЗДІЛ","ГЛАВА","章节")+" "+(page+1)+" / 20",cx,62f,12f,cream)
        button(c,"‹",RectF(13f,19f,51f,60f),enabled=page>0){page--}
        button(c,"›",RectF(W-51,19f,W-13,60f),enabled=page<19){page++}
        val cols=if(W>650)10 else 5;val rows=50/cols;val gap=6f
        val tw=(bw-gap*(cols-1))/cols;val th=min(66f,(H-160-gap*(rows-1))/rows)
        val x0=(W-bw)/2;val y0=83f
        for(j in 0 until 50){val i=page*50+j;val x=x0+(j%cols)*(tw+gap);val y=y0+(j/cols)*(th+gap);val unlocked=store.practice||i<=store.unlocked
            val r=RectF(x,y,x+tw,y+th);panel(c,r,if(unlocked)0xe61a283c.toInt() else 0xb30c1420.toInt(),alpha(gold,if(unlocked)100 else 25),5f)
            text(c,(i+1).toString(),r.centerX(),y+th*.47f,15f,if(unlocked)cream else 0xff637080.toInt(),bold=true)
            val stars=store.stars(i);text(c,if(unlocked)"★".repeat(stars)+"☆".repeat(3-stars) else "◇",r.centerX(),y+th*.8f,11f,alpha(gold,if(unlocked)230 else 65))
            if(unlocked)hits.add(Hit(r){start(i)})
        }
        button(c,l("Back","Назад","Назад","返回"),RectF(cx-105,H-61,cx+105,H-18)){screen="title"}
    }
    private fun settings(c:Canvas){
        backdrop(c,currentChapter());val cx=W/2;val bw=min(W-36,450f);val x=cx-bw/2;val top=max(38f,(H-625)/2)
        text(c,l("Settings","Налаштування","Настройки","设置"),cx,top+28,26f,gold,bold=true)
        text(c,l("Language","Мова","Язык","语言"),cx,top+61,13f)
        val langs=listOf("EN","UA","RU","中文");for(i in 0..3){val a=x+i*bw/4;button(c,langs[i],RectF(a+3,top+72,a+bw/4-3,top+113),store.lang==i){store.lang=i}}
        text(c,l("Game mode","Режим","Режим","模式"),cx,top+145,13f)
        for((i,m) in GameMode.entries.withIndex()){button(c,mode(m),RectF(x,top+155+i*40,x+bw,top+190+i*40),store.mode==m){val changed=store.mode!=m;store.mode=m;if(changed&&settingsBack=="pause")e?.let{start(it.level.number-1);screen="settings";settingsBack="intro"}}}
        val y=top+363
        button(c,l("Music","Музика","Музыка","音乐")+if(store.music)"  ✓" else "  —",RectF(x,y,x+bw/2-4,y+42),store.music){store.music=!store.music;if(store.music)audio.resume() else audio.pause()}
        button(c,l("Sound","Звук","Звук","音效")+if(store.sound)"  ✓" else "  —",RectF(cx+4,y,x+bw,y+42),store.sound){store.sound=!store.sound}
        button(c,l("Practice · all levels","Практика · усі рівні","Практика · все уровни","练习 · 全关卡")+if(store.practice)" ✓" else "",RectF(x,y+55,x+bw,y+98),store.practice){store.practice=!store.practice}
        wrapped(c,l("Practice does not record scores or unlock progress.","Практика не зберігає рекорди чи прогрес.","Практика не сохраняет рекорды и прогресс.","练习不会记录成绩或解锁进度。"),cx,y+120,bw,11f,alpha(cream,180))
        button(c,l("Back","Назад","Назад","返回"),RectF(cx-105,min(H-57,y+152),cx+105,min(H-15,y+194))){screen=settingsBack}
    }
    private fun start(index:Int){
        if(index !in levels.indices)return
        val i=if(store.practice)index else min(index,store.unlocked)
        e=Engine(levels[i],store.mode);store.last=i;page=i/50;screen="intro";barrierMode=false;savedResult=false
        zoom=1f;panX=0f;panY=0f;trail.clear();lastTrail=0.0;accumulator=0.0;previous=0;lastEvent="";eventAt=0.0
        boardBitmap?.recycle();boardBitmap=null
    }
    private fun guide(d:Level):String=when(d.family){
        "mirror"->l("Rotate the mirror to align with the corridor. Aim at the cell beyond it.","Поверніть дзеркало вздовж коридору й цільтесь за нього.","Поверните зеркало вдоль коридора и цельтесь в клетку за ним.","旋转镜子使其沿通道，瞄准镜子后的格子。")
        "portal"->l("Paired portals connect separate rooms. Aim directly at a portal to land at its exit.","Парні портали з'єднують зали.","Парные порталы соединяют комнаты. Цельтесь прямо в портал для точного выхода.","配对传送门连接房间，直接瞄准入口。")
        "prism"->l("Charge at a blue rune or reflect off a mirror. Reach each prism before the light fades.","Зарядіться на синій руні й досягніть призми.","Зарядитесь на синей руне или отражением. Достигните призмы до исчезновения заряда.","在蓝色符文充能，或利用镜面反射，在能量消失前到达棱镜。")
        "key"->l("Collect the key before entering locked chambers.","Зберіть ключ перед замкненими залами.","Соберите ключ перед входом в запертые залы.","先收集钥匙，再进入上锁的房间。")
        "laser","patrol"->l("Study the rhythm of hazards and guards. Move when the crossing is clear.","Вивчіть ритм пасток і варти.","Изучите ритм ловушек и стражей. Пересекайте проход, когда он свободен.","观察陷阱与守卫节奏，选择安全时机。")
        else->l("Explore branches, collect all stars and prisms, and plan your route through the gates.","Досліджуйте відгалуження та зберіть усі цілі.","Исследуйте развилки, соберите все звёзды и призмы, спланируйте путь через врата.","探索分支、收集所有星星与棱镜，规划穿越门的路线。")
    }
    private fun makeBoard(d:Level):Bitmap{
        val unit=56f;val b=Bitmap.createBitmap((d.w*unit).toInt(),(d.h*unit).toInt(),Bitmap.Config.ARGB_8888);val c=Canvas(b)
        val ch=(d.number-1)/50;val floor=theme("floor",ch);val tileA=theme("tileA",ch);val tileB=theme("tileB",ch);val tileC=theme("tileC",ch);val wall=theme("wall",ch);val brass=theme("brass",ch);val cyan=theme("cyan",ch);val ink=theme("ink",ch)
        c.drawColor(floor)
        for(y in 0 until d.h)for(x in 0 until d.w){
            val a=x*unit;val z=y*unit;val r=a+unit;val btm=z+unit;val p=Cell(x,y)
            if(d.tile(p)=='#'){
                fill(c,alpha(Color.BLACK,175),a,z,r,btm)
                paint.shader=LinearGradient(a,z,r,btm,intArrayOf(tileA,wall,tileC,ink),null,Shader.TileMode.CLAMP);c.drawRect(a+2,z+2,r-2,btm-2,paint);paint.shader=null
                poly(c,listOf(a+2 to z+2,r-2 to z+2,r-9 to z+9,a+9 to z+9),alpha(brass,150))
                poly(c,listOf(a+2 to z+2,a+9 to z+9,a+9 to btm-9,a+2 to btm-2),alpha(brass,85))
                poly(c,listOf(a+2 to btm-2,a+9 to btm-9,r-9 to btm-9,r-2 to btm-2),alpha(Color.BLACK,170))
                paint.shader=LinearGradient(a+10,z+10,r-10,btm-10,wall,tileC,Shader.TileMode.CLAMP);c.drawRect(a+9,z+9,r-9,btm-9,paint);paint.shader=null
                line(c,a+10,z+10,r-10,z+10,alpha(brass,60))
                if((x+y+ch)%3==0)circle(c,a+unit/2,z+unit/2,unit*.16f,alpha(brass,38),1.5f)
                for(dx in 0..1)for(dy in 0..1)circle(c,a+6+dx*(unit-12),z+6+dy*(unit-12),1.5f,alpha(brass,140))
            }else{
                paint.shader=LinearGradient(a,z,r,btm,if((x+y)%2==0)tileB else tileA,tileC,Shader.TileMode.CLAMP);c.drawRect(a+1.5f,z+1.5f,r-1.5f,btm-1.5f,paint);paint.shader=null
                paint.color=alpha(cyan,42);paint.style=Paint.Style.STROKE;paint.strokeWidth=1f;c.drawRect(a+3,z+3,r-3,btm-3,paint);paint.style=Paint.Style.FILL
                if((x+y+ch)%4==0){line(c,a+unit*.3f,z+unit*.5f,a+unit*.7f,z+unit*.5f,alpha(cyan,20));line(c,a+unit*.5f,z+unit*.3f,a+unit*.5f,z+unit*.7f,alpha(cyan,20))}
            }
        }
        return b
    }
    private fun posX(p:Cell)=boardX+(p.x+.5f)*tile
    private fun posY(p:Cell)=boardY+(p.y+.5f)*tile
    private fun posX(p:Vec)=boardX+p.x.toFloat()*tile
    private fun posY(p:Vec)=boardY+p.y.toFloat()*tile
    private fun drawBoard(c:Canvas,g:Engine){
        val d=g.level;val upper=100f;val lower=H-112f
        val fit=min((W-20)/d.w,(lower-upper)/d.h).coerceAtLeast(1f);tile=fit*zoom
        val bw=d.w*tile;val bh=d.h*tile;val maxPanX=max(0f,(bw-(W-18))/2+fit);val maxPanY=max(0f,(bh-(lower-upper))/2+fit)
        panX=panX.coerceIn(-maxPanX,maxPanX);panY=panY.coerceIn(-maxPanY,maxPanY)
        boardX=(W-bw)/2+panX;boardY=(upper+lower-bh)/2+panY
        c.save();c.clipRect(8f,upper,W-8,lower)
        val bitmap=boardBitmap?:makeBoard(d).also{boardBitmap=it}
        paint.shader=null;paint.alpha=255;c.drawBitmap(bitmap,null,RectF(boardX,boardY,boardX+bw,boardY+bh),paint)
        val brass=theme("brass");val cyan=theme("cyan");val coral=theme("coral")
        val spawn=d.spawn;circle(c,posX(spawn),posY(spawn),tile*.36f,alpha(brass,100),tile*.035f)
        val px=posX(g.position);val py=posY(g.position)
        paint.shader=RadialGradient(px,py,tile*3.6f,intArrayOf(alpha(if(g.charge>0)blue else brass,63),0),null,Shader.TileMode.CLAMP);c.drawCircle(px,py,tile*3.6f,paint);paint.shader=null
        for(p in g.lasers){val on=g.laserOn(p);val x=posX(p);val y=posY(p);val horizontal=d.tile(p+Cell(-1,0))=='#'&&d.tile(p+Cell(1,0))=='#'
            val a=if(horizontal)tile*.5f else 0f;val b=if(horizontal)0f else tile*.5f
            if(on)line(c,x-a,y-b,x+a,y+b,alpha(coral,100),tile*.17f)
            line(c,x-a,y-b,x+a,y+b,if(on)0xffffc8b1.toInt() else alpha(coral,100),tile*(if(on).045f else .018f))
        }
        val colors=listOf(0xff77c7ff.toInt(),0xffffca69.toInt(),0xffc9a3ff.toInt(),0xff1beaff.toInt(),0xff77ff91.toInt(),0xffff8bd6.toInt(),0xffff9855.toInt(),0xffb9faff.toInt(),0xffe6f5ff.toInt())
        for(p in g.portals.keys){val tag=d.tile(p);val x=posX(p);val y=posY(p);val col=colors[(tag-'1').coerceIn(0,8)];portal(c,x,y,tile*.34f,col,t);text(c,tag.toString(),x,y+tile*.09f,tile*.23f,col,bold=true)}
        for(p in d.cells("D"))if(!g.key){val x=posX(p);val y=posY(p);fill(c,alpha(brass,125),x-tile*.37f,y-tile*.37f,x+tile*.37f,y+tile*.37f);for(j in -2..2)line(c,x+j*tile*.14f,y-tile*.34f,x+j*tile*.14f,y+tile*.34f,brass,tile*.045f);circle(c,x,y,tile*.15f,cream,tile*.04f)}
        for(p in g.traps){val x=posX(p);val y=posY(p);sprite(c,"fire",x,y,tile*.73f);circle(c,x,y,tile*.36f,alpha(coral,180),tile*.025f)}
        for(p in g.specials){val x=posX(p);val y=posY(p);val ch=d.tile(p);when(ch){
            'C'->{sprite(c,"water",x,y,tile*.84f);circle(c,x,y,tile*.34f,blue,tile*.025f)}
            'F'->sprite(c,"ice",x,y,tile*.83f)
            'P'->{sprite(c,"fire",x,y,tile*.75f,if(g.pulseOn(p))255 else 90);circle(c,x,y,tile*.36f,alpha(coral,if(g.pulseOn(p))190 else 60),tile*.03f)}
            'A'->sprite(c,"leaf",x,y,tile*.76f)
            'G'->portal(c,x,y,tile*.31f,cyan,-t*1.6)
            'V'->{circle(c,x,y,tile*.31f,alpha(coral,80),tile*.04f);text(c,"−",x,y+tile*.12f,tile*.38f,coral)}
            'B'->{fill(c,alpha(if(p in g.broken)Color.BLACK else cyan,if(p in g.broken)210 else 65),x-tile*.42f,y-tile*.42f,x+tile*.42f,y+tile*.42f);line(c,x-tile*.38f,y-tile*.4f,x+tile*.24f,y+tile*.4f,alpha(cream,140),tile*.026f)}
        }}
        for(p in g.bonuses){circle(c,posX(p),posY(p),tile*.14f,brass);circle(c,posX(p),posY(p),tile*.23f,alpha(brass,100),tile*.03f)}
        for(p in g.keys){val x=posX(p);val y=posY(p);circle(c,x-tile*.12f,y-tile*.12f,tile*.12f,brass,tile*.05f);line(c,x-tile*.04f,y-tile*.04f,x+tile*.25f,y+tile*.25f,brass,tile*.07f);line(c,x+tile*.17f,y+tile*.16f,x+tile*.28f,y+tile*.05f,brass,tile*.05f)}
        for(p in g.targets){val x=posX(p);val y=posY(p)+(sin(t*3+p.x)*tile*.02).toFloat();val prism=d.tile(p)=='o';val col=if(prism)cyan else brass;circle(c,x,y,tile*.36f,alpha(col,if(prism&&g.charge<=0)70 else 140),tile*.026f);sprite(c,if(prism)"prism" else "star",x,y,tile*.82f,if(prism&&g.charge<=0)155 else 255)}
        for((p,a) in g.mirrors){val x=posX(p);val y=posY(p);val rad=a*PI/180;val dx=(cos(rad)*tile*.43).toFloat();val dy=(sin(rad)*tile*.43).toFloat()
            circle(c,x,y,tile*.39f,alpha(brass,90),tile*.04f);line(c,x-dx,y-dy,x+dx,y+dy,alpha(Color.BLACK,180),tile*.13f);line(c,x-dx,y-dy,x+dx,y+dy,cyan,tile*.065f);line(c,x-dx,y-dy,x+dx,y+dy,cream,tile*.025f);circle(c,x,y,tile*.08f,brass)
        }
        for(p in g.barriers){val x=posX(p);val y=posY(p);circle(c,x,y,tile*.27f,alpha(brass,95));circle(c,x,y,tile*.27f,brass,tile*.05f);circle(c,x,y,tile*.15f,alpha(cream,140),tile*.025f)}
        for(s in d.guards){val p=s.at(g.time);val x=posX(p);val y=posY(p);circle(c,x,y,tile*.33f,alpha(coral,40));circle(c,x,y,tile*.24f,coral,tile*.05f);c.save();c.translate(x,y);c.rotate((t*95).toFloat());for(i in 0..3){c.rotate(90f);poly(c,listOf(0f to -tile*.34f,tile*.10f to -tile*.18f,-tile*.10f to -tile*.18f),coral)};c.restore();circle(c,x,y,tile*.095f,cream)}
        g.hint?.let{route->var last=g.position;for(m in route.moves){for(p in m.path){val p2=p.center();if(last.distance(p2)<=8&&(!m.portal||last.distance(p2)<=1.6)){
            paint.style=Paint.Style.STROKE;paint.strokeWidth=tile*.035f;paint.color=alpha(brass,180);paint.pathEffect=DashPathEffect(floatArrayOf(tile*.1f,tile*.1f),0f);c.drawLine(posX(last),posY(last),posX(p2),posY(p2),paint);paint.pathEffect=null;paint.style=Paint.Style.FILL};last=p2}}
            route.moves.firstOrNull()?.let{m->circle(c,posX(m.aim),posY(m.aim),tile*(.34f+.03f*sin(t*5).toFloat()),gold,tile*.045f);m.mirror?.let{p->circle(c,posX(p),posY(p),tile*.43f,blue,tile*.03f)}}
        }
        g.goal?.let{p->line(c,px,py,posX(p),posY(p),alpha(cream,65),tile*.02f)}
        var last:Triple<Vec,Double,Boolean>?=null
        for(tr in trail){last?.let{a->if(a.first.distance(tr.first)<1.8){val f=((tr.second+2.4-g.time)/2.4).coerceIn(0.0,1.0).toFloat();val col=if(tr.third)blue else brass;line(c,posX(a.first),posY(a.first),posX(tr.first),posY(tr.first),alpha(col,(150*f).toInt()),tile*(.025f+.045f*f));line(c,posX(a.first),posY(a.first),posX(tr.first),posY(tr.first),alpha(cream,(60*f).toInt()),tile*.015f)}};last=tr}
        if(g.mode==GameMode.DARKNESS){
            for(y in 0 until d.h)for(x in 0 until d.w){val p=Cell(x,y);val dist=p.center().distance(g.position);val dark=if(dist<=4.0)0 else if(p in g.explored)185 else 252;if(dark>0)fill(c,Color.argb(dark,3,7,16),boardX+x*tile,boardY+y*tile,boardX+(x+1)*tile,boardY+(y+1)*tile)}
        }
        if(!g.lost)orb(c,px,py,tile*.19f,g.charge>0,if(g.inv>0&&sin(t*14)<0)130 else 255)
        c.restore()
    }
    private fun hintText(g:Engine):String{
        if(g.waitingForSafe)return l("Waiting for a safe crossing…","Очікуємо безпечний прохід…","Ожидание безопасного прохода…","等待安全通行…")
        if(g.hintEnabled){
            val r=g.hint;val m=r?.moves?.firstOrNull()
            return when{
                m==null->l("No safe route. Remove barriers or restart.","Немає безпечного шляху. Приберіть бар'єри.","Нет безопасного пути. Уберите барьеры или перезапустите.","没有安全路线，请移除障碍或重启。")
                m.mirror!=null->if(m.angle==90)l("Rotate mirror vertical; aim beyond it.","Поверніть дзеркало вертикально.","Поверните зеркало вертикально и цельтесь за него.","镜子转为垂直，瞄准后方。") else l("Rotate mirror horizontal; aim beyond it.","Поверніть дзеркало горизонтально.","Поверните зеркало горизонтально и цельтесь за него.","镜子转为水平，瞄准后方。")
                m.timed->l("Tap the highlighted landing tile. The orb will wait.","Торкніться позначеної клітинки.","Нажмите выделенную клетку: сфера дождётся момента.","点击高亮落点，光球会等待。")
                m.portal->l("Enter the paired portal.","Увійдіть у парний портал.","Войдите в парный портал.","进入配对传送门。")
                r.purpose=="charge"->l("Recharge, then reach the prism.","Зарядіться й досягніть призми.","Зарядитесь и достигните призмы.","先充能，再到达棱镜。")
                r.purpose=="key"->l("Find the key first.","Спочатку знайдіть ключ.","Сначала найдите ключ.","先找到钥匙。")
                else->l("Aim at the highlighted tile.","Цільтесь у позначену клітинку.","Цельтесь в выделенную клетку.","瞄准高亮格子。")
            }
        }
        return if(barrierMode)l("Tap a floor tile to place or remove a barrier.","Торкніться підлоги для бар'єра.","Нажмите на пол для установки или удаления барьера.","点击地面放置或移除障碍。") else l("Tap a tile to fly · tap a mirror to rotate","Торкніться клітинки · обертайте дзеркала","Нажмите клетку для полёта · зеркало для поворота","点击格子飞行 · 点击镜子旋转")
    }
    private fun game(c:Canvas){
        val g=e?:return;backdrop(c,(g.level.number-1)/50);drawBoard(c,g)
        val cx=W/2
        text(c,l("CHAMBER","ЗАЛ","ЗАЛ","殿堂")+" "+g.level.number+" · "+family(g.level.family),cx,23f,15f,gold,bold=true,maxWidth=W-70)
        text(c,art.realm((g.level.number-1)/50,store.lang)+" · "+mode(g.mode),cx,42f,11f,cream,maxWidth=W-50)
        val top=52f;val bw=min(W-20,590f);val left=(W-bw)/2
        panel(c,RectF(left,top,left+bw,top+37),0xd40a1422.toInt(),alpha(gold,80),5f)
        text(c,"♥".repeat(g.lives.coerceAtLeast(0)),left+39,top+24,15f,0xffff8978.toInt(),maxWidth=64f)
        text(c,"★ "+(g.level.cells("*o").size-g.targets.size)+"/"+g.level.cells("*o").size,left+bw*.30f,top+24,13f,gold)
        text(c,fmt(if(g.mode==GameMode.TRIAL)g.level.par-g.time else g.time),left+bw*.56f,top+24,13f,cream)
        text(c,g.score.toString(),left+bw*.77f,top+24,13f,cream)
        button(c,"Ⅱ",RectF(left+bw-37,top+2,left+bw-3,top+35)){screen="pause"}
        if(g.charge>0){val r=RectF(left,H-121,left+bw*(g.charge/Engine.CHARGE).toFloat(),H-117);fill(c,blue,r.left,r.top,r.right,r.bottom)}
        text(c,hintText(g),cx,H-91,11.5f,if(g.hintEnabled)gold else cream,maxWidth=W-22)
        val names=listOf(l("Hint","Підказка","Подсказка","提示"),l("Brake","Стоп","Стоп","停止"),l("Barrier","Бар'єр","Барьер","障碍"),l("Zoom","Масштаб","Масштаб","缩放"))
        val btnWidth=(bw-15)/4
        for(i in 0..3){val a=left+i*(btnWidth+5);button(c,names[i],RectF(a,H-76,a+btnWidth,H-26),when(i){0->g.hintEnabled;2->barrierMode;3->zoom>1;else->false}){
            when(i){0->{barrierMode=false;if(g.hintEnabled)g.hideHint()else g.requestHint()};1->g.brake();2->barrierMode=!barrierMode;3->{zoom=if(zoom>1)1f else 1.75f;panX=0f;panY=0f}}
        }}
        if(g.lost||g.won){if(!savedResult){savedResult=true;if(g.won)store.win(g);screen="result"}}
    }
    private fun card(c:Canvas,kind:String){
        val g=e?:return
        backdrop(c,(g.level.number-1)/50);drawBoard(c,g);fill(c,0xb5070d18.toInt(),0f,0f,W,H)
        val bw=min(W-30,450f);val height=when(kind){"intro"->330f;"pause"->330f;else->320f};val cx=W/2;val y=(H-height)/2
        panel(c,RectF(cx-bw/2,y,cx+bw/2,y+height),0xf0142030.toInt(),gold,15f)
        when(kind){
            "intro"->{text(c,l("CHAMBER","ЗАЛ","ЗАЛ","殿堂")+" "+g.level.number,cx,y+40,12f,gold);text(c,family(g.level.family),cx,y+81,27f,cream,bold=true,maxWidth=bw-30);wrapped(c,guide(g.level),cx,y+117,bw-42,14f)
                text(c,l("Target time","Цільовий час","Целевое время","目标时间")+" "+fmt(g.level.par.toDouble())+" · "+g.targets.size+" ★",cx,y+207,13f,gold)
                button(c,l("Enter chamber","Увійти","Войти","进入"),RectF(cx-bw/2+22,y+226,cx+bw/2-22,y+278),true){screen="game";previous=0L}
                button(c,l("Atlas","Атлас","Атлас","图鉴"),RectF(cx-88,y+286,cx+88,y+318)){screen="atlas"}}
            "pause"->{text(c,l("Paused","Пауза","Пауза","暂停"),cx,y+55,30f,gold,bold=true)
                button(c,l("Resume","Продовжити","Продолжить","继续"),RectF(cx-bw/2+25,y+80,cx+bw/2-25,y+128),true){screen="game";previous=0}
                button(c,l("Restart","Почати знову","Заново","重试"),RectF(cx-bw/2+25,y+138,cx+bw/2-25,y+186)){start(g.level.number-1)}
                button(c,l("Settings","Налаштування","Настройки","设置"),RectF(cx-bw/2+25,y+196,cx+bw/2-25,y+244)){settingsBack="pause";screen="settings"}
                button(c,l("Atlas","Атлас","Атлас","图鉴"),RectF(cx-bw/2+25,y+254,cx+bw/2-25,y+302)){screen="atlas"}}
            else->{text(c,if(g.won)l("Chamber complete","Зал пройдено","Зал пройден","完成殿堂") else l("Light extinguished","Світло згасло","Свет погас","光芒熄灭"),cx,y+48,26f,gold,bold=true,maxWidth=bw-30)
                for(i in 0..2)sprite(c,"star",cx+(i-1)*60,y+98,53f,if(i<g.stars())255 else 60)
                text(c,g.score.toString()+" · "+fmt(g.time),cx,y+154,23f,cream)
                val next=g.won&&g.level.number<1000&&(store.practice||g.level.number<=store.unlocked)
                button(c,if(next)l("Next chamber","Наступний зал","Следующий зал","下一关") else l("Retry","Повторити","Повторить","重试"),RectF(cx-bw/2+22,y+185,cx+bw/2-22,y+237),true){start(if(next)g.level.number else g.level.number-1)}
                button(c,l("Atlas","Атлас","Атлас","图鉴"),RectF(cx-bw/2+22,y+249,cx+bw/2-22,y+296)){screen="atlas"}}
        }
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas);if(width<=0||height<=0)return
        val now=System.nanoTime();val dt=if(previous==0L)0.0 else ((now-previous)/1e9).coerceIn(0.0,.05);previous=now
        if(!suspended)t+=dt
        if(screen=="game"&&!suspended){e?.let{g->accumulator+=dt;while(accumulator>=1.0/120){g.step(1.0/120);accumulator-=1.0/120}
            if(g.moving&&g.time-lastTrail>.032){trail.addLast(Triple(g.position,g.time,g.charge>0));lastTrail=g.time}
            while(trail.isNotEmpty()&&(trail.size>80||g.time-trail.first().second>2.4))trail.removeFirst()
            val event=g.consumeEvent();if(event.isNotEmpty()){if(event!=lastEvent||t-eventAt>.10){audio.play(event);lastEvent=event;eventAt=t};if(event=="portal"||event=="hurt")trail.clear()}
        }}else accumulator=0.0
        ui=min(width/390f,height/800f).coerceAtLeast(.3f);W=width/ui;H=height/ui;canvas.save();canvas.scale(ui,ui);hits.clear()
        when(screen){
            "loading"->loading(canvas)
            "error"->{backdrop(canvas,0);text(canvas,"Fold Atlas",W/2,H*.4f,30f,gold,bold=true);wrapped(canvas,errorMessage,W/2,H*.46f,W-40)}
            "title"->title(canvas)
            "atlas"->atlas(canvas)
            "settings"->settings(canvas)
            "game"->game(canvas)
            "intro","pause","result"->card(canvas,screen)
        }
        canvas.restore();if(!suspended&&!disposed)postInvalidateOnAnimation()
    }
    override fun onTouchEvent(event:MotionEvent):Boolean{
        if(disposed||suspended)return false
        scaleDetector.onTouchEvent(event);val x=event.x/ui;val y=event.y/ui
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN->{downX=x;downY=y;dragX=x;dragY=y;dragged=false;return true}
            MotionEvent.ACTION_POINTER_DOWN->{dragged=true;return true}
            MotionEvent.ACTION_MOVE->{if(screen=="game"&&zoom>1&&event.pointerCount==1&&!scaleDetector.isInProgress&&downY in 100f..H-112){if(hypot(x-downX,y-downY)>7)dragged=true;if(dragged){panX+=x-dragX;panY+=y-dragY}};dragX=x;dragY=y;return true}
            MotionEvent.ACTION_UP->{if(!dragged&&!scaleDetector.isInProgress){val hit=hits.lastOrNull{it.r.contains(x,y)};if(hit!=null){hit.action();audio.play("aim")}
                else if(screen=="game"&&y in 100f..H-112){val p=Cell(floor((x-boardX)/tile).toInt(),floor((y-boardY)/tile).toInt());e?.let{g->if(p.x in 0 until g.level.w&&p.y in 0 until g.level.h)g.tap(p,barrierMode)}}
                performClick()};invalidate();return true}
            MotionEvent.ACTION_CANCEL->{dragged=false;return true}
        };return true
    }
    override fun performClick():Boolean{super.performClick();return true}
    fun suspendGame(){suspended=true;if(screen=="game")screen="pause";audio.pause();store.persist()}
    fun resumeGame(){suspended=false;previous=0;if(levels.isNotEmpty())audio.resume();invalidate()}
    fun dispose(){disposed=true;audio.destroy();boardBitmap?.recycle()}
    fun back():Boolean{when(screen){"game"->screen="pause";"pause"->screen="game";"settings"->screen=settingsBack;"atlas"->screen="title";"intro","result"->screen="atlas";"title"->return false;"loading"->return false;else->return false};invalidate();return true}
}
