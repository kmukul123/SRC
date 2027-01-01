package com.cobf.reader.cache

import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

actual object TextCompression {
    private const val PREFIX = "gz:"
    private const val MIN_COMPRESS_BYTES = 128

    actual fun compressIfBeneficial(raw: String): String {
        val bytes = raw.toByteArray(Charsets.UTF_8)
        if (bytes.size < MIN_COMPRESS_BYTES) return raw
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(bytes) }
        val encoded = PREFIX + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        return if (encoded.length < raw.length) encoded else raw
    }

    actual fun decompressIfCompressed(stored: String): String {
        if (!stored.startsWith(PREFIX)) return stored
        return runCatching {
            val gzBytes = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
            GZIPInputStream(ByteArrayInputStream(gzBytes)).use {
                it.readBytes().toString(Charsets.UTF_8)
            }
        }.getOrDefault(stored)
    }
}
