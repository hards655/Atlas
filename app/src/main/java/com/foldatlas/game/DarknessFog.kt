package com.foldatlas.game

import android.graphics.*
import kotlin.math.hypot

/** Native equivalent of HTML v14's separate 32px/cell fog layers. */
internal class DarknessFog(width:Int,height:Int) {
    companion object {
        const val PPU=32
        const val RADIUS=4
        const val MEMORY_ALPHA=122
    }
    private val memory=Bitmap.createBitmap(width*PPU,height*PPU,Bitmap.Config.ARGB_8888)
    private val overlay=Bitmap.createBitmap(width*PPU,height*PPU,Bitmap.Config.ARGB_8888)
    private val memoryCanvas=Canvas(memory)
    private val overlayCanvas=Canvas(overlay)
    private val stamp=Bitmap.createBitmap(2*RADIUS*PPU,2*RADIUS*PPU,Bitmap.Config.ARGB_8888)
    private val stampPaint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val erasePaint=Paint(Paint.FILTER_BITMAP_FLAG).apply{xfermode=PorterDuffXfermode(PorterDuff.Mode.DST_OUT)}
    private val outputPaint=Paint(Paint.FILTER_BITMAP_FLAG)
    private val bloomPaint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var lastX=Double.NaN;private var lastY=Double.NaN
    private var drawnX=Double.NaN;private var drawnY=Double.NaN
    init {
        val r=(RADIUS*PPU).toFloat()
        stampPaint.shader=RadialGradient(r,r,r,intArrayOf(Color.WHITE,Color.WHITE,Color.argb(250,255,255,255),Color.argb(209,255,255,255),Color.argb(112,255,255,255),Color.argb(26,255,255,255),0x00ffffff),floatArrayOf(0f,.68f,.76f,.84f,.91f,.97f,1f),Shader.TileMode.CLAMP)
        Canvas(stamp).drawRect(0f,0f,2*r,2*r,stampPaint)
        stampPaint.shader=null
    }
    fun update(x:Double,y:Double) {
        val left=(x*PPU-stamp.width/2).toFloat();val top=(y*PPU-stamp.height/2).toFloat()
        if(!lastX.isFinite()||hypot(x-lastX,y-lastY)>=.14){
            memoryCanvas.drawBitmap(stamp,left,top,stampPaint);lastX=x;lastY=y
        }
        if(x==drawnX&&y==drawnY)return
        drawnX=x;drawnY=y
        // Never erase pixels on the game canvas. Only cut holes in this opaque fog bitmap.
        overlay.eraseColor(0xff03060d.toInt())
        erasePaint.alpha=MEMORY_ALPHA;overlayCanvas.drawBitmap(memory,0f,0f,erasePaint)
        erasePaint.alpha=255;overlayCanvas.drawBitmap(stamp,left,top,erasePaint)
    }
    fun draw(canvas:Canvas,board:RectF,playerX:Float,playerY:Float,tile:Float,color:Int,alive:Boolean) {
        canvas.drawBitmap(overlay,null,board,outputPaint)
        if(alive){
            fun tint(a:Int)=Color.argb(a,Color.red(color),Color.green(color),Color.blue(color))
            val r=tile*2.55f
            bloomPaint.shader=RadialGradient(playerX,playerY,r,intArrayOf(tint(33),tint(33),tint(11),tint(0)),floatArrayOf(0f,.12f/2.55f,.42f,1f),Shader.TileMode.CLAMP)
            bloomPaint.xfermode=PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            canvas.drawCircle(playerX,playerY,r,bloomPaint)
            bloomPaint.shader=null;bloomPaint.xfermode=null
        }
    }
    internal fun alphaAt(x:Int,y:Int)=Color.alpha(overlay.getPixel(x,y))
    fun dispose(){memory.recycle();overlay.recycle();stamp.recycle()}
}
