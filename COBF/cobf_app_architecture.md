# COBF Custom Android App — Architecture & Decisions

> **Status:** Living research document. Wrong or superseded recommendations are marked with ~~strikethrough~~ and replaced inline so the reasoning history stays visible.

---

## 1. Goal & Requirements

> Full checklist tracked in [cobf_requirements.md](cobf_requirements.md).

- **Platform:** ~~Custom **native Android app** (Kotlin + Jetpack Compose)~~ **Cross-platform native app (Kotlin Multiplatform + Compose Multiplatform)** targeting **Android** (mobile) and **Windows Desktop** (JVM) — iOS possible later. **Not** an in-app WebView reader.
- ~~**Browser testing note:** Browsers block direct cross-origin requests to `thecobf.com` (CORS) and hide forum cookies from JS, so the Web target will use a tiny **local dev proxy** on `localhost` during testing. Android & Desktop connect directly to `thecobf.com`.~~  
  **Updated (2027-01-01):** Dropping the Web/browser target eliminates CORS and proxy complexity completely. Both **Windows Desktop** and **Android** use native HTTP clients (`Ktor` + `OkHttp` engine) and talk directly to `thecobf.com` with persistent cookies.
- **Core features:**
  - Log in to `thecobf.com` and persist session.
  - Track **Members I Follow** and **All Activity** (plus other streams like *Unread Content* / *Content I Started*).
  - Load older items (infinite scroll / pagination).
  - Follow / unfollow members and threads.
  - Ignore threads (hide unwanted threads from feeds).
  - Read threads natively (offline cache via Room).

---

## 2. Data Strategy (Updated as Findings Came In)

- ~~**Initial idea:** Use RSS feeds as the primary feed source + WebView to read full threads.~~  
  **Correction (2027-01-01):** Superseded for two reasons:
  1. User wants a **native app UI**, not an in-app WebView reader.
  2. Invision Community RSS feeds are **capped at 25 items and do not support pagination** (`?page=2`, `&offset=`), whereas the Activity Stream's XHR `POST` endpoint natively returns **JSON with 25-item HTML chunks and timestamp-based infinite pagination** (`before=<unix_timestamp>`).
- **Current recommended strategy:**
  - **Activity streams & pagination:** Authenticated `POST` to `/forum/discover/` (and `/discover/followed-members/`, etc.), extract JSON `results`, parse `<li>` items with **Jsoup**.
  - **Full thread reading:** Fetch thread HTML with session cookies, parse posts with **Jsoup**, render natively in Compose + cache in **Room**.
  - **Thread ignoring:** Local **Room** table of ignored `topicId`s (fast, instant, works across all streams even without server-side ignore support).
  - **Follow / unfollow members & threads:** Triggered via authenticated HTTP calls to the topic/profile follow endpoints *(to be verified on live pages)*.
  - **RSS feeds:** Optional lightweight fallback / quick poll for new items only (not required if direct Activity Stream `POST` works cleanly).

---

## 3. Recommended Libraries (~~Native Kotlin / Android~~ Kotlin Multiplatform)

| Purpose | Library | License / Notes |
| --- | --- | --- |
| HTML parsing | ~~**`org.jsoup:jsoup`**~~ **`com.fleeksoft.ksoup:ksoup`** | MIT — pure Kotlin Multiplatform Jsoup port (same API, works on Android & Windows JVM; iOS-ready) |
| HTTP & cookies | ~~**`OkHttp`** + persistent cookie jar~~ **Ktor Client** (OkHttp engine on Android & Windows JVM) | Apache 2.0 — shared networking layer with persistent cookie storage, **no CORS** |
| Local DB / offline cache | ~~**Room** (SQLite)~~ **SQLDelight** (or Room KMP) | Apache 2.0 — stores cached items, read/unread state, **followed members (`notify`)**, **followed threads (`notify`)**, and **ignored threads** (matches `references/feed-flow` pattern) |
| Background sync & notifications | **WorkManager** (Android) + **System tray / toast** (Windows) | Apache 2.0 — polls followed activity and notifies only where `notify = true` and not ignored |
| UI | **Compose Multiplatform + Material 3** | Shared **identical look & feel** across Android (primary) & Windows Desktop; responsive list-detail layout on wide windows |
| Images | **Coil 3 (KMP)** *(to confirm versions at scaffold)* | Avatars & inline post images across Android + Desktop |
| Serialization | **`kotlinx.serialization`** | JSON parsing for IPS AJAX responses & `cobf_state.json` sync |
| DI / Navigation | **Koin + Compose Navigation** *(verify versions against `references/feed-flow`)* | Lightweight KMP wiring |
| Text-to-Speech (TTS) | KMP `expect/actual` `TtsEngine` | **Android:** `android.speech.tts.TextToSpeech` (free, offline, supports foreground media notification); **Windows:** built-in SAPI / `System.Speech` |
| RSS parsing (optional fallback) | **`com.prof18.rssparser:rssparser`** | Apache 2.0 — Kotlin Multiplatform RSS/Atom/RDF parser if RSS is ever used |

### Testing & CI Strategy (Tests Written As We Go + GitHub Actions)
- **Write tests alongside each feature** (not deferred to the end).
- **HTML parser tests (`Ksoup`):** Run against saved anonymized HTML/JSON fixtures (All Activity, Members I Follow, followed members list, pagination chunk, multi-page thread) so any COBF markup change is caught immediately.
- **Sync merge tests:** Verify `cobf_state.json` last-write-wins + tombstone merges (`ignored_threads`, per-follow `notify`, `saved_posts`, `read_watermarks`).
- **Filtering & notification logic tests:** Confirm ignored threads are hidden and never trigger notifications, and `notify = false` suppresses alerts.
- **GitHub Actions CI/CD:**
  - `ubuntu-latest`: run `./gradlew jvmTest` + build **Android APK** (JDK & Android SDK preinstalled).
  - `windows-latest`: build **Windows Desktop** package/artifact.
  - Ensure `.gitignore` excludes `cobf_rss_feeds_and_app_notes.md` (personal RSS key) and `references/`.

---

## 4. Open-Source Apps Evaluated (For Forking vs. Reference)

- **Decision:** Build a clean, small Kotlin + Compose app rather than forking a full general-purpose RSS reader (since neither has Invision Community auth, AJAX pagination, or forum follow/ignore support).
- **Reference repos worth checking if needed:**
  - **`prof18/feed-flow`** (`Apache 2.0`, Kotlin Multiplatform + Compose) — clean Material 3 feed list, permissive license.
  - **`spacecowboy/Feeder`** (`GPL-3.0`, Kotlin + Jetpack Compose + Room + WorkManager) — solid local-first sync, unread tracking, and notification patterns.
- **Not used:**
  - ~~**Tapatalk**~~ — COBF does not support Tapatalk.
  - ~~**Invision Community REST API**~~ — requires admin-issued API keys; unavailable to regular members.

### Two-Store Separation (Synced State vs. Local-Only Cache)
- **Store 1 — Synced User State (`cobf_state.json` via Google Drive `appDataFolder`, tiny ~KB):**
  - `ignoredThreads`, `followedMembers` (`enabledInApp` + `notify`), `followedTopics` (`notify`), `savedPosts` (bookmarks + excerpt + note), and `readWatermarks`.
  - Every entry uses `updatedAt` (epoch millis) + `isDeleted` tombstone for conflict-free LWW merges.
- **Store 2 — Local-Only Cache DB (SQLDelight `cobf_cache.db`, NEVER synced):**
  - Bulky server data strictly on local disk: cached activity items, cached topic pages/posts, avatar/image cache, session cookies/`csrfKey`, and `alreadyNotifiedCommentIds`.
  - Can be cleared/rebuilt anytime without losing followed members, ignored threads, notification prefs, or saved posts.

### Natural Primary Keys (From COBF / Invision Community)
No synthetic UUIDs needed — COBF exposes permanent numeric IDs everywhere:
- **Message / Post:** `commentId` (e.g. `720077` from `?do=findComment&comment=720077` and `data-commentid="720077"`).
- **Topic / Thread:** `topicId` (e.g. `14738` from `/forum/topic/14738-.../`).
- **Member:** `memberId` (e.g. `149` from `/forum/profile/149-.../`).
- **Why required:** deduplicating pagination/auto-poll results, conflict-free bookmark/ignore sync, `readWatermarks`, and preventing duplicate notifications.

### Sync Architecture Note (Why Not Live SQLite / Custom P2P)
- ~~**Syncing the live SQLite `.db` file directly**~~ → **Avoid:** Concurrent writes corrupt SQLite files.
- **Recommended pattern:** Keep **SQLDelight** purely local on each device, and sync a small **timestamped JSON state file** (`cobf_state.json` with `updatedAt` + `isDeleted` tombstones) containing `ignored_threads`, per-follow `notify` flags, `saved_posts`, and `read_watermarks`. Both devices merge it cleanly into their local DB.
- **Decision (2027-01-01): Use Google Drive (`appDataFolder`) sync** by adapting the Apache 2.0 Kotlin Multiplatform module already cloned in `references/feed-flow/feedSync/googledrive/` (`commonMain`, `androidMain`, `jvmMain`, plus `iosMain` if added later).
- ~~**Copying Syncthing source code into the app**~~ → **Rejected (2027-01-01):** Syncthing is a large Go daemon (MPL-2.0), not a small Kotlin library; embedding it on Android + Windows is huge overkill for syncing a tiny JSON file.
- **Two safe, serverless transport options for `cobf_state.json` (same merge logic for both):**
  1. **Google Drive `appDataFolder` *(primary choice)*** — HTTPS-encrypted, works when only one device is online, zero extra apps, reference code already cloned in `references/feed-flow/feedSync/googledrive/` (`GoogleDriveDataSourceAndroid.kt` & `GoogleDriveDataSourceJvmImpl.kt`).
  2. **Syncthing-shared folder *(optional future backend)*** — user installs Syncthing separately; our app just reads/writes `cobf_state.json` in that folder.
- **True embedded P2P CRDT DBs** (`Automerge`, `Yjs`, `cr-sqlite`) exist, but lack turnkey Kotlin Multiplatform transport/discovery/NAT traversal — overkill for a personal 2-device app.

---

## 5. Key Risks to De-Risk First

1. **Cloudflare bot protection:** Verify whether `OkHttp` can reach `https://thecobf.com/forum/discover/` with valid cookies without hitting a JS challenge. (Fallback: one-time WebView login to acquire `cf_clearance` + IPS session cookies and share them via `CookieManager`.)
2. **Exact `POST` body & CSRF requirements:** Confirm whether `before=` pagination requires a `csrfKey` or specific form fields.
3. **Topic & profile follow endpoints:** Inspect a thread page and a member profile page before building follow/unfollow UI.

---

## Change Log

- **2027-01-01:** Initial creation. Recorded shift from ~~RSS + WebView~~ to native Compose + Activity Stream XHR/JSON scraping + Jsoup + Room + OkHttp.
- **2027-01-01:** Shifted from ~~Android-only (Jsoup/OkHttp/Room)~~ to **Kotlin Multiplatform + Compose Multiplatform** (`Ksoup` + `Ktor` + `SQLDelight`), added **local dev proxy** note for browser CORS testing, and local storage schema for `followed_members`, `followed_threads`, `ignored_threads` with per-item `notify` flags.
- **2027-01-01:** Dropped ~~Web/browser target~~ in favor of **Windows Desktop + Android** — no CORS, no proxy needed, same `OkHttp` engine on both.
- **2027-01-01:** Locked **read-only v1** (no reply/CKEditor integration needed; **"Open in Browser"** handles replying and advanced forum actions).
- **2027-01-01:** **Implemented & verified locally (16/16 JVM unit tests passing):**
  - `:shared` KMP module (`Models`, `UrlIds`, `ActivityStreamParser`, `FollowedContentParser`, `TopicPageParser`, `CobfClient`, `SyncStateMerger`, `SyncStateCodec`, `FeedFilter`, `SpeechTextFormatter`, `SecureCredentialStore`, SQLDelight `CobfCacheDatabase` + `LocalCacheRepository`).
  - `:desktopApp` Windows Compose Multiplatform app (high-contrast slate theme, Material icons, `WindowsDpapiCredentialStore`, `WindowsTtsEngine` `System.Speech` auto-advance, `LocalFileStateStore`, headless `ScreenshotRenderer` `--screenshots`).
  - `.github/workflows/cobf-ci.yml` (`shared-tests` on `ubuntu-latest` + `windows-build` producing `COBF-Reader-Windows.zip`).
