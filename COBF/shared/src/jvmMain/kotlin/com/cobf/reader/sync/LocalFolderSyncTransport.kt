package com.cobf.reader.sync

import java.io.File

/**
 * [SyncTransport] backed by a shared folder on disk (`cobf_state.json`).
 * Works out of the box with Syncthing, OneDrive, Google Drive Desktop, or local tests
 * with zero OAuth configuration required.
 */
class LocalFolderSyncTransport(
    private val syncDir: File,
    private val fileName: String = DEFAULT_FILE_NAME,
) : SyncTransport {

    private val targetFile: File
        get() = File(syncDir, fileName)

    override suspend fun downloadStateJson(): String? =
        if (targetFile.exists()) targetFile.readText(Charsets.UTF_8) else null

    override suspend fun uploadStateJson(json: String) {
        syncDir.mkdirs()
        // Write atomically via temp file to avoid partially written JSON during Syncthing/Drive sync.
        val tmp = File(syncDir, "$fileName.tmp")
        tmp.writeText(json, Charsets.UTF_8)
        if (!tmp.renameTo(targetFile)) {
            targetFile.writeText(json, Charsets.UTF_8)
            tmp.delete()
        }
    }

    companion object {
        const val DEFAULT_FILE_NAME = "cobf_state.json"
    }
}
