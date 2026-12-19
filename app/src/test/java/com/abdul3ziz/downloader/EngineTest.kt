package com.abdul3ziz.downloader

import com.abdul3ziz.downloader.engine.Engine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {
    @Test fun validUrls() {
        assertTrue(Engine.isValidUrl("https://example.com/watch?v=1"))
        assertTrue(Engine.isValidUrl("http://example.com/a"))
    }

    @Test fun invalidUrls() {
        assertFalse(Engine.isValidUrl("not a url"))
        assertFalse(Engine.isValidUrl("ftp://example.com/x"))
        assertFalse(Engine.isValidUrl(""))
    }

    @Test fun extractsUrlFromSharedText() {
        assertEquals(
            "https://example.com/v/123",
            Engine.extractUrl("شاهد هذا الفيديو https://example.com/v/123 رائع")
        )
        assertNull(Engine.extractUrl("no link here"))
    }

    @Test fun formatSelector() {
        assertEquals("bv*+ba/b", Engine.selector(0))
        assertEquals("bv*[height<=720]+ba/b[height<=720]", Engine.selector(720))
    }
}

class EngineParseTest {
    private fun parse(json: String) = Engine.parse("https://x.test/v", org.json.JSONObject(json))

    @Test fun normalVideoFormats() {
        val info = parse("""{"title":"t","formats":[
          {"vcodec":"avc1","acodec":"none","height":720,"ext":"mp4","filesize":100},
          {"vcodec":"avc1","acodec":"none","height":1080,"ext":"mp4","filesize":200},
          {"vcodec":"none","acodec":"mp4a","ext":"m4a","filesize":50}]}""")
        assertEquals(listOf(1080, 720), info.formats.map { it.height })
        assertTrue(info.hasAudio)
    }

    @Test fun directLinkWithoutCodecsOrFormatsStillWorks() {
        // Direct file links often have no "formats" list and no codec/height info.
        val info = parse("""{"title":"clip","url":"https://x.test/a.mp4","ext":"mp4"}""")
        assertEquals("clip", info.title)
    }

    @Test fun formatsWithMissingCodecAreNotRejected() {
        val info = parse("""{"title":"t","formats":[{"url":"https://x.test/a.mp4","ext":"mp4"}]}""")
        assertEquals("t", info.title)
    }

    @Test fun audioOnlyDirectLink() {
        val info = parse("""{"title":"song","formats":[{"url":"https://x.test/a.mp3","ext":"mp3"}]}""")
        assertTrue(info.hasAudio)
    }

    @Test fun loginErrorsAreClassified() {
        val e = Engine.mapError("ERROR: [TikTok] 1: This video is private. Log in for access")
        assertEquals(com.abdul3ziz.downloader.engine.ErrorKind.LOGIN, e.kind)
    }

    @Test fun publicFailureIsNotLogin() {
        val e = Engine.mapError("ERROR: Unable to extract webpage video data; please report this issue")
        assertEquals(com.abdul3ziz.downloader.engine.ErrorKind.UPDATE, e.kind)
    }
}

class VersionAgeTest {
    @Test fun ageOfVersion() {
        val now = java.time.LocalDate.of(2026, 12, 19)
        assertEquals(37L, Engine.versionAgeDays("2026.11.12", now))
        assertEquals(37L, Engine.versionAgeDays("2026.11.12.232845", now))
        assertNull(Engine.versionAgeDays("-", now))
    }
}
