package com.cobf.reader.desktop

import java.awt.Desktop
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.util.Properties

/**
 * Helper for launching Google's standard OAuth 2.0 browser flow for Drive `appDataFolder` sync.
 * Reads `client_id` from `~/.cobf-reader/google_oauth.properties` (never committed to git).
 *
 * For zero-OAuth sync today, point **Shared sync folder path** at a Google Drive Desktop,
 * OneDrive, or Syncthing folder instead.
 */
object GoogleDriveOAuthHelper {
    private const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private const val REDIRECT_URI = "http://127.0.0.1:8765/callback"

    private val configFile = File(
        File(System.getProperty("user.home"), ".cobf-reader"),
        "google_oauth.properties",
    )

    fun loadClientId(): String? {
        if (!configFile.exists()) return null
        return runCatching {
            Properties().apply { configFile.inputStream().use(::load) }
                .getProperty("client_id")
                ?.trim()
                ?.ifBlank { null }
        }.getOrNull()
    }

    fun buildAuthUrl(clientId: String): String {
        val encRedirect = URLEncoder.encode(REDIRECT_URI, Charsets.UTF_8)
        val encScope = URLEncoder.encode(SCOPE, Charsets.UTF_8)
        return "https://accounts.google.com/o/oauth2/v2/auth" +
            "?client_id=$clientId" +
            "&redirect_uri=$encRedirect" +
            "&response_type=code" +
            "&scope=$encScope" +
            "&access_type=offline"
    }

    fun openBrowserForDriveConnect(): Result<String> = runCatching {
        val clientId = loadClientId()
            ?: error("Missing ~/.cobf-reader/google_oauth.properties (client_id=...). See google_drive_setup.md or use Shared sync folder.")
        val url = buildAuthUrl(clientId)
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().browse(URI(url))
        }
        "Opened Google Drive sign-in in your browser"
    }
}
