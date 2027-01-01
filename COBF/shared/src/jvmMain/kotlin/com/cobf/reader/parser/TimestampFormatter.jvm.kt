package com.cobf.reader.parser

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val localDateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

actual fun formatIsoLocal(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    val trimmed = iso.trim()
    return runCatching {
        val instant = runCatching { Instant.parse(trimmed) }
            .getOrElse { OffsetDateTime.parse(trimmed).toInstant() }
        instant.atZone(ZoneId.systemDefault()).format(localDateTimeFormatter)
    }.getOrElse {
        TimestampFormatter.formatCompact(trimmed)
    }
}
