package com.cobf.reader.auth

import kotlinx.serialization.Serializable

/**
 * Local-only authenticated COBF session.
 * SECURITY: Never include this model in `LocalSyncState` / `cobf_state.json` / Google Drive sync.
 */
@Serializable
data class StoredSession(
    val cookieHeader: String,
    val username: String? = null,
    val csrfKey: String? = null,
    val savedAtEpochMs: Long = 0L,
)

/**
 * Platform-specific encrypted storage for [StoredSession]:
 * - Android: Android Keystore + `BiometricPrompt` (AES-256-GCM)
 * - Windows: Windows DPAPI (`CurrentUser` scope, optionally gated by Windows Hello)
 */
interface SecureCredentialStore {
    fun loadSession(): StoredSession?
    fun saveSession(session: StoredSession)
    fun clearSession()
}
