package com.cobf.reader.cache

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.cobf.reader.model.ActivityItem
import com.cobf.reader.model.PostQuote
import com.cobf.reader.model.TopicPage
import com.cobf.reader.model.TopicPost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocalCacheRepositoryTest {

    private fun createRepo(): LocalCacheRepository {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        CobfCacheDatabase.Schema.create(driver)
        return LocalCacheRepository(CobfCacheDatabase(driver))
    }

    @Test
    fun deduplicatesAndOrdersActivityItemsByNewestFirst() {
        val repo = createRepo()
        val older = ActivityItem(
            commentId = "100",
            topicId = "14738",
            title = "BOC",
            url = "https://thecobf.com/forum/topic/14738-boc/?do=findComment&comment=100",
            authorName = "Alice",
            timestampUnix = 1000L,
            tags = listOf("value", "ideas"),
        )
        val newer = older.copy(
            commentId = "101",
            timestampUnix = 2000L,
            isUnread = true,
            replyCount = 50,
        )
        val updatedOlder = older.copy(snippet = "Updated snippet")

        repo.saveActivityItems("all", listOf(older, newer, updatedOlder))

        val loaded = repo.getActivityItems("all")
        assertEquals(listOf("101", "100"), loaded.map { it.commentId })
        assertEquals("Updated snippet", loaded[1].snippet)
        assertEquals(listOf("value", "ideas"), loaded[1].tags)
        assertTrue(loaded[0].isUnread)
    }

    @Test
    fun storesAndRestoresTopicPageWithQuotesOffline() {
        val repo = createRepo()
        val page = TopicPage(
            topicId = "14738",
            title = "BOC - Boston Omaha",
            currentPage = 36,
            totalPages = 40,
            isFollowing = true,
            followId = "14738",
            posts = listOf(
                TopicPost(
                    commentId = "720077",
                    authorName = "ValueHunter",
                    timestampIso = "2027-01-01T00:10:00Z",
                    bodyHtml = "<p>NAV looks solid.</p>",
                    bodyPlainText = "NAV looks solid.",
                    quotes = listOf(PostQuote(username = "Bob", bodyText = "Any update?")),
                ),
            ),
        )

        repo.saveTopicPage(page, fetchedAtEpochMs = 9999L)
        val loaded = repo.getTopicPage("14738", 36)
        assertNotNull(loaded)
        assertEquals("BOC - Boston Omaha", loaded.title)
        assertEquals(40, loaded.totalPages)
        assertTrue(loaded.isFollowing)
        assertEquals(1, loaded.posts.size)
        assertEquals("Bob", loaded.posts[0].quotes[0].username)

        val latest = repo.getLatestCachedTopicPage("14738")
        assertNotNull(latest)
        assertEquals(36, latest.currentPage)
        assertEquals(1, latest.posts.size)
    }

    @Test
    fun clearContentCachePreservesNotifiedComments() {
        val repo = createRepo()
        repo.saveActivityItems(
            "followed_members",
            listOf(
                ActivityItem(
                    commentId = "500",
                    topicId = "10",
                    title = "FFH",
                    url = "https://thecobf.com/forum/topic/10-ffh/?do=findComment&comment=500",
                    authorName = "PremFan",
                    timestampUnix = 5000L,
                ),
            ),
        )
        repo.markCommentNotified("500", "10", 5001L)
        repo.setMeta("last_poll_all", "5000")

        repo.clearContentCache()

        assertTrue(repo.getActivityItems("followed_members").isEmpty())
        assertNull(repo.getMeta("last_poll_all"))
        assertTrue("500" in repo.getNotifiedCommentIds())
    }
}
