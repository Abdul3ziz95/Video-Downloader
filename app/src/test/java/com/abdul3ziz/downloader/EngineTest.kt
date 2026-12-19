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

class PlatformsTest {
    private fun id(u: String) = com.abdul3ziz.downloader.engine.Platforms.detect(u)?.id

    @Test fun detectsAllPlatforms() {
        assertEquals("tiktok", id("https://vt.tiktok.com/ZSG4JKgqe/"))
        assertEquals("tiktok", id("https://www.tiktok.com/@a/video/1"))
        assertEquals("instagram", id("https://www.instagram.com/reel/abc/"))
        assertEquals("facebook", id("https://fb.watch/abc/"))
        assertEquals("youtube", id("https://youtu.be/abc"))
        assertEquals("x", id("https://twitter.com/a/status/1"))
        assertEquals("snapchat", id("https://www.snapchat.com/spotlight/x"))
        assertEquals("pinterest", id("https://pin.it/abc"))
        assertEquals("reddit", id("https://v.redd.it/abc"))
        assertEquals("threads", id("https://www.threads.net/@a/post/1"))
        assertEquals("vimeo", id("https://vimeo.com/123"))
        assertEquals("dailymotion", id("https://www.dailymotion.com/video/x1"))
        assertEquals("twitch", id("https://clips.twitch.tv/abc"))
        assertEquals("likee", id("https://likee.video/@a/video/1"))
        assertEquals("kwai", id("https://www.kwai.com/@a/video/1"))
        assertEquals("telegram", id("https://t.me/chan/12"))
        assertEquals("vk", id("https://vk.com/video-1_2"))
        assertEquals("linkedin", id("https://www.linkedin.com/posts/x"))
        assertNull(id("https://example.com/a.mp4"))
        assertNull(id("https://notyoutube.com/x"))
    }

    @Test fun sessionCheck() {
        val c = com.abdul3ziz.downloader.engine.CookieStore
        assertFalse(c.hasSession("tiktok.com", "tt_webid=1; ttwid=2"))
        assertTrue(c.hasSession("tiktok.com", "tt_webid=1; sessionid=abc"))
        assertFalse(c.hasSession("facebook.com", "c_user=1"))
        assertTrue(c.hasSession("facebook.com", "c_user=1; xs=2"))
        assertTrue(c.hasSession("vimeo.com", "anything=1"))
    }
}


class PlaylistAndSectionTest {
    @Test fun playlistUrls() {
        assertTrue(Engine.isPlaylistUrl("https://www.youtube.com/playlist?list=PL123"))
        assertTrue(Engine.isPlaylistUrl("https://soundcloud.com/a/sets/b"))
        assertFalse(Engine.isPlaylistUrl("https://www.youtube.com/watch?v=abc&list=PL123"))
        assertFalse(Engine.isPlaylistUrl("https://vt.tiktok.com/ZSG4JKgqe/"))
    }

    @Test fun sections() {
        assertTrue(Engine.validSection("0:10", "0:30"))
        assertTrue(Engine.validSection("0:00", "1:02:03"))
        assertFalse(Engine.validSection("0:30", "0:10"))
        assertFalse(Engine.validSection("", "0:10"))
        assertFalse(Engine.validSection("a", "0:10"))
        assertFalse(Engine.validSection("0:10", "0:10"))
    }
}
