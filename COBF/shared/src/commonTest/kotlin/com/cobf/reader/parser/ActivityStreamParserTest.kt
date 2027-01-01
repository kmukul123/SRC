package com.cobf.reader.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ActivityStreamParserTest {

    private val parser = ActivityStreamParser()

    @Test
    fun parsesFullPageAndHandlesDivWrappedLoadedBatch() {
        val html = """
            <html>
              <head><title>All Activity - Corner of Berkshire and Fairfax</title></head>
              <body>
                <h1>All Activity</h1>
                <script>ipsSettings = { "csrfKey": "abc123csrf" };</script>
                <ol class="ipsStream ipsStream_withTimeline ipsList_reset" data-role="streamContent">
                  <li class="ipsStreamItem_time">Past hour</li>
                  <li class="ipsStreamItem" data-role="activityItem" data-timestamp="1798755900">
                    <div class="ipsStreamItem_unread">
                      <a class="ipsUserPhoto" href="https://thecobf.com/forum/profile/42-alice/">
                        <img src="https://thecobf.com/uploads/alice.png" />
                      </a>
                      <h2 class="ipsStreamItem_title">
                        <a data-linktype="star" href="https://thecobf.com/forum/topic/14738-boc-boston-omaha/?do=getNewComment">
                          <span class="ipsItemStatus"></span>
                        </a>
                        <span class="ipsType_break ipsContained">
                          <a data-linktype="link" data-searchable href="https://thecobf.com/forum/topic/14738-boc-boston-omaha/?do=findComment&amp;comment=720077">
                            BOC - Boston Omaha Corporation
                          </a>
                        </span>
                      </h2>
                      <p class="ipsStreamItem_status ipsType_blendLinks">
                        <a class="ipsType_break" href="https://thecobf.com/forum/profile/42-alice/">Alice</a>
                        replied to
                        <a class="ipsType_break" href="https://thecobf.com/forum/profile/9-bob/">Bob</a>'s topic in
                        <a href="https://thecobf.com/forum/9-investment-ideas/">Investment Ideas</a>
                      </p>
                      <div class="ipsStreamItem_snippet">
                        <div data-ipstruncate>Great earnings call summary this quarter.</div>
                      </div>
                      <ul class="ipsList_inline ipsStreamItem_meta">
                        <li>
                          <a class="ipsType_blendLinks" href="https://thecobf.com/forum/topic/14738-boc-boston-omaha/?do=findComment&amp;comment=720077">
                            <time datetime="2027-01-01T00:10:00Z">5 minutes ago</time>
                          </a>
                        </li>
                        <li>
                          <a class="ipsType_blendLinks" href="https://thecobf.com/forum/topic/14738-boc-boston-omaha/#comments">
                            <i class="fa fa-comment"></i> 812 replies
                          </a>
                        </li>
                      </ul>
                      <ul class="ipsTags">
                        <li><a class="ipsTag" rel="tag" data-tag-label="value">value</a></li>
                      </ul>
                    </div>
                  </li>
                  <div>
                    <li class="ipsStreamItem" data-role="activityItem" data-timestamp="1798755714">
                      <h2 class="ipsStreamItem_title">
                        <span class="ipsType_break ipsContained">
                          <a data-linktype="link" href="https://thecobf.com/forum/topic/999-ffh-fairfax/?do=findComment&amp;comment=720050">
                            FFH - Fairfax Financial
                          </a>
                        </span>
                      </h2>
                      <p class="ipsStreamItem_status">
                        <a class="ipsType_break" href="https://thecobf.com/forum/profile/10-carol/">Carol</a>
                        posted in
                        <a href="https://thecobf.com/forum/4-general-discussion/">General Discussion</a>
                      </p>
                      <div class="ipsStreamItem_snippet"><div data-ipstruncate>Book value update.</div></div>
                    </li>
                  </div>
                </ol>
                <ol class="ipsList_reset">
                  <li data-role="loadMoreContainer">
                    <a data-action="loadMore" href="#">Load more activity</a>
                  </li>
                </ol>
              </body>
            </html>
        """.trimIndent()

        val page = parser.parseFullPage(html)

        assertEquals("All Activity", page.title)
        assertEquals("abc123csrf", page.csrfKey)
        assertTrue(page.hasMore)
        assertEquals(2, page.items.size)
        assertEquals(1798755714L, page.oldestTimestamp)
        assertEquals(1798755900L, page.newestTimestamp)

        val first = page.items[0]
        assertEquals("14738", first.topicId)
        assertEquals("720077", first.commentId)
        assertEquals("BOC - Boston Omaha Corporation", first.title)
        assertTrue(first.isUnread)
        assertNotNull(first.unreadUrl)
        assertEquals("Alice", first.authorName)
        assertEquals("42", first.authorId)
        assertEquals("Investment Ideas", first.forumName)
        assertEquals("Great earnings call summary this quarter.", first.snippet)
        assertEquals(812, first.replyCount)
        assertEquals(listOf("value"), first.tags)

        val second = page.items[1]
        assertEquals("999", second.topicId)
        assertEquals("720050", second.commentId)
        assertFalse(second.isUnread)
        assertEquals("Carol", second.authorName)
        assertEquals("General Discussion", second.forumName)
    }

    @Test
    fun parsesAjaxJsonFragmentWithZeroResults() {
        val json = """
            {
              "title": "All Activity",
              "blurb": "",
              "config": "{}",
              "count": "0",
              "results": "<li class='ipsBox_alt' data-role='streamNoResultsMessage'>No new activity</li>",
              "id": "",
              "url": "https://thecobf.com/forum/discover/"
            }
        """.trimIndent()

        val page = parser.parseAjaxJson(json)
        assertEquals("All Activity", page.title)
        assertTrue(page.items.isEmpty())
        assertFalse(page.hasMore)
    }
}
