(() => {
  if ((globalThis.ReadAloudSettings || globalThis.__readAloudSettingsLoaded) && typeof module === 'undefined') return;
  globalThis.__readAloudSettingsLoaded = true;

  var DEFAULT_GLOBAL = {
  sentencePauseMs: 1000,
  commaPauseMs: 0,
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

var STORAGE_KEY = 'readAloudSettings';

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

function isHdVoice(voice) {
  if (!voice || !voice.name) return false;
  return /\b(natural|neural|hd|premium|enhanced|high[- ]quality|studio)\b|\((natural|neural|hd|premium|enhanced)\)/i.test(
    voice.name
  );
}

function isFemaleVoice(voice) {
  if (!voice || !voice.name) return false;
  return /\b(female|woman|jenny|aria|michelle|samantha|victoria|zira|susan|hazel|heera|catherine|linda|stephanie|sarah|emma|olivia|ava|elvira|denise|celeste|mathilde|brigitte|katja|amalia|elsa|francesca|claudia)\b/i.test(
    voice.name
  );
}

function isMaleVoice(voice) {
  if (!voice || !voice.name) return false;
  return /\b(male|man|guy|christopher|eric|roger|steffan|david|george|mark|richard|james|brian|william|john|thomas|alvaro|jorge|henri|paul|stefan|bernd|diego)\b/i.test(
    voice.name
  );
}

// Automatically selects two high-quality/HD voices matching the user's language,
// preferring one female and one male voice for clean sentence-alternating dialogue.
function findDefaultVoices(voices, targetLang) {
  if (!Array.isArray(voices) || voices.length === 0) {
    return { voiceA: null, voiceB: null };
  }

  const userLang = (
    targetLang ||
    (typeof navigator !== 'undefined' && ((navigator.languages && navigator.languages[0]) || navigator.language)) ||
    'en-US'
  ).toLowerCase();
  const primaryPrefix = userLang.split('-')[0];

  let langPool = voices.filter((v) => {
    const vLang = (v.lang || '').toLowerCase();
    return vLang.startsWith(primaryPrefix) || vLang.replace(/_/g, '-').startsWith(primaryPrefix);
  });

  if (!langPool.length) {
    langPool = voices.filter((v) => (v.lang || '').toLowerCase().startsWith('en'));
  }
  if (!langPool.length) {
    langPool = voices.slice();
  }

  const hdVoices = langPool.filter(isHdVoice);
  const googleVoices = langPool.filter((v) => /\bgoogle\b/i.test(v.name));
  const pool =
    hdVoices.length >= 2
      ? hdVoices
      : hdVoices.length === 1
      ? [...hdVoices, ...langPool.filter((v) => v !== hdVoices[0])]
      : googleVoices.length >= 2
      ? googleVoices
      : langPool;

  const female = pool.find(isFemaleVoice);
  const male = pool.find((v) => v !== female && isMaleVoice(v));

  let voiceA = null;
  let voiceB = null;

  if (female && male) {
    voiceA = female;
    voiceB = male;
  } else if (pool.length >= 2) {
    voiceA = pool[0];
    voiceB = pool[1];
  } else {
    voiceA = pool[0] || null;
    voiceB = voices.find((v) => v !== voiceA) || voiceA;
  }

  return { voiceA, voiceB };
}

async function resolveForSite(hostname) {
  const settings = await loadSettings();
  return { ...settings.global, ...(settings.perSite[hostname] || {}) };
}

globalThis.ReadAloudSettings = {
  DEFAULT_GLOBAL,
  STORAGE_KEY,
  isHdVoice,
  findDefaultVoices,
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
