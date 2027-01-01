package com.cobf.reader.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TimestampFormatterTest {

    @Test
    fun formatsIsoUtcTimestampCompactly() {
        assertEquals("2027-01-01 00:10 UTC", TimestampFormatter.formatCompact("2027-01-01T00:10:00Z"))
        assertEquals("2027-01-01 14:35", TimestampFormatter.formatCompact("2027-01-01T14:35:22+10:00"))
        assertNull(TimestampFormatter.formatCompact(null))
        assertNull(TimestampFormatter.formatCompact("  "))
    }
}
