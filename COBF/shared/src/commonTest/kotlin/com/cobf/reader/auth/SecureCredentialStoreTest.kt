package com.cobf.reader.auth

import com.cobf.reader.model.LocalSyncState
import com.cobf.reader.sync.SyncStateCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class SecureCredentialStoreTest {

    @Test
    fun savesLoadsUpdatesAndClearsSession() {
        val store: SecureCredentialStore = InMemoryCredentialStore()
        assertNull(store.loadSession())

        val first = StoredSession(
            cookieHeader = "ips4_member_id=149",
            username = "kmukul",
            csrfKey = "tokenA",
            savedAtEpochMs = 1000L,
        )
        store.saveSession(first)
        assertEquals(first, store.loadSession())

        val updated = first.copy(csrfKey = "tokenB", savedAtEpochMs = 2000L)
        store.saveSession(updated)
        assertEquals("tokenB", store.loadSession()?.csrfKey)

        store.clearSession()
        assertNull(store.loadSession())
    }

    @Test
    fun syncStateJsonNeverContainsSessionOrCookieFields() {
        val encoded = SyncStateCodec.encode(LocalSyncState())
        assertFalse(encoded.contains("cookieHeader", ignoreCase = true))
        assertFalse(encoded.contains("password", ignoreCase = true))
        assertFalse(encoded.contains("csrfKey", ignoreCase = true))
    }
}
