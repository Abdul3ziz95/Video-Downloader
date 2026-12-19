package com.abdul3ziz.downloader

import android.util.Log
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.test.platform.app.InstrumentationRegistry
import com.abdul3ziz.downloader.ui.LoginUa
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Diagnostic: does the TikTok login form render in a WebView with each configuration? Logs only. */
class LoginPageDiagTest {
    private fun run(label: String, strip: Boolean, full: Boolean) {
        val inst = InstrumentationRegistry.getInstrumentation()
        val result = StringBuilder()
        val done = CountDownLatch(1)
        inst.runOnMainSync {
            val w = WebView(inst.targetContext)
            w.settings.javaScriptEnabled = true
            w.settings.domStorageEnabled = true
            if (full) {
                @Suppress("DEPRECATION") w.settings.databaseEnabled = true
                w.settings.useWideViewPort = true
                w.settings.loadWithOverviewMode = true
                w.settings.javaScriptCanOpenWindowsAutomatically = true
                w.settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            if (strip) w.settings.userAgentString = LoginUa.strip(w.settings.userAgentString)
            result.append("ua=").append(w.settings.userAgentString).append(" | ")
            w.webViewClient = WebViewClient()
            w.loadUrl("https://www.tiktok.com/login/phone-or-email/email")
            val h = android.os.Handler(android.os.Looper.getMainLooper())
            var n = 0
            val tick = object : Runnable {
                override fun run() {
                    w.evaluateJavascript("(function(){return document.querySelectorAll('input').length+'|'+(document.body?document.body.innerText.length:0)+'|'+document.title})()") { v ->
                        result.setLength(result.indexOf("|") + 2)
                        result.append("t=${n * 3}s -> $v")
                        if (++n < 12) h.postDelayed(this, 3000) else done.countDown()
                    }
                }
            }
            h.postDelayed(tick, 3000)
        }
        done.await(60, TimeUnit.SECONDS)
        Log.i("LOGIN_DIAG", "$label: $result")
    }

    @Test fun diag() {
        run("A current-old (wv UA, basic settings)", strip = false, full = false)
        run("B full settings, wv UA", strip = false, full = true)
        run("C full settings, stripped UA (app config)", strip = true, full = true)
    }
}
