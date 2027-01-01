package com.cobf.reader.parser

/**
 * Formats ISO-8601 UTC timestamps from COBF HTML into a compact, readable label.
 */
object TimestampFormatter {
    private val isoRegex = Regex("""^(\d{4}-\d{2}-\d{2})T(\d{2}:\d{2})""")

    fun formatCompact(iso: String?): String? {
        if (iso.isNullOrBlank()) return null
        val match = isoRegex.find(iso.trim()) ?: return iso.trim()
        val suffix = if (iso.trim().endsWith("Z")) " UTC" else ""
        return "${match.groupValues[1]} ${match.groupValues[2]}$suffix"
    }
}

/**
 * Converts an ISO-8601 timestamp into the device's **local timezone** (e.g. `2027-01-01 10:10`).
 */
expect fun formatIsoLocal(iso: String?): String?
