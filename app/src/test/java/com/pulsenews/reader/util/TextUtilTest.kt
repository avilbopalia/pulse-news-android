package com.pulsenews.reader.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextUtilTest {
    @Test
    fun isWebUrlAcceptsOnlyAbsoluteHttpAndHttps() {
        assertTrue(isWebUrl("https://example.com/story"))
        assertTrue(isWebUrl("http://example.com"))
        assertTrue(isWebUrl("HTTPS://example.com/path?q=1"))
    }

    @Test
    fun isWebUrlRejectsOtherSchemesAndMalformedUrls() {
        assertFalse(isWebUrl(""))
        assertFalse(isWebUrl("not a url"))
        assertFalse(isWebUrl("https://"))
        assertFalse(isWebUrl("javascript:alert(1)"))
        assertFalse(isWebUrl("file:///etc/passwd"))
        assertFalse(isWebUrl("intent://scan/#Intent;scheme=zxing;end"))
        assertFalse(isWebUrl("einkbro://example.com"))
    }
}
