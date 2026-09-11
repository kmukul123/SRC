const els = {
  status: document.getElementById('status'),
  voiceA: document.getElementById('voiceA'),
  voiceB: document.getElementById('voiceB'),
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
  const nameA = getVoiceDisplayName(selectedAURI, voices);
  const nameB = getVoiceDisplayName(selectedBURI, voices);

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
      : 'Only basic voices found. Add Speech packs in Windows Settings → Time & Language → Language & region (Narrator voices are not accessible to browsers).';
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
    const { playing, paused, index, total } = result.response;
    if (playing && !paused) setStatus(`Reading — segment ${index + 1} of ${total}`);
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
  const { playing, paused, index, total } = result.response || {};
  updatePlayPauseButton(playing, paused);
  if (total === 0) setStatus('No readable text found on this page.');
  else if (playing && !paused) setStatus(`${label} — segment ${index + 1} of ${total}`);
  else if (paused) setStatus(`Paused — segment ${index + 1} of ${total}`);
  else setStatus('Stopped');
}

playPauseEl.addEventListener('click', () => command('toggle', 'Reading'));
document.getElementById('stop').addEventListener('click', () => command('stop', 'Stopped'));
document.getElementById('next').addEventListener('click', () => command('skipNext', 'Reading'));
document.getElementById('prev').addEventListener('click', () => command('skipPrev', 'Reading'));

// Sync the button label with playback that may already be in progress from a
// previous popup session or the keyboard shortcut.
send({ type: 'status' }).then((result) => {
  if (result?.ok && result.response) updatePlayPauseButton(result.response.playing, result.response.paused);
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
