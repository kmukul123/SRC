package com.cobf.reader.desktop

import com.cobf.reader.model.LocalSyncState
import com.cobf.reader.sync.SyncStateCodec
import java.io.File

/**
 * Local file storage for `cobf_state.json` under `~/.cobf-reader/`.
 * Structured to plug directly into Google Drive `appDataFolder` sync via `SyncStateMerger`.
 */
class LocalFileStateStore(
    private val stateFile: File = File(
        File(System.getProperty("user.home"), ".cobf-reader"),
        "cobf_state.json",
    ),
) {
    fun load(): LocalSyncState = runCatching {
        if (!stateFile.exists()) LocalSyncState()
        else SyncStateCodec.decode(stateFile.readText(Charsets.UTF_8))
    }.getOrDefault(LocalSyncState())

    fun save(state: LocalSyncState) {
        stateFile.parentFile?.mkdirs()
        stateFile.writeText(SyncStateCodec.encode(state), Charsets.UTF_8)
    }
}
