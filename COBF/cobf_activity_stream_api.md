# COBF Activity Stream — Technical Findings & Selectors

> **Status:** Living research document. Outdated or incorrect findings are marked with ~~strikethrough~~ and replaced inline so the change history stays visible.  
> **Security:** Do **not** store personal session cookies, passwords, or RSS `key=` tokens in this file. (See `cobf_rss_feeds_and_app_notes.md` privately — keep it gitignored.)

---

## 1. Platform & Base URLs

- **Forum software:** Invision Community (IPS) behind Cloudflare (`server: cloudflare`, `cf-cache-status: DYNAMIC`)
- **Logged-in test account observed:** `kmukul` (`x-ips-loggedin: 1`)
- **Activity Stream URLs:**
  - All Activity: `https://thecobf.com/forum/discover/`
  - Members I Follow: `https://thecobf.com/forum/discover/followed-members/`
  - Unread Content: `https://thecobf.com/forum/discover/unread/`
  - Content I Started: `https://thecobf.com/forum/discover/content-started/`
  - Search: `https://thecobf.com/forum/search/`
  - Custom stream creation: `https://thecobf.com/forum/discover/?do=create`

---

## 2. How the Stream Page Loads Data (Does It Use RSS?)

- ~~**Assumption to check:** Does the activity stream page consume the `.xml/` RSS feed?~~  
  **Verified (2027-01-01): No.** The Activity Stream page renders HTML directly from Invision Community's backend (`core.front.streams`) and loads older/newer items via AJAX/JSON. The `.xml/` RSS links are separate, read-only exports of the same stream capped at 25 items.

### Pagination ("Load more activity")
- **Trigger element:** `[data-role="loadMoreContainer"] a[data-action="loadMore"]` (`href="#"`, JS-only — no `<noscript>` pagination links).
- **Network call:** XHR `POST` to the stream URL (e.g., `https://thecobf.com/forum/discover/` or `https://thecobf.com/forum/discover/followed-members/`).
  - **Headers:**
    - `X-Requested-With: XMLHttpRequest`
    - `Content-Type: application/x-www-form-urlencoded; charset=UTF-8`
    - `Accept: */*`
    - `Referer: <streamUrl>?&before=<timestamp>`
  - **Form body parameters (verified from `front_front_streams.js`):**
    - `before=<unix_timestamp>` (from the last `li[data-role="activityItem"]`'s `data-timestamp`)
    - `view=<expanded|condensed>`
    - any active stream filter diff (e.g. `stream_date_type=relative`)
    - `csrfKey=<token>`
- **Response format:** HTTP `200`, `Content-Type: application/json;charset=UTF-8`, JSON object with keys:
  - `title`, `blurb`, `config` (JSON-encoded string), `count` (e.g. `"25"`), `results` (HTML fragment of `<li>` elements), `id`, `url`
- **Verified result:** One click appended **+25 older items** (`27 → 52` on All Activity; `25 → 50` on Members I Follow).
- **Auto-polling (newer items):** `POST https://thecobf.com/forum/discover/` with `after=<unix_timestamp>&csrfKey=<token>` (every ~15s on All Activity; not present on Members I Follow). When there are no new items, `count` is `"0"`.

### RSS Feed Findings (for comparison)
- **RSS 2.0 XML feeds exist** (verified in `cobf_rss_feeds_and_app_notes.md`), e.g.:
  - `https://thecobf.com/forum/discover/all.xml/`
  - `https://thecobf.com/forum/discover/4.xml/?member=<id>&key=<key>` (*Members I Follow*)
  - `https://thecobf.com/forum/9-investment-ideas.xml/?member=<id>&key=<key>`
- **Hard limits:**
  - Capped at **25 items**.
  - **No pagination** (`?page=2` / `&offset=` are not supported by Invision Community RSS feeds).
  - Read-only (no login, no follow/unfollow, no thread ignore).

---

## 3. Verified HTML Selectors (All Activity)

| Element | Selector / Attribute | Notes |
| --- | --- | --- |
| Stream controller | `[data-streamid="all"][data-controller="core.front.streams.main, core.front.core.ignoredComments"]` | Outer wrapper |
| Results wrapper | `div[data-role="streamResults"][data-streamurl="https://thecobf.com/forum/discover/"]` | Has `data-autopoll=""` |
| Stream list | `ol.ipsStream[data-role="streamContent"]` | Contains `li.ipsStreamItem_time` headers + items |
| Activity item | `ol.ipsStream li[data-role="activityItem"]` | **Must be descendant selector** — loaded batches are wrapped inside an extra unclassed `<div>` (`ol.ipsStream > div > li`) |
| Item timestamp (cursor) | `data-timestamp` attribute on `<li>` | Unix seconds |
| Unread wrapper | `div.ipsStreamItem_unread` | Present on unread items |
| First unread post link | `h2.ipsStreamItem_title a[data-linktype="star"][href*="?do=getNewComment"]` | Contains `span.ipsItemStatus` |
| Thread title & comment URL | `h2.ipsStreamItem_title span.ipsType_break.ipsContained a[data-linktype="link"][data-searchable]` | Topic ID & comment ID are in `/forum/topic/<topicId>-<slug>/?do=findComment&comment=<commentId>` |
| Avatar link | `a.ipsUserPhoto.ipsUserPhoto_mini[href*="/forum/profile/"]` | Inside `div.ipsStreamItem_header` |
| Author profile link | `p.ipsStreamItem_status a.ipsType_break[href*="/forum/profile/"]` | First profile link is the post author; second (when present) is the topic starter |
| Forum / board link | `p.ipsStreamItem_status a[href^="https://thecobf.com/forum/"]:not([href*="/profile/"])` | e.g., `/forum/4-general-discussion/` |
| Post snippet | `div.ipsStreamItem_snippet div[data-ipstruncate]` | Rich text excerpt |
| Timestamp permalink | `ul.ipsStreamItem_meta li a.ipsType_blendLinks time` | Has ISO UTC `datetime`, `title`, `data-short`; parent `<a>` is permalink |
| Reply count | `ul.ipsStreamItem_meta li a.ipsType_blendLinks` containing `i.fa.fa-comment` | |
| Tags | `ul.ipsTags li a.ipsTag[rel="tag"][data-tag-label]` | Optional |
| Stream Options trigger | `a#elStreamOptions` | Menu `#elStreamOptions_menu` contains default-stream toggle & RSS link |
| Load more button | `a[data-action="loadMore"]` | Inside `li[data-role="loadMoreContainer"]` |
| Follow / Unfollow buttons | **None on Activity Stream page** | Count of `[data-followapp]`, `.ipsFollow`, `[data-action*="follow"]` is `0` here — must inspect topic & member profile pages |

---

---

## 4. Manage Followed Content (`/forum/followed/`)

Used for **post-login onboarding** (show members the user already follows on COBF) and syncing followed topics.

- **Tabs (`.ipsSideMenu a.ipsSideMenu_item`):**
  - Followed Topics (default): `https://thecobf.com/forum/followed/?type=forums_topic`
  - Followed Members: `https://thecobf.com/forum/followed/?type=core_member`
  - Pagination (when multi-page): `&page=<N>` via `ul.ipsPagination li.ipsPagination_page a[data-page]`
- **List items:** `#elFollowedContent ol.ipsDataList[data-role="tableRows"] > li.ipsDataItem[data-controller="core.front.system.manageFollowed"]`
- **Followed Member selectors:**
  - `memberId`: `li[data-followid]` (`"member-<id>"`) or `[data-controller="core.front.core.followButton"][data-followid="<id>"]` (`data-followapp="core"`, `data-followarea="member"`)
  - Name & profile URL: `.ipsDataItem_main h3 a` (text & `href`)
  - Avatar: `.ipsDataItem_icon a.ipsUserPhoto img` (`src`)
  - Notification frequency: `li[data-role="followFrequency"]` (e.g. `"Immediate notification"`, `"No notifications"`)
  - Follow date: `li[data-role="followDate"] time` (`datetime` + text)
- **Followed Topic selectors:**
  - Title & URL: `.ipsDataItem_main h4.ipsDataItem_title a`
  - `topicId`: `[data-controller="core.front.core.followButton"][data-followid="<id>"]` (`data-followapp="forums"`, `data-followarea="topic"`)
  - Notification frequency: `li[data-role="followFrequency"]`

---

## 5. Topic / Thread Page (`/forum/topic/<id>-<slug>/page/<N>/`)

| Element | Selector / Attribute |
| --- | --- |
| Post container | `article.cPost.ipsComment[id^="elComment_"]` |
| Comment ID | `div[id^="comment-"][data-controller="core.front.core.comment"]` → `data-commentid` (plus JSON `data-quotedata`) |
| Author name & profile URL | `aside.cAuthorPane h3.cAuthorPane_author a` |
| Avatar | `aside.cAuthorPane li[data-role="photo"] a.ipsUserPhoto img` (`src`) |
| Timestamp & permalink | `.ipsComment_meta a[href*="#findComment-"] time` (`datetime` ISO UTC) |
| Post body HTML | `.cPost_contentWrap div[data-role="commentContent"]` |
| Quotes | `blockquote.ipsQuote` (`data-ipsquote-username`, `data-ipsquote-timestamp`, `.ipsQuote_citation`, `.ipsQuote_contents`) |
| Pagination | `ul.ipsPagination` (URL pattern `/forum/topic/<id>-<slug>/page/<N>/#comments`) |

### Follow / Unfollow Endpoints
- **Button wrapper:** `[data-controller="core.front.core.followButton"][data-followapp="forums"][data-followarea="topic"][data-followid="<topicId>"]` containing `div.ipsFollow[data-following="true"|"false"]` (same pattern for members with `follow_app=core`, `follow_area=member`).
- **Load form (GET):** `https://thecobf.com/forum/index.php?app=core&module=system&controller=notifications&do=follow&follow_app=<app>&follow_area=<area>&follow_id=<id>`
- **Save/Follow (POST, `application/x-www-form-urlencoded`):**
  - Action: `https://thecobf.com/forum/notifications/?do=follow&follow_app=<app>&follow_area=<area>&follow_id=<id>`
  - Key fields: `follow_type` (`immediate` / `daily` / `weekly` / `none`), `follow_public_checkbox` / `follow_public`, `follow_submitted`, `radio_follow_type__empty`, `csrfKey=<token>`
- **Unfollow (POST):** URL from `[data-action="unfollow"]` inside the loaded follow form (`?app=core&module=system&controller=notifications&do=unfollow&id=<followHash>&follow_app=...&follow_area=...&csrfKey=<token>&ref=<base64Url>`).
- **Refresh button markup (GET):** `?app=core&module=system&controller=notifications&do=button&follow_app=...&follow_area=...&follow_id=...`

---

## 6. Still To Verify (Open Questions)

- ~~Exact `POST` form body parameters (e.g., `before`, `after`, `csrfKey`, `query` params) sent by "Load more activity" and auto-poll.~~ → **Verified (2027-01-01)** above.
- ~~Whether direct HTTP requests from outside the browser (`OkHttp` / `curl`) bypass or hit a Cloudflare bot challenge.~~  
  **Verified (2027-01-01): HTTP `403 Forbidden`!** Unauthenticated `curl.exe` requests (both default UA and Chrome UA) to `https://thecobf.com/forum/discover/` returned `HTTP/1.1 403 Forbidden` (`Server: cloudflare`, `x-turbo-charged-by: LiteSpeed`, body: `Error 403 - Forbidden` with Cloudflare `jsd/main.js` script). **Implication:** Direct bare HTTP polling without a real authenticated browser session / WebView login cookie will likely be blocked — plan for a real **user-driven login screen** (and test with a legitimate logged-in cookie).
- ~~DOM selectors & pagination on the **Members I Follow** stream (`/forum/discover/followed-members/`) — confirm it matches All Activity.~~ → **Verified (2027-01-01):** Identical selectors & `POST` pagination (`data-streamid="4"`, no auto-poll notice).
- ~~DOM structure of a **topic/thread page** (posts, quotes, pagination, follow/unfollow button endpoint).~~ → **Verified (2027-01-01)** above.
- ~~DOM structure of a **member profile page** (follow/unfollow button endpoint).~~ → **Verified (2027-01-01):** Uses same `followButton` endpoint with `follow_app=core`, `follow_area=member`.
- Login flow (standard form + CSRF token + cookies, or WebView-based one-time login to capture Cloudflare & IPS session cookies).
- Confirm **Unread Content** (`/forum/discover/unread/`) & **Content I Started** (`/forum/discover/content-started/`).
- Confirm whether COBF has any server-side "ignore topic" feature (or if ignoring stays strictly local in SQLDelight).

---

## Change Log

- **2027-01-01:** Initial creation from live browser inspection of `https://thecobf.com/forum/discover/` (All Activity) and prior RSS notes.
- **2027-01-01:** Added Phase 1 `403 Forbidden` Cloudflare test result, exact `POST` body params (`before`, `after`, `view`, `csrfKey`), **Members I Follow** confirmation, **Manage Followed Content** (`/forum/followed/`), **Topic/Thread Page** selectors, and **Follow/Unfollow** AJAX endpoints.
