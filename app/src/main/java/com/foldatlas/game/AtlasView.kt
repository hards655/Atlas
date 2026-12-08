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
    private var loadingObjects:Bitmap?=null;private var loadingLogo:Bitmap?=null
    @Volatile private var disposed=false
    private var suspended=false;private var savedResult=false;private var barrierMode=false
    private var page=0;private var t=0.0;private var previous=0L;private var accumulator=0.0
    private var ui=1f;private var W=390f;private var H=800f
    private var boardX=0f;private var boardY=0f;private var tile=1f
    private var zoom=1f;private var panX=0f;private var panY=0f
    private var dragX=0f;private var dragY=0f;private var downX=0f;private var downY=0f;private var dragged=false
    private var boardBitmap:Bitmap?=null
    private var darknessFog:DarknessFog?=null
    private data class TrailPoint(val position:Vec,var life:Double,val charged:Boolean)
    private var lastTrail=0.0;private var trail=ArrayDeque<TrailPoint>()
    private val fx=AtlasEffects();private val mirrorAngles=mutableMapOf<Cell,Float>();private var doorOpening=0f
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
                art.load({p->post{if(!disposed){progress=p*85/100;invalidate()}}}){objects,logo->post{if(!disposed){loadingObjects=objects;loadingLogo=logo;invalidate()}}}
                val campaign=art.campaign{n->if(n%10==0||n==1000)post{if(!disposed){loadingCount=n;progress=85+n*14/1000;invalidate()}}}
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
    private fun currentChapter()=(when(screen){"title","codex"->store.last/50;"atlas"->page;else->e?.level?.number?.minus(1)?.div(50)?:store.last/50}).coerceIn(0,19)
    private fun fill(c:Canvas,color:Int,l:Float,t:Float,r:Float,b:Float){paint.shader=null;paint.color=color;paint.style=Paint.Style.FILL;c.drawRect(l,t,r,b,paint)}
    private fun line(c:Canvas,x:Float,y:Float,a:Float,b:Float,color:Int,width:Float=1f){paint.shader=null;paint.color=color;paint.style=Paint.Style.STROKE;paint.strokeWidth=width;paint.strokeCap=Paint.Cap.ROUND;c.drawLine(x,y,a,b,paint);paint.style=Paint.Style.FILL}
    private fun circle(c:Canvas,x:Float,y:Float,r:Float,color:Int,stroke:Float=0f){paint.shader=null;paint.color=color;paint.style=if(stroke>0)Paint.Style.STROKE else Paint.Style.FILL;paint.strokeWidth=stroke;c.drawCircle(x,y,r,paint);paint.style=Paint.Style.FILL}
    private fun text(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int=cream,center:Boolean=true,bold:Boolean=false,maxWidth:Float=1000f){
        paint.shader=null;paint.style=Paint.Style.FILL;paint.color=color;paint.typeface=if(bold)serif else Typeface.create("serif",Typeface.NORMAL);paint.textAlign=if(center)Paint.Align.CENTER else Paint.Align.LEFT;paint.textSize=size
        if(paint.measureText(s)>maxWidth)paint.textSize=size*maxWidth/paint.measureText(s)
        c.drawText(s,x,y,paint)
    }
    private fun wrapped(c:Canvas,s:String,cx:Float,top:Float,w:Float,size:Float=14f,color:Int=cream):Float{
        paint.typeface=Typeface.create("serif",Typeface.NORMAL);paint.textSize=size
        val out=mutableListOf<String>();var a=""
        for(word in s.split(' ')){val next=if(a.isEmpty())word else "$a $word";if(paint.measureText(next)>w&&a.isNotEmpty()){out.add(a);a=word}else a=next}
        if(a.isNotEmpty())out.add(a)
        var y=top;for(row in out){text(c,row,cx,y,size,color,maxWidth=w);y+=size*1.45f};return y
    }
    private fun poly(c:Canvas,points:List<Pair<Float,Float>>,color:Int){
        paint.shader=null;paint.style=Paint.Style.FILL;paint.color=color
        val p=Path();points.forEachIndexed{i,v->if(i==0)p.moveTo(v.first,v.second)else p.lineTo(v.first,v.second)};p.close();c.drawPath(p,paint)
    }
    private var scroll=0f;private var maxScroll=0f;private var oldScreen=""
    private var selectedMirror:Cell?=null
    private var stageLeft=8f;private var stageRight=382f;private var stageTop=102f;private var stageBottom=650f
    private val wide get()=W>=710f
    private val icons=listOf("play","map","back","next","redo","ccw","cw","pause","settings","compass","sound","mute","moon","lock")
    private fun tr(k:String)=art.label(k,store.lang)
    private fun modeKey(m:GameMode)=if(m==GameMode.DARKNESS)"dark" else m.name.lowercase()
    private fun levelName(d:Level)=art.levelLabel(d,store.lang)
    private fun mechIcon(c:Canvas,name:String,x:Float,y:Float,size:Float){val i=art.mechanics().indexOf(name);if(i<0)return;val b=art.atlas("ref-codex"+currentChapter());val a=i%5*96;val z=i/5*96;tex(c,b,Rect(a,z,a+96,z+96),RectF(x-size/2,y-size/2,x+size/2,y+size/2))}
    private fun tex(c:Canvas,b:Bitmap,s:Rect,d:RectF,a:Int=255){paint.shader=null;paint.style=Paint.Style.FILL;paint.alpha=a;c.drawBitmap(b,s,d,paint);paint.alpha=255}
    private fun skin(c:Canvas,i:Int,r:RectF,opacity:Int=255){
        if(r.width()<=0||r.height()<=0)return
        val b=art.atlas("ref-skins"+currentChapter());val x=(i%4)*160+8;val y=(i/4)*112+8
        if(i==3){tex(c,b,Rect(x,y,x+144,y+96),r,opacity);return}
        val cap=if(i in 4..6||i==14)46 else 18
        val cx=min(r.width()/2,if(cap==46)r.height()/2 else 18f);val cy=min(r.height()/2,if(cap==46)r.height()/2 else 18f)
        val xx=intArrayOf(x,x+cap,x+144-cap,x+144);val yy=intArrayOf(y,y+cap,y+96-cap,y+96)
        val dx=floatArrayOf(r.left,r.left+cx,r.right-cx,r.right);val dy=floatArrayOf(r.top,r.top+cy,r.bottom-cy,r.bottom)
        for(j in 0..2)for(k in 0..2)if(dx[k+1]>dx[k]&&dy[j+1]>dy[j])tex(c,b,Rect(xx[k],yy[j],xx[k+1],yy[j+1]),RectF(dx[k],dy[j],dx[k+1],dy[j+1]),opacity)
    }
    private fun ico(c:Canvas,name:String,x:Float,y:Float,size:Float,opacity:Int=255){
        val n=icons.indexOf(name);if(n<0)return
        tex(c,art.atlas("ref-icons"),Rect(n*48,0,n*48+48,48),RectF(x-size/2,y-size/2,x+size/2,y+size/2),opacity)
    }
    private fun objectArt(c:Canvas,index:Int,x:Float,y:Float,angle:Float=0f,opacity:Int=255){
        drawObjectFrame(c,art.atlas("ref-objects"+currentChapter()),index,x,y,tile*2.5f,angle,opacity)
    }
    // The loader and game both draw the same source pixels through this function.
    private fun drawObjectFrame(c:Canvas,b:Bitmap,index:Int,x:Float,y:Float,size:Float,angle:Float=0f,opacity:Int=255){
        val a=index%8*160;val z=index/8*160
        c.save();c.translate(x,y);c.rotate(angle);tex(c,b,Rect(a,z,a+160,z+160),RectF(-size/2,-size/2,size/2,size/2),opacity);c.restore()
    }
    private fun refButton(c:Canvas,label:String,r:RectF,kind:Int=4,icon:String="",enabled:Boolean=true,action:()->Unit){
        skin(c,kind,r,if(enabled)255 else 100)
        val col=alpha(theme("parch"),if(enabled)255 else 130)
        if(icon.isNotEmpty()){ico(c,icon,r.left+19,r.centerY(),17f);text(c,label,r.centerX()+9,r.centerY()+5,15f,col,bold=true,maxWidth=r.width()-41)}
        else text(c,label,r.centerX(),r.centerY()+5,15f,col,bold=true,maxWidth=r.width()-12)
        if(enabled)hits.add(Hit(RectF(r),action))
    }
    private fun iconButton(c:Canvas,name:String,r:RectF,action:()->Unit){skin(c,3,r);ico(c,name,r.centerX(),r.centerY(),r.width()*.51f);hits.add(Hit(RectF(r),action))}
    private fun relic(c:Canvas,label:String,name:String,r:RectF,enabled:Boolean=true,selected:Boolean=false,action:()->Unit){
        val a=if(enabled)255 else 100;skin(c,if(selected)12 else 1,r,a)
        val s=if(wide)36f else 25f;val x=r.centerX();val y=r.top+s*.61f
        circle(c,x,y,s*.52f,alpha(theme("brass"),a),1f);circle(c,x,y,s*.46f,alpha(0xff152b4e.toInt(),a))
        if(name in icons)ico(c,name,x,y,s*.66f,a)else sprite(c,name,x,y,s*.90f,a)
        text(c,label,x,r.bottom-10,if(wide)11f else 10f,alpha(theme("parch"),a),maxWidth=r.width()-5)
        if(enabled)hits.add(Hit(RectF(r),action))
    }
    private fun leftWrap(c:Canvas,s:String,x:Float,y0:Float,w:Float,size:Float,color:Int):Float{
        paint.typeface=Typeface.create("serif",Typeface.NORMAL);paint.textSize=size
        val words=if(s.contains(' '))s.split(' ')else s.map{it.toString()};val rows=mutableListOf<String>();var a=""
        for(word in words){val next=if(a.isEmpty())word else a+(if(s.contains(' '))" " else "")+word;if(paint.measureText(next)>w&&a.isNotEmpty()){rows.add(a);a=word}else a=next};if(a.isNotEmpty())rows.add(a)
        var y=y0;for(row in rows){text(c,row,x,y,size,color,false,maxWidth=w);y+=size*1.35f};return y
    }
    private fun modeGrid(c:Canvas,x:Float,y:Float,w:Float,settings:Boolean=false){
        val ww=(w-8)/2
        for((i,m) in GameMode.entries.withIndex()){
            val a=x+i%2*(ww+8);val b=y+i/2*50;val r=RectF(a,b,a+ww,b+44);skin(c,if(m==store.mode)12 else 11,r)
            val name=listOf("star","water","fire","leaf","moon")[i]
            if(name=="moon")ico(c,name,a+ww*.23f,b+22,25f)else sprite(c,name,a+ww*.23f,b+22,27f)
            text(c,tr(modeKey(m)),a+ww*.67f,b+27,13f,theme("parch"),bold=true,maxWidth=ww*.59f)
            hits.add(Hit(r){val changed=store.mode!=m;store.mode=m;if(changed&&settings&&settingsBack=="pause"){e?.let{start(it.level.number-1);screen="settings";settingsBack="intro"}}})
        }
    }
    private fun panel(c:Canvas,r:RectF,color:Int=0xe5121b29.toInt(),edge:Int=alpha(gold,110),cut:Float=12f){skin(c,8,r)}
    private fun button(c:Canvas,s:String,r:RectF,selected:Boolean=false,enabled:Boolean=true,action:()->Unit){refButton(c,s,r,if(selected)5 else 4,enabled=enabled,action=action)}
    private fun sprite(c:Canvas,name:String,x:Float,y:Float,size:Float,opacity:Int=255){
        val b=art.sprites[name]?:return
        paint.shader=null;paint.alpha=opacity;paint.style=Paint.Style.FILL;c.drawBitmap(b,null,RectF(x-size/2,y-size/2,x+size/2,y+size/2),paint);paint.alpha=255
    }
    private fun backdrop(c:Canvas,ch:Int){
        if(levels.isEmpty()){paint.shader=RadialGradient(W/2,H*.35f,max(W,H)*.7f,intArrayOf(0xff253b58.toInt(),0xff101925.toInt(),0xff070c16.toInt()),null,Shader.TileMode.CLAMP);c.drawRect(0f,0f,W,H,paint);paint.shader=null;return}
        val b=art.hall(ch.coerceIn(0,19))
        val k=max(W/b.width,H/b.height);val bw=b.width*k;val bh=b.height*k
        paint.alpha=255;c.drawBitmap(b,null,RectF((W-bw)/2,(H-bh)/2,(W+bw)/2,(H+bh)/2),paint)
        paint.shader=LinearGradient(0f,0f,0f,H,intArrayOf(0x19000000,0x00000000,0x36000000),null,Shader.TileMode.CLAMP);c.drawRect(0f,0f,W,H,paint);paint.shader=null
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
        val cy=H*.48f;val cx=W/2
        loadingLogo?.let{b->tex(c,b,Rect(0,0,b.width,b.height),RectF(cx-36,cy-193,cx+36,cy-121))}
        text(c,"FOLD ATLAS",cx,cy-98,42f,gold,bold=true,maxWidth=W-24)
        text(c,"T H E  A E T H E R  A R C H I V E",cx,cy-73,10f,cream,maxWidth=W-24)
        val span=min(W*.31f,155f);val a=cx-span;val b=cx+span;val flyY=cy+1
        val sheet=loadingObjects
        if(sheet!=null){
            // Same charge-portal pair, badge, and charged orb frame used in the live game.
            val unit=min(78f,W*.20f);val size=unit*2.5f
            val frame=(t*3).toInt()%4
            line(c,a,flyY,b,flyY,alpha(blue,65),1f)
            fx.portal(c,a,flyY,unit,4,t)
            fx.portal(c,b,flyY,unit,4,t)
            val phase=(t/1.55)%2.0;val dir=if(phase<1)1 else -1
            val f=if(dir>0)phase else 2-phase
            val eased=f*f*(3-2*f)
            val px=(a+(b-a)*eased).toFloat()
            val enter=(min(f,1-f)/.13).coerceIn(0.0,1.0)
            val shrink=(.16+.84*enter).toFloat()
            // Neon trail disappears as the player enters either portal.
            for(i in 12 downTo 1){
                val q=(if(dir>0)f-i*.023 else f+i*.023).coerceIn(0.0,1.0)
                val z=(a+(b-a)*q*q*(3-2*q)).toFloat()
                line(c,z,flyY,px,flyY,alpha(blue,((13-i)*6*enter).toInt()),max(.8f,3.5f-i*.20f))
            }
            drawObjectFrame(c,sheet,4,px,flyY,size*shrink,(t*210*dir).toFloat(),(95+160*enter).toInt())
        }
        val y=cy+75
        for(i in 0..20)line(c,a+(b-a)*i/20,y-8,a+(b-a)*i/20,y+5,if(i<=progress/5)blue else alpha(cream,55),if(i%5==0)2f else 1f)
        line(c,a,y+6,a+(b-a)*progress/100f,y+6,blue,2f)
        text(c,if(progress>=85)l("Opening chambers","Відкриваємо зали","Открываем залы","打开殿堂")+" · "+loadingCount+"/1000" else l("Preparing light & textures","Готуємо текстури","Готовим текстуры","准备光影与纹理"),cx,y+29,12f)
        text(c,"$progress%",cx,y+59,22f,blue,bold=true)
    }
    private fun measured(name:String):RectF{
        val kind=if(wide)"l" else "p";val refW=if(wide)1280f else 390f;val refH=if(wide)720f else 844f
        val q=art.layouts.getJSONObject(kind+store.lang).getJSONArray(name)
        val x=q.getDouble(0).toFloat();val y=q.getDouble(1).toFloat();val w=q.getDouble(2).toFloat();val h=q.getDouble(3).toFloat()
        val sx=W/refW;val top=if(y>refH*.70f)y+H-refH else y
        return RectF(x*sx,top,(x+w)*sx,top+h)
    }
    private fun title(c:Canvas){
        backdrop(c,store.last/50)
        // Native responsive menu in every state; use original skins, not the tall baked title panel.
        val bw=min(W-28,540f);val left=if(wide)max(24f,(W-bw)/2)else 14f;val x=left+18;val ww=bw-36;val cx=left+bw/2
        val panelHeight=650f;val top=max(12f,(H-panelHeight)/2)-scroll
        skin(c,7,RectF(left,top,left+bw,top+panelHeight))
        val col=theme("brass");val parch=theme("parch")
        poly(c,listOf(cx to top-6,cx+6 to top,cx to top+6,cx-6 to top),parch)
        poly(c,listOf(cx to top+panelHeight-6,cx+6 to top+panelHeight,cx to top+panelHeight+6,cx-6 to top+panelHeight),parch)
        sprite(c,"logo",left+bw-48,top+51,56f)
        text(c,tr("tag").uppercase(),x,top+30,11f,col,false,true,ww-64)
        text(c,if(store.lang==3)"折光图鉴" else "FOLD ATLAS",x,top+78,37f,col,false,true,ww-66)
        text(c,tr("sub"),x,top+104,12f,col,false,maxWidth=ww)
        leftWrap(c,tr("desc"),x,top+134,ww,15f,alpha(parch,215))
        val next=if(store.practice)store.last else min(store.last,store.unlocked);val half=(ww-8)/2
        refButton(c,if(store.totalStars()>0)tr("continue")+" · "+(next+1) else tr("play"),RectF(x,top+226,x+half,top+270),5,"play"){start(next)}
        refButton(c,tr("atlas"),RectF(x+half+8,top+226,x+ww,top+270),4,"map"){page=next/50;screen="atlas"}
        text(c,tr("mode").uppercase(),x,top+294,11f,col,false,true);modeGrid(c,x,top+307,ww)
        leftWrap(c,tr(modeKey(store.mode)+"D"),x,top+475,ww,13f,alpha(parch,190))
        text(c,tr("stars")+": "+store.totalStars()+" / 3000",x,top+530,12f,col,false,maxWidth=half)
        refButton(c,tr("sound")+": "+tr(if(store.sound)"on" else "off"),RectF(x+half+8,top+508,x+ww,top+548),6,if(store.sound)"sound" else "mute"){store.sound=!store.sound}
        refButton(c,tr("music")+": "+tr(if(store.music)"on" else "off"),RectF(x,top+554,x+half,top+594),6,"sound"){store.music=!store.music;if(store.music)audio.resume()else audio.pause()}
        refButton(c,tr("settings"),RectF(x+half+8,top+554,x+ww,top+594),6,"settings"){settingsBack="title";screen="settings"}
        refButton(c,tr("codex"),RectF(x,top+600,x+half,top+640),6,"compass"){screen="codex"}
        refButton(c,l("Unlock all","Відкрити всі","Открыть все","解锁全部")+(if(store.practice)" ✓" else ""),RectF(x+half+8,top+600,x+ww,top+640),6,if(store.practice)"lock" else "map"){store.practice=!store.practice}
        maxScroll=max(0f,panelHeight+24-H)
    }
    private fun atlas(c:Canvas){
        backdrop(c,page);fill(c,0xa8071020.toInt(),0f,0f,W,H);val bw=min(W-28,1080f);val x=(W-bw)/2;val y=-scroll;val col=theme("brass")
        iconButton(c,"back",RectF(x,y+15,x+43,y+58)){screen="title"};text(c,tr(modeKey(store.mode)).uppercase(),x+53,y+28,10f,col,false,true);text(c,tr("atlas"),x+53,y+49,22f,theme("parch"),false,true,bw-180);text(c,"★ "+store.totalStars()+" / 3000",x+bw-60,y+43,13f,col)
        skin(c,15,RectF(x,y+75,x+bw,y+132));refButton(c,"‹",RectF(x+7,y+82,x+48,y+125),enabled=page>0){page--;scroll=0f};text(c,tr("chapter")+" "+(page+1)+" · "+(page+1)+"/20",x+bw*.39f,y+108,14f,theme("parch"),bold=true,maxWidth=bw*.48f)
        refButton(c,if(store.practice)"✓" else "◇",RectF(x+bw-93,y+82,x+bw-52,y+125)){store.practice=!store.practice};refButton(c,"›",RectF(x+bw-48,y+82,x+bw-7,y+125),enabled=page<19){page++;scroll=0f}
        val cols=if(wide)10 else 5;val gap=5f;val pad=9f;val rows=(50+cols-1)/cols;val tw=(bw-2*pad-gap*(cols-1))/cols;val th=if(wide)65f else 60f;val bottom=y+219+rows*(th+gap)+pad
        skin(c,9,RectF(x,y+146,x+bw,bottom));text(c,tr("chapter").uppercase()+" "+(page+1)+" · "+(page*50+1)+"–"+((page+1)*50),x+pad,y+169,11f,col,false,true);text(c,art.realm(page,store.lang),x+pad,y+194,23f,theme("parch"),false,true,bw-2*pad);text(c,tr("completed")+": "+(page*50 until page*50+50).count{store.stars(it)>0}+"/50 · "+tr(modeKey(store.mode)),x+pad,y+211,12f,theme("parch"),false)
        for(j in 0 until 50){val i=page*50+j;val a=x+pad+j%cols*(tw+gap);val z=y+219+j/cols*(th+gap);val r=RectF(a,z,a+tw,z+th);if(r.bottom<0||r.top>H)continue
            val unlocked=store.practice||i<=store.unlocked;val stars=store.stars(i);skin(c,10,r,if(unlocked)255 else 105);val cx=r.centerX();circle(c,cx,z+15,12f,if(stars>0)col else theme("ink2"));circle(c,cx,z+15,12f,alpha(col,if(unlocked)255 else 100),1f)
            if(unlocked)text(c,(i+1).toString(),cx,z+19,12f,if(stars>0)theme("ink")else col,bold=true)else ico(c,"lock",cx,z+15,14f,110)
            text(c,if(i<9)levelName(levels[i])else art.reference.getJSONObject("families").getJSONArray(levels[i].family).getString(store.lang),cx,z+36,10f,alpha(theme("parch"),if(unlocked)255 else 115),bold=true,maxWidth=tw-6);text(c,"★".repeat(stars)+"☆".repeat(3-stars),cx,z+52,11f,alpha(col,if(unlocked)230 else 75));if(unlocked)hits.add(Hit(r){start(i)})
        };maxScroll=max(0f,bottom+scroll+15-H)
    }
    private fun settings(c:Canvas){
        backdrop(c,currentChapter());fill(c,0xb0030815.toInt(),0f,0f,W,H);val bw=min(W-36,580f);val x=(W-bw)/2;val top=max(18f,(H-620)/2)-scroll;val left=x+20;val ww=bw-40
        skin(c,8,RectF(x,top,x+bw,top+620));text(c,tr("brand"),left,top+33,11f,theme("brass"),false,true);text(c,tr("settings"),left,top+72,32f,theme("parch"),false,true);text(c,tr("language"),left,top+108,15f,theme("parch"),false)
        val langs=listOf("English","Українська","Русский","简体中文");val order=listOf(1,0,2,3);val w2=(ww-8)/2
        for(j in 0..3){val i=order[j];val a=left+j%2*(w2+8);val z=top+121+j/2*50;refButton(c,langs[i],RectF(a,z,a+w2,z+44),if(store.lang==i)12 else 4){store.lang=i}}
        text(c,tr("mode"),left,top+247,15f,theme("parch"),false);modeGrid(c,left,top+258,ww,true);leftWrap(c,tr(modeKey(store.mode)+"D"),left,top+424,ww,13f,alpha(theme("parch"),185))
        refButton(c,tr("sound")+": "+tr(if(store.sound)"on" else "off"),RectF(left,top+454,left+w2,top+498),4,if(store.sound)"sound" else "mute"){store.sound=!store.sound}
        refButton(c,tr("music")+": "+tr(if(store.music)"on" else "off"),RectF(left+w2+8,top+454,left+ww,top+498),4,"sound"){store.music=!store.music;if(store.music)audio.resume()else audio.pause()}
        refButton(c,l("Practice · all levels","Практика · усі рівні","Практика · все уровни","练习 · 全关卡")+(if(store.practice)" ✓" else ""),RectF(left,top+506,left+ww,top+550)){store.practice=!store.practice};refButton(c,tr("back"),RectF(left,top+562,left+126,top+606),5,"back"){screen=settingsBack};maxScroll=max(0f,656-H)
    }
    private fun codex(c:Canvas){
        backdrop(c,store.last/50);fill(c,0xb0030815.toInt(),0f,0f,W,H);val bw=min(W-36,580f);val x=(W-bw)/2;val y=18f-scroll;val names=art.mechanics()
        skin(c,8,RectF(x,y,x+bw,y+98+names.size*82+65));text(c,tr("relics"),x+20,y+47,26f,theme("parch"),false,true,bw-40)
        for((i,k)in names.withIndex()){val z=y+68+i*82;val r=RectF(x+15,z,x+bw-15,z+75);if(r.bottom<0||r.top>H)continue;skin(c,10,r);mechIcon(c,k,x+43,z+37,48f);text(c,tr(k),x+75,z+22,14f,theme("parch"),false,true,bw-100);leftWrap(c,tr(k+"D"),x+75,z+41,bw-100,12f,alpha(theme("parch"),190))}
        refButton(c,tr("back"),RectF(x+20,y+78+names.size*82,x+150,y+122+names.size*82),5,"back"){screen="title"};maxScroll=max(0f,18+98+names.size*82+65-H)
    }
    private fun start(index:Int){
        if(index !in levels.indices)return
        val i=if(store.practice)index else min(index,store.unlocked)
        e=Engine(levels[i],store.mode);store.last=i;page=i/50;screen="intro";barrierMode=false;savedResult=false
        zoom=1f;panX=0f;panY=0f;selectedMirror=null;trail.clear();fx.clear();mirrorAngles.clear();e?.mirrors?.forEach{(p,a)->mirrorAngles[p]=a.toFloat()};doorOpening=0f;lastTrail=0.0;accumulator=0.0;previous=0;lastEvent="";eventAt=0.0
        boardBitmap?.recycle();boardBitmap=null;darknessFog?.dispose();darknessFog=null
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
        val info=art.boardInfo;val unit=info.getInt("unit");val cols=info.getInt("columns");val perPage=info.getInt("perPage");val m=info.getJSONArray("maps").getJSONObject(d.number-1)
        check(m.getInt("w")==d.w&&m.getInt("h")==d.h)
        val indices=m.getJSONArray("tiles");val b=Bitmap.createBitmap(d.w*unit,d.h*unit,Bitmap.Config.ARGB_8888);val c=Canvas(b);val chapter=(d.number-1)/50
        // Identical original static pixels (including chapter motifs, sparkle, bevel outlines and spawn).
        for(y in 0 until d.h)for(x in 0 until d.w){
            val n=indices.getInt(y*d.w+x);val p=n%perPage;val sheet=art.atlas("ref-exact-"+chapter+"-"+n/perPage)
            val sx=p%cols*unit;val sy=p/cols*unit
            tex(c,sheet,Rect(sx,sy,sx+unit,sy+unit),RectF((x*unit).toFloat(),(y*unit).toFloat(),((x+1)*unit).toFloat(),((y+1)*unit).toFloat()))
        };return b
    }
    private fun posX(p:Cell)=boardX+(p.x+.5f)*tile
    private fun posY(p:Cell)=boardY+(p.y+.5f)*tile
    private fun posX(p:Vec)=boardX+p.x.toFloat()*tile
    private fun posY(p:Vec)=boardY+p.y.toFloat()*tile
    private fun drawBoard(c:Canvas,g:Engine){
        val d=g.level
        val stage=measured("stage");stageLeft=stage.left;stageRight=stage.right;stageTop=stage.top;stageBottom=H-(if(wide)720f else 844f)+stage.bottom
        val fit=floor(min((stageRight-stageLeft-28)/d.w,(stageBottom-stageTop-28)/d.h)).coerceAtLeast(5f);tile=fit*zoom;val bw=d.w*tile;val bh=d.h*tile;val maxPanX=max(0f,(bw-(stageRight-stageLeft-18))/2+fit);val maxPanY=max(0f,(bh-(stageBottom-stageTop))/2+fit)
        panX=panX.coerceIn(-maxPanX,maxPanX);panY=panY.coerceIn(-maxPanY,maxPanY);boardX=(stageLeft+stageRight-bw)/2+panX;boardY=(stageTop+stageBottom-bh)/2+panY
        c.save();c.clipRect(stageLeft,stageTop,stageRight,stageBottom)
        val margin=if(wide)12f else 9f;skin(c,13,RectF(boardX-margin,boardY-margin,boardX+bw+margin,boardY+bh+margin))
        val bitmap=boardBitmap?:makeBoard(d).also{boardBitmap=it};paint.shader=null;paint.alpha=255;c.drawBitmap(bitmap,null,RectF(boardX,boardY,boardX+bw,boardY+bh),paint)
        val brass=theme("brass");val cyan=theme("cyan");val coral=theme("coral")
        
        val px=posX(g.position);val py=posY(g.position)
        paint.shader=RadialGradient(px,py,tile*3.6f,intArrayOf(alpha(if(g.charge>0)blue else brass,63),0),null,Shader.TileMode.CLAMP);c.drawCircle(px,py,tile*3.6f,paint);paint.shader=null
        val ink=theme("ink");val parch=theme("parch")
        for(p in g.lasers){
            val horizontal=d.tile(p+Cell(-1,0))=='#'&&d.tile(p+Cell(1,0))=='#'
            val period=d.laserPeriod;val phase=(g.time+if(d.tile(p)=='l')period/2 else 0.0)%period
            val off=if(horizontal)Cell(1,0)else Cell(0,1)
            val endA=d.tile(Cell(p.x-off.x,p.y-off.y)) !in "Ll";val endB=d.tile(Cell(p.x+off.x,p.y+off.y)) !in "Ll"
            fx.laser(c,posX(p),posY(p),tile,horizontal,g.laserOn(p),phase>period-.45,endA,endB,coral,brass,t,p.x)
        }
        for(p in g.portals.keys)fx.portal(c,posX(p),posY(p),tile,d.tile(p)-'0',t)
        for(p in d.cells("D"))fx.door(c,posX(p),posY(p),tile,brass,ink,theme("ink3"),doorOpening)
        for(p in g.traps)fx.trap(c,posX(p),posY(p),tile,coral,ink,t)
        for(p in g.specials){if(d.tile(p)=='G'){fx.gravity(c,posX(p),posY(p),tile,t);continue};val index=when(d.tile(p)){'C'->15;'P'->if(g.pulseOn(p))16 else 17;'F'->18;'V'->19;'A'->20;'B'->if(p in g.broken)24 else if(p in g.cracked)23 else 22;else->15};objectArt(c,index,posX(p),posY(p));if(d.tile(p)=='A'&&g.respawn==p)text(c,"✓",posX(p),posY(p)+tile*.36f,tile*.16f,parch,bold=true)}
        for(p in g.bonuses)fx.bonus(c,posX(p),posY(p),tile,brass,parch,t,p.x+.5)
        for(p in g.keys)fx.key(c,posX(p),posY(p),tile,brass,t)
        for(p in g.targets)objectArt(c,if(d.tile(p)=='o')if(g.charge>0)2 else 1 else 0,posX(p),posY(p)+if(d.tile(p)=='*')(sin(t*3)*tile*.025).toFloat()else 0f)
        for((p,angle) in g.mirrors){objectArt(c,5,posX(p),posY(p),mirrorAngles[p]?:angle.toFloat());if(p==selectedMirror)fx.selection(c,posX(p),posY(p),tile,brass,t)}
        for(p in g.barriers)objectArt(c,12,posX(p),posY(p))
        for(s in d.guards){val p=s.at(g.time);val z=s.at(g.time+.04);val dx=z.x-p.x;val dy=z.y-p.y;val len=hypot(dx,dy).coerceAtLeast(.00001);fx.guard(c,posX(p),posY(p),tile,coral,ink,parch,dx/len,dy/len,t)}
        g.hint?.let{route->var last=g.position;for(m in route.moves){for(p in m.path){val p2=p.center();if(last.distance(p2)<=8&&(!m.portal||last.distance(p2)<=1.6)){
            paint.style=Paint.Style.STROKE;paint.strokeWidth=tile*.035f;paint.color=alpha(brass,180);paint.pathEffect=DashPathEffect(floatArrayOf(tile*.1f,tile*.1f),(-t*tile*.6).toFloat());c.drawLine(posX(last),posY(last),posX(p2),posY(p2),paint);paint.pathEffect=null;paint.style=Paint.Style.FILL};last=p2}}
            route.moves.firstOrNull()?.let{m->circle(c,posX(m.aim),posY(m.aim),tile*(.34f+.03f*sin(t*5).toFloat()),gold,tile*.045f);m.mirror?.let{p->circle(c,posX(p),posY(p),tile*.43f,blue,tile*.03f)}}
        }
        g.goal?.let{p->
            paint.style=Paint.Style.STROKE;paint.strokeWidth=tile*.03f;paint.color=alpha(parch,77);paint.pathEffect=DashPathEffect(floatArrayOf(tile*.12f,tile*.1f),0f)
            c.drawLine(px,py,posX(p),posY(p),paint);paint.pathEffect=DashPathEffect(floatArrayOf(tile*.08f,tile*.08f),(t*tile*.32).toFloat());paint.color=alpha(parch,153);c.drawCircle(posX(p),posY(p),tile*.16f,paint);paint.pathEffect=null;paint.style=Paint.Style.FILL
        }
        var last:TrailPoint?=null
        paint.xfermode=PorterDuffXfermode(PorterDuff.Mode.ADD)
        for(tr in trail){last?.let{a->if(a.position.distance(tr.position)<1.8){val f=(tr.life/2.5).coerceIn(0.0,1.0).toFloat();val col=if(tr.charged)blue else brass;line(c,posX(a.position),posY(a.position),posX(tr.position),posY(tr.position),alpha(col,(255*.16*f).toInt()),tile*.19f*(.58f*f+.14f));line(c,posX(a.position),posY(a.position),posX(tr.position),posY(tr.position),alpha(Color.WHITE,(255*.12*f).toInt()),tile*.19f*(.15f*f+.03f))}};last=tr}
        paint.xfermode=null
        fx.draw(c,boardX,boardY,tile)
        if(g.mode==GameMode.DARKNESS){
            val fog=darknessFog?:DarknessFog(d.w,d.h).also{darknessFog=it}
            fog.update(g.position.x,g.position.y)
            fog.draw(c,RectF(boardX,boardY,boardX+d.w*tile,boardY+d.h*tile),px,py,tile,if(g.charge>0)blue else brass,!g.lost)
        }
        if(!g.lost){objectArt(c,if(g.charge>0)4 else 3,px,py,0f,if(g.inv>0)((if(g.mode==GameMode.DARKNESS).78+.22*abs(sin(t*14)) else .35+.65*abs(sin(t*14)))*255).toInt() else 255);if(g.charge>0){paint.style=Paint.Style.STROKE;paint.strokeWidth=tile*.035f;paint.color=blue;paint.pathEffect=DashPathEffect(floatArrayOf(tile*.1f,tile*.07f),(t*tile*.4).toFloat());c.drawCircle(px,py,tile*.33f,paint);paint.pathEffect=null;paint.style=Paint.Style.FILL}}
        if(g.mode!=GameMode.DARKNESS&&screen=="game"){val s=d.spawn;fx.veil(c,RectF(boardX,boardY,boardX+bw,boardY+bh),posX(s),posY(s),tile)}
        if(fx.flash>0)fill(c,alpha(coral,(255*fx.flash*.32).toInt()),boardX,boardY,boardX+bw,boardY+bh)
        c.restore()
    }
    private fun hintText(g:Engine):String{
        if(g.waitingForSafe)return l("Waiting for a safe crossing…","Очікуємо безпечний прохід…","Ожидание безопасного прохода…","等待安全通行…")
        if(g.hintEnabled){
            val r=g.hint;val m=r?.moves?.firstOrNull()
            return when{
                m==null->l("No safe route. Tap Restart to restore this chamber.","Немає шляху. Натисніть «Заново» для відновлення зали.","Нет безопасного пути. Нажмите «Заново», чтобы восстановить зал.","没有安全路线，点击重来恢复密室。")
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
        val g=e?:return;val d=g.level;backdrop(c,(d.number-1)/50);drawBoard(c,g);val parch=theme("parch");val brass=theme("brass")
        val header=if(wide)72f else 43f;line(c,8f,8f,8f,header,brass,1.7f);val titleX=if(wide)65f else 15f;if(wide)sprite(c,"logo",34f,35f,47f)
        text(c,(tr("chapter")+" "+((d.number-1)/50+1)+" · "+tr("level")+" "+d.number+"/1000").uppercase(),titleX,22f,11f,parch,false,true,if(wide)W*.30f else W-105);text(c,levelName(d),titleX,40f,if(wide)23f else 16f,parch,false,true,if(wide)W*.30f else W-105)
        iconButton(c,"settings",measured("gameSettings")){settingsBack="pause";screen="settings"};iconButton(c,"pause",measured("pauseBtn")){screen="pause"}
        val sy=measured("stat0").top
        val labels=listOf(tr("score"),tr("lives"),tr("objectives"),tr("time")+" · "+fmt(d.par.toDouble()))
        for(i in 0..3){val r=measured("stat"+i);val sw=r.width();skin(c,0,r);text(c,labels[i].uppercase(),r.centerX(),sy+16,if(wide)11f else 9.5f,parch,maxWidth=sw-6)
            when(i){0->text(c,g.score.toString(),r.centerX(),r.bottom-11,18f,parch,bold=true);1->{val n=if(g.mode==GameMode.SURVIVAL)1 else 3;for(j in 0 until n){val a=r.centerX()+(j-(n-1)*.5f)*18;val y=r.bottom-16;poly(c,listOf(a to y-8,a+8 to y,a to y+8,a-8 to y),if(j<g.lives)brass else theme("ink"));line(c,a-7,y,a,y-7,alpha(parch,200),1f);line(c,a,y-7,a+7,y,alpha(parch,200),1f)}};2->text(c,(d.cells("*o").size-g.targets.size).toString()+"/"+d.cells("*o").size,r.centerX(),r.bottom-11,18f,parch,bold=true);3->text(c,fmt(if(g.mode==GameMode.TRIAL)d.par-g.time else g.time),r.centerX(),r.bottom-11,18f,parch,bold=true)}
        }
        if(wide){if(W>1050){val r=RectF(8f,H*.36f,stageLeft-10,H*.65f);skin(c,9,r);sprite(c,"logo",r.centerX(),r.top+46,62f);text(c,tr("chapter")+" "+((d.number-1)/50+1),r.centerX(),r.top+95,12f,brass);text(c,art.realm((d.number-1)/50,store.lang),r.centerX(),r.top+121,18f,parch,bold=true,maxWidth=r.width()-16);text(c,tr(modeKey(g.mode)),r.centerX(),r.top+150,12f,parch)}
            val r=RectF(W-188,H*.32f,W-8,H*.70f);skin(c,9,r);text(c,tr("objectives"),r.centerX(),r.top+28,18f,parch,bold=true,maxWidth=r.width()-10);text(c,tr("goalText"),r.centerX(),r.top+52,11f,parch,maxWidth=r.width()-14)
            for((i,a)in listOf('*','o').withIndex()){val all=d.cells(a.toString()).size;if(all==0)continue;val z=r.top+80+i*54;sprite(c,if(a=='*')"star"else "prism",r.left+28,z,32f);val got=all-g.targets.count{d.tile(it)==a};text(c,"$got/$all",r.right-28,z+4,14f,parch);fill(c,theme("ink"),r.left+52,z+13,r.right-15,z+19);fill(c,brass,r.left+52,z+13,r.left+52+(r.width()-67)*got/all,z+19)}
        }else{val y=H-140;val all=d.cells("*").size;val prism=d.cells("o").size;val cx=W/2;val s=if(prism>0)cx-47 else cx-12;sprite(c,"star",s-7,y+2,22f);text(c,(all-g.targets.count{d.tile(it)=='*'}).toString()+"/"+all,s+22,y+6,11f,parch);if(prism>0){sprite(c,"prism",cx+35,y+2,22f);text(c,(prism-g.targets.count{d.tile(it)=='o'}).toString()+"/"+prism,cx+61,y+6,11f,parch)}}
        val guide=if(g.hintEnabled||barrierMode)hintText(g)else if(g.time<3.2)tr("guide")else "";if(guide.isNotEmpty()){val maxw=min(if(wide)420f else 210f,stageRight-stageLeft-12);val center=(stageLeft+stageRight)/2;val ht=if(guide.length>58)76f else 50f;val r=RectF(center-maxw/2,stageTop+7,center+maxw/2,stageTop+7+ht);skin(c,14,r);wrapped(c,guide,center,r.top+23,maxw-27,14f,parch)}
        val keys=listOf("restartGame","aimMode","barrierMode","rotL","rotR","stopBtn","hintBtn")
        val names=listOf(tr("restart"),tr("aim"),tr("barrier")+" "+g.barriers.size+"/3",tr("left"),tr("right"),tr("stop"),tr("hint"))
        val artNames=listOf("redo","orb","ice","ccw","cw","water","prism")
        skin(c,2,measured(".seg"))
        for(i in keys.indices)relic(c,names[i],artNames[i],measured(keys[i]),enabled=i !in 3..4||selectedMirror!=null,selected=(i==1&&!barrierMode||i==2&&barrierMode)){dockAction(i,g)}
        if(g.won||g.lost){if(!savedResult){savedResult=true;if(g.won)store.win(g);screen="result"}}
    }
    private fun dockAction(i:Int,g:Engine){when(i){0->start(g.level.number-1);1->barrierMode=false;2->barrierMode=true;3->selectedMirror?.let{g.rotate(it,-45)};4->selectedMirror?.let{g.rotate(it,45)};5->g.brake();6->{barrierMode=false;if(g.hintEnabled&&g.hint!=null)g.hideHint()else{if(g.requestHint()==null&&g.barriers.isNotEmpty()){g.barriers.toList().forEach{g.toggleBarrier(it)};g.requestHint()}}}}}
    private fun card(c:Canvas,kind:String){
        val g=e?:return;val d=g.level;backdrop(c,(d.number-1)/50);drawBoard(c,g);fill(c,0xb0030815.toInt(),0f,0f,W,H)
        val bw=min(W-36,580f);val x=(W-bw)/2;val left=x+20;val ww=bw-40;val col=theme("brass");val parch=theme("parch")
        val mechs=art.levelMechanics(d)
        val height=if(kind=="intro")max(350f,328f+mechs.size*66)else if(kind=="pause")300f else 440f
        val y=max(18f,(H-height)/2)-scroll;skin(c,8,RectF(x,y,x+bw,y+height));text(c,(tr("chapter")+" "+((d.number-1)/50+1)+" · "+tr("level")+" "+d.number+" · "+tr(modeKey(g.mode))).uppercase(),left,y+32,10.5f,col,false,true,ww)
        when(kind){
            "intro"->{text(c,levelName(d),left,y+70,30f,parch,false,true,ww);leftWrap(c,tr(modeKey(g.mode)+"D"),left,y+97,ww,13f,alpha(parch,185))
                val tip=RectF(left,y+132,left+ww,y+225);skin(c,10,tip);text(c,tr("tip").uppercase(),left+10,y+151,11f,col,false,true);leftWrap(c,art.levelTip(d,store.lang),left+10,y+170,ww-20,13f,parch)
                for((i,m)in mechs.withIndex()){val z=y+235+i*66;skin(c,10,RectF(left,z,left+ww,z+59));mechIcon(c,m,left+29,z+29,43f);text(c,tr(m),left+58,z+20,14f,parch,false,true,ww-70);leftWrap(c,tr(m+"D"),left+58,z+37,ww-70,11f,alpha(parch,180))}
                val bottom=y+239+mechs.size*66;text(c,tr("par")+": "+fmt(d.par.toDouble()),left,bottom+13,12f,col,false);refButton(c,tr("begin"),RectF(left,bottom+24,left+ww*.58f,bottom+68),5,"play"){screen="game";previous=0L};refButton(c,tr("atlas"),RectF(left+ww*.60f,bottom+24,left+ww,bottom+68),4,"map"){screen="atlas"}}
            "pause"->{text(c,tr("pause"),left,y+77,34f,parch,false,true);refButton(c,tr("resume"),RectF(left,y+100,left+ww,y+145),5,"play"){screen="game";previous=0};refButton(c,tr("restart"),RectF(left,y+155,left+ww/2-4,y+200),4,"redo"){start(d.number-1)};refButton(c,tr("settings"),RectF(left+ww/2+4,y+155,left+ww,y+200),4,"settings"){settingsBack="pause";screen="settings"};refButton(c,tr("atlas"),RectF(left,y+210,left+ww,y+255),4,"map"){screen="atlas"}}
            else->{text(c,tr(if(g.won)"victory" else "defeat"),left,y+77,30f,parch,false,true,ww);for(i in 0..2)sprite(c,"star",W/2+(i-1)*65,y+137,if(i==1)72f else 56f,if(i<g.stars())255 else 65)
                val lines=listOf(tr("objectives") to ((d.cells("*o").size-g.targets.size).toString()+"/"+d.cells("*o").size),tr("lives") to g.lives.toString(),tr("time") to fmt(g.time));for((i,row)in lines.withIndex()){val z=y+205+i*34;text(c,row.first,left,z,14f,alpha(parch,180),false);text(c,row.second,left+ww-32,z,14f,parch);line(c,left,z+9,left+ww,z+9,alpha(col,75))}
                text(c,tr("total").uppercase(),left,y+328,12f,col,false,true);text(c,g.score.toString(),left+ww-50,y+331,31f,col,bold=true)
                val next=g.won&&d.number<1000&&(store.practice||d.number<=store.unlocked)
                refButton(c,tr(if(next)"next"else "retry"),RectF(left,y+350,left+ww*.60f,y+397),5,if(next)"next"else "redo"){start(if(next)d.number else d.number-1)};refButton(c,tr("atlas"),RectF(left+ww*.62f,y+350,left+ww,y+397),4,"map"){screen="atlas"}}
        };maxScroll=max(0f,height+36-H)
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas);if(width<=0||height<=0)return
        val now=System.nanoTime();val dt=if(previous==0L)0.0 else ((now-previous)/1e9).coerceIn(0.0,.05);previous=now
        if(!suspended)t+=dt
        if(screen=="game"&&!suspended){e?.let{g->
            val oldScore=g.score;val oldCharge=g.charge;val oldPos=g.position;val oldLives=g.lives
            var portal=false;var mirror=false;var wall=false
            accumulator+=dt;while(accumulator>=1.0/120){
                val old=g.position;g.step(1.0/120);accumulator-=1.0/120
                val event=g.consumeEvent()
                if(event.isNotEmpty()&&(event!=lastEvent||t-eventAt>.10)){audio.play(event);lastEvent=event;eventAt=t}
                if(event=="portal"||old.distance(g.position)>1.8){portal=true;trail.clear();fx.burst(old,blue,12);fx.burst(g.position,blue,12)}
                if(event=="mirror")mirror=true
                if(event=="wall")wall=true
            }
            if(mirror||g.charge>oldCharge+.3)fx.burst(g.position,blue,10,2.0)
            if(wall&&t-eventAt<.12)fx.burst(g.position,cream,4,1.4,.03)
            if(g.lives<oldLives){fx.damage(g.damageAt?:oldPos,theme("coral"));trail.clear()}
            if(g.score>oldScore){fx.burst(g.position,if(g.charge>0)blue else theme("brass"));fx.points(g.position,g.score-oldScore,theme("parch"))}
            for((cell,angle) in g.mirrors){val old=mirrorAngles[cell]?:angle.toFloat();val delta=((angle-old+270f)%180f)-90f;mirrorAngles[cell]=old+delta*min(1f,(dt*14).toFloat())}
            if(g.key)doorOpening=min(1f,doorOpening+(dt*1.6).toFloat())
            for(tr in trail)tr.life-=dt*(if(g.moving).42 else 1.05)
            if(g.moving&&g.time-lastTrail>.032){trail.addLast(TrailPoint(g.position,2.5,g.charge>0));lastTrail=g.time}
            while(trail.isNotEmpty()&&(trail.size>78||trail.first().life<=0))trail.removeFirst()
            fx.update(dt)
        }}else accumulator=0.0
        ui=(if(width>height)min(width/1100f,height/650f)else width/390f).coerceAtLeast(.3f);W=width/ui;H=height/ui;if(oldScreen!=screen){scroll=0f;maxScroll=0f;oldScreen=screen};canvas.save();canvas.scale(ui,ui);hits.clear()
        when(screen){
            "loading"->loading(canvas)
            "error"->{backdrop(canvas,0);text(canvas,"Fold Atlas",W/2,H*.4f,30f,gold,bold=true);wrapped(canvas,errorMessage,W/2,H*.46f,W-40)}
            "title"->title(canvas)
            "atlas"->atlas(canvas)
            "settings"->settings(canvas)
            "codex"->codex(canvas)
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
            MotionEvent.ACTION_MOVE->{if(screen in listOf("title","atlas","settings","codex","intro","pause","result")&&event.pointerCount==1){if(hypot(x-downX,y-downY)>7)dragged=true;if(dragged){scroll=(scroll+dragY-y).coerceIn(0f,maxScroll)}};if(screen=="game"&&zoom>1&&event.pointerCount==1&&!scaleDetector.isInProgress&&downY in stageTop..stageBottom){if(hypot(x-downX,y-downY)>7)dragged=true;if(dragged){panX+=x-dragX;panY+=y-dragY}};dragX=x;dragY=y;return true}
            MotionEvent.ACTION_UP->{if(!dragged&&!scaleDetector.isInProgress){val hit=hits.lastOrNull{it.r.contains(x,y)};if(hit!=null){hit.action();audio.play("aim")}
                else if(screen=="game"&&y in stageTop..stageBottom&&x in stageLeft..stageRight){val p=Cell(floor((x-boardX)/tile).toInt(),floor((y-boardY)/tile).toInt());e?.let{g->if(p.x in 0 until g.level.w&&p.y in 0 until g.level.h){if(p in g.mirrors&&!barrierMode)selectedMirror=p;g.tap(p,barrierMode)}}}
                performClick()};invalidate();return true}
            MotionEvent.ACTION_CANCEL->{dragged=false;return true}
        };return true
    }
    override fun performClick():Boolean{super.performClick();return true}
    fun suspendGame(){suspended=true;if(screen=="game")screen="pause";audio.pause();store.persist()}
    fun resumeGame(){suspended=false;previous=0;if(levels.isNotEmpty())audio.resume();invalidate()}
    fun dispose(){disposed=true;audio.destroy();boardBitmap?.recycle();darknessFog?.dispose();darknessFog=null}
    fun back():Boolean{when(screen){"game"->screen="pause";"pause"->screen="game";"settings"->screen=settingsBack;"atlas","codex"->screen="title";"intro","result"->screen="atlas";"title"->return false;"loading"->return false;else->return false};invalidate();return true}
}
