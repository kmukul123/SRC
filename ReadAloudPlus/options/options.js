const FIELDS = ['sentencePauseMs', 'commaPauseMs'];
const els = {
  voiceFilter: document.getElementById('voiceFilter'),
  voiceSearchFilter: document.getElementById('voiceSearchFilter'),
  languageSuggestions: document.getElementById('languageSuggestions'),
  voiceA: document.getElementById('voiceA'),
  voiceB: document.getElementById('voiceB'),
  rate: document.getElementById('rate'),
  rateOut: document.getElementById('rateOut'),
  pitch: document.getElementById('pitch'),
  pitchOut: document.getElementById('pitchOut'),
  highlight: document.getElementById('highlight'),
  jumpOnSelect: document.getElementById('jumpOnSelect'),
  debugLogging: document.getElementById('debugLogging'),
  voiceHint: document.getElementById('voiceHint'),
  saved: document.getElementById('saved'),
  siteList: document.getElementById('siteList'),
  noSites: document.getElementById('noSites'),
  newSiteHost: document.getElementById('newSiteHost'),
  addSite: document.getElementById('addSite'),
  dictList: document.getElementById('dictList'),
  noDictEntries: document.getElementById('noDictEntries'),
  newDictWord: document.getElementById('newDictWord'),
  newDictPronunciation: document.getElementById('newDictPronunciation'),
  testDictEntry: document.getElementById('testDictEntry'),
  addDictEntry: document.getElementById('addDictEntry'),
};
const pauseEls = Object.fromEntries(FIELDS.map((id) => [id, document.getElementById(id)]));

function isHdVoice(voice) {
  if (typeof ReadAloudSettings !== 'undefined' && ReadAloudSettings.isHdVoice) {
    return ReadAloudSettings.isHdVoice(voice);
  }
  if (!voice || !voice.name) return false;
  return /\b(natural|neural|hd|premium|enhanced|high[- ]quality|studio)\b|\((natural|neural|hd|premium|enhanced)\)/i.test(
    voice.name
  );
}

function isLocalVoice(voice) {
  if (!voice) return false;
  if (typeof voice.localService === 'boolean') {
    return voice.localService;
  }
  return !/\b(online|network)\b/i.test(voice.name);
}

function matchesVoiceFilter(voice, filterType) {
  switch (filterType) {
    case 'local-hd':
      return isLocalVoice(voice) && isHdVoice(voice);
    case 'hd':
      return isHdVoice(voice);
    case 'local':
      return isLocalVoice(voice);
    case 'online':
      return !isLocalVoice(voice) || /\bonline\b/i.test(voice.name);
    case 'all':
    default:
      return true;
  }
}

function formatLocaleDisplayName(rawTag) {
  const normTag = (rawTag || '').replace(/_/g, '-');
  const parts = normTag.split('-');
  const langPart = parts[0].toLowerCase();
  const regionPart = parts[1] ? parts[1].toUpperCase() : '';

  try {
    const languageNames = new Intl.DisplayNames(['en'], { type: 'language' });
    const regionNames = new Intl.DisplayNames(['en'], { type: 'region' });

    let langName = languageNames.of(langPart) || langPart;
    langName = langName.charAt(0).toUpperCase() + langName.slice(1);

    if (regionPart) {
      const regionName = regionNames.of(regionPart) || regionPart;
      return `${langName} (${regionName})`;
    }
    return langName;
  } catch {
    return normTag;
  }
}

function normalizeLocaleTag(tag) {
  if (!tag) return '';
  return tag.replace(/_/g, '-');
}

function matchesSearchFilter(voice, query) {
  if (!query || !query.trim()) return true;
  const terms = query
    .toLowerCase()
    .replace(/[()[\]{},;]/g, ' ')
    .split(/\s+/)
    .filter(Boolean);

  const normLang = normalizeLocaleTag(voice.lang || '');
  const localeDisplayName = formatLocaleDisplayName(normLang).toLowerCase();
  const voiceName = (voice.name || '').toLowerCase();
  const voiceURI = (voice.voiceURI || '').toLowerCase();
  const langTag = normLang.toLowerCase();

  const searchable = `${voiceName} ${langTag} ${localeDisplayName} ${voiceURI}`;

  return terms.every((term) => {
    if (term === 'uk' && (searchable.includes('united kingdom') || searchable.includes('en-gb') || searchable.includes('great britain'))) {
      return true;
    }
    if (term === 'us' && (searchable.includes('united states') || searchable.includes('en-us') || searchable.includes('usa'))) {
      return true;
    }
    if (term === 'au' && (searchable.includes('australia') || searchable.includes('en-au'))) {
      return true;
    }
    if (term === 'ca' && (searchable.includes('canada') || searchable.includes('en-ca') || searchable.includes('fr-ca'))) {
      return true;
    }
    if (term === 'in' && (searchable.includes('india') || searchable.includes('en-in') || searchable.includes('hi-in'))) {
      return true;
    }
    return searchable.includes(term);
  });
}

function getFilteredVoices(voices, filterType, searchQuery) {
  return voices.filter((v) => matchesVoiceFilter(v, filterType) && matchesSearchFilter(v, searchQuery));
}

function detectUserLocale() {
  const primary = (navigator.languages && navigator.languages[0]) || navigator.language || 'en-US';
  return normalizeLocaleTag(primary);
}

function populateLanguageSuggestions(voices) {
  const detectedUserLocale = detectUserLocale();
  const localeMap = new Map();

  for (const voice of voices) {
    if (!voice.lang) continue;
    const tag = normalizeLocaleTag(voice.lang);
    const parts = tag.split('-');
    const normKey =
      parts.length > 1 ? `${parts[0].toLowerCase()}-${parts[1].toUpperCase()}` : parts[0].toLowerCase();

    if (!localeMap.has(normKey)) {
      const displayName = formatLocaleDisplayName(normKey);
      localeMap.set(normKey, { tag: normKey, displayName });
    }
  }

  const sortedLocales = Array.from(localeMap.values()).sort((a, b) =>
    a.displayName.localeCompare(b.displayName)
  );

  if (els.languageSuggestions) {
    els.languageSuggestions.innerHTML = '';
    for (const item of sortedLocales) {
      const isDetected = item.tag.toLowerCase() === detectedUserLocale.toLowerCase();
      const option = document.createElement('option');
      option.value = item.displayName;
      option.label = isDetected ? `${item.tag} (Detected)` : item.tag;
      els.languageSuggestions.appendChild(option);
    }
  }
}

function fillVoiceSelect(select, selectedURI, voices, allVoices = voices) {
  select.innerHTML = '';
  select.add(new Option('Browser default', ''));

  const isSelectedInFiltered = voices.some((v) => v.voiceURI === selectedURI);
  const selectedVoice = allVoices.find((v) => v.voiceURI === selectedURI);

  if (selectedURI && !isSelectedInFiltered && selectedVoice) {
    const label = `[Selected] ${selectedVoice.name} (${selectedVoice.lang})${selectedVoice.localService ? '' : ' — online'}`;
    select.add(new Option(label, selectedVoice.voiceURI));
  }

  if (voices.length === 0) {
    const noMatchOpt = new Option('(No voices matching filter)', '');
    noMatchOpt.disabled = true;
    select.add(noMatchOpt);
  } else {
    for (const voice of voices) {
      select.add(new Option(`${voice.name} (${voice.lang})${voice.localService ? '' : ' — online'}`, voice.voiceURI));
    }
  }

  select.value = selectedURI && (isSelectedInFiltered || selectedVoice) ? selectedURI : '';
}

function populateVoices(selectedAURI, selectedBURI) {
  const allVoices = speechSynthesis.getVoices();
  populateLanguageSuggestions(allVoices);

  const filterType = els.voiceFilter.value || 'all';
  const searchQuery = els.voiceSearchFilter.value || '';
  const filtered = getFilteredVoices(allVoices, filterType, searchQuery);

  fillVoiceSelect(els.voiceA, selectedAURI, filtered, allVoices);
  fillVoiceSelect(els.voiceB, selectedBURI, filtered, allVoices);

  const isMac = navigator.userAgent.includes('Mac');
  const hasNatural = allVoices.some((v) => isHdVoice(v));
  const noLocalHdMatch = filterType === 'local-hd' && filtered.length === 0 && allVoices.length > 0;

  if ((allVoices.length && !hasNatural) || noLocalHdMatch) {
    els.voiceHint.hidden = false;
    if (isMac) {
      els.voiceHint.innerHTML = `
        <strong>No HD / Natural local voices found:</strong>
        <span>To download high-quality voices on macOS:</span>
        <ol>
          <li>Open <strong>System Settings → Accessibility → Spoken Content</strong>.</li>
          <li>Under <strong>System Voice</strong>, select <strong>Manage Voices...</strong></li>
          <li>Download an <strong>Enhanced</strong> or <strong>Premium</strong> voice, then restart your browser.</li>
        </ol>
      `;
    } else {
      els.voiceHint.innerHTML = `
        <strong>Note on Windows Natural Voices:</strong>
        <span>Windows offline Natural voices are restricted to the Narrator app and cannot be accessed by web browsers.</span>
        <p style="margin: 6px 0 0;">To use high-definition natural voices, switch the <strong>Voice type</strong> above to <strong>"Natural / HD / Neural (All)"</strong> or <strong>"Online only"</strong> to access Microsoft's built-in neural voices (such as <em>Microsoft Jenny Online</em> or <em>Microsoft Aria Online</em>).</p>
      `;
    }
  } else {
    els.voiceHint.hidden = true;
  }
}

function makeVoiceSelect(selectedURI) {
  const select = document.createElement('select');
  const allVoices = speechSynthesis.getVoices();
  const filterType = els.voiceFilter.value || 'all';
  const searchQuery = els.voiceSearchFilter.value || '';
  const filtered = getFilteredVoices(allVoices, filterType, searchQuery);
  fillVoiceSelect(select, selectedURI, filtered, allVoices);
  return select;
}

function labeled(text, ...controls) {
  const label = document.createElement('label');
  label.append(text, ...controls);
  return label;
}

// Speaks with the current Voice A / speed / pitch from the form above, so "Test" previews
// pronunciations the same way the page will actually read them.
function speakTest(text) {
  if (!text.trim()) return;
  speechSynthesis.cancel();
  const utterance = new SpeechSynthesisUtterance(text);
  utterance.rate = Number(els.rate.value) || 1.4;
  utterance.pitch = Number(els.pitch.value) || 1;
  const voice = speechSynthesis.getVoices().find((v) => v.voiceURI === els.voiceA.value);
  if (voice) {
    utterance.voice = voice;
    utterance.lang = voice.lang;
  }
  speechSynthesis.speak(utterance);
}

async function renderDictionary() {
  const { global } = await ReadAloudSettings.loadSettings();
  const entries = Object.entries(global.pronunciations || {}).sort(([a], [b]) => a.localeCompare(b));
  els.dictList.innerHTML = '';
  els.noDictEntries.hidden = entries.length > 0;

  for (const [word, pronunciation] of entries) {
    const li = document.createElement('li');

    const text = document.createElement('span');
    const wordEl = document.createElement('span');
    wordEl.className = 'dict-word';
    wordEl.textContent = word;
    if (pronunciation) {
      text.append(wordEl, ' → ', pronunciation);
    } else {
      const skipped = document.createElement('span');
      skipped.className = 'dict-skipped';
      skipped.textContent = '(skipped / silent)';
      text.append(wordEl, ' → ', skipped);
    }

    const buttons = document.createElement('div');
    const test = document.createElement('button');
    test.textContent = '▶ Test';
    if (!pronunciation) {
      test.disabled = true;
      test.title = 'No audio (skipped)';
    } else {
      test.addEventListener('click', () => speakTest(pronunciation));
    }

    const remove = document.createElement('button');
    remove.textContent = 'Remove';
    remove.addEventListener('click', async () => {
      const { global: current } = await ReadAloudSettings.loadSettings();
      const pronunciations = { ...current.pronunciations };
      delete pronunciations[word];
      await ReadAloudSettings.saveGlobal({ pronunciations });
      renderDictionary();
    });
    buttons.append(test, remove);

    li.append(text, buttons);
    els.dictList.appendChild(li);
  }
}

els.testDictEntry.addEventListener('click', () => {
  const val = els.newDictPronunciation.value.trim();
  if (val) speakTest(val);
});

els.addDictEntry.addEventListener('click', async () => {
  const word = els.newDictWord.value.trim();
  const pronunciation = els.newDictPronunciation.value.trim();
  if (!word) return;
  const { global } = await ReadAloudSettings.loadSettings();
  const pronunciations = { ...global.pronunciations, [word]: pronunciation };
  await ReadAloudSettings.saveGlobal({ pronunciations });
  els.newDictWord.value = '';
  els.newDictPronunciation.value = '';
  renderDictionary();
});

async function renderSites() {
  const { global, perSite } = await ReadAloudSettings.loadSettings();
  const hosts = Object.keys(perSite).sort();
  els.siteList.innerHTML = '';
  els.noSites.hidden = hosts.length > 0;

  for (const host of hosts) {
    const effective = { ...global, ...perSite[host] };

    const li = document.createElement('li');
    li.className = 'site-row';

    const header = document.createElement('div');
    header.className = 'site-row-header';
    const name = document.createElement('strong');
    name.textContent = host;
    const remove = document.createElement('button');
    remove.textContent = 'Remove';
    remove.addEventListener('click', async () => {
      await ReadAloudSettings.clearSite(host);
      renderSites();
    });
    header.append(name, remove);

    const voiceA = makeVoiceSelect(effective.voiceAURI);
    voiceA.addEventListener('change', () => ReadAloudSettings.saveForSite(host, { voiceAURI: voiceA.value }));

    const voiceB = makeVoiceSelect(effective.voiceBURI);
    voiceB.addEventListener('change', () => ReadAloudSettings.saveForSite(host, { voiceBURI: voiceB.value }));

    const rate = document.createElement('input');
    rate.type = 'range';
    rate.min = '0.5';
    rate.max = '2';
    rate.step = '0.05';
    rate.value = effective.rate;
    const rateOut = document.createElement('output');
    rateOut.textContent = `${Number(effective.rate).toFixed(2)}x`;
    rate.addEventListener('input', () => {
      rateOut.textContent = `${Number(rate.value).toFixed(2)}x`;
    });
    rate.addEventListener('change', () => ReadAloudSettings.saveForSite(host, { rate: Number(rate.value) }));

    const pitch = document.createElement('input');
    pitch.type = 'range';
    pitch.min = '0.5';
    pitch.max = '2';
    pitch.step = '0.05';
    pitch.value = effective.pitch;
    const pitchOut = document.createElement('output');
    pitchOut.textContent = Number(effective.pitch).toFixed(2);
    pitch.addEventListener('input', () => {
      pitchOut.textContent = Number(pitch.value).toFixed(2);
    });
    pitch.addEventListener('change', () => ReadAloudSettings.saveForSite(host, { pitch: Number(pitch.value) }));

    const controls = document.createElement('div');
    controls.className = 'site-controls';
    controls.append(
      labeled('Voice A', voiceA),
      labeled('Voice B', voiceB),
      labeled('Speed', rate, rateOut),
      labeled('Pitch', pitch, pitchOut),
    );

    li.append(header, controls);
    els.siteList.appendChild(li);
  }
}

els.addSite.addEventListener('click', async () => {
  const host = els.newSiteHost.value.trim().toLowerCase();
  if (!host) return;
  const { global } = await ReadAloudSettings.loadSettings();
  await ReadAloudSettings.saveForSite(host, {
    voiceAURI: global.voiceAURI,
    voiceBURI: global.voiceBURI,
    rate: global.rate,
    pitch: global.pitch,
  });
  els.newSiteHost.value = '';
  renderSites();
});

async function load() {
  const { global } = await ReadAloudSettings.loadSettings();
  els.voiceFilter.value = global.voiceFilter || 'all';
  els.rate.value = global.rate;
  els.rateOut.value = `${Number(global.rate).toFixed(2)}x`;
  els.pitch.value = global.pitch;
  els.pitchOut.value = Number(global.pitch).toFixed(2);
  els.highlight.checked = global.highlight;
  els.jumpOnSelect.checked = global.jumpOnSelect;
  els.debugLogging.checked = global.debugLogging;
  for (const field of FIELDS) pauseEls[field].value = global[field];

  const allVoices = speechSynthesis.getVoices();
  populateLanguageSuggestions(allVoices);
  const savedFilter = global.voiceLangFilter;
  if (savedFilter && savedFilter !== 'auto' && savedFilter !== 'all') {
    els.voiceSearchFilter.value = savedFilter;
  } else {
    els.voiceSearchFilter.value = '';
  }

  const defaults =
    typeof ReadAloudSettings !== 'undefined' && ReadAloudSettings.findDefaultVoices
      ? ReadAloudSettings.findDefaultVoices(allVoices)
      : { voiceA: null, voiceB: null };
  const effectiveA = global.voiceAURI || defaults.voiceA?.voiceURI || '';
  const effectiveB = global.voiceBURI || defaults.voiceB?.voiceURI || '';

  populateVoices(effectiveA, effectiveB);
  renderSites();
  renderDictionary();
}

async function persist() {
  const patch = {
    rate: Number(els.rate.value),
    pitch: Number(els.pitch.value),
    voiceFilter: els.voiceFilter.value,
    voiceLangFilter: els.voiceSearchFilter.value.trim() || 'all',
    voiceAURI: els.voiceA.value,
    voiceBURI: els.voiceB.value,
    highlight: els.highlight.checked,
    jumpOnSelect: els.jumpOnSelect.checked,
    debugLogging: els.debugLogging.checked,
  };
  for (const field of FIELDS) patch[field] = Number(pauseEls[field].value);
  await ReadAloudSettings.saveGlobal(patch);
  els.rateOut.value = `${patch.rate.toFixed(2)}x`;
  els.pitchOut.value = patch.pitch.toFixed(2);
  els.saved.hidden = false;
  setTimeout(() => {
    els.saved.hidden = true;
  }, 1500);
}

function onFilterChange() {
  populateVoices(els.voiceA.value, els.voiceB.value);
  renderSites();
  persist();
}

els.voiceFilter.addEventListener('change', onFilterChange);
els.voiceSearchFilter.addEventListener('input', onFilterChange);
els.voiceSearchFilter.addEventListener('change', onFilterChange);

for (const el of [
  els.rate,
  els.pitch,
  els.voiceA,
  els.voiceB,
  els.highlight,
  els.jumpOnSelect,
  els.debugLogging,
  ...Object.values(pauseEls),
]) {
  el.addEventListener('change', persist);
}
els.rate.addEventListener('input', () => {
  els.rateOut.value = `${Number(els.rate.value).toFixed(2)}x`;
});
els.pitch.addEventListener('input', () => {
  els.pitchOut.value = Number(els.pitch.value).toFixed(2);
});

speechSynthesis.addEventListener('voiceschanged', () => {
  populateLanguageSuggestions(speechSynthesis.getVoices());
  populateVoices(els.voiceA.value, els.voiceB.value);
  renderSites();
});
load();
