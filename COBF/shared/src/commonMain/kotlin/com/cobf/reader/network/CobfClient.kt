package com.cobf.reader.network

import com.cobf.reader.model.FollowedMember
import com.cobf.reader.model.FollowedTopic
import com.cobf.reader.model.StreamPage
import com.cobf.reader.model.TopicPage
import com.cobf.reader.parser.ActivityStreamParser
import com.cobf.reader.parser.FollowedContentParser
import com.cobf.reader.parser.TopicPageParser
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.isSuccess

/**
 * Shared Ktor client for `https://thecobf.com/forum/` using the verified
 * Activity Stream AJAX POST, Manage Followed Content, and Topic Page endpoints.
 */
class CobfClient(
    private val httpClient: HttpClient,
    private val streamParser: ActivityStreamParser = ActivityStreamParser(),
    private val followedParser: FollowedContentParser = FollowedContentParser(),
    private val topicParser: TopicPageParser = TopicPageParser(),
    private val cookieHeaderProvider: () -> String? = { null },
) {
    /**
     * Fetches the initial HTML of an activity stream
     * (e.g. [ALL_ACTIVITY_URL] or [MEMBERS_I_FOLLOW_URL]).
     */
    suspend fun fetchStream(streamUrl: String = ALL_ACTIVITY_URL): StreamPage {
        val response = httpClient.get(streamUrl) {
            applySessionHeaders(referer = BASE_FORUM_URL)
        }
        check(response.status.isSuccess()) {
            "Failed to load stream ($streamUrl): HTTP ${response.status.value}"
        }
        return streamParser.parseFullPage(response.bodyAsText())
    }

    /**
     * Loads the next 25 older items using the verified IPS AJAX POST protocol.
     */
    suspend fun loadMoreActivity(
        streamUrl: String,
        beforeTimestamp: Long,
        view: String = "expanded",
        csrfKey: String,
        extraParams: Map<String, String> = emptyMap(),
    ): StreamPage {
        val params = Parameters.build {
            append("before", beforeTimestamp.toString())
            append("view", view)
            extraParams.forEach { (k, v) -> append(k, v) }
            append("csrfKey", csrfKey)
        }
        val response = httpClient.post(streamUrl) {
            applySessionHeaders(referer = "$streamUrl?&before=$beforeTimestamp")
            header("X-Requested-With", "XMLHttpRequest")
            header(HttpHeaders.Accept, "*/*")
            setBody(FormDataContent(params))
        }
        check(response.status.isSuccess()) {
            "Failed to load more activity: HTTP ${response.status.value}"
        }
        return streamParser.parseAjaxJson(response.bodyAsText())
    }

    /**
     * Polls for newer activity items posted after [afterTimestamp].
     */
    suspend fun pollNewActivity(
        streamUrl: String,
        afterTimestamp: Long,
        csrfKey: String,
    ): StreamPage {
        val params = Parameters.build {
            append("after", afterTimestamp.toString())
            append("csrfKey", csrfKey)
        }
        val response = httpClient.post(streamUrl) {
            applySessionHeaders(referer = streamUrl)
            header("X-Requested-With", "XMLHttpRequest")
            header(HttpHeaders.Accept, "*/*")
            setBody(FormDataContent(params))
        }
        check(response.status.isSuccess()) {
            "Failed to poll new activity: HTTP ${response.status.value}"
        }
        return streamParser.parseAjaxJson(response.bodyAsText())
    }

    /**
     * Fetches members currently followed on COBF (`/forum/followed/?type=core_member`).
     */
    suspend fun fetchFollowedMembers(page: Int = 1): List<FollowedMember> {
        val url = if (page <= 1) FOLLOWED_MEMBERS_URL else "$FOLLOWED_MEMBERS_URL&page=$page"
        val response = httpClient.get(url) {
            applySessionHeaders(referer = BASE_FORUM_URL)
        }
        check(response.status.isSuccess()) {
            "Failed to load followed members: HTTP ${response.status.value}"
        }
        return followedParser.parseFollowedMembers(response.bodyAsText())
    }

    /**
     * Fetches topics currently followed on COBF (`/forum/followed/?type=forums_topic`).
     */
    suspend fun fetchFollowedTopics(page: Int = 1): List<FollowedTopic> {
        val url = if (page <= 1) FOLLOWED_TOPICS_URL else "$FOLLOWED_TOPICS_URL&page=$page"
        val response = httpClient.get(url) {
            applySessionHeaders(referer = BASE_FORUM_URL)
        }
        check(response.status.isSuccess()) {
            "Failed to load followed topics: HTTP ${response.status.value}"
        }
        return followedParser.parseFollowedTopics(response.bodyAsText())
    }

    /**
     * Fetches and parses a topic/thread page into native [TopicPage] posts.
     */
    suspend fun fetchTopicPage(topicUrl: String): TopicPage {
        val response = httpClient.get(topicUrl) {
            applySessionHeaders(referer = ALL_ACTIVITY_URL)
        }
        check(response.status.isSuccess()) {
            "Failed to load topic page: HTTP ${response.status.value}"
        }
        return topicParser.parseTopicPage(response.bodyAsText(), topicUrl = topicUrl)
    }

    /**
     * Follows a topic or member (or updates notification frequency) using the verified
     * IPS AJAX POST endpoint (`/forum/notifications/?do=follow...`).
     *
     * @param followApp `"forums"` for topics, `"core"` for members.
     * @param followArea `"topic"` or `"member"`.
     * @param followType `"immediate"`, `"daily"`, `"weekly"`, or `"none"`.
     */
    suspend fun followOrUpdateNotify(
        followApp: String,
        followArea: String,
        followId: String,
        followType: String = "immediate",
        csrfKey: String,
        publicFollow: Boolean = true,
    ): Boolean {
        val url = "${BASE_FORUM_URL}notifications/?do=follow" +
            "&follow_app=$followApp&follow_area=$followArea&follow_id=$followId"
        val params = Parameters.build {
            append("follow_type", followType)
            append("follow_public_checkbox", if (publicFollow) "1" else "0")
            append("follow_public", if (publicFollow) "1" else "0")
            append("follow_submitted", "1")
            append("radio_follow_type__empty", "0")
            append("csrfKey", csrfKey)
        }
        val response = httpClient.post(url) {
            applySessionHeaders(referer = BASE_FORUM_URL)
            header("X-Requested-With", "XMLHttpRequest")
            header(HttpHeaders.Accept, "*/*")
            setBody(FormDataContent(params))
        }
        return response.status.isSuccess()
    }

    /**
     * Unfollows a topic or member using the `do=unfollow` URL parsed from the follow form.
     */
    suspend fun unfollow(unfollowUrl: String): Boolean {
        val response = httpClient.post(unfollowUrl) {
            applySessionHeaders(referer = BASE_FORUM_URL)
            header("X-Requested-With", "XMLHttpRequest")
            header(HttpHeaders.Accept, "*/*")
        }
        return response.status.isSuccess()
    }

    /**
     * Marks the entire COBF site as read on the server using IPS's `markread` controller.
     */
    suspend fun markSiteRead(csrfKey: String): Boolean {
        val url = "${BASE_FORUM_URL}index.php?app=core&module=system&controller=markread&csrfKey=$csrfKey"
        val response = httpClient.get(url) {
            applySessionHeaders(referer = ALL_ACTIVITY_URL)
            header("X-Requested-With", "XMLHttpRequest")
        }
        return response.status.isSuccess()
    }

    private fun io.ktor.client.request.HttpRequestBuilder.applySessionHeaders(referer: String) {
        header(HttpHeaders.Referrer, referer)
        header(HttpHeaders.UserAgent, DEFAULT_USER_AGENT)
        cookieHeaderProvider()?.takeIf { it.isNotBlank() }?.let { cookie ->
            header(HttpHeaders.Cookie, cookie)
        }
    }

    /**
     * Searches COBF (`/forum/search/?q=<query>&quick=1`) and parses matching items.
     */
    suspend fun search(query: String): StreamPage {
        val response = httpClient.get("${BASE_FORUM_URL}search/") {
            url {
                parameters.append("q", query.trim())
                parameters.append("quick", "1")
            }
            applySessionHeaders(referer = BASE_FORUM_URL)
        }
        check(response.status.isSuccess()) {
            "Search failed: HTTP ${response.status.value}"
        }
        return streamParser.parseFullPage(response.bodyAsText())
    }

    companion object {
        const val BASE_FORUM_URL = "https://thecobf.com/forum/"
        const val ALL_ACTIVITY_URL = "https://thecobf.com/forum/discover/"
        const val MEMBERS_I_FOLLOW_URL = "https://thecobf.com/forum/discover/followed-members/"
        const val UNREAD_URL = "https://thecobf.com/forum/discover/unread/"
        const val FOLLOWED_MEMBERS_URL = "https://thecobf.com/forum/followed/?type=core_member"
        const val FOLLOWED_TOPICS_URL = "https://thecobf.com/forum/followed/?type=forums_topic"
        const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
