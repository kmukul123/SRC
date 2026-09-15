(() => {
  if (globalThis.ReadAloudSettings && typeof module === 'undefined') return;

  const DEFAULT_GLOBAL = {
  sentencePauseMs: 400,
  commaPauseMs: 150,
  rate: 1.4,
  pitch: 1,
  voiceAURI: '',
  voiceBURI: '',
  voiceFilter: 'all',
  voiceLangFilter: 'auto',
  highlight: true,
  jumpOnSelect: true,
  debugLogging: false,
  pronunciations: {},
};

const STORAGE_KEY = 'readAloudSettings';

// storage.local is authoritative — it always works, regardless of account/sync policy.
// storage.sync is best-effort on top of it (lets settings follow a signed-in profile),
// but on managed profiles a sync write can silently no-op, so it must never be the only copy.
async function readRaw() {
  try {
    const local = await chrome.storage.local.get(STORAGE_KEY);
    if (local && local[STORAGE_KEY]) return local[STORAGE_KEY];
  } catch {
    // ignore
  }
  try {
    const synced = await chrome.storage.sync.get(STORAGE_KEY);
    if (synced && synced[STORAGE_KEY]) return synced[STORAGE_KEY];
  } catch {
    // ignore
  }
  return null;
}

async function writeRaw(value) {
  await chrome.storage.local.set({ [STORAGE_KEY]: value });
  try {
    await chrome.storage.sync.set({ [STORAGE_KEY]: value });
  } catch {
    // ignore — local write above already succeeded
  }
}

async function loadSettings() {
  const stored = await readRaw();
  const global = { ...DEFAULT_GLOBAL, ...(stored?.global || {}) };
  // Migrate existing profiles holding the old default speed (1.5) to the new default (1.4)
  if (stored?.global && stored.global.rate === 1.5 && !stored.rate14Migrated) {
    global.rate = 1.4;
    stored.global.rate = 1.4;
    stored.rate14Migrated = true;
    writeRaw(stored).catch(() => {});
  }
  return {
    global,
    perSite: stored?.perSite || {},
  };
}

async function saveGlobal(patch) {
  const settings = await loadSettings();
  settings.global = { ...settings.global, ...patch };
  settings.rate14Migrated = true;
  await writeRaw(settings);
  return settings;
}

async function saveForSite(hostname, patch) {
  const settings = await loadSettings();
  settings.perSite[hostname] = { ...(settings.perSite[hostname] || {}), ...patch };
  await writeRaw(settings);
  return settings;
}

async function clearSite(hostname) {
  const settings = await loadSettings();
  delete settings.perSite[hostname];
  await writeRaw(settings);
  return settings;
}

async function resolveForSite(hostname) {
  const settings = await loadSettings();
  return { ...settings.global, ...(settings.perSite[hostname] || {}) };
}

globalThis.ReadAloudSettings = {
  DEFAULT_GLOBAL,
  STORAGE_KEY,
  loadSettings,
  saveGlobal,
  saveForSite,
  clearSite,
  resolveForSite,
};

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = globalThis.ReadAloudSettings;
  }
})();
