# Google Drive `appDataFolder` Sync Setup (5-Minute Checklist)

The app already includes the pluggable `SyncTransport` + `SyncEngine` (tested with LWW merges & tombstones) and the Apache 2.0 Kotlin Multiplatform reference module at `references/feed-flow/feedSync/googledrive/`.

## When you're ready to enable automatic Google Drive sync
1. Go to [Google Cloud Console](https://console.cloud.google.com/) and create a free project (e.g. `cobf-reader`).
2. Enable the **Google Drive API**.
3. Configure **OAuth Consent Screen** (External or Testing, add your Google email as a test user).
4. Add scope: `https://www.googleapis.com/auth/drive.appdata` (private hidden app folder — the app **cannot** see your other Drive files).
5. Create **two OAuth 2.0 Client IDs**:
   - **Android:** package name `com.cobf.reader.android` + your debug/release SHA-1 fingerprint.
   - **Desktop (Windows):** type *Desktop app* (uses loopback receiver like `BlockingLoopbackReceiver.kt` in `references/feed-flow/feedSync/googledrive/`).
6. Store the client IDs in **`local.properties`** (already gitignored — never commit secrets to git).

## Zero-OAuth Alternative (Works Immediately Today)
`LocalFolderSyncTransport` is already implemented and tested in `:shared` — point it at a **Syncthing**, **OneDrive**, or **Google Drive Desktop** shared folder to sync `cobf_state.json` atomically across devices with zero OAuth setup.
