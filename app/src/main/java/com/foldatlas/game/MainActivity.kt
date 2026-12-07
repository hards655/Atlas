package com.foldatlas.game

import android.app.Activity
import android.os.Bundle
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager

@Suppress("DEPRECATION")
class MainActivity:Activity(){
    private lateinit var atlas:AtlasView
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if(Build.VERSION.SDK_INT>=28)window.attributes=window.attributes.apply{layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES}
        atlas=AtlasView(this)
        setContentView(atlas);immersive()
    }
    private fun immersive(){if(Build.VERSION.SDK_INT>=30){window.setDecorFitsSystemWindows(false);window.insetsController?.apply{hide(WindowInsets.Type.systemBars());systemBarsBehavior=WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE}}else window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE}
    override fun onWindowFocusChanged(focus:Boolean){super.onWindowFocusChanged(focus);if(focus)immersive()}
    override fun onPause(){if(::atlas.isInitialized)atlas.suspendGame();super.onPause()}
    override fun onResume(){super.onResume();if(::atlas.isInitialized)atlas.resumeGame();immersive()}
    override fun onBackPressed(){if(!atlas.back())finish()}
    override fun onDestroy(){if(::atlas.isInitialized)atlas.dispose();super.onDestroy()}
}
