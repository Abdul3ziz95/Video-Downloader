package com.abdul3ziz.downloader

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.abdul3ziz.downloader.data.DownloadEntity
import com.abdul3ziz.downloader.data.Status
import com.abdul3ziz.downloader.engine.CookieStore
import com.abdul3ziz.downloader.engine.DownloadService
import com.abdul3ziz.downloader.engine.Engine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real end-to-end test on an emulator: engine start, analysis and a real download through the
 * real DownloadService, even when a stale anonymous cookie file exists (the bug that broke
 * public downloads).
 */
@RunWith(AndroidJUnit4::class)
class DownloadFlowTest {
    private val urls = listOf(
        "https://www.w3schools.com/html/mov_bbb.mp4",
        "https://upload.wikimedia.org/wikipedia/commons/8/87/Schlossbergbahn.webm",
        "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4"
    )

    @Test fun publicDownloadWorksWithStaleAnonymousCookies() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<App>()
        // Simulate the old bug: anonymous cookies saved for a site.
        urls.forEach { u ->
            CookieStore.domainOf(u)?.let { CookieStore.save(app, it, "tt_webid=1; foo=bar") }
        }
        CookieStore.purgeAnonymous(app)
        urls.forEach { assertTrue(!CookieStore.has(app, it)) } // anonymous cookies must be purged

        Engine.init(app)
        var lastErr: Throwable? = null
        var info: com.abdul3ziz.downloader.engine.MediaInfo? = null
        var used: String? = null
        for (u in urls) {
            try { info = Engine.analyze(app, u); used = u; break } catch (e: Throwable) { lastErr = e }
        }
        assertTrue("analyze failed for all urls: $lastErr", info != null && used != null)

        val dao = App.db.downloads()
        val id = dao.insert(
            DownloadEntity(
                url = used!!, title = info!!.title, platform = info.platform, thumbnail = null,
                formatSelector = Engine.selector(0), audioOnly = false, container = "mp4"
            )
        )
        // Keep the app in the foreground so Android allows the foreground service to start.
        val scenario = androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java)
        DownloadService.kick(app)
        var status = ""
        val end = System.currentTimeMillis() + 240_000
        while (System.currentTimeMillis() < end) {
            status = dao.get(id)?.status ?: ""
            if (status == Status.COMPLETED || status == Status.FAILED) break
            Thread.sleep(1000)
        }
        scenario.close()
        val row = dao.get(id)!!
        assertEquals("status=$status detail=${row.errorDetail} key=${row.errorKey}", Status.COMPLETED, status)
        assertTrue(row.totalBytes > 0)
    }
}
