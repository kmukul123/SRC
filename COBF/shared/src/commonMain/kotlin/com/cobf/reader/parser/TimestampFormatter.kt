package com.cobf.reader.parser

/**
 * Formats ISO-8601 UTC timestamps from COBF HTML into a compact, readable label
 * (e.g. `2027-01-01T00:10:00Z` -> `2027-01-01 00:10 UTC`).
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
