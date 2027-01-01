package com.cobf.reader.domain

import com.cobf.reader.model.LocalSyncState
import com.cobf.reader.model.TopicPost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReadWatermarkHelperTest {

    private val posts = listOf(
        TopicPost("p1", "Alice", bodyHtml = "", bodyPlainText = "One"),
        TopicPost("p2", "Bob", bodyHtml = "", bodyPlainText = "Two"),
        TopicPost("p3", "Carol", bodyHtml = "", bodyPlainText = "Three"),
    )

    @Test
    fun marksReadAdvancesWatermarkAndMarkUnreadMovesBackOrClears() {
        var state = LocalSyncState()

        // Mark p2 read -> watermark moves to p2
        state = ReadWatermarkHelper.togglePostReadState(
            state = state,
            topicId = "14738",
            posts = posts,
            postIndex = 1,
            currentlyUnread = true,
            nowUnixSeconds = 1000L,
        )
        assertEquals("p2", state.readWatermarks["14738"]?.lastReadCommentId)

        // Mark p2 unread -> watermark moves back to p1
        state = ReadWatermarkHelper.togglePostReadState(
            state = state,
            topicId = "14738",
            posts = posts,
            postIndex = 1,
            currentlyUnread = false,
            nowUnixSeconds = 1005L,
        )
        assertEquals("p1", state.readWatermarks["14738"]?.lastReadCommentId)

        // Mark p1 unread -> sets hasManualUnread=true with null lastReadCommentId
        state = ReadWatermarkHelper.togglePostReadState(
            state = state,
            topicId = "14738",
            posts = posts,
            postIndex = 0,
            currentlyUnread = false,
            nowUnixSeconds = 1010L,
        )
        assertNull(state.readWatermarks["14738"]?.lastReadCommentId)
        kotlin.test.assertTrue(state.readWatermarks["14738"]?.hasManualUnread == true)
    }
}
