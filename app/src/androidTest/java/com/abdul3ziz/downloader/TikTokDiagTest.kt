package com.abdul3ziz.downloader

import android.util.Log
import androidx.test.core.app.ApplicationProvider
import com.abdul3ziz.downloader.engine.Engine
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** Diagnostic only (never fails): what does the real engine say for the user's TikTok link? */
class TikTokDiagTest {
    @Test fun tiktok() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<App>()
        Engine.init(app)
        Log.i("TT_DIAG", "engine=${Engine.version(app)}")
        for (u in listOf("https://vt.tiktok.com/ZSG4JKgqe/")) {
            try {
                val i = Engine.analyze(app, u)
                Log.i("TT_DIAG", "OK $u title=${i.title} formats=${i.formats.map { it.height }} platform=${i.platform}")
            } catch (e: Throwable) {
                Log.i("TT_DIAG", "FAIL $u : ${e.message}")
            }
        }
    }
}
