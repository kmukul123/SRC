package com.cobf.reader.sync

import com.cobf.reader.model.LocalSyncState
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Shared codec for reading/writing `cobf_state.json` locally and via Google Drive sync.
 */
object SyncStateCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(state: LocalSyncState): String = json.encodeToString(state)

    fun decode(raw: String): LocalSyncState =
        if (raw.isBlank()) LocalSyncState() else json.decodeFromString(raw)
}
