package com.cobf.reader.domain

import com.cobf.reader.model.LocalSyncState
import com.cobf.reader.model.ReadWatermark
import com.cobf.reader.model.TopicPost

/**
 * Computes per-message `readWatermarks` updates when toggling Read / Unread on a post inside a thread.
 */
object ReadWatermarkHelper {

    fun togglePostReadState(
        state: LocalSyncState,
        topicId: String,
        posts: List<TopicPost>,
        postIndex: Int,
        currentlyUnread: Boolean,
        nowUnixSeconds: Long,
    ): LocalSyncState {
        if (postIndex !in posts.indices) return state
        val newLastReadId = if (currentlyUnread) {
            posts[postIndex].commentId
        } else {
            posts.getOrNull(postIndex - 1)?.commentId
        }
        val updated = if (newLastReadId == null) {
            if (currentlyUnread) {
                state.readWatermarks - topicId
            } else {
                state.readWatermarks + (
                    topicId to ReadWatermark(
                        topicId = topicId,
                        lastReadCommentId = null,
                        lastReadTimestampUnix = 0L,
                        hasManualUnread = true,
                    )
                    )
            }
        } else {
            val isNowUnread = !currentlyUnread || postIndex < posts.lastIndex
            state.readWatermarks + (
                topicId to ReadWatermark(
                    topicId = topicId,
                    lastReadCommentId = newLastReadId,
                    lastReadTimestampUnix = if (isNowUnread) 0L else nowUnixSeconds,
                    hasManualUnread = isNowUnread,
                )
                )
        }
        return state.copy(readWatermarks = updated)
    }
}
