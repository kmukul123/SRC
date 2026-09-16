const els = {
  status: document.getElementById('status'),
  voiceA: document.getElementById('voiceA'),
  voiceB: document.getElementById('voiceB'),
  voiceABadge: document.getElementById('voiceABadge'),
  voiceBBadge: document.getElementById('voiceBBadge'),
  rate: document.getElementById('rate'),
  rateOut: document.getElementById('rateOut'),
  pitch: document.getElementById('pitch'),
  pitchOut: document.getElementById('pitchOut'),
  voiceHint: document.getElementById('voiceHint'),
};

let hostname = '';
let hasOverride = false;

function send(payload) {
  return chrome.runtime.sendMessage({ type: 'command', payload });
}

function setStatus(text) {
  els.status.textContent = text;
}

async function currentHostname() {
  const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
  try {
    return new URL(tab.url).hostname;
  } catch {
    return '';
  }
}

let currentAURI = '';
let currentBURI = '';

function getVoiceDisplayName(uri, voices) {
  if (!uri) return 'Browser default';
  const voice = voices.find((v) => v.voiceURI === uri);
  if (voice) {
    return `${voice.name} (${voice.lang})${voice.localService ? '' : ' — online'}`;
  }
  return uri;
}

function updateVoiceDisplay(selectedAURI, selectedBURI) {
  const voices = speechSynthesis.getVoices();
  let aURI = selectedAURI;
  let bURI = selectedBURI;
  if ((!aURI || !bURI) && typeof ReadAloudSettings !== 'undefined' && ReadAloudSettings.findDefaultVoices) {
    const defaults = ReadAloudSettings.findDefaultVoices(voices);
    if (!aURI && defaults.voiceA) aURI = defaults.voiceA.voiceURI;
    if (!bURI && defaults.voiceB) bURI = defaults.voiceB.voiceURI;
  }
  const nameA = getVoiceDisplayName(aURI, voices);
  const nameB = getVoiceDisplayName(bURI, voices);

  if (els.voiceA) {
    els.voiceA.textContent = nameA;
    els.voiceA.title = `${nameA} (Click to change in Settings)`;
  }
  if (els.voiceB) {
    els.voiceB.textContent = nameB;
    els.voiceB.title = `${nameB} (Click to change in Settings)`;
  }

  const hasNatural = voices.some((v) =>
    /\b(natural|neural|hd|premium|enhanced|high[- ]quality|studio|online)\b|\((natural|neural|hd|premium|enhanced)\)/i.test(
      v.name
    )
  );
  if (voices.length && !hasNatural) {
    els.voiceHint.hidden = false;
    els.voiceHint.textContent = navigator.userAgent.includes('Mac')
      ? 'Only basic voices found. Add better ones in System Settings → Accessibility → Spoken Content → Manage Voices.'
      : 'Only basic voices found. In Settings, switch the Voice filter to "Online only" to use high-quality neural voices.';
  } else {
    els.voiceHint.hidden = true;
  }
}

async function refreshFromSettings() {
  hostname = await currentHostname();

  const all = await ReadAloudSettings.loadSettings();
  hasOverride = Boolean(all.perSite[hostname]);

  const effective = { ...all.global, ...(all.perSite[hostname] || {}) };
  els.rate.value = effective.rate;
  els.rateOut.value = `${Number(effective.rate).toFixed(2)}x`;
  els.pitch.value = effective.pitch;
  els.pitchOut.value = Number(effective.pitch).toFixed(2);
  currentAURI = effective.voiceAURI;
  currentBURI = effective.voiceBURI;
  updateVoiceDisplay(currentAURI, currentBURI);
}

async function persist() {
  const patch = {
    rate: Number(els.rate.value),
    pitch: Number(els.pitch.value),
  };

  // If this site already has its own overrides (set via the options page), keep
  // editing those so the quick controls actually affect what's playing here;
  // otherwise a popup edit would silently do nothing on an overridden site.
  if (hasOverride && hostname) {
    await ReadAloudSettings.saveForSite(hostname, patch);
  } else {
    await ReadAloudSettings.saveGlobal(patch);
  }
  els.rateOut.value = `${patch.rate.toFixed(2)}x`;
  els.pitchOut.value = patch.pitch.toFixed(2);

  // Apply speed/pitch to what's currently playing, instead of only on the next Play.
  const result = await send({ type: 'refreshSettings' });
  if (result?.ok && result.response) {
    handleStatus(result.response);
  }
}

const playPauseEl = document.getElementById('playPause');
const shortcutHintEl = document.getElementById('shortcutHint');
const shortcutKeyEl = document.getElementById('shortcutKey');

let shortcutLabel = '';
let lastPlaying = false;
let lastPaused = false;

function updatePlayPauseButton(playing, paused) {
  lastPlaying = playing;
  lastPaused = paused;
  const showPause = playing && !paused;
  playPauseEl.textContent = showPause ? '⏸ Pause' : '▶ Play';
  const keyPart = shortcutLabel ? ` (${shortcutLabel})` : '';
  playPauseEl.title = `${showPause ? 'Pause' : 'Play'}${keyPart}`;
}

function updateActiveVoiceHighlight(playing, paused, activeVoice) {
  const isA = (playing || paused) && activeVoice === 'A';
  const isB = (playing || paused) && activeVoice === 'B';

  if (els.voiceA) {
    els.voiceA.classList.toggle('is-speaking', isA && !paused);
    els.voiceA.classList.toggle('is-paused', isA && paused);
  }
  if (els.voiceB) {
    els.voiceB.classList.toggle('is-speaking', isB && !paused);
    els.voiceB.classList.toggle('is-paused', isB && paused);
  }

  if (els.voiceABadge) {
    els.voiceABadge.hidden = !isA;
    els.voiceABadge.textContent = paused ? '⏸ Paused' : '🔊 Speaking';
  }
  if (els.voiceBBadge) {
    els.voiceBBadge.hidden = !isB;
    els.voiceBBadge.textContent = paused ? '⏸ Paused' : '🔊 Speaking';
  }
}

function handleStatus(res, label = 'Reading') {
  if (!res) return;
  const { playing, paused, index, total, activeVoice } = res;
  updatePlayPauseButton(playing, paused);

  if (total === 0) {
    setStatus('No readable text found on this page.');
  } else if (playing && !paused) {
    setStatus(`${label} — segment ${index + 1} of ${total}`);
  } else if (paused) {
    setStatus(`Paused — segment ${index + 1} of ${total}`);
  } else {
    setStatus('Stopped');
  }

  updateActiveVoiceHighlight(playing, paused, activeVoice);
}

// Reflects whatever the user actually has bound at chrome://extensions/shortcuts, since the
// manifest's suggested_key is only a starting default and may have been reassigned or cleared.
chrome.commands.getAll().then((commands) => {
  const bound = commands.find((c) => c.name === 'toggle-read-aloud')?.shortcut || '';
  shortcutLabel = bound;
  if (bound) {
    shortcutKeyEl.textContent = bound;
    shortcutHintEl.hidden = false;
  } else {
    shortcutHintEl.hidden = true;
  }
  updatePlayPauseButton(lastPlaying, lastPaused);
});

async function command(type, label) {
  const result = await send({ type });
  if (!result?.ok) {
    setStatus(result?.error || 'Failed');
    return;
  }
  handleStatus(result.response, label);
}

playPauseEl.addEventListener('click', () => command('toggle', 'Reading'));
document.getElementById('stop').addEventListener('click', () => command('stop', 'Stopped'));
document.getElementById('next').addEventListener('click', () => command('skipNext', 'Reading'));
document.getElementById('prev').addEventListener('click', () => command('skipPrev', 'Reading'));

// Sync with playback in progress from background or other triggers
send({ type: 'status' }).then((result) => {
  if (result?.ok && result.response) handleStatus(result.response);
});

// Receive real-time playback updates as sentences/voices alternate
chrome.runtime.onMessage.addListener((message) => {
  if (message?.type === 'statusUpdate' && message.status) {
    handleStatus(message.status);
  }
});

function openOptions(event) {
  if (event) event.preventDefault();
  chrome.runtime.openOptionsPage();
}

document.getElementById('openOptions').addEventListener('click', openOptions);
if (els.voiceA) els.voiceA.addEventListener('click', openOptions);
if (els.voiceB) els.voiceB.addEventListener('click', openOptions);

for (const el of [els.rate, els.pitch]) {
  el.addEventListener('change', persist);
}
els.rate.addEventListener('input', () => {
  els.rateOut.value = `${Number(els.rate.value).toFixed(2)}x`;
});
els.pitch.addEventListener('input', () => {
  els.pitchOut.value = Number(els.pitch.value).toFixed(2);
});

speechSynthesis.addEventListener('voiceschanged', () => updateVoiceDisplay(currentAURI, currentBURI));
refreshFromSettings();
