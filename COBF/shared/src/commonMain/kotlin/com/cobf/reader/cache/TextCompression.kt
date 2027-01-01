package com.cobf.reader.cache

/**
 * Lightweight, backwards-compatible compression for cached `body_html` in SQLite.
 * Values compressed with GZIP are prefixed with `"gz:"` so existing plain rows still read cleanly.
 */
expect object TextCompression {
    fun compressIfBeneficial(raw: String): String
    fun decompressIfCompressed(stored: String): String
}
