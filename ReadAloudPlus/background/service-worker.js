if (typeof importScripts === 'function') {
  try {
    importScripts('/shared/settings.js');
  } catch {
    // Ignore if already loaded via background.scripts
  }
}

const INJECTABLE = /^https?:|^file:/;

// Mirrors the content script's toggle. Service worker logs appear under
// edge://extensions → Read Aloud Plus → "service worker".
let debugLogging = false;

function log(...args) {
  if (debugLogging) console.log('[Read Aloud Plus SW]', ...args);
}

function logError(...args) {
  if (debugLogging) console.error('[Read Aloud Plus SW Error]', ...args);
}

async function refreshDebugFlag() {
  const { global } = await ReadAloudSettings.loadSettings();
  debugLogging = Boolean(global.debugLogging);
}

refreshDebugFlag();
chrome.storage.onChanged.addListener((changes) => {
  const next = changes[ReadAloudSettings.STORAGE_KEY]?.newValue?.global?.debugLogging;
  if (next !== undefined) debugLogging = Boolean(next);
});

const MENU_ITEMS = [
  // `page` alone disappears as soon as text is selected, so list every context explicitly.
  { id: 'rap-read-here', title: 'Read aloud from here', contexts: ['page', 'frame', 'image', 'link', 'selection'] },
  { id: 'rap-read-selection', title: 'Read selection aloud', contexts: ['selection'] },
  { id: 'rap-stop', title: 'Stop reading aloud', contexts: ['page', 'frame', 'selection'] },
];

const MENU_COMMANDS = {
  'rap-read-here': 'playFromHere',
  'rap-read-selection': 'playSelection',
  'rap-stop': 'stop',
};

function createMenus() {
  chrome.contextMenus.removeAll(() => {
    if (chrome.runtime.lastError) {
      // Ignore cleanup error
    }
    for (const item of MENU_ITEMS) {
      chrome.contextMenus.create(item, () => {
        if (chrome.runtime.lastError) {
          // Ignore duplicate item error on reload
        }
      });
    }
  });
}

chrome.runtime.onInstalled.addListener(createMenus);
chrome.runtime.onStartup.addListener(createMenus);

// The content script is declared in the manifest, but pages already open when the
// extension was installed or reloaded won't have it yet — inject it on demand.
async function ensureInjected(tabId, url) {
  if (!url || !INJECTABLE.test(url)) {
    log('cannot inject content script on restricted URL:', url);
    return false;
  }
  try {
    await chrome.scripting.insertCSS({ target: { tabId }, files: ['content/reader.css'] });
    await chrome.scripting.executeScript({
      target: { tabId },
      files: ['shared/settings.js', 'content/reader.js'],
    });
    log('content scripts injected successfully into tab', tabId);
    return true;
  } catch (err) {
    logError('failed to inject content script on tab', tabId, err.message);
    return false;
  }
}

chrome.contextMenus.onClicked.addListener(async (info, tab) => {
  const command = MENU_COMMANDS[info.menuItemId];
  if (!command || !tab?.id) return;
  log('context menu clicked:', info.menuItemId, '→', command, info.selectionText ? '(with selection)' : '');
  try {
    const response = await chrome.tabs.sendMessage(tab.id, { type: command });
    log('content script responded to menu click:', response);
  } catch (error) {
    log('content script missing, injecting and retrying:', error.message);
    const injected = await ensureInjected(tab.id, tab.url);
    if (injected) {
      try {
        const retryResp = await chrome.tabs.sendMessage(tab.id, { type: command === 'playFromHere' ? 'play' : command });
        log('retry responded:', retryResp);
      } catch (retryErr) {
        logError('retry message failed:', retryErr.message);
      }
    }
  }
});

chrome.commands.onCommand.addListener(async (command, tab) => {
  if (command !== 'toggle-read-aloud') return;
  const activeTab = tab?.id ? tab : (await chrome.tabs.query({ active: true, currentWindow: true }))[0];
  if (!activeTab?.id) return;
  log('keyboard shortcut triggered:', command, 'on tab:', activeTab.id, activeTab.url);
  try {
    await chrome.tabs.sendMessage(activeTab.id, { type: 'toggle' });
  } catch (error) {
    log('content script missing on shortcut, injecting and retrying:', error.message);
    const injected = await ensureInjected(activeTab.id, activeTab.url);
    if (injected) {
      try {
        await chrome.tabs.sendMessage(activeTab.id, { type: 'toggle' });
      } catch (retryErr) {
        logError('retry toggle message failed:', retryErr.message);
      }
    }
  }
});

chrome.runtime.onMessage.addListener((message, _sender, sendResponse) => {
  if (message?.type !== 'command') return false;
  (async () => {
    const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
    if (!tab) throw new Error('No active tab.');
    log('popup/options command:', message.payload, 'on tab:', tab.id, tab.url);
    let response;
    try {
      response = await chrome.tabs.sendMessage(tab.id, message.payload);
    } catch {
      const injected = await ensureInjected(tab.id, tab.url);
      if (injected) {
        response = await chrome.tabs.sendMessage(tab.id, message.payload);
      } else {
        throw new Error('Read Aloud Plus cannot run on this page.');
      }
    }
    sendResponse({ ok: true, response, url: tab.url });
  })().catch((error) => {
    logError('command execution failed:', error.message);
    sendResponse({ ok: false, error: error.message });
  });
  return true;
});
  return true;
});
