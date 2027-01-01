package com.cobf.reader.desktop

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.cobf.reader.cache.CobfCacheDatabase
import com.cobf.reader.cache.LocalCacheRepository
import java.io.File

/**
 * Provides the local-only SQLite cache database (`~/.cobf-reader/cobf_cache.db`).
 * NEVER synced to Google Drive; safe to clear/rebuild without losing user preferences.
 */
object DesktopCacheProvider {
    fun open(
        dbFile: File = File(
            File(System.getProperty("user.home"), ".cobf-reader"),
            "cobf_cache.db",
        ),
    ): LocalCacheRepository {
        dbFile.parentFile?.mkdirs()
        val isNew = !dbFile.exists()
        val driver = JdbcSqliteDriver("jdbc:sqlite:${dbFile.absolutePath}")
        if (isNew) {
            CobfCacheDatabase.Schema.create(driver)
        }
        return LocalCacheRepository(CobfCacheDatabase(driver))
    }
}
