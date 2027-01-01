package com.cobf.reader.desktop

import com.cobf.reader.network.CobfClient
import com.microsoft.playwright.BrowserType
import com.microsoft.playwright.Playwright
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Launches a visible Microsoft Edge window via Playwright at `https://thecobf.com/forum/login/`
 * (reusing the system-installed Edge — no separate Chromium download needed).
 *
 * Waits until the user signs in and redirects back to `/forum/` with an `ips4_member_id` cookie,
 * captures the cookie header automatically, and closes the login window.
 */
object WindowsBrowserLogin {

    suspend fun loginAndCaptureCookies(
        loginUrl: String = "${CobfClient.BASE_FORUM_URL}login/",
        timeoutMs: Long = 180_000L,
    ): String = withContext(Dispatchers.IO) {
        // Reuse system-installed Microsoft Edge instead of downloading Playwright's bundled browsers.
        val createOptions = Playwright.CreateOptions().setEnv(
            mapOf("PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD" to "1"),
        )
        Playwright.create(createOptions).use { playwright ->
            val launchOptions = BrowserType.LaunchOptions()
                .setHeadless(false)
                .setChannel("msedge")
            val browser = playwright.chromium().launch(launchOptions)
            try {
                val context = browser.newContext()
                val page = context.newPage()
                page.navigate(loginUrl)

                val deadline = System.currentTimeMillis() + timeoutMs
                while (System.currentTimeMillis() < deadline) {
                    val cookies = context.cookies(listOf("https://thecobf.com", CobfClient.BASE_FORUM_URL))
                    val hasMemberCookie = cookies.any { it.name == "ips4_member_id" && it.value.isNotBlank() }
                    val currentUrl = runCatching { page.url() }.getOrDefault("")
                    val leftLogin = currentUrl.startsWith(CobfClient.BASE_FORUM_URL) &&
                        !currentUrl.contains("/login", ignoreCase = true)

                    if (hasMemberCookie && leftLogin) {
                        return@withContext cookies.joinToString("; ") { "${it.name}=${it.value}" }
                    }
                    Thread.sleep(500L)
                }
                error("Login timed out before COBF session cookie was detected.")
            } finally {
                browser.close()
            }
        }
    }
}
