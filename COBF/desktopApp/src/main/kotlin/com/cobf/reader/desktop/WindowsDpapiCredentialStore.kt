package com.cobf.reader.desktop

import com.cobf.reader.auth.SecureCredentialStore
import com.cobf.reader.auth.StoredSession
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Base64

/**
 * Windows DPAPI-backed [SecureCredentialStore] using `ProtectedData` (`CurrentUser` scope).
 * Encrypts the session JSON to `~/.cobf-reader/session.dpapi` using the OS user's DPAPI key.
 * Never synced to Google Drive or git.
 */
class WindowsDpapiCredentialStore(
    private val file: File = File(
        File(System.getProperty("user.home"), ".cobf-reader"),
        "session.dpapi",
    ),
) : SecureCredentialStore {

    private val json = Json { ignoreUnknownKeys = true }

    override fun loadSession(): StoredSession? {
        if (!file.exists()) return null
        return runCatching {
            val encryptedBase64 = file.readText(Charsets.UTF_8).trim()
            if (encryptedBase64.isEmpty()) return null
            val decrypted = runPowerShell(
                "Add-Type -AssemblyName System.Security; " +
                    "\$enc = [Convert]::FromBase64String('$encryptedBase64'); " +
                    "\$dec = [System.Security.Cryptography.ProtectedData]::Unprotect(\$enc, \$null, [System.Security.Cryptography.DataProtectionScope]::CurrentUser); " +
                    "[Console]::Out.Write([Text.Encoding]::UTF8.GetString(\$dec));",
            )
            json.decodeFromString(StoredSession.serializer(), decrypted)
        }.getOrNull()
    }

    override fun saveSession(session: StoredSession) {
        val rawBytes = json.encodeToString(session).toByteArray(Charsets.UTF_8)
        val rawBase64 = Base64.getEncoder().encodeToString(rawBytes)
        val encryptedBase64 = runPowerShell(
            "Add-Type -AssemblyName System.Security; " +
                "\$raw = [Convert]::FromBase64String('$rawBase64'); " +
                "\$enc = [System.Security.Cryptography.ProtectedData]::Protect(\$raw, \$null, [System.Security.Cryptography.DataProtectionScope]::CurrentUser); " +
                "[Console]::Out.Write([Convert]::ToBase64String(\$enc));",
        ).trim()
        file.parentFile?.mkdirs()
        file.writeText(encryptedBase64, Charsets.UTF_8)
    }

    override fun clearSession() {
        if (file.exists()) {
            file.delete()
        }
    }

    private fun runPowerShell(script: String): String {
        val process = ProcessBuilder(
            "powershell.exe",
            "-NoProfile",
            "-NonInteractive",
            "-Command",
            script,
        ).start()
        val output = process.inputStream.bufferedReader(Charsets.UTF_8).readText()
        val error = process.errorStream.bufferedReader(Charsets.UTF_8).readText()
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            error("DPAPI PowerShell operation failed (exit $exitCode): $error")
        }
        return output
    }
}
