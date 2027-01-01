package com.cobf.reader.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TopicPageParserTest {

    private val parser = TopicPageParser()

    @Test
    fun parsesTopicPostsQuotesPaginationAndFollowState() {
        val html = """
            <html>
              <body>
                <h1 class="ipsType_pageTitle">BOC - Boston Omaha Corporation</h1>
                <div data-controller="core.front.core.followButton" data-followapp="forums" data-followarea="topic" data-followid="14738">
                  <div class="ipsFollow" data-role="followButton" data-following="true"></div>
                </div>
                <ul class="ipsPagination">
                  <li class="ipsPagination_page"><a data-page="1" href="/forum/topic/14738-boc/page/1/">1</a></li>
                  <li class="ipsPagination_page ipsPagination_active"><a data-page="36" href="/forum/topic/14738-boc/page/36/">36</a></li>
                  <li class="ipsPagination_last"><a data-page="40" href="/forum/topic/14738-boc/page/40/">40</a></li>
                </ul>
                <article class="cPost ipsComment" id="elComment_720077">
                  <aside class="cAuthorPane">
                    <h3 class="cAuthorPane_author">
                      <a href="https://thecobf.com/forum/profile/42-alice/">Alice</a>
                    </h3>
                    <ul>
                      <li data-role="photo"><a class="ipsUserPhoto"><img src="https://thecobf.com/uploads/alice.png" /></a></li>
                    </ul>
                  </aside>
                  <div id="comment-720077_wrap" data-controller="core.front.core.comment" data-commentid="720077">
                    <div class="ipsComment_meta">
                      <a href="https://thecobf.com/forum/topic/14738-boc/#findComment-720077">
                        <time datetime="2027-01-01T00:10:00Z">Today</time>
                      </a>
                    </div>
                    <div class="cPost_contentWrap">
                      <div data-role="commentContent">
                        <blockquote class="ipsQuote" data-ipsquote-username="Bob" data-ipsquote-timestamp="1798750000">
                          <div class="ipsQuote_citation">Bob said:</div>
                          <div class="ipsQuote_contents"><p>What is the NAV?</p></div>
                        </blockquote>
                        <p>Around \$28 per share based on the Q3 filing.</p>
                      </div>
                    </div>
                  </div>
                </article>
              </body>
            </html>
        """.trimIndent()

        val page = parser.parseTopicPage(html)
        assertEquals("14738", page.topicId)
        assertEquals("BOC - Boston Omaha Corporation", page.title)
        assertEquals(36, page.currentPage)
        assertEquals(40, page.totalPages)
        assertTrue(page.isFollowing)
        assertEquals(1, page.posts.size)

        val post = page.posts[0]
        assertEquals("720077", post.commentId)
        assertEquals("Alice", post.authorName)
        assertEquals("2027-01-01T00:10:00Z", post.timestampIso)
        assertEquals(1, post.quotes.size)
        assertEquals("Bob", post.quotes[0].username)
        assertEquals("What is the NAV?", post.quotes[0].bodyText)
        assertTrue(post.bodyPlainText.contains("Q3 filing"))
        assertTrue(!post.bodyPlainText.contains("What is the NAV?"))
    }
}
