package com.cobf.reader.cache

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TextCompressionTest {

    @Test
    fun leavesShortTextAndUncompressedLegacyRowsUnchanged() {
        val short = "<p>Hi</p>"
        assertEquals(short, TextCompression.compressIfBeneficial(short))
        assertEquals(short, TextCompression.decompressIfCompressed(short))
    }

    @Test
    fun compressesRepetitiveHtmlAndRoundTripsCleanly() {
        val html = "<div class='post'><p>" + "Value investing compounding ".repeat(20) + "</p></div>"
        val compressed = TextCompression.compressIfBeneficial(html)
        assertTrue(compressed.startsWith("gz:"))
        assertTrue(compressed.length < html.length)
        assertEquals(html, TextCompression.decompressIfCompressed(compressed))
    }
}
