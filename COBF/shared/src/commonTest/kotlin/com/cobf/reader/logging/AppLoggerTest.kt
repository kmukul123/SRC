package com.cobf.reader.logging

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLoggerTest {

    @Test
    fun enabledByDefaultAndToggleable() {
        val logger = AppLogger(clock = { 1000L })
        assertTrue(logger.enabled)

        logger.i("App", "Started")
        assertEquals(1, logger.entries.size)

        logger.enabled = false
        logger.w("App", "Should not be logged")
        assertEquals(1, logger.entries.size)

        logger.enabled = true
        logger.d("Net", "Resumed")
        assertEquals(2, logger.entries.size)
        assertEquals("Resumed", logger.entries.last().message)
    }

    @Test
    fun respectsRingBufferLimitAndClears() {
        val logger = AppLogger(maxEntries = 2, clock = { 1000L })
        logger.i("T", "one")
        logger.i("T", "two")
        logger.i("T", "three")

        assertEquals(listOf("two", "three"), logger.entries.map { it.message })

        logger.clear()
        assertTrue(logger.entries.isEmpty())
    }

    @Test
    fun redactsSensitiveTokensAndCookies() {
        val logger = AppLogger(clock = { 1000L })
        logger.d("Auth", "POST csrfKey=supersecret123&key=abc999")
        logger.d("Auth", "Cookie: ips4_member_id=149; ips4_pass_hash=deadbeef")

        val first = logger.entries[0].message
        assertFalse(first.contains("supersecret123"))
        assertFalse(first.contains("abc999"))
        assertTrue(first.contains("csrfKey=<redacted>"))
        assertTrue(first.contains("key=<redacted>"))

        val second = logger.entries[1].message
        assertFalse(second.contains("deadbeef"))
        assertTrue(second.contains("<redacted>"))
    }
}
