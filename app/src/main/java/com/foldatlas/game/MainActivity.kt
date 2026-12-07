package com.foldatlas.game

import android.app.Activity
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import java.security.MessageDigest

@Suppress("DEPRECATION")
class MainActivity : Activity() {
    private lateinit var web: WebView
    private val host = "atlas.local"
    private val entry = "https://atlas.local/index.html"
    @Volatile private var verifiedGame: ByteArray? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WebView.setWebContentsDebuggingEnabled(false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        web = WebView(this).apply {
            setBackgroundColor(Color.rgb(11, 18, 32))
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                allowFileAccessFromFileURLs = false
                allowUniversalAccessFromFileURLs = false
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                mediaPlaybackRequiresUserGesture = true
                setSupportZoom(false)
            }
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView, request: WebResourceRequest
                ): WebResourceResponse? {
                    val uri = request.url
                    if (uri.scheme == "https" && uri.host == host && uri.path == "/index.html") {
                        val bytes = verifiedGame ?: return WebResourceResponse("text/plain", "UTF-8", 503, "Unavailable", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                        return WebResourceResponse("text/html", "UTF-8", ByteArrayInputStream(bytes))
                    }
                    if (uri.scheme == "data" || uri.scheme == "blob") return null
                    return WebResourceResponse(
                        "text/plain", "UTF-8", 403, "Forbidden", emptyMap(),
                        ByteArrayInputStream("Offline".toByteArray())
                    )
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView, request: WebResourceRequest
                ): Boolean = request.url.toString() != entry
            }
            webChromeClient = WebChromeClient()
        }
        setContentView(web)
        immersive()
        // Verify the actual packaged bytes before executing any game code.
        Thread {
            val bytes = runCatching { assets.open("index.html").use { it.readBytes() } }.getOrNull()
            val hash = bytes?.let { MessageDigest.getInstance("SHA-256").digest(it).joinToString("") { b -> "%02x".format(b.toInt() and 0xff) } }
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    if (bytes == null || hash != BuildConfig.GAME_SHA256) {
                        android.app.AlertDialog.Builder(this)
                            .setTitle("Fold Atlas")
                            .setMessage("The game file is damaged. Reinstall the official application.")
                            .setCancelable(false)
                            .setPositiveButton(android.R.string.ok) { _, _ -> finish() }.show()
                    } else {
                        verifiedGame = bytes
                        web.loadUrl(entry)
                    }
                }
            }
        }.start()
    }

    private fun immersive() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.apply {
                hide(WindowInsets.Type.systemBars())
                systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    override fun onPause() {
        if (::web.isInitialized) {
            web.evaluateJavascript(
                "if(typeof pause==='function')pause();if(typeof persist==='function')persist();if(typeof musicAudio!=='undefined'&&musicAudio)musicAudio.pause();",
                null
            )
            web.onPause()
            web.pauseTimers()
        }
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (::web.isInitialized) {
            web.resumeTimers()
            web.onResume()
            immersive()
            web.evaluateJavascript("if(typeof syncMusic==='function')syncMusic();", null)
        }
    }

    override fun onBackPressed() {
        web.evaluateJavascript(
            """
            (function(){
                if(typeof screen!=='string')return 'exit';
                if(cardType==='settings'||cardType==='codex'){backFromSettings();return 'handled'}
                if(screen==='game'){
                    if(cardType==='pause'||cardType==='intro'||cardType==='result'){
                        closeCard();page=Math.floor(game.idx/50);show('map');
                    }else if(!cardType){pause()}
                    else{closeCard()}
                    return 'handled';
                }
                if(cardType){closeCard();return 'handled'}
                if(screen==='map'){show('title');return 'handled'}
                return 'exit';
            })()
            """.trimIndent()
        ) { result -> if (result == "\"exit\"") finish() }
    }

    override fun onDestroy() {
        if (::web.isInitialized) {
            (web.parent as? android.view.ViewGroup)?.removeView(web)
            web.destroy()
            verifiedGame = null
        }
        super.onDestroy()
    }
}
