package com.cobf.reader.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TimestampFormatterLocalTest {

    @Test
    fun convertsIsoUtcToLocalFormatWithoutUtcSuffix() {
        val formatted = formatIsoLocal("2027-01-01T00:10:00Z")
        assertNotNull(formatted)
        assertFalse(formatted.contains("UTC"))
        assertTrue(Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}""").matches(formatted))
    }

    @Test
    fun handlesNullBlankAndUnparseableInputsSafely() {
        assertNull(formatIsoLocal(null))
        assertNull(formatIsoLocal("   "))
        assertEquals("not-a-date", formatIsoLocal("not-a-date"))
    }
}
