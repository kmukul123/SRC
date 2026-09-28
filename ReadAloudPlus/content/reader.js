(() => {
  if (globalThis.__readAloudPlusLoaded && typeof module === 'undefined') return;
  globalThis.__readAloudPlusLoaded = true;

  const HIGHLIGHT_CLASS = 'rap-word-active';
  const SENTENCE_CLASS = 'rap-sentence-active';
  const WRAPPER_ATTR = 'data-rap-wrap';

  const SKIP_TAGS = new Set([
    'SCRIPT', 'STYLE', 'NOSCRIPT', 'IFRAME', 'SVG', 'CANVAS', 'AUDIO', 'VIDEO',
    'NAV', 'ASIDE', 'FOOTER', 'HEADER', 'FORM', 'BUTTON', 'SELECT', 'TEXTAREA', 'INPUT',
  ]);

  const BLOCK_TAGS = new Set([
    'ADDRESS', 'ARTICLE', 'ASIDE', 'BLOCKQUOTE', 'CANVAS', 'DD', 'DIV', 'DL', 'DT',
    'FIELDSET', 'FIGCAPTION', 'FIGURE', 'FOOTER', 'FORM', 'H1', 'H2', 'H3', 'H4',
    'H5', 'H6', 'HEADER', 'HGROUP', 'HR', 'LI', 'MAIN', 'NAV', 'NOSCRIPT', 'OL', 'P',
    'PRE', 'SECTION', 'TABLE', 'TBODY', 'TD', 'TFOOT', 'TH', 'THEAD', 'TR', 'UL',
  ]);

  const supportsCustomHighlight = typeof CSS !== 'undefined' && Boolean(CSS.highlights);

  const state = {
    settings: null,
    segments: [],
    index: 0,
    playing: false,
    paused: false,
    currentUtterance: null,
    currentCharIndex: null,
    pauseTimer: null,
    fallbackTimer: null,
    boundaryWatchdog: null,
    sawBoundary: false,
    activeWordEl: null,
    activeSegmentEl: null,
    wrappers: [],
    lastContextTarget: null,
    lastContextRange: null,
    lastContextAnchor: null,
  };

  // Diagnostics are off by default — tick "Log diagnostics to the console" in the options
  // page. Read eagerly rather than at play start, because the contextmenu handler runs long
  // before any settings are resolved, and storage.onChanged keeps it live without a reload.
  let debugLogging = false;

  function log(...args) {
    if (debugLogging) console.log('%c[Read Aloud Plus]', 'color:#b45309;font-weight:bold', ...args);
  }

  function logError(...args) {
    if (debugLogging) console.error('%c[Read Aloud Plus Error]', 'color:#ef4444;font-weight:bold', ...args);
  }

  function preview(text, max = 60) {
    const clean = String(text).replace(/\s+/g, ' ').trim();
    return clean.length > max ? `${clean.slice(0, max)}…` : clean;
  }

  if (typeof ReadAloudSettings !== 'undefined') {
    ReadAloudSettings.loadSettings().then(({ global }) => {
      debugLogging = Boolean(global.debugLogging);
      log('content script ready on', typeof location !== 'undefined' ? location.href : '');
    });
  }

  if (typeof chrome !== 'undefined' && chrome.storage?.onChanged) {
    chrome.storage.onChanged.addListener((changes) => {
      const next = changes[ReadAloudSettings?.STORAGE_KEY]?.newValue?.global?.debugLogging;
      if (next !== undefined) debugLogging = Boolean(next);
    });
  }

  // Resolve a viewport point to the exact text node + character offset under it.
  function caretPointFromPoint(x, y) {
    if (document.caretRangeFromPoint) {
      const range = document.caretRangeFromPoint(x, y);
      if (range) return { node: range.startContainer, offset: range.startOffset };
      log('caretRangeFromPoint returned nothing at', x, y);
    } else if (document.caretPositionFromPoint) {
      const position = document.caretPositionFromPoint(x, y);
      if (position) return { node: position.offsetNode, offset: position.offset };
      log('caretPositionFromPoint returned nothing at', x, y);
    } else {
      log('no caret-from-point API available in this browser');
    }
    return null;
  }

  // Highlight wrappers are torn down and the DOM rebuilt on every (re)start, so a raw
  // text-node reference goes stale. Unwrapping preserves textContent exactly, so an
  // offset measured within a stable ancestor element survives the rebuild instead.
  function stableElementFor(node) {
    let el = node.nodeType === Node.TEXT_NODE ? node.parentElement : node;
    const wrapper = el?.closest?.(`[${WRAPPER_ATTR}]`);
    if (wrapper?.parentElement) el = wrapper.parentElement;
    return el;
  }

  function makeAnchor(node, offset) {
    if (!node || node.nodeType !== Node.TEXT_NODE) {
      log('no anchor: caret landed on an element, not text', node);
      return null;
    }
    const element = stableElementFor(node);
    if (!element) return null;

    const walker = document.createTreeWalker(element, NodeFilter.SHOW_TEXT);
    let total = 0;
    let current;
    while ((current = walker.nextNode())) {
      if (current === node) {
        const anchor = { element, offset: total + offset };
        log('anchor', `<${element.tagName.toLowerCase()}>`, `offset ${anchor.offset}`, '→', preview(
          element.textContent.slice(anchor.offset, anchor.offset + 40),
        ));
        return anchor;
      }
      total += current.nodeValue.length;
    }
    log('no anchor: text node not found under', element);
    return null;
  }

  // Resolves a DOM Range (e.g. from window.getSelection()) into a stable text anchor,
  // handling cases where the range starts on an Element node rather than a Text node.
  function anchorFromRange(range) {
    if (!range) return null;
    let node = range.startContainer;
    let offset = range.startOffset;

    if (node.nodeType === Node.ELEMENT_NODE) {
      const child = node.childNodes[offset] || node.childNodes[0];
      if (child) {
        if (child.nodeType === Node.TEXT_NODE) {
          node = child;
          offset = 0;
        } else {
          const walker = document.createTreeWalker(child, NodeFilter.SHOW_TEXT);
          const firstText = walker.nextNode();
          if (firstText) {
            node = firstText;
            offset = 0;
          } else {
            return null;
          }
        }
      } else {
        return null;
      }
    }

    return makeAnchor(node, offset);
  }

  // Clears the native browser blue selection box so it doesn't clash with reading highlights.
  function clearBrowserSelection() {
    try {
      const sel = typeof window !== 'undefined' && window.getSelection ? window.getSelection() : null;
      if (!sel) return;
      if (typeof sel.removeAllRanges === 'function') {
        sel.removeAllRanges();
      } else if (typeof sel.empty === 'function') {
        sel.empty();
      }
    } catch {
      // Ignore
    }
  }

  // The contextMenus API reports neither click coordinates nor the target element, so
  // remember them here while the menu is still opening. The caret is resolved now rather
  // than on menu click, while the point is guaranteed to still match what the user saw.
  if (typeof document !== 'undefined') {
    document.addEventListener(
      'contextmenu',
      (event) => {
        let target = event.target;
        const wrapper = target?.closest?.(`[${WRAPPER_ATTR}]`);
        if (wrapper?.parentElement) target = wrapper.parentElement;
        state.lastContextTarget = target;

        const selection = window.getSelection();
        state.lastContextRange =
          selection && selection.rangeCount && !selection.isCollapsed ? selection.getRangeAt(0).cloneRange() : null;

        // A selection means "start at the first selected word"; otherwise use the click point.
        const point = state.lastContextRange
          ? { node: state.lastContextRange.startContainer, offset: state.lastContextRange.startOffset }
          : caretPointFromPoint(event.clientX, event.clientY);
        state.lastContextAnchor = point ? makeAnchor(point.node, point.offset) : null;
        log(
          'right-click at',
          `${event.clientX},${event.clientY}`,
          state.lastContextRange ? '(using selection start)' : '(using click point)',
          'target',
          target,
        );
      },
      true,
    );
  }

  function isVisible(el) {
    if (!el) return false;
    const style = getComputedStyle(el);
    if (style.display === 'none' || style.visibility === 'hidden' || style.opacity === '0') return false;
    if (el.getAttribute('aria-hidden') === 'true') return false;
    return true;
  }

  function findContentRoot() {
    const candidates = ['article', 'main', '[role="main"]', '#content', '.post', '.article-body'];
    for (const selector of candidates) {
      const el = document.querySelector(selector);
      if (el && isVisible(el) && el.innerText && el.innerText.trim().length > 200) return el;
    }
    return document.body;
  }

  function getBlockContainer(node) {
    let el = node.parentElement;
    while (el && el !== document.body) {
      if (BLOCK_TAGS.has(el.tagName)) return el;
      el = el.parentElement;
    }
    return el || document.body;
  }

  function collectBlocks(root, range) {
    const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT | NodeFilter.SHOW_ELEMENT, {
      acceptNode(node) {
        if (node.nodeType === Node.ELEMENT_NODE) {
          if (SKIP_TAGS.has(node.tagName)) return NodeFilter.FILTER_REJECT;
          if (node.hasAttribute(WRAPPER_ATTR)) return NodeFilter.FILTER_REJECT;
          if (!isVisible(node)) return NodeFilter.FILTER_REJECT;
          if (node.tagName === 'BR' || node.tagName === 'HR') return NodeFilter.FILTER_ACCEPT;
          return NodeFilter.FILTER_SKIP;
        }
        if (node.nodeType === Node.TEXT_NODE) {
          if (!node.nodeValue) return NodeFilter.FILTER_REJECT;
          const parent = node.parentElement;
          if (!parent || SKIP_TAGS.has(parent.tagName)) return NodeFilter.FILTER_REJECT;
          if (parent.closest(`[${WRAPPER_ATTR}]`)) return NodeFilter.FILTER_REJECT;
          if (!isVisible(parent)) return NodeFilter.FILTER_REJECT;
          if (range && !range.intersectsNode(node)) return NodeFilter.FILTER_REJECT;
          return NodeFilter.FILTER_ACCEPT;
        }
        return NodeFilter.FILTER_REJECT;
      },
    });

    const blocks = [];
    let currentContainer = null;
    let currentChunks = [];

    const flushBlock = () => {
      if (!currentChunks.length) return;
      let blockText = '';
      const mappedChunks = [];
      for (const chunk of currentChunks) {
        const startInBlock = blockText.length;
        blockText += chunk.text;
        const endInBlock = blockText.length;
        mappedChunks.push({
          node: chunk.node,
          startInNode: chunk.startInNode,
          endInNode: chunk.endInNode,
          startInBlock,
          endInBlock,
        });
      }
      if (blockText.trim().length > 0) {
        blocks.push({
          container: currentContainer,
          text: blockText,
          chunks: mappedChunks,
        });
      }
      currentChunks = [];
    };

    let node;
    while ((node = walker.nextNode())) {
      if (node.nodeType === Node.ELEMENT_NODE) {
        if (currentChunks.length > 0) {
          currentChunks.push({
            node: null,
            startInNode: 0,
            endInNode: 1,
            text: '\n',
          });
        }
        continue;
      }

      const container = getBlockContainer(node);
      if (container !== currentContainer) {
        flushBlock();
        currentContainer = container;
      }

      let startInNode = 0;
      let endInNode = node.nodeValue.length;
      if (range) {
        if (node === range.startContainer) startInNode = Math.max(0, range.startOffset);
        if (node === range.endContainer) endInNode = Math.min(node.nodeValue.length, range.endOffset);
      }
      if (endInNode > startInNode) {
        currentChunks.push({
          node,
          startInNode,
          endInNode,
          text: node.nodeValue.slice(startInNode, endInNode),
        });
      }
    }
    flushBlock();
    return blocks;
  }

  function getTargetsForSpan(chunks, spanStart, spanEnd) {
    const targets = [];
    for (const chunk of chunks) {
      if (!chunk.node) continue;
      const overlapStart = Math.max(chunk.startInBlock, spanStart);
      const overlapEnd = Math.min(chunk.endInBlock, spanEnd);
      if (overlapEnd > overlapStart) {
        targets.push({
          node: chunk.node,
          startInNode: chunk.startInNode + (overlapStart - chunk.startInBlock),
          endInNode: chunk.startInNode + (overlapEnd - chunk.startInBlock),
          startInSegment: overlapStart - spanStart,
          endInSegment: overlapEnd - spanStart,
        });
      }
    }
    return targets;
  }

  function splitSentences(text) {
    let rawParts = [];
    if (typeof Intl !== 'undefined' && Intl.Segmenter) {
      const segmenter = new Intl.Segmenter(document.documentElement.lang || 'en', { granularity: 'sentence' });
      rawParts = [...segmenter.segment(text)].map((s) => ({ text: s.segment, start: s.index }));
    } else {
      const regex = /[^.!?]+[.!?]*\s*/g;
      let match;
      while ((match = regex.exec(text))) rawParts.push({ text: match[0], start: match.index });
    }
    if (!rawParts.length) return [{ text, start: 0 }];

    // Intl.Segmenter splits on raw line breaks (\n) even mid-sentence.
    // Merge back chunks that were only split by line breaks without terminal punctuation (. ! ?),
    // or chunks where a period is immediately followed by a letter/digit (e.g. reader.js, 3.14).
    const merged = [];
    for (const part of rawParts) {
      if (merged.length > 0) {
        const prevText = merged[merged.length - 1].text;
        // 1-character lookahead: if previous chunk ended with '.' (no space) and next chunk starts with alphanumeric (no space)
        if (/\.$/.test(prevText) && /^[a-zA-Z0-9]/.test(part.text)) {
          merged[merged.length - 1].text += part.text;
          continue;
        }
        if (!endsSentence(prevText)) {
          merged[merged.length - 1].text += part.text;
          continue;
        }
      }
      merged.push({ text: part.text, start: part.start });
    }
    return merged;
  }

  const ABBR_REGEX = /(?:^|\s|\()(?:e\.g|i\.e|etc|vs|mr|mrs|ms|dr|prof|inc|ltd|jr|sr|co|corp|approx|dept|fig|est|no|vol)\.[,]?$/i;

  // The punctuation that ends a segment decides how long we pause after speaking it.
  // Closing quotes/brackets are stripped first so `He said "Stop."` still counts as a
  // sentence ending rather than falling through to the default.
  // Unpunctuated text boundaries (e.g. at a <p> or <div> without a period) have no extra pause (0ms).
  function pauseAfter(text, settings) {
    const trimmed = text.trimEnd().replace(/["'”’)\]}»]+$/u, '');
    if (ABBR_REGEX.test(trimmed)) return 0;
    const last = trimmed.slice(-1);
    if (/[.!?…。！？]/u.test(last)) return settings.sentencePauseMs ?? 1000;
    if (/[,、，]/u.test(last)) return settings.commaPauseMs ?? 0;
    return 0;
  }

  function endsSentence(text) {
    const trimmed = text.trimEnd().replace(/["'”’)\]}»]+$/u, '');
    if (ABBR_REGEX.test(trimmed)) return false;
    return /[.!?…。！？]/u.test(trimmed.slice(-1));
  }

  // The content-root heuristic can exclude the very text the user right-clicked (sidebars,
  // comments, pages with a misleading <article>). Widen to <body> rather than silently
  // starting somewhere else entirely.
  function pickRoot(range, focusEl) {
    if (range) return document.body;
    const root = findContentRoot();
    if (focusEl && root !== document.body && !root.contains(focusEl)) {
      log('start point sits outside the detected content root', root, '— widening to <body>');
      return document.body;
    }
    return root;
  }

  function buildSegments(settings, range, focusEl) {
    const root = pickRoot(range, focusEl);
    const blocks = collectBlocks(root, range);
    const segments = [];
    // Tracks which voice speaks each segment: alternates A/B strictly after terminal sentence punctuation (. ! ?)
    let sentenceIndex = 0;
    let previousEndedSentence = false;
    const shouldSplitCommas = Boolean(settings.commaPauseMs && settings.commaPauseMs > 0);

    for (const block of blocks) {
      const sentences = splitSentences(block.text);
      for (let i = 0; i < sentences.length; i++) {
        const sentence = sentences[i];
        if (!sentence.text.trim()) continue;

        // Strict alternation: only switch voices if the previous segment ended with a terminal sentence mark (. ! ?)
        if (segments.length > 0 && previousEndedSentence) {
          sentenceIndex++;
        }

        if (shouldSplitCommas && /[,、，]/.test(sentence.text)) {
          // Split on commas so each comma gets the configured comma pause.
          // Voice parity remains consistent across all clauses of the sentence.
          const commaRegex = /[^,、，]+[,、，]?/g;
          let match;
          let pendingClause = null;
          while ((match = commaRegex.exec(sentence.text))) {
            const rawClause = match[0];
            if (!rawClause.trim()) continue;
            const clauseStartInBlock = sentence.start + match.index;
            const clauseEndInBlock = clauseStartInBlock + rawClause.length;

            if (pendingClause) {
              pendingClause.text += rawClause;
              pendingClause.endInBlock = clauseEndInBlock;
            } else {
              pendingClause = {
                text: rawClause,
                startInBlock: clauseStartInBlock,
                endInBlock: clauseEndInBlock,
              };
            }

            const trimmedClause = pendingClause.text.trimEnd().replace(/["'”’)\]}»]+$/u, '');
            // If clause ends with an abbreviation like "e.g.," or "i.e.,", don't split here — keep going to merge with following clause
            if (ABBR_REGEX.test(trimmedClause)) {
              continue;
            }

            const targets = getTargetsForSpan(block.chunks, pendingClause.startInBlock, pendingClause.endInBlock);
            if (targets.length) {
              const pauseMs = pauseAfter(pendingClause.text, settings);
              segments.push({
                targets,
                text: pendingClause.text,
                pauseMs,
                sentenceIndex,
              });
              previousEndedSentence = endsSentence(pendingClause.text);
            }
            pendingClause = null;
          }

          if (pendingClause) {
            const targets = getTargetsForSpan(block.chunks, pendingClause.startInBlock, pendingClause.endInBlock);
            if (targets.length) {
              const pauseMs = pauseAfter(pendingClause.text, settings);
              segments.push({
                targets,
                text: pendingClause.text,
                pauseMs,
                sentenceIndex,
              });
              previousEndedSentence = endsSentence(pendingClause.text);
            }
          }
        } else {
          const sentStartInBlock = sentence.start;
          const sentEndInBlock = sentStartInBlock + sentence.text.length;
          const targets = getTargetsForSpan(block.chunks, sentStartInBlock, sentEndInBlock);
          if (!targets.length) continue;

          const pauseMs = pauseAfter(sentence.text, settings);
          segments.push({
            targets,
            text: sentence.text,
            pauseMs,
            sentenceIndex,
          });
          previousEndedSentence = endsSentence(sentence.text);
        }
      }
    }
    log(`built ${segments.length} segments from`, root, `(${blocks.length} blocks)`);
    return segments;
  }

  function clearHighlight() {
    if (supportsCustomHighlight) {
      CSS.highlights.delete('rap-sentence-active');
      CSS.highlights.delete('rap-word-active');
    }
    if (state.activeWordEl) {
      state.activeWordEl.classList.remove(HIGHLIGHT_CLASS);
      state.activeWordEl = null;
    }
    if (state.activeSegmentEl) {
      state.activeSegmentEl.classList.remove(SENTENCE_CLASS);
      state.activeSegmentEl = null;
    }
  }

  function unwrapAll() {
    clearHighlight();
    for (const wrapper of state.wrappers) {
      const parent = wrapper.parentNode;
      if (!parent) continue;
      parent.replaceChild(document.createTextNode(wrapper.textContent), wrapper);
      parent.normalize();
    }
    state.wrappers = [];
  }

  function wrapSegmentFallback(segment) {
    const firstTarget = segment.targets[0];
    if (!firstTarget || !firstTarget.node.parentNode) return null;
    const node = firstTarget.node;
    const value = node.nodeValue;
    const start = firstTarget.startInNode;
    const end = firstTarget.endInNode;
    if (start < 0 || end > value.length) return null;

    const before = value.slice(0, start);
    const after = value.slice(end);

    const wrapper = document.createElement('span');
    wrapper.setAttribute(WRAPPER_ATTR, '');
    wrapper.className = SENTENCE_CLASS;

    const wordRegex = /(\s+)|(\S+)/g;
    let match;
    while ((match = wordRegex.exec(segment.text))) {
      if (match[1]) {
        wrapper.appendChild(document.createTextNode(match[1]));
      } else {
        const span = document.createElement('span');
        span.className = 'rap-word';
        span.dataset.rapStart = String(match.index);
        span.dataset.rapEnd = String(match.index + match[2].length);
        span.textContent = match[2];
        wrapper.appendChild(span);
      }
    }

    const parent = node.parentNode;
    const afterNode = document.createTextNode(after);
    node.nodeValue = before;
    parent.insertBefore(wrapper, node.nextSibling);
    parent.insertBefore(afterNode, wrapper.nextSibling);

    state.wrappers.push(wrapper);
    return wrapper;
  }

  function highlightSegment(segment) {
    if (!state.settings?.highlight || !segment?.targets?.length) return;
    if (supportsCustomHighlight) {
      const sentenceRanges = [];
      for (const target of segment.targets) {
        try {
          const range = document.createRange();
          range.setStart(target.node, target.startInNode);
          range.setEnd(target.node, target.endInNode);
          sentenceRanges.push(range);
        } catch (e) {
          log('error creating sentence range', e);
        }
      }
      if (sentenceRanges.length) {
        CSS.highlights.set('rap-sentence-active', new Highlight(...sentenceRanges));
      }
    } else {
      const wrapper = state.activeSegmentEl || wrapSegmentFallback(segment);
      if (wrapper) state.activeSegmentEl = wrapper;
    }
  }

  function findWordBounds(text, index) {
    if (!text || index < 0 || index >= text.length) return null;
    let start = index;
    let end = index;
    if (/\s/.test(text[start])) {
      while (start < text.length && /\s/.test(text[start])) start++;
      if (start >= text.length) return null;
      end = start;
    }
    while (start > 0 && !/\s/.test(text[start - 1])) start--;
    while (end < text.length && !/\s/.test(text[end])) end++;
    return { start, end };
  }

  function domPositionFromSegmentOffset(segment, offset) {
    for (const target of segment.targets) {
      if (offset >= target.startInSegment && offset <= target.endInSegment) {
        return {
          node: target.node,
          offset: target.startInNode + (offset - target.startInSegment),
        };
      }
    }
    const last = segment.targets[segment.targets.length - 1];
    return last ? { node: last.node, offset: last.endInNode } : null;
  }

  function getWordRangeAt(segment, charIndex) {
    const bounds = findWordBounds(segment.text, charIndex);
    if (!bounds) return null;
    const startPos = domPositionFromSegmentOffset(segment, bounds.start);
    const endPos = domPositionFromSegmentOffset(segment, bounds.end);
    if (!startPos || !endPos) return null;
    try {
      const range = document.createRange();
      range.setStart(startPos.node, startPos.offset);
      range.setEnd(endPos.node, endPos.offset);
      return range;
    } catch {
      return null;
    }
  }

  function scrollRangeIntoView(range) {
    try {
      const rect = range.getBoundingClientRect();
      if (!rect || (rect.width === 0 && rect.height === 0)) return;
      const vh = window.innerHeight || document.documentElement.clientHeight;
      const inView = rect.top >= 50 && rect.bottom <= vh - 50;
      if (!inView) {
        const el = range.startContainer.parentElement;
        el?.scrollIntoView({ block: 'center', behavior: 'smooth' });
      }
    } catch {
      // Ignore scroll errors
    }
  }

  function highlightWordAtFallback(wrapper, charIndex) {
    if (!wrapper) return;
    const spans = wrapper.querySelectorAll('.rap-word');
    for (const span of spans) {
      const start = Number(span.dataset.rapStart);
      const end = Number(span.dataset.rapEnd);
      if (charIndex >= start && charIndex < end) {
        if (state.activeWordEl === span) return;
        if (state.activeWordEl) state.activeWordEl.classList.remove(HIGHLIGHT_CLASS);
        span.classList.add(HIGHLIGHT_CLASS);
        state.activeWordEl = span;
        span.scrollIntoView({ block: 'center', behavior: 'smooth' });
        return;
      }
    }
  }

  function highlightWordAt(segment, charIndex) {
    if (!state.settings?.highlight || !segment) return;
    if (supportsCustomHighlight) {
      const wordRange = getWordRangeAt(segment, charIndex);
      if (wordRange) {
        CSS.highlights.set('rap-word-active', new Highlight(wordRange));
        scrollRangeIntoView(wordRange);
      }
    } else if (state.activeSegmentEl) {
      highlightWordAtFallback(state.activeSegmentEl, charIndex);
    }
  }

  function startFallbackHighlight(segment, spokenText, mapIndex) {
    const words = [];
    const wordRegex = /\S+/g;
    let match;
    const textToScan = spokenText || segment.text;
    while ((match = wordRegex.exec(textToScan))) {
      const origIdx = mapIndex ? mapIndex(match.index) : match.index;
      words.push(origIdx);
    }
    if (!words.length) return;
    const wordsPerSecond = 2.7 * (state.settings?.rate || 1.4);
    const intervalMs = Math.max(120, 1000 / wordsPerSecond);
    let i = 0;
    state.fallbackTimer = setInterval(() => {
      if (i >= words.length || !state.playing || state.paused) {
        clearInterval(state.fallbackTimer);
        state.fallbackTimer = null;
        return;
      }
      state.currentCharIndex = words[i];
      highlightWordAt(segment, words[i]);
      i++;
    }, intervalMs);
  }

  function stopTimers() {
    clearTimeout(state.pauseTimer);
    clearTimeout(state.boundaryWatchdog);
    clearInterval(state.fallbackTimer);
    state.pauseTimer = null;
    state.boundaryWatchdog = null;
    state.fallbackTimer = null;
  }


  // On a page's very first speechSynthesis use, getVoices() can come back empty until the
  // async 'voiceschanged' event fires — if play() starts before then, pickVoiceFor() finds
  // neither Voice A nor Voice B and both silently fall back to the same browser default,
  // looking like alternation is broken. Wait once per page for the real list to arrive.
  function ensureVoicesLoaded() {
    if (speechSynthesis.getVoices().length) return Promise.resolve();
    return new Promise((resolve) => {
      const done = () => {
        speechSynthesis.removeEventListener('voiceschanged', done);
        resolve();
      };
      speechSynthesis.addEventListener('voiceschanged', done);
      setTimeout(done, 500);
    });
  }

  // Alternates by sentence: even sentenceIndex speaks with Voice A, odd with Voice B.
  // If voiceAURI or voiceBURI is unset, automatically resolves two HD voices if available.
  function pickVoiceFor(segment) {
    const isEven = segment.sentenceIndex % 2 === 0;
    const uri = isEven ? state.settings?.voiceAURI : state.settings?.voiceBURI;
    const allVoices = speechSynthesis.getVoices();
    let chosen = null;
    if (uri) {
      chosen = allVoices.find((v) => v.voiceURI === uri) || null;
    }
    // If not configured or configured voice was not found in browser:
    // Resolve smart defaults (two HD voices if available)
    if (!chosen && typeof ReadAloudSettings !== 'undefined' && ReadAloudSettings.findDefaultVoices) {
      const defaults = ReadAloudSettings.findDefaultVoices(allVoices);
      chosen = isEven ? defaults.voiceA : defaults.voiceB;
    }
    const label = isEven ? 'Voice A' : 'Voice B';
    if (chosen) {
      log(`Sentence ${segment.sentenceIndex} (${label}): using voice ${chosen.name} (${chosen.lang})`);
    } else {
      log(`Sentence ${segment.sentenceIndex} (${label}): using browser default voice`);
    }
    return chosen;
  }

  // Text-only substitution — the Web Speech API has no phoneme/SSML control, so a
  // "pronunciation" is really just speaking a different word instead. Whole-word,
  // case-insensitive, so "SQL" matches "SQL"/"sql" but not the "SQL" inside "SQLite".
  // Only the text handed to the utterance changes; the DOM/highlighting keeps the
  // original word, so word-boundary sync can drift slightly within a substituted segment.
  function applyPronunciationsWithMap(text, pronunciations) {
    const entries = Object.entries(pronunciations || {}).filter(([key]) => key.trim());
    if (!entries.length) {
      return { spokenText: text, mapIndex: (i) => i };
    }

    const matches = [];
    for (const [key, value] of entries) {
      const trimmed = key.trim();
      const escaped = trimmed.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
      const leading = /^\w/.test(trimmed) ? '\\b' : '(?<=[\\s(\\[{\"\']|^)';
      const trailing = /\w$/.test(trimmed) ? '\\b' : '(?=[\\s)\\]}\"\'.,!?:;]|$|\\b)';
      const regex = new RegExp(leading + escaped + trailing, 'gi');
      let m;
      while ((m = regex.exec(text)) !== null) {
        matches.push({
          start: m.index,
          end: m.index + m[0].length,
          matchText: m[0],
          replacement: value ?? '',
        });
      }
    }

    if (!matches.length) {
      return { spokenText: text, mapIndex: (i) => i };
    }

    // Sort by start position
    matches.sort((a, b) => a.start - b.start);

    // Keep non-overlapping matches
    const nonOverlapping = [];
    let lastEnd = -1;
    for (const m of matches) {
      if (m.start >= lastEnd) {
        nonOverlapping.push(m);
        lastEnd = m.end;
      }
    }

    let spokenText = '';
    const ranges = [];
    let origPos = 0;

    for (const m of nonOverlapping) {
      // Preceding unchanged slice
      if (m.start > origPos) {
        const slice = text.slice(origPos, m.start);
        const spokenStart = spokenText.length;
        spokenText += slice;
        ranges.push({
          spokenStart,
          spokenEnd: spokenText.length,
          origStart: origPos,
          origEnd: m.start,
          isReplacement: false,
        });
      }

      let replacement = m.replacement;
      let matchEnd = m.end;

      // When skipping a word, absorb an adjacent trailing space to avoid double spacing
      if (!replacement && text[matchEnd] === ' ') {
        matchEnd++;
      }

      const spokenStart = spokenText.length;
      spokenText += replacement;
      ranges.push({
        spokenStart,
        spokenEnd: spokenText.length,
        origStart: m.start,
        origEnd: matchEnd,
        isReplacement: true,
      });

      origPos = matchEnd;
    }

    // Trailing unchanged slice
    if (origPos < text.length) {
      const slice = text.slice(origPos);
      const spokenStart = spokenText.length;
      spokenText += slice;
      ranges.push({
        spokenStart,
        spokenEnd: spokenText.length,
        origStart: origPos,
        origEnd: text.length,
        isReplacement: false,
      });
    }

    function mapIndex(spokenIdx) {
      if (spokenIdx < 0) return 0;
      for (const r of ranges) {
        if (spokenIdx >= r.spokenStart && spokenIdx < r.spokenEnd) {
          if (r.isReplacement) {
            return r.origStart;
          }
          return r.origStart + (spokenIdx - r.spokenStart);
        }
      }
      const last = ranges[ranges.length - 1];
      return last ? last.origEnd : text.length;
    }

    return { spokenText, mapIndex };
  }

  function applyPronunciations(text, pronunciations) {
    return applyPronunciationsWithMap(text, pronunciations).spokenText;
  }

  function speakCurrent() {
    // Prevent speaking if playback was stopped or paused while waiting in pauseTimer
    if (!state.playing || state.paused) return;
    if (state.index >= state.segments.length) {
      stop();
      return;
    }

    const segment = state.segments[state.index];
    const { spokenText, mapIndex } = applyPronunciationsWithMap(segment.text, state.settings?.pronunciations);
    if (spokenText !== segment.text) log('pronunciation substitution', preview(segment.text), '→', preview(spokenText));

    if (!spokenText.trim()) {
      // Segment was completely silenced/skipped by dictionary — advance directly
      clearHighlight();
      state.index++;
      speakCurrent();
      return;
    }

    highlightSegment(segment);
    log(`speak ${state.index}/${state.segments.length} (pause ${segment.pauseMs}ms after) →`, preview(segment.text));

    const utterance = new SpeechSynthesisUtterance(spokenText);
    state.currentUtterance = utterance;
    state.currentCharIndex = null;
    utterance.rate = state.settings?.rate ?? 1.4;
    utterance.pitch = state.settings?.pitch ?? 1;
    const voice = pickVoiceFor(segment);
    if (voice) {
      utterance.voice = voice;
      utterance.lang = voice.lang;
    }

    state.sawBoundary = false;
    utterance.onstart = () => {
      log(`utterance began speaking segment ${state.index + 1}/${state.segments.length}:`, preview(spokenText));
      // Clear browser text selection only after speech actually begins playing
      clearBrowserSelection();
      if (!state.boundaryWatchdog && !state.sawBoundary) {
        state.boundaryWatchdog = setTimeout(() => {
          if (state.sawBoundary || state.paused || !state.playing) return;
          log('no boundary events from this voice — using the estimated highlight timer');
          startFallbackHighlight(segment, spokenText, mapIndex);
        }, 400);
      }
    };

    utterance.onboundary = (event) => {
      clearBrowserSelection();
      if (event.name && event.name !== 'word') return;
      if (!state.playing || state.paused) return;
      state.sawBoundary = true;
      clearInterval(state.fallbackTimer);
      state.fallbackTimer = null;
      const origCharIndex = mapIndex(event.charIndex);
      state.currentCharIndex = origCharIndex;
      highlightWordAt(segment, origCharIndex);
    };

    utterance.onend = () => {
      log(`segment ${state.index + 1}/${state.segments.length} finished speaking (waiting ${segment.pauseMs}ms pause)`);
      state.currentUtterance = null;
      state.currentCharIndex = null;
      stopTimers();
      if (!state.playing || state.paused) return;
      restoreSegment(segment);
      clearHighlight();
      state.index++;
      // Inter-sentence / punctuation pause: waits pauseMs before speaking the next segment.
      // If paused during this window, pause() cancels pauseTimer to prevent highlight jumping.
      if (segment.pauseMs > 0) {
        state.pauseTimer = setTimeout(speakCurrent, segment.pauseMs);
      } else {
        speakCurrent();
      }
    };

    utterance.onerror = (event) => {
      // If user intentionally stopped or paused, speech was cancelled deliberately.
      if (!state.playing || state.paused) {
        state.currentUtterance = null;
        state.currentCharIndex = null;
        stopTimers();
        clearHighlight();
        return;
      }

      logError(`speech synthesis error [${event.error}] on segment ${state.index + 1}/${state.segments.length}:`, preview(spokenText));
      state.currentUtterance = null;
      state.currentCharIndex = null;
      stopTimers();
      restoreSegment(segment);
      clearHighlight();
      state.index++;
      if (state.playing && !state.paused) {
        if (segment.pauseMs > 0) {
          state.pauseTimer = setTimeout(speakCurrent, segment.pauseMs);
        } else {
          speakCurrent();
        }
      }
    };

    notifyStatus();
    speechSynthesis.speak(utterance);
  }

  // Drop the leading part of a segment so speech begins at the word containing `offset`.
  function trimSegmentToOffset(segment, offsetInSegment) {
    if (!segment || !segment.text) return;
    let start = Math.max(0, Math.min(offsetInSegment, segment.text.length - 1));
    if (/\s/.test(segment.text[start])) {
      while (start < segment.text.length && /\s/.test(segment.text[start])) start++;
    } else {
      while (start > 0 && !/\s/.test(segment.text[start - 1])) start--;
    }
    if (start <= 0 || start >= segment.text.length) return;

    if (!segment.rawText) {
      segment.rawText = segment.text;
      segment.rawTargets = segment.targets;
    }

    segment.text = segment.text.slice(start);
    const newTargets = [];
    for (const t of (segment.targets || [])) {
      if (t.endInSegment <= start) continue;
      const trimStart = Math.max(0, start - t.startInSegment);
      newTargets.push({
        node: t.node,
        startInNode: t.startInNode + trimStart,
        endInNode: t.endInNode,
        startInSegment: Math.max(0, t.startInSegment - start),
        endInSegment: t.endInSegment - start,
      });
    }
    segment.targets = newTargets;
  }

  function restoreSegment(segment) {
    if (segment?.rawText) {
      segment.text = segment.rawText;
      segment.targets = segment.rawTargets;
      delete segment.rawText;
      delete segment.rawTargets;
    }
  }

  // Segment containing the anchored word, trimmed to start at that word. Returns -1 when
  // the anchor can't be matched at all, so the caller can fall back to the clicked element.
  function indexAtAnchor(anchor) {
    if (!anchor?.element) return -1;
    if (!document.contains(anchor.element)) {
      log('anchor element is no longer in the document — the page changed since the right-click');
      return -1;
    }

    const walker = document.createTreeWalker(anchor.element, NodeFilter.SHOW_TEXT);
    const baseOffsets = new Map();
    let total = 0;
    let node;
    while ((node = walker.nextNode())) {
      baseOffsets.set(node, total);
      total += node.nodeValue.length;
    }

    let following = -1;
    let candidates = 0;
    for (let i = 0; i < state.segments.length; i++) {
      const segment = state.segments[i];
      for (const target of segment.targets) {
        const base = baseOffsets.get(target.node);
        if (base === undefined) continue;
        candidates++;
        const start = base + target.startInNode;
        const end = base + target.endInNode;
        if (anchor.offset >= start && anchor.offset < end) {
          const offsetInSegment = target.startInSegment + (anchor.offset - start);
          trimSegmentToOffset(segment, offsetInSegment);
          log(`anchor matched segment ${i} →`, preview(segment.text));
          return i;
        }
        if (following < 0 && start >= anchor.offset) following = i;
      }
    }

    if (!candidates) {
      log('anchor element holds no readable segments — it was skipped during extraction');
    } else if (following >= 0) {
      log(`anchor fell between segments; using the next one (${following}) →`, preview(state.segments[following].text));
    } else {
      log(`anchor offset ${anchor.offset} is past all ${candidates} segments in its element`);
    }
    return following;
  }

  // First segment at or after the right-clicked element, in document order.
  function indexAtElement(el) {
    if (!el) return 0;
    for (let i = 0; i < state.segments.length; i++) {
      const parent = state.segments[i].targets[0]?.node.parentElement;
      if (!parent) continue;
      if (el === parent || el.contains(parent)) return i;
      if (el.compareDocumentPosition(parent) & Node.DOCUMENT_POSITION_FOLLOWING) return i;
    }
    // Nothing follows the click, so it sits below the last readable text. Starting at the
    // very top would be the most surprising possible answer; start at the end instead.
    log('no segment at or after the clicked element — starting at the last segment');
    return Math.max(0, state.segments.length - 1);
  }

  async function play(options = {}) {
    let anchor = options.anchor || (options.fromHere ? state.lastContextAnchor : null);
    let startFrom = options.fromHere ? state.lastContextTarget : null;

    // If playFromHere was triggered without a captured context anchor (e.g. content script reloaded/injected
    // on demand), check if there is an active selection in the window to use as anchor
    if (options.fromHere && !anchor && !startFrom) {
      const selection = typeof window !== 'undefined' && window.getSelection ? window.getSelection() : null;
      if (selection && selection.rangeCount && !selection.isCollapsed && selection.toString().trim()) {
        anchor = anchorFromRange(selection.getRangeAt(0));
      }
    }

    if (!options.fromHere && !options.anchor && state.paused) {
      resume();
      return status();
    }
    stop();
    state.settings = await ReadAloudSettings.resolveForSite(location.hostname);
    debugLogging = Boolean(state.settings.debugLogging);
    await ensureVoicesLoaded();
    log('play', { fromHere: Boolean(options.fromHere), anchor: Boolean(anchor) });
    state.segments = buildSegments(state.settings, null, anchor?.element || startFrom);

    // Prefer the exact clicked/selected word; fall back to the clicked element's first segment.
    let index = anchor ? indexAtAnchor(anchor) : -1;
    if (index < 0 && startFrom) {
      log('anchor unusable — falling back to the clicked element');
      index = indexAtElement(startFrom);
    }
    if (index < 0) index = 0;
    state.index = index;

    if (!state.segments.length) {
      log('no readable text found');
      return status();
    }
    log(`starting at segment ${index} of ${state.segments.length} →`, preview(state.segments[index]?.text));
    state.playing = true;
    state.paused = false;
    speakCurrent();
    return status();
  }

  // Voice/rate/pitch are baked into a SpeechSynthesisUtterance when it's created and can't
  // be changed while it's speaking — so apply a live change by re-speaking the same segment
  // from its start with the new utterance settings, instead of waiting for the next Play.
  async function refreshSettings() {
    const previous = state.settings;
    state.settings = await ReadAloudSettings.resolveForSite(typeof location !== 'undefined' ? location.hostname : '');
    debugLogging = Boolean(state.settings.debugLogging);

    const shouldRestart =
      state.playing &&
      !state.paused &&
      previous &&
      (previous.rate !== state.settings.rate ||
        previous.pitch !== state.settings.pitch ||
        previous.voiceAURI !== state.settings.voiceAURI ||
        previous.voiceBURI !== state.settings.voiceBURI);

    if (shouldRestart) {
      log('voice/rate/pitch changed while reading — restarting the current segment with the new settings');
      stopTimers();
      clearHighlight();
      speechSynthesis.cancel();
      speakCurrent();
    }
    return status();
  }

  function notifyStatus() {
    try {
      chrome.runtime.sendMessage({ type: 'statusUpdate', status: status() }).catch?.(() => {});
    } catch {
      // Ignore when no listener exists
    }
  }

  // Pauses playback immediately and cancels all pending timers.
  // Bulletproof pause implementation against Chromium's 15s pause timeout/hang:
  // In Chromium (Issue 679437), calling speechSynthesis.pause() stalls or silently disconnects
  // after ~15s, causing subsequent speechSynthesis.resume() to never play audio or fire callbacks.
  // Instead of leaving the browser in a frozen pause state:
  // 1. We record our exact word offset (state.currentCharIndex).
  // 2. We slice the remaining unread text in the segment with trimSegmentToOffset.
  // 3. We call speechSynthesis.cancel() to release the OS audio device/IPC stream.
  // Upon resume(), speakCurrent() starts a fresh utterance with the remaining text from the exact
  // paused word, bypassing the browser pause timeout bug entirely.
  function pause() {
    if (!state.playing || state.paused) return status();
    state.paused = true;
    stopTimers();
    log(`playback paused at segment ${state.index + 1}/${state.segments.length} (word offset ${state.currentCharIndex ?? 0})`);
    if (state.currentUtterance && state.segments[state.index]) {
      if (state.currentCharIndex != null && state.currentCharIndex > 0) {
        trimSegmentToOffset(state.segments[state.index], state.currentCharIndex);
        log(`trimmed segment ${state.index + 1} to resume from offset ${state.currentCharIndex} →`, preview(state.segments[state.index].text));
      }
      state.currentUtterance = null;
      state.currentCharIndex = null;
    }
    speechSynthesis.cancel();
    notifyStatus();
    return status();
  }

  // Resumes playback:
  // - Ensures synthesis engine is unpaused and clear of residual state.
  // - Calls speakCurrent() so speech begins immediately from the current (or trimmed) segment.
  function resume() {
    if (!state.paused) return status();
    state.paused = false;
    log(`playback resumed at segment ${state.index + 1}/${state.segments.length} →`, preview(state.segments[state.index]?.text));
    speechSynthesis.resume();
    speechSynthesis.cancel();
    speakCurrent();
    notifyStatus();
    return status();
  }

  function stop() {
    log('playback stopped and reset');
    state.playing = false;
    state.paused = false;
    state.currentUtterance = null;
    state.currentCharIndex = null;
    stopTimers();
    speechSynthesis.cancel();
    unwrapAll();
    if (state.segments[state.index]) restoreSegment(state.segments[state.index]);
    state.segments = [];
    state.index = 0;
    notifyStatus();
    return status();
  }

  function skip(delta) {
    if (!state.segments.length) return status();
    stopTimers();
    clearHighlight();
    speechSynthesis.cancel();
    state.currentUtterance = null;
    state.currentCharIndex = null;
    if (state.segments[state.index]) restoreSegment(state.segments[state.index]);
    state.index = Math.max(0, Math.min(state.segments.length - 1, state.index + delta));
    state.paused = false;
    log(`skipped ${delta > 0 ? '+1' : '-1'} to segment ${state.index + 1} of ${state.segments.length} →`, preview(state.segments[state.index]?.text));
    if (state.playing) speakCurrent();
    else notifyStatus();
    return status();
  }

  function status() {
    let activeVoice = null;
    if (state.playing && state.segments[state.index]) {
      activeVoice = state.segments[state.index].sentenceIndex % 2 === 0 ? 'A' : 'B';
    }
    return {
      playing: state.playing,
      paused: state.paused,
      index: state.index,
      total: state.segments.length,
      hostname: typeof location !== 'undefined' ? location.hostname : '',
      activeVoice,
    };
  }

  function handleMessage(message, _sender, sendResponse) {
    log('message received in tab:', message?.type, 'current state:', { playing: state.playing, paused: state.paused, index: state.index });
    switch (message?.type) {
      case 'play':
        play().then(sendResponse);
        return true;
      case 'playFromHere':
        play({ fromHere: true }).then(sendResponse);
        return true;
      case 'pause':
        sendResponse(pause());
        return false;
      case 'resume':
        sendResponse(resume());
        return false;
      case 'stop':
        sendResponse(stop());
        return false;
      case 'toggle': {
        // 1. If actively playing, pause playback immediately (even if text is selected)
        if (state.playing && !state.paused) {
          sendResponse(pause());
          return false;
        }

        // Check if a word or phrase is currently selected
        const selection = typeof window !== 'undefined' && window.getSelection ? window.getSelection() : null;
        let anchor = null;
        if (selection && selection.rangeCount && !selection.isCollapsed && selection.toString().trim()) {
          anchor = anchorFromRange(selection.getRangeAt(0));
          if (anchor) {
            log('starting playback from selected word', anchor);
          }
        }

        // 2. If paused:
        // If text is selected, start playing from that selected word; otherwise resume where paused
        if (state.paused) {
          if (anchor) {
            play({ anchor }).then(sendResponse);
            return true;
          }
          sendResponse(resume());
          return false;
        }

        // 3. If stopped (nothing is playing):
        // If text is selected, start from that selected word; otherwise start from top
        play(anchor ? { anchor } : {}).then(sendResponse);
        return true;
      }
      case 'skipNext':
        sendResponse(skip(1));
        return false;
      case 'skipPrev':
        sendResponse(skip(-1));
        return false;
      case 'status':
        sendResponse(status());
        return false;
      case 'refreshSettings':
        refreshSettings().then(sendResponse);
        return true;
      default:
        return false;
    }
  }

  if (typeof chrome !== 'undefined' && chrome.runtime?.onMessage?.addListener) {
    chrome.runtime.onMessage.addListener(handleMessage);
  }

  // Selecting text mid-read jumps playback to the first selected word (only while actively reading, not when paused).
  if (typeof document !== 'undefined') {
    document.addEventListener(
      'mouseup',
      () => {
        if (!state.playing || state.paused || !state.settings?.jumpOnSelect) return;
        // Selection isn't finalised until after the mouseup handlers run.
        setTimeout(() => {
          if (!state.playing || state.paused) return;
          const selection = window.getSelection();
          if (!selection || !selection.rangeCount || selection.isCollapsed) return;

          const range = selection.getRangeAt(0);
          const container =
            range.startContainer.nodeType === Node.TEXT_NODE ? range.startContainer.parentElement : range.startContainer;
          // Don't hijack selections inside form fields or editors.
          if (container?.closest?.('input, textarea, [contenteditable=""], [contenteditable="true"]')) return;

          const anchor = anchorFromRange(range);
          if (anchor) {
            log('selection made while reading — jumping to it');
            play({ anchor });
          }
        }, 0);
      },
      true,
    );
  }

  if (typeof window !== 'undefined') {
    window.addEventListener('pagehide', stop);
  }

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = {
      state,
      BLOCK_TAGS,
      SKIP_TAGS,
      getBlockContainer,
      collectBlocks,
      buildSegments,
      splitSentences,
      pauseAfter,
      endsSentence,
      getTargetsForSpan,
      anchorFromRange,
      clearBrowserSelection,
      trimSegmentToOffset,
      restoreSegment,
      indexAtAnchor,
      handleMessage,
      applyPronunciations,
      applyPronunciationsWithMap,
      pickVoiceFor,
      play,
      pause,
      resume,
      stop,
      skip,
      status,
      refreshSettings,
    };
  }
})();
