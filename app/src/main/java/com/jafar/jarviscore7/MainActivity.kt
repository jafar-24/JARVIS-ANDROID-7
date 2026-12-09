package com.jafar.jarviscore7

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient

class MainActivity : Activity() {

    private lateinit var jarvisView: WebView

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        )

        initializeJarvis()
    }

    private fun initializeJarvis() {

        jarvisView = WebView(this)

        jarvisView.apply {

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = false
                allowContentAccess = false
            }

            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()

            setBackgroundColor(
                android.graphics.Color.rgb(1, 5, 16)
            )
        }

        setContentView(jarvisView)

        jarvisView.loadUrl(
            "file:///android_asset/index.html"
        )
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (::jarvisView.isInitialized && jarvisView.canGoBack()) {
            jarvisView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        if (::jarvisView.isInitialized) {
            jarvisView.destroy()
        }

        super.onDestroy()
    }
}