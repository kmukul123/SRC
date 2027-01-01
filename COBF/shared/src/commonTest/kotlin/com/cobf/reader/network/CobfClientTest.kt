package com.cobf.reader.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CobfClientTest {

    @Test
    fun loadMoreActivitySendsVerifiedAjaxPostHeadersAndFormParams() = runTest {
        var capturedMethod: HttpMethod? = null
        var capturedXRequestedWith: String? = null
        var capturedReferer: String? = null
        var capturedCookie: String? = null
        var capturedBodyText: String? = null

        val mockEngine = MockEngine { request ->
            capturedMethod = request.method
            capturedXRequestedWith = request.headers["X-Requested-With"]
            capturedReferer = request.headers[HttpHeaders.Referrer]
            capturedCookie = request.headers[HttpHeaders.Cookie]
            capturedBodyText = (request.body as? FormDataContent)?.formData?.entries()
                ?.joinToString("&") { (k, v) -> "$k=${v.first()}" }

            respond(
                content = """
                    {
                      "title": "All Activity",
                      "blurb": "",
                      "config": "{}",
                      "count": "1",
                      "results": "<li class='ipsStreamItem' data-role='activityItem' data-timestamp='1798750000'><h2 class='ipsStreamItem_title'><span class='ipsType_break ipsContained'><a data-linktype='link' href='https://thecobf.com/forum/topic/123-test/?do=findComment&amp;comment=456'>Test Topic</a></span></h2><p class='ipsStreamItem_status'><a class='ipsType_break' href='https://thecobf.com/forum/profile/7-sam/'>Sam</a></p></li>",
                      "id": "",
                      "url": "https://thecobf.com/forum/discover/"
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val client = CobfClient(
            httpClient = HttpClient(mockEngine),
            cookieHeaderProvider = { "ips4_member_id=149" },
        )

        val page = client.loadMoreActivity(
            streamUrl = CobfClient.ALL_ACTIVITY_URL,
            beforeTimestamp = 1798755714L,
            view = "expanded",
            csrfKey = "testCsrf",
        )

        assertEquals(HttpMethod.Post, capturedMethod)
        assertEquals("XMLHttpRequest", capturedXRequestedWith)
        assertEquals("https://thecobf.com/forum/discover/?&before=1798755714", capturedReferer)
        assertEquals("ips4_member_id=149", capturedCookie)
        assertTrue(capturedBodyText!!.contains("before=1798755714"))
        assertTrue(capturedBodyText!!.contains("view=expanded"))
        assertTrue(capturedBodyText!!.contains("csrfKey=testCsrf"))

        assertEquals(1, page.items.size)
        assertEquals("123", page.items[0].topicId)
        assertEquals("456", page.items[0].commentId)
        assertEquals("Sam", page.items[0].authorName)
    }
}
