package com.cobf.reader.auth

/**
 * Simple in-memory [SecureCredentialStore] for unit tests and previews.
 */
class InMemoryCredentialStore(
    private var current: StoredSession? = null,
) : SecureCredentialStore {
    override fun loadSession(): StoredSession? = current

    override fun saveSession(session: StoredSession) {
        current = session
    }

    override fun clearSession() {
        current = null
    }
}
