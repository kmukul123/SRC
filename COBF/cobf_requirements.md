# COBF Android App — Requirements

> **Status:** Living requirements document. Changed or dropped requirements are marked with ~~strikethrough~~ and updated inline so decisions stay traceable.

---

## 1. Product Vision
A **custom cross-platform native app** (primarily **Android**, plus **Windows Desktop** for easy testing and desktop use — iOS possible later) for reading and tracking **Corner of Berkshire and Fairfax** (`thecobf.com`).

- ~~In-app WebView / web-wrapper reader~~ → **Rejected (2027-01-01):** User wants a real **native app UI** (native feed list, native thread view, native controls).
- ~~Android-only app~~ → **Updated (2027-01-01):** User wants **cross-platform** support for easier testing on PC.
- ~~Web / browser build as test target~~ → **Dropped (2027-01-01):** Avoids browser **CORS** and cookie-access restrictions. **Windows Desktop + Android** has **no CORS** and runs directly against `thecobf.com`.

---

## 2. Must-Have Requirements (v1)

### Authentication & Session
- [ ] Log in to `thecobf.com` inside the app.
- [ ] Stay logged in across app restarts (persistent session/cookies).
- [ ] **Secure encrypted credential/session storage (never synced):** Store session cookies (and optional login password) encrypted with hardware-backed OS security:
  - **Android:** **Android Keystore + `BiometricPrompt`** (fingerprint / biometric unlock, AES-256-GCM).
  - **Windows:** **Windows DPAPI / Credential Manager** (optional Windows Hello).
- [ ] **Post-login onboarding flow:** After logging in, load the **Activity page** and show the list of **COBF members the user is already following** so they can **select which ones to add to the app** (including per-member `notify: ON/OFF`).

### Feeds & Activity Tracking
- [ ] View **Members I Follow** activity stream.
- [ ] View **All Activity** stream (plus other streams like *Unread Content* / *Content I Started* as supported).
- [ ] **Load older items (pagination / infinite scroll)** — go further back than the 25-item RSS cap.
- [ ] See unread status, author, forum/board, timestamp, snippet, and reply count.
- [ ] Pull-to-refresh (and optional background polling) for new activity.
- [ ] Local caching of seen items for fast startup and offline browsing.

### Following & Ignoring (Stored Locally)
- [ ] **Follow / unfollow members** and **store the followed members list locally**.
- [ ] **Follow / unfollow threads (topics)** and **store the followed threads list locally**.
- [ ] **Ignore threads** and **store the ignored threads list locally** — hide unwanted threads from feeds.
- [ ] Sync/populate local followed lists after login (and keep them up to date when changed in the app).

### Notifications
- [ ] Support **notifications** for new activity (15–30 min polling via Android `WorkManager` + Windows while app/tray is open).
- [ ] **Per-follow notification toggle:** When following a **thread** or a **member**, allow selecting **notifications ON or OFF** individually.
- [ ] Never notify for ignored threads.

### Saved / Bookmarked Posts
- [ ] **Save important posts** to a dedicated **Saved Posts** page (accessible offline with post text/excerpt, author, topic, link, and optional note).
- [ ] Sync saved posts across devices.

### Text-to-Speech (Read Aloud)
- [ ] Read thread/feed messages aloud using device **Text-to-Speech (TTS)**.
- [ ] Speak **author name + message body**, then **auto-advance to the next message**.
- [ ] Playback controls: Play / Pause / Next / Previous / Stop, speed selector, and highlight the currently spoken post.
- [ ] Clean speech text (strip raw URLs, HTML markup, boilerplate signatures; option to skip or announce quoted replies).

### Cross-Device Sync (Serverless)
- [ ] Sync app-only state across Windows & Android **without hosting a custom server** (recommended: **Google Drive `appDataFolder` or Dropbox** single encrypted-in-transit JSON file — see `references/feed-flow/feedSync/`).
- [ ] State included in sync JSON (`updatedAt` / tombstone per item for conflict-free merging):
  - `ignored_threads`
  - per-follow `notify: ON/OFF` settings (for threads & members)
  - `saved_posts` (bookmarked important posts)
  - `read_watermarks` (`topicId` → `lastReadCommentId` / `lastReadTimestamp`, complementing COBF's server-side unread state)

### Native Reading Experience
- [ ] Open a thread and read posts in a **native Android UI** (not a WebView).
- [ ] Paginate through multi-page threads and jump to first unread / latest comment.

---

## 3. Open Decisions / Nice-to-Have (To Confirm)
- ~~**Replying / posting new comments** from the app (v1 read/follow/ignore only, or include posting?).~~ → **Decided (2027-01-01): Read-only for v1.** No in-app reply/post composer; provide an **"Open in Browser"** button on threads/posts for replying and other advanced actions.
- [ ] **Ignore members** (hide posts by specific users in addition to ignoring threads).
- [ ] ~~**Push / local notifications** when a followed member posts or a followed thread has new replies.~~ → **Moved to Must-Have (2027-01-01)** with per-follow ON/OFF toggle.
- [ ] **Custom streams** support (e.g., Investment Ideas or user-created IPS streams).
- [ ] **Rich media rendering** (inline images, quotes, links, tables, embedded videos/charts inside native thread view).
- [ ] **Mark thread / mark site read** synced back to the forum server.
- [ ] **Recommended / High-Signal Members discovery (v2 idea):** Suggest notable COBF contributors to follow based on objective forum signals (e.g., Investment Ideas engagement/reputation) or an editable curated list.
- [ ] ~~**Sync ignored threads** (local-only Room DB is the baseline unless cloud sync is desired).~~ → **Confirmed (2027-01-01):** Store followed threads, ignored threads, and followed members locally.

---

### Build, CI & Testing
- [ ] **Write unit tests as we go** (every parser, sync merge, filter/notification, and state change gets JVM tests alongside the implementation).
- [ ] **GitHub Actions CI/CD:** Run unit tests on every push and build **Android APK** (`ubuntu-latest`) + **Windows Desktop build** (`windows-latest`) as downloadable artifacts.

## 4. Constraints & Non-Goals
- **No official COBF API or Tapatalk:** Must work as a normal member account via standard forum endpoints.
- **No hardcoded secrets:** Never commit passwords, cookies, or personal RSS `key=` tokens to git.
- **Not a generic multi-site RSS reader:** Focused specifically on COBF (no need for OPML import, arbitrary feed discovery, etc.).

---

## Change Log
- **2027-01-01:** Initial requirements captured from user conversation (native Android app, login, followed members tracking, follow/unfollow members & threads, ignore threads, pagination for older items, rejected ~~in-app WebView reader~~).
- **2027-01-01:** Updated for **cross-platform + browser testing**, **local storage** of followed threads / ignored threads / followed members, and **notifications with per-follow ON/OFF toggle** for threads and members.
- **2027-01-01:** Switched test target from ~~Web / browser~~ to **Windows Desktop + Android** (Compose Multiplatform) to completely avoid browser CORS and cookie limits.
- **2027-01-01:** Confirmed **read-only v1** (no replying/posting in-app; use **"Open in Browser"** for replying and advanced actions).
- **2027-01-01:** Confirmed **15–30 minute notification polling** (Android `WorkManager` + Windows while app/tray is open).
- **2027-01-01:** Added **Saved / Bookmarked Posts** page and **serverless cross-device sync** scope (`ignored_threads`, per-follow `notify` settings, `saved_posts`, `read_watermarks`). Noted ~~P2P LAN sync~~ rejected due to complexity, background limits, and open-port security risks.
- **2027-01-01:** Added **Text-to-Speech (TTS) read-aloud** requirement (speak author + message, auto-advance to next message, playback controls).
- **2027-01-01:** Added **post-login flow** (load Activity page + show followed COBF members to select and add), **write-tests-as-we-go** policy, and **GitHub Actions** builds for Android APK & Windows Desktop.
- **2027-01-01:** Added **biometric-encrypted local credential/session storage** requirement (Android Keystore + `BiometricPrompt`, Windows DPAPI / Credential Manager; never synced to Google Drive).
- **2027-01-01:** Completed Milestone 1–2 (`:shared` parsers/client/SQLDelight `cobf_cache.db`/sync merger/filters/TTS formatter/DPAPI credential store + `:desktopApp` Windows UI + headless `--screenshots` + GitHub Actions CI, 16/16 JVM unit tests passing).
