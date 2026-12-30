package com.pulsenews.reader.util

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Consolidated tests for URL validation and privacy-safe diagnostics. */
class SupportUtilsTest {
    private val events = mutableListOf<DiagnosticEvent>()
    private lateinit var originalSink: DiagnosticSink

    @Before
    fun setUp() {
        originalSink = Diagnostics.sink
        Diagnostics.sink = DiagnosticSink { events += it }
    }

    @After
    fun tearDown() {
        Diagnostics.sink = originalSink
    }

    @Test
    fun isWebUrlAcceptsOnlyAbsoluteHttpAndHttps() {
        assertTrue(isWebUrl("https://example.com/story"))
        assertTrue(isWebUrl("http://example.com"))
        assertTrue(isWebUrl("HTTPS://example.com/path?q=1"))

        assertFalse(isWebUrl(""))
        assertFalse(isWebUrl("not a url"))
        assertFalse(isWebUrl("https://"))
        assertFalse(isWebUrl("javascript:alert(1)"))
        assertFalse(isWebUrl("file:///etc/passwd"))
        assertFalse(isWebUrl("intent://scan/#Intent;scheme=zxing;end"))
        assertFalse(isWebUrl("einkbro://example.com"))
    }

    @Test
    fun redactsPrivateDataAndBoundsMessageLength() {
        val raw = "fetch failed for https://example.com/path?secret=abc user@example.com " +
            "Bearer abcdefghijklmnopqrstuvwxyz0123456789"
        val clean = Diagnostics.redact(raw)
        assertFalse(clean.contains("example.com"))
        assertFalse(clean.contains("secret"))
        assertFalse(clean.contains("user@example.com"))
        assertFalse(clean.contains("abcdefghijklmnopqrstuvwxyz0123456789"))
        assertTrue(clean.contains("[url]"))
        assertTrue(clean.contains("[email]"))
        assertTrue(clean.contains("[token]"))
        assertTrue(Diagnostics.redact("a ".repeat(200)).length <= 160)
    }

    @Test
    fun errorSummaryAndEventsUseOnlyClassNamesAndRedactedText() {
        val error = IllegalStateException(
            "failed at https://private.example/feed?token=secret user@example.com",
            java.net.UnknownHostException("secret-host.internal"),
        )
        assertEquals("IllegalStateException -> UnknownHostException", Diagnostics.errorSummary(error))
        assertFalse(Diagnostics.errorSummary(error).contains("secret"))

        Diagnostics.warn("Refresh", "failed http=500 https://hidden.example/x", error)
        assertEquals(1, events.size)
        assertEquals("W", events.single().level)
        assertEquals("Refresh", events.single().tag)
        assertEquals(
            "failed http=500 [url] (IllegalStateException -> UnknownHostException)",
            events.single().message,
        )

        events.clear()
        Diagnostics.info("Job", "refresh from https://hidden.example/feed")
        assertEquals("I", events.single().level)
        assertEquals("refresh from [url]", events.single().message)
    }

    @Test
    fun throwingSinkNeverBreaksCaller() {
        Diagnostics.sink = DiagnosticSink { throw IllegalStateException("sink down") }
        Diagnostics.warn("Refresh", "failure", RuntimeException("x"))
    }
}
