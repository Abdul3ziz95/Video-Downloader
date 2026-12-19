package com.abdul3ziz.downloader

import androidx.test.core.app.ApplicationProvider
import com.abdul3ziz.downloader.engine.CookieStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CookieImportTest {
    private val tab = "\t"
    private fun line(d: String, n: String, v: String) = "$d${tab}TRUE$tab/${tab}TRUE${tab}1893456000$tab$n$tab$v"

    @Test fun importsRealSessionAndRejectsAnonymous() {
        val app = ApplicationProvider.getApplicationContext<App>()
        CookieStore.clearAll(app)
        val text = "# Netscape HTTP Cookie File\n" +
            line(".tiktok.com", "sessionid", "abc") + "\n" +
            "#HttpOnly_" + line(".tiktok.com", "sid_tt", "abc") + "\n" +
            line(".instagram.com", "csrftoken", "x") + "\n" // anonymous: must be rejected
        val r = CookieStore.importNetscape(app, text)
        assertEquals(listOf("TikTok"), r.imported)
        assertEquals(listOf("Instagram"), r.rejected)
        assertTrue(CookieStore.has(app, "https://vt.tiktok.com/ZSG4JKgqe/"))
        assertFalse(CookieStore.has(app, "https://www.instagram.com/reel/x"))
        CookieStore.clearAll(app)
    }
}
