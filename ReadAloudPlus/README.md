# Read Aloud Plus

> **A modern, high-performance browser extension for dual-voice alternating text-to-speech, customizable punctuation pauses, and synchronized word-level highlighting.**

[![Microsoft Edge Add-ons](https://img.shields.io/badge/Microsoft_Edge-Available_on_Add--ons-0078D7?logo=microsoftedge&logoColor=white)](https://microsoftedge.microsoft.com/addons/detail/read-aloud-plus/jobjkeahlajafoombjfnlinjnnhjanga)
[![Manifest V3](https://img.shields.io/badge/Manifest-V3-success)](#)
[![Tests](https://img.shields.io/badge/Tests-60%20passing-brightgreen)](#)

---

## 🌟 Install

- **Microsoft Edge Add-ons (Official Store):**  
  👉 [**Get Read Aloud Plus for Microsoft Edge**](https://microsoftedge.microsoft.com/addons/detail/read-aloud-plus/jobjkeahlajafoombjfnlinjnnhjanga)

- **Manual / Developer Mode Installation (Edge & Chrome):**
  1. Clone or download this repository.
  2. Open `edge://extensions` or `chrome://extensions`.
  3. Enable **Developer mode** (toggle in the bottom-left or top-right).
  4. Click **Load unpacked** and select the extension directory.

---

## 🚀 Key Features

* **🎭 Alternating Dual-Voice Reading:** Alternates between two natural voices (Voice A / Voice B) on each sentence boundary, improving retention, focus, and listening stamina during long reading sessions.
* **⏱️ Configurable Pause Durations:** Set exact pause lengths (in milliseconds) after sentences (`.`, `!`, `?`) and commas (`,`, `;`, `:`), restoring natural conversational pacing.
* **✨ High-Performance Word & Sentence Highlighting:** Uses modern browser **CSS Custom Highlight API** (`CSS.highlights`) for zero-layout-shift, ultra-smooth synchronized highlighting, with automatic DOM wrapper fallback.
* **🎯 Read Aloud From Here:** Right-click anywhere on the page (or on selected text) to start reading immediately from that exact word or paragraph.
* **🖱️ Jump On Selection:** Highlight or select text mid-playback to automatically jump reading to that point in real-time.
* **⏸️ Chromium Pause-Bug Immunity:** Automatically mitigates Chromium's known 15-second speech synthesis timeout bug by cleanly slicing segments and executing instant resumes.
* **📖 Custom Pronunciation Dictionary:** Define custom case-insensitive phonetic substitutions (e.g., `SQL` → `sequel`, `VIC` → `V-I-C`) without altering the original text on the page.
* **🌐 Per-Site Configuration Overrides:** Save custom speech rates, pitches, voices, and pause durations for specific websites.
* **⌨️ Global Keyboard Shortcut:** Press `Alt + Shift + S` (or custom configured shortcut) to instantly play/pause or start reading from selected text.
* **🛡️ 100% Private & Local:** Runs entirely on-device using standard Web Speech APIs. Zero analytics, zero tracking, and no external data transmissions.

---

## ⌨️ Shortcuts & Controls

| Action | Shortcut / Trigger | Description |
| --- | --- | --- |
| **Play / Pause / Resume** | `Alt + Shift + S` | Toggles playback. If text is selected while paused or stopped, starts reading from the selection. |
| **Read Aloud from Here** | Right-click → **Read aloud from here** | Starts reading from the right-clicked word or selection start. |
| **Stop Reading** | Right-click → **Stop reading aloud** or Popup **Stop** | Halts playback and resets all highlighting. |
| **Skip Forward / Back** | Popup `Next` / `Prev` buttons | Skips forward or backward segment by segment. |

---

## 📂 Project Structure

```
ReadAloudPlus/
├── manifest.json              # Manifest V3 configuration & permissions
├── background/
│   └── service-worker.js      # Background service worker, context menus & command router
├── content/
│   ├── reader.js              # Core engine: segmentation, speech lifecycle, highlight sync
│   └── reader.css             # Sentence and word highlight styling (light & dark mode)
├── shared/
│   └── settings.js            # Storage layer: global defaults, per-site overrides, voice matching
├── popup/
│   ├── popup.html             # Quick transport controls (play/pause/stop/skip, speed, pitch)
│   ├── popup.css
│   └── popup.js
├── options/
│   ├── options.html           # Full settings, pause timings, pronunciations, site overrides
│   ├── options.css
│   └── options.js
├── icons/                     # Extension icons (16px, 32px, 48px, 128px)
├── dist/                      # Packaged release archives
└── tests/
    └── reader.test.js         # Automated test suite (60 tests across 9 test suites)
```

---

## 🧪 Testing

The codebase includes an extensive suite of **60 unit and integration tests** covering sentence segmentation, pause timing, keyboard state machines, DOM caret resolution, Chromium pause bug immunity, speech error recovery, and codebase-wide JavaScript syntax validation.

Run the test suite using Node.js:

```bash
npm test
```

### Test Suites Overview:
1. **Suite 1:** Sentence boundary segmentation & abbreviation handling
2. **Suite 2:** Punctuation pause rules & duration mapping
3. **Suite 3:** Keyboard shortcut toggle & playback state machine
4. **Suite 4:** Mouse selection isolation & `jumpOnSelect`
5. **Suite 5:** Anchor resolution & segment slicing
6. **Suite 6:** Robust pause/resume lifecycle & pause bug immunity
7. **Suite 7:** Natural HD voice detection & smart pairing
8. **Suite 8:** Speech synthesis error recovery (`onerror: interrupted`)
9. **Suite 9:** Codebase-wide JavaScript AST syntax & manifest verification

---

## 🔒 Privacy & Permissions

Read Aloud Plus is built with privacy as a first principle:
* `storage`: Used solely to store user preferences and per-site configurations locally in your browser.
* `activeTab` & `scripting`: Used to inject and execute the reader engine on the active tab when requested.
* `contextMenus`: Used to provide the "Read aloud from here" right-click menu option.

No browsing history, page contents, or personal information is ever collected or sent to external servers.

---

## 📄 License

MIT License. Feel free to use, modify, and distribute.
