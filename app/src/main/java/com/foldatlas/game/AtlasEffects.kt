package com.foldatlas.game

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

/** Continuous, resolution-independent versions of the original Canvas effects. */
internal class AtlasEffects {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val colors=intArrayOf(0xff77c7ff.toInt(),0xffffca69.toInt(),0xffc9a3ff.toInt(),0xff1beaff.toInt(),0xff77ff91.toInt(),0xffff8bd6.toInt(),0xffff9855.toInt(),0xffb9faff.toInt(),0xffe6f5ff.toInt())
    private fun a(col:Int,alpha:Double)=Color.argb((alpha.coerceIn(0.0,1.0)*255).toInt(),Color.red(col),Color.green(col),Color.blue(col))
    private fun fill(c:Canvas,x:Float,y:Float,r:Float,col:Int){p.shader=null;p.pathEffect=null;p.style=Paint.Style.FILL;p.color=col;c.drawCircle(x,y,r,p)}
    private fun stroke(c:Canvas,x:Float,y:Float,r:Float,col:Int,width:Float,dash:FloatArray?=null,phase:Float=0f){p.shader=null;p.style=Paint.Style.STROKE;p.strokeWidth=width;p.color=col;p.pathEffect=dash?.let{DashPathEffect(it,phase)};c.drawCircle(x,y,r,p);p.pathEffect=null;p.style=Paint.Style.FILL}
    private fun seg(c:Canvas,x:Float,y:Float,z:Float,w:Float,col:Int,width:Float,dash:FloatArray?=null,phase:Float=0f){p.shader=null;p.style=Paint.Style.STROKE;p.strokeWidth=width;p.strokeCap=Paint.Cap.ROUND;p.color=col;p.pathEffect=dash?.let{DashPathEffect(it,phase)};c.drawLine(x,y,z,w,p);p.pathEffect=null;p.style=Paint.Style.FILL}
    private fun halo(c:Canvas,x:Float,y:Float,r:Float,col:Int,strength:Double){p.style=Paint.Style.FILL;p.color=Color.WHITE;p.shader=RadialGradient(x,y,r,intArrayOf(a(col,strength),a(col,strength*.27),0),floatArrayOf(0f,.4f,1f),Shader.TileMode.CLAMP);c.drawCircle(x,y,r,p);p.shader=null}
    private inline fun unit(c:Canvas,x:Float,y:Float,s:Float,block:()->Unit){c.save();c.translate(x,y);c.scale(s,s);block();c.restore()}
    fun portal(c:Canvas,x:Float,y:Float,s:Float,tag:Int,t:Double){
        val col=colors[(tag-1).coerceIn(0,8)]
        unit(c,x,y,s){
            halo(c,0f,0f,.57f,col,.37)
            c.save();c.rotate((t*1.2*180/PI).toFloat());stroke(c,0f,0f,.37f,col,.04f,floatArrayOf(.12f,.08f))
            c.rotate((-t*2.6*180/PI).toFloat());stroke(c,0f,0f,.26f,col,.03f,floatArrayOf(.05f,.06f))
            halo(c,0f,0f,.24f,col,.9)
            for(i in 0..2){val ang=t*2+i*2*PI/3;fill(c,(cos(ang)*.31).toFloat(),(sin(ang)*.31).toFloat(),.03f,col)}
            c.restore()
            fill(c,0f,0f,.155f,0xe6050c19.toInt())
            p.color=Color.WHITE;p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.DEFAULT_BOLD;p.textSize=.21f
            c.drawText(tag.toString(),0f,.008f-(p.ascent()+p.descent())/2,p)
            val badge=when(tag){4->"⚡";5->"■";6->"↻";else->""}
            if(badge.isNotEmpty()){p.textSize=.18f;c.drawText(badge,0f,.48f-(p.ascent()+p.descent())/2,p)}
        }
    }
    fun trap(c:Canvas,x:Float,y:Float,s:Float,col:Int,ink:Int,t:Double){unit(c,x,y,s){
        val path=Path()
        for(i in 0..17){val ang=-t*.7-PI/2+i*PI/9;val r=if(i%2==0).36 else .36*.68;val xx=(cos(ang)*r).toFloat();val yy=(sin(ang)*r).toFloat();if(i==0)path.moveTo(xx,yy)else path.lineTo(xx,yy)}
        path.close();p.shader=null;p.style=Paint.Style.FILL;p.color=a(col,.14);c.drawPath(path,p);p.style=Paint.Style.STROKE;p.strokeWidth=.03f;p.color=a(col,.85);c.drawPath(path,p);p.style=Paint.Style.FILL
        halo(c,0f,0f,.48f,col,.45);val r=(.13+.02*sin(t*5)).toFloat();fill(c,0f,0f,r,ink);stroke(c,0f,0f,r,col,.04f)
    }}
    fun guard(c:Canvas,x:Float,y:Float,s:Float,col:Int,ink:Int,parch:Int,dx:Double,dy:Double,t:Double){unit(c,x,y,s){
        c.save();c.rotate((t*1.6*180/PI).toFloat());stroke(c,0f,0f,.42f,a(col,.55),.025f,floatArrayOf(.06f,.06f));c.restore()
        halo(c,0f,0f,.55f,col,.48);fill(c,0f,0f,.23f,col);fill(c,(dx*.07).toFloat(),(dy*.07).toFloat(),.12f,ink);fill(c,(dx*.1).toFloat(),(dy*.1).toFloat(),.045f,parch)
    }}
    fun key(c:Canvas,x:Float,y:Float,s:Float,col:Int,t:Double){unit(c,x,y,s){
        val by=(sin(t*3)*.04).toFloat();halo(c,0f,by,.4f,col,.32);stroke(c,-.14f,by,.11f,col,.06f);seg(c,-.03f,by,.27f,by,col,.06f);seg(c,.18f,by,.18f,by+.1f,col,.06f);seg(c,.27f,by,.27f,by+.12f,col,.06f)
    }}
    fun bonus(c:Canvas,x:Float,y:Float,s:Float,col:Int,parch:Int,t:Double,cellX:Double){unit(c,x,y,s){
        val by=(sin(t*3+cellX)*.04).toFloat();halo(c,0f,by,.3f,col,.35);stroke(c,0f,by,.13f,col,.04f);fill(c,0f,by,.045f,parch)
        for(i in 0..3){val ang=t*1.5+i*PI/2;seg(c,(cos(ang)*.2).toFloat(),by+(sin(ang)*.2).toFloat(),(cos(ang)*.28).toFloat(),by+(sin(ang)*.28).toFloat(),col,.025f)}
    }}
    fun gravity(c:Canvas,x:Float,y:Float,s:Float,t:Double){unit(c,x,y,s){
        val col=0xff7ab7ff.toInt();halo(c,0f,0f,.48f,col,.30);stroke(c,0f,0f,.39f,col,.045f)
        c.save();for(i in 0..2){c.rotate(((t*.7+i*1.9)*180/PI).toFloat());seg(c,.1f,0f,.29f,0f,a(col,.8-i*.18),.03f)};c.restore()
        halo(c,0f,0f,.25f,col,.65);halo(c,0f,0f,.12f,Color.WHITE,.85)
        p.color=0xfffff3d4.toInt();p.typeface=Typeface.DEFAULT_BOLD;p.textAlign=Paint.Align.CENTER;p.textSize=.16f;c.drawText("↺",0f,.32f-(p.ascent()+p.descent())/2,p)
    }}
    fun laser(c:Canvas,x:Float,y:Float,s:Float,horizontal:Boolean,on:Boolean,warn:Boolean,endA:Boolean,endB:Boolean,col:Int,brass:Int,t:Double,cellX:Int){unit(c,x,y,s){
        val x1=if(horizontal)-.5f else 0f;val y1=if(horizontal)0f else -.5f
        val x2=if(horizontal).5f else 0f;val y2=if(horizontal)0f else .5f
        p.style=Paint.Style.FILL;p.color=brass
        if(endA)c.drawRect(x1-.09f,y1-.05f,x1+.09f,y1+.05f,p)
        if(endB)c.drawRect(x2-.09f,y2-.05f,x2+.09f,y2+.05f,p)
        if(on){seg(c,x1,y1,x2,y2,a(col,.14),.26f);seg(c,x1,y1,x2,y2,col,(.1+sin(t*40+cellX)*.018).toFloat());seg(c,x1,y1,x2,y2,0xe6ffece2.toInt(),.03f)}
        else if(warn)seg(c,x1,y1,x2,y2,a(col,.35+.45*abs(sin(t*28))),.035f,floatArrayOf(.08f,.07f))
        else seg(c,x1,y1,x2,y2,a(col,.22),.025f,floatArrayOf(.03f,.09f))
    }}
    fun door(c:Canvas,x:Float,y:Float,s:Float,brass:Int,ink:Int,ink3:Int,opening:Float){unit(c,x,y,s){
        if(opening>=1){p.style=Paint.Style.STROKE;p.color=a(brass,.25);p.strokeWidth=.02f;p.pathEffect=DashPathEffect(floatArrayOf(.05f,.05f),0f);c.drawRect(-.42f,-.42f,.42f,.42f,p);p.pathEffect=null;p.style=Paint.Style.FILL}
        else{val o=opening;p.style=Paint.Style.FILL;p.color=a(ink3,1-o*.7.toDouble());c.drawRect(-.47f,-.47f,.47f,.47f,p);c.save();c.clipRect(-.47f,-.47f,.47f,.47f)
            for(i in 0..3){val z=-.3f+i*.2f;seg(c,z,-.5f-o,z,.5f-o,a(brass,1-o*.7.toDouble()),.05f)}
            p.style=Paint.Style.STROKE;p.strokeWidth=.03f;p.color=a(brass,1-o*.7.toDouble());c.drawRect(-.42f,-.42f-o,.42f,.42f-o,p);p.style=Paint.Style.FILL;fill(c,0f,-.05f-o,.08f,ink);c.restore()}
    }}
    fun selection(c:Canvas,x:Float,y:Float,s:Float,col:Int,t:Double){unit(c,x,y,s){c.save();c.rotate((t*.8*180/PI).toFloat());stroke(c,0f,0f,.47f,col,.025f,floatArrayOf(.07f,.06f));c.restore()}}
    private data class Particle(var x:Double,var y:Double,var vx:Double,var vy:Double,var life:Double,val max:Double,val color:Int,val size:Double)
    private data class Floater(val x:Double,var y:Double,val text:String,val color:Int,var life:Double=1.2)
    private val particles=ArrayList<Particle>()
    private val floaters=ArrayList<Floater>()
    private val rng=Random(1827)
    var flash=0.0;private set
    var reveal=0.0;private set
    fun clear(){particles.clear();floaters.clear();flash=0.0;reveal=0.0}
    fun burst(pos:Vec,col:Int,n:Int=14,speed:Double=2.5,size:Double=.05){repeat(n){val ang=rng.nextDouble()*2*PI;val v=speed*(.3+rng.nextDouble()*.9);val life=.4+rng.nextDouble()*.45;particles.add(Particle(pos.x,pos.y,cos(ang)*v,sin(ang)*v,life,life,col,size))};while(particles.size>220)particles.removeAt(0)}
    fun points(pos:Vec,n:Int,col:Int){if(n>0)floaters.add(Floater(pos.x,pos.y-.2,"+$n",col))}
    fun damage(pos:Vec,col:Int){flash=.75;burst(pos,col,24,3.1,.065)}
    fun update(dt:Double){for(q in particles){q.x+=q.vx*dt;q.y+=q.vy*dt;val f=exp(-2.6*dt);q.vx*=f;q.vy*=f;q.life-=dt};particles.removeAll{it.life<=0}
        for(q in floaters){q.y-=dt*.7;q.life-=dt};floaters.removeAll{it.life<=0};flash=max(0.0,flash-dt*1.4);reveal+=dt}
    fun draw(c:Canvas,left:Float,top:Float,s:Float){c.save();c.translate(left,top);c.scale(s,s);p.xfermode=PorterDuffXfermode(PorterDuff.Mode.ADD)
        for(q in particles){val f=(q.life/q.max).coerceIn(0.0,1.0);fill(c,q.x.toFloat(),q.y.toFloat(),(q.size*(.4+.6*f)).toFloat(),a(q.color,f))}
        p.xfermode=null
        p.typeface=Typeface.DEFAULT_BOLD;p.textSize=.4f;p.textAlign=Paint.Align.CENTER
        for(q in floaters){p.color=a(q.color,(q.life/.6).coerceIn(0.0,1.0));c.drawText(q.text,q.x.toFloat(),q.y.toFloat(),p)}
        c.restore()
    }
    fun veil(c:Canvas,r:RectF,x:Float,y:Float,s:Float){if(reveal>=1.3)return
        val radius=(hypot(r.width(),r.height())+2*s)*(1-(1-(reveal/1.3).coerceIn(0.0,1.0)).pow(3.0)).toFloat()+.01f
        val start=max(0f,1-2*s/radius)
        p.style=Paint.Style.FILL;p.color=Color.WHITE;p.shader=RadialGradient(x,y,radius,intArrayOf(0x000f182a,0xff0f182a.toInt()),floatArrayOf(start,1f),Shader.TileMode.CLAMP);c.drawRect(r,p);p.shader=null
    }
}
