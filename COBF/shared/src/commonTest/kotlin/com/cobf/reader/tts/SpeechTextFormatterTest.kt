package com.cobf.reader.tts

import com.cobf.reader.model.PostQuote
import com.cobf.reader.model.TopicPost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpeechTextFormatterTest {

    private val post = TopicPost(
        commentId = "1",
        authorName = "Alice",
        bodyHtml = "<p>Check https://example.com/report.pdf for details.</p>",
        bodyPlainText = "Check https://example.com/report.pdf   for details.",
        quotes = listOf(
            PostQuote(username = "Bob", bodyText = "What about valuation?"),
        ),
    )

    @Test
    fun formatsAuthorAndBodySkippingQuotesByDefault() {
        val speech = SpeechTextFormatter.formatForSpeech(post, includeQuotes = false)
        assertEquals("Alice wrote: Check link for details.", speech)
        assertFalse(speech.contains("valuation"))
    }

    @Test
    fun includesQuotesWhenRequested() {
        val speech = SpeechTextFormatter.formatForSpeech(post, includeQuotes = true)
        assertTrue(speech.startsWith("Alice wrote:"))
        assertTrue(speech.contains("Quoting Bob: What about valuation? End quote."))
        assertTrue(speech.contains("Check link for details."))
    }
}
