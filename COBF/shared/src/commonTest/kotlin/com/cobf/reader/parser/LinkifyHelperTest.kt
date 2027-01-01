package com.cobf.reader.parser

import kotlin.test.Test
import kotlin.test.assertEquals

class LinkifyHelperTest {

    @Test
    fun findsUrlsAndTrimsTrailingPunctuation() {
        val text = "See https://thecobf.com/forum/topic/14738-boc/, and also (https://example.com/report.pdf)."
        val links = LinkifyHelper.findLinks(text)

        assertEquals(2, links.size)
        assertEquals("https://thecobf.com/forum/topic/14738-boc/", links[0].url)
        assertEquals("https://example.com/report.pdf", links[1].url)
        assertEquals(links[0].url, text.substring(links[0].start, links[0].endExclusive))
        assertEquals(links[1].url, text.substring(links[1].start, links[1].endExclusive))
    }
}
