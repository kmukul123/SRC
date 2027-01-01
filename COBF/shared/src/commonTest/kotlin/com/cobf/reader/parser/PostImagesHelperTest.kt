package com.cobf.reader.parser

import kotlin.test.Test
import kotlin.test.assertEquals

class PostImagesHelperTest {

    @Test
    fun extractsInlineImagesSkipsQuotesEmojisAndNormalizesUrls() {
        val html = """
            <blockquote class="ipsQuote">
              <img src="https://thecobf.com/uploads/quoted.png" />
            </blockquote>
            <p>Check this chart:</p>
            <img data-src="https://thecobf.com/uploads/chart1.png" src="data:image/gif;base64,R0lGODlh" />
            <img src="/forum/uploads/chart2.jpg" />
            <img src="//cdn.example.com/chart3.png" />
            <img class="ipsEmoji" src="https://twemoji.maxcdn.com/smile.png" />
            <img src="https://thecobf.com/uploads/emoticons/wink.gif" />
            <img src="https://thecobf.com/uploads/chart1.png" />
        """.trimIndent()

        val urls = PostImagesHelper.extractImageUrls(html)
        assertEquals(
            listOf(
                "https://thecobf.com/uploads/chart1.png",
                "https://thecobf.com/forum/uploads/chart2.jpg",
                "https://cdn.example.com/chart3.png",
            ),
            urls,
        )
    }
}
