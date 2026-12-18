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
