# COBF Android App — Research Plan

> **Status:** Living checklist. Update items with `[x]` as verified, and use ~~strikethrough~~ when an assumption or step turns out wrong or unnecessary.  
> **Security:** Never record passwords, session cookies, `cf_clearance`, or personal RSS `key=` tokens in this file.

---

## Phase 1: Transport, Auth & Cloudflare (Highest Risk)
- [x] **Direct HTTP test (non-browser):** Verified **2027-01-01** — unauthenticated `curl.exe` (default UA and Chrome UA) to `https://thecobf.com/forum/discover/` returns **HTTP `403 Forbidden`** (`Server: cloudflare`, `x-turbo-charged-by: LiteSpeed`, Cloudflare `jsd/main.js` script). A real user login flow / authenticated browser session cookies are required.
- [ ] **Login flow inspection:** Inspect the login form on `thecobf.com/forum/login/` (required fields, `csrfKey`, redirect flow, 2FA if any, session cookie names & TTL).
- [ ] **Cookie sharing strategy:** Confirm whether one-time WebView login → extracting cookies into `OkHttp` `CookieJar` works cleanly for background requests (including `cf_clearance` if Cloudflare sets one).
- [ ] **User-Agent / Header sensitivity:** Verify whether Cloudflare requires matching `User-Agent` / `Accept` / `Referer` / `X-Requested-With` headers between login and API calls.

## Phase 2: Activity Streams & Pagination Protocol
- [x] **Exact `POST` body for "Load more activity":** Verified **2027-01-01** (`before`, `view`, filter diffs, `csrfKey` → JSON with `count`, `results`).
- [x] **Exact `POST` body for auto-poll (newer items):** Verified **2027-01-01** (`after=<timestamp>&csrfKey=<token>`).
- [x] **Verify `Members I Follow` stream (`/forum/discover/followed-members/`):** Verified **2027-01-01** (same selectors & `POST` pagination; `data-streamid="4"`, no auto-poll notice).
- [ ] **Verify `Unread Content` (`/forum/discover/unread/`) & `Content I Started` (`/forum/discover/content-started/`):** Confirm any differences (e.g., `streamReadType`, filters).
- [ ] **Verify custom streams (`/forum/discover/?do=create`):** Confirm whether custom streams use the same endpoint/selectors with a numeric stream ID.
- ~~[ ] **Confirm RSS fallback need:** Decide whether `com.prof18.rssparser` is even needed once `POST` stream fetching is proven reliable.~~ → **Not needed for primary feeds** (Activity Stream `POST` handles full HTML + pagination).

## Phase 3: Topic / Thread Pages (Native Reading)
- [x] **Thread HTML structure:** Verified **2027-01-01** (see [cobf_activity_stream_api.md](cobf_activity_stream_api.md)).
- [x] **Thread pagination:** Verified **2027-01-01** (`/forum/topic/<id>-<slug>/page/<N>/#comments` via `ul.ipsPagination`).
- [ ] **Mark-as-read behavior:** Check whether fetching a thread page automatically marks it read on the server, and find the endpoint for "Mark site read".
- [ ] **Rich content edge cases:** Nested quotes, code/tables, YouTube/tweet embeds, financial charts/attachments, spoiler tags.

## Phase 4: Follow, Unfollow & Ignore Actions
- [x] **Follow / Unfollow thread:** Verified **2027-01-01** (`do=follow` / `do=unfollow` AJAX `POST` with `follow_type` & `csrfKey`).
- [x] **Follow / Unfollow member:** Verified **2027-01-01** (same endpoint with `follow_app=core&follow_area=member`).
- [x] **Existing followed lists:** Verified **2027-01-01** (`/forum/followed/?type=core_member` & `?type=forums_topic`).
- [ ] **Ignore thread strategy:** Confirm whether COBF has any server-side "ignore topic" feature; if not, finalize local **Room** `ignored_topics (topicId, title, ignoredAt)` filtering.
- [ ] **Ignore member (optional):** Check if IPS's native ignore user list is worth exposing or mirroring locally.

## Phase 5: Open-Source Reference Review (Before Scaffolding)
- [x] **Optional clone for UI/sync patterns:** `prof18/feed-flow` (Apache 2.0) — cloned to `references/feed-flow` on 2027-01-01; ready to inspect Material 3 feed list, state management, and repo structure.
- [ ] **Optional clone for local-first caching:** `spacecowboy/Feeder` (GPL-3.0) — inspect Room schema, unread filtering, and `WorkManager` sync scheduling.
- [ ] **Pick final module structure:** Single Android module (`app`) vs. `data` / `ui` / `parser` split for clean Jsoup parser unit tests (saving anonymized HTML fixtures for tests).

## Phase 6: Posting / Replying (~~Out of Scope for v1? — Decide~~ Decided: Out of Scope)
- ~~[ ] Decide if **v1 is read + follow/unfollow + ignore only**, or should also include **replying to threads** (requires inspecting CKEditor/IPS reply `POST` endpoint).~~ → **Decided (2027-01-01): Read-only v1.** Provide an **"Open in Browser"** button for replying and advanced actions.

---

## Research Log

- **2027-01-01:** Created research plan after inspecting **All Activity** (`/forum/discover/`) and documenting selectors & XHR `POST` pagination in [cobf_activity_stream_api.md](cobf_activity_stream_api.md).
