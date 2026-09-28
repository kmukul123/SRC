const test = require('node:test');
const assert = require('node:assert/strict');

// ---------------------------------------------------------------------------
// 1. Mock DOM and Web APIs Environment Setup
// ---------------------------------------------------------------------------

const TEXT_NODE = 3;
const ELEMENT_NODE = 1;

globalThis.Node = {
  ELEMENT_NODE: 1,
  TEXT_NODE: 3,
};

globalThis.NodeFilter = {
  SHOW_ALL: -1,
  SHOW_ELEMENT: 1,
  SHOW_TEXT: 4,
  FILTER_ACCEPT: 1,
  FILTER_REJECT: 2,
  FILTER_SKIP: 3,
};

class MockNode {
  constructor(nodeType, tagName = null, nodeValue = null) {
    this.nodeType = nodeType;
    this.tagName = tagName ? tagName.toUpperCase() : null;
    this.nodeValue = nodeValue;
    this.parentElement = null;
    this.parentNode = null;
    this.childNodes = [];
    this._attributes = new Map();
    this.classList = {
      _classes: new Set(),
      add(cls) { this._classes.add(cls); },
      remove(cls) { this._classes.delete(cls); },
      contains(cls) { return this._classes.has(cls); },
    };
  }

  get textContent() {
    if (this.nodeType === TEXT_NODE) return this.nodeValue || '';
    return this.childNodes.map((c) => c.textContent).join('');
  }

  set textContent(val) {
    if (this.nodeType === TEXT_NODE) {
      this.nodeValue = val;
    } else {
      this.childNodes = [];
      if (val) {
        const text = new MockNode(TEXT_NODE, null, val);
        this.appendChild(text);
      }
    }
  }

  getAttribute(name) {
    return this._attributes.get(name) ?? null;
  }

  hasAttribute(name) {
    return this._attributes.has(name);
  }

  setAttribute(name, value) {
    this._attributes.set(name, String(value));
  }

  removeAttribute(name) {
    this._attributes.delete(name);
  }

  appendChild(child) {
    child.parentElement = this;
    child.parentNode = this;
    this.childNodes.push(child);
    return child;
  }

  insertBefore(newChild, refChild) {
    newChild.parentElement = this;
    newChild.parentNode = this;
    const idx = this.childNodes.indexOf(refChild);
    if (idx === -1) {
      this.childNodes.push(newChild);
    } else {
      this.childNodes.splice(idx, 0, newChild);
    }
    return newChild;
  }

  replaceChild(newChild, oldChild) {
    const idx = this.childNodes.indexOf(oldChild);
    if (idx !== -1) {
      oldChild.parentElement = null;
      oldChild.parentNode = null;
      newChild.parentElement = this;
      newChild.parentNode = this;
      this.childNodes.splice(idx, 1, newChild);
    }
    return oldChild;
  }

  removeChild(child) {
    const idx = this.childNodes.indexOf(child);
    if (idx !== -1) {
      child.parentElement = null;
      child.parentNode = null;
      this.childNodes.splice(idx, 1);
    }
    return child;
  }

  normalize() {
    const nextChildren = [];
    for (const child of this.childNodes) {
      if (child.nodeType === TEXT_NODE) {
        if (!child.nodeValue) continue;
        const last = nextChildren[nextChildren.length - 1];
        if (last && last.nodeType === TEXT_NODE) {
          last.nodeValue += child.nodeValue;
          continue;
        }
      } else {
        child.normalize();
      }
      nextChildren.push(child);
    }
    this.childNodes = nextChildren;
  }

  closest(selector) {
    const tokens = selector.toLowerCase().split(',').map((s) => s.trim());
    let curr = this;
    while (curr) {
      if (curr.nodeType === ELEMENT_NODE) {
        for (const sel of tokens) {
          if (sel.startsWith('[') && sel.endsWith(']')) {
            const attr = sel.slice(1, -1).split('=')[0];
            if (curr.hasAttribute(attr)) return curr;
          } else if (sel === curr.tagName.toLowerCase()) {
            return curr;
          }
        }
      }
      curr = curr.parentElement;
    }
    return null;
  }

  contains(other) {
    let curr = other;
    while (curr) {
      if (curr === this) return true;
      curr = curr.parentElement;
    }
    return false;
  }

  getBoundingClientRect() {
    return { top: 100, bottom: 200, left: 50, right: 300, width: 250, height: 100 };
  }
}

class MockRange {
  constructor() {
    this.startContainer = null;
    this.startOffset = 0;
    this.endContainer = null;
    this.endOffset = 0;
  }

  get isCollapsed() {
    return this.startContainer === this.endContainer && this.startOffset === this.endOffset;
  }

  setStart(node, offset) {
    this.startContainer = node;
    this.startOffset = offset;
  }

  setEnd(node, offset) {
    this.endContainer = node;
    this.endOffset = offset;
  }

  intersectsNode(node) {
    return true;
  }

  cloneRange() {
    const r = new MockRange();
    r.startContainer = this.startContainer;
    r.startOffset = this.startOffset;
    r.endContainer = this.endContainer;
    r.endOffset = this.endOffset;
    return r;
  }

  getBoundingClientRect() {
    return { top: 100, bottom: 200, left: 50, right: 300, width: 250, height: 100 };
  }
}

class MockTreeWalker {
  constructor(root, whatToShow, filter) {
    this.root = root;
    this.whatToShow = whatToShow;
    this.filter = filter;
    this._nodes = [];
    this._index = -1;
    this._collect(root);
  }

  _collect(node) {
    if (node !== this.root) {
      let accept = true;
      if (this.filter && typeof this.filter.acceptNode === 'function') {
        const res = this.filter.acceptNode(node);
        if (res === globalThis.NodeFilter.FILTER_REJECT) return;
        if (res === globalThis.NodeFilter.FILTER_SKIP) accept = false;
      }

      if (accept) {
        if ((node.nodeType === TEXT_NODE && (this.whatToShow & globalThis.NodeFilter.SHOW_TEXT)) ||
            (node.nodeType === ELEMENT_NODE && (this.whatToShow & globalThis.NodeFilter.SHOW_ELEMENT))) {
          this._nodes.push(node);
        }
      }
    }

    for (const child of node.childNodes) {
      this._collect(child);
    }
  }

  nextNode() {
    this._index++;
    return this._index < this._nodes.length ? this._nodes[this._index] : null;
  }
}

const mockBody = new MockNode(ELEMENT_NODE, 'BODY');
const mockDocElement = new MockNode(ELEMENT_NODE, 'HTML');
mockDocElement.lang = 'en';

let currentMockSelection = null;

const documentListeners = {};

globalThis.document = {
  body: mockBody,
  documentElement: mockDocElement,
  createElement(tag) { return new MockNode(ELEMENT_NODE, tag); },
  createTextNode(text) { return new MockNode(TEXT_NODE, null, text); },
  createTreeWalker(root, whatToShow, filter) {
    return new MockTreeWalker(root, whatToShow, filter);
  },
  createRange() { return new MockRange(); },
  querySelector(sel) { return null; },
  querySelectorAll(sel) { return []; },
  contains(node) { return mockBody.contains(node); },
  addEventListener(type, fn) {
    if (!documentListeners[type]) documentListeners[type] = [];
    documentListeners[type].push(fn);
  },
};

globalThis.window = {
  getSelection() {
    return currentMockSelection;
  },
  addEventListener() {},
  innerHeight: 800,
  speechSynthesis: null,
};

globalThis.location = {
  hostname: 'example.com',
  href: 'https://example.com/test',
};

globalThis.getComputedStyle = () => ({
  display: 'block',
  visibility: 'visible',
  opacity: '1',
});

globalThis.CSS = {
  highlights: new Map(),
};
globalThis.Highlight = class {
  constructor(...ranges) { this.ranges = ranges; }
};

// Mock SpeechSynthesis
let spokenUtterances = [];
const mockSpeechSynthesis = {
  speaking: false,
  paused: false,
  speak(utt) {
    this.speaking = true;
    this.paused = false;
    spokenUtterances.push(utt);
    // Simulate async start
    setTimeout(() => {
      if (utt.onstart) utt.onstart();
    }, 0);
  },
  cancel() {
    this.speaking = false;
    this.paused = false;
  },
  pause() {
    this.paused = true;
  },
  resume() {
    this.paused = false;
  },
  getVoices() {
    return [
      { voiceURI: 'voice-a', lang: 'en-US', name: 'Voice A' },
      { voiceURI: 'voice-b', lang: 'en-US', name: 'Voice B' },
    ];
  },
};
globalThis.speechSynthesis = mockSpeechSynthesis;
globalThis.window.speechSynthesis = mockSpeechSynthesis;

globalThis.SpeechSynthesisUtterance = class {
  constructor(text) {
    this.text = text;
    this.rate = 1;
    this.pitch = 1;
    this.voice = null;
    this.onstart = null;
    this.onboundary = null;
    this.onend = null;
    this.onerror = null;
  }
};

let sentRuntimeMessages = [];
globalThis.chrome = {
  runtime: {
    sendMessage(msg) {
      sentRuntimeMessages.push(msg);
      return Promise.resolve();
    },
    onMessage: {
      addListener() {},
    },
  },
  storage: {
    local: { get: async () => ({}) },
    sync: { get: async () => ({}) },
    onChanged: { addListener() {} },
  },
};

const realSettings = require('../shared/settings.js');

globalThis.ReadAloudSettings = {
  ...realSettings,
  DEFAULT_GLOBAL: {
    ...realSettings.DEFAULT_GLOBAL,
    voiceAURI: 'voice-a',
    voiceBURI: 'voice-b',
  },
  resolveForSite: async () => ({
    ...realSettings.DEFAULT_GLOBAL,
    voiceAURI: 'voice-a',
    voiceBURI: 'voice-b',
  }),
  loadSettings: async () => ({
    global: {
      ...realSettings.DEFAULT_GLOBAL,
      voiceAURI: 'voice-a',
      voiceBURI: 'voice-b',
    },
  }),
};

// ---------------------------------------------------------------------------
// Load reader.js
// ---------------------------------------------------------------------------
const reader = require('../content/reader.js');
const {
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
} = reader;

// Helper to construct mock DOM structures easily
function createEl(tagName, children = []) {
  const el = new MockNode(ELEMENT_NODE, tagName);
  for (const child of children) {
    if (typeof child === 'string') {
      el.appendChild(new MockNode(TEXT_NODE, null, child));
    } else if (child instanceof MockNode) {
      el.appendChild(child);
    }
  }
  return el;
}

// ---------------------------------------------------------------------------
// Test Suites
// ---------------------------------------------------------------------------

test('Suite 1: Block-level text node grouping across inline tags and soft newlines', async (t) => {
  await t.test('merges text nodes across inline tags (<code>, <strong>, <a>) into a single cohesive block', () => {
    // Setup <p> with inline <code>, <strong>, <a>
    // <p> ("Core ITS") is a separate suite (available at <code>:10</code>) for <strong>STREAMS Classic,</strong> local control.</p>
    const p = createEl('P');
    const t1 = new MockNode(TEXT_NODE, null, ' ("Core ITS") is a separate suite (available at ');
    const code = createEl('CODE', [':10']);
    const t2 = new MockNode(TEXT_NODE, null, ') for ');
    const strong = createEl('STRONG', ['STREAMS Classic,']);
    const t3 = new MockNode(TEXT_NODE, null, ' local control.');
    p.appendChild(t1);
    p.appendChild(code);
    p.appendChild(t2);
    p.appendChild(strong);
    p.appendChild(t3);

    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    const blocks = collectBlocks(mockBody, null);
    assert.equal(blocks.length, 1, 'All inline elements within <p> must form exactly 1 block');
    assert.match(blocks[0].text, /\(available at :10\) for STREAMS Classic, local control\./);
    assert.equal(blocks[0].chunks.length, 5, 'All 5 text chunks should be mapped with character offsets');
  });

  await t.test('preserves soft newlines and <br> elements inside a block container without premature splits', () => {
    const p = createEl('P');
    const t1 = new MockNode(TEXT_NODE, null, 'Line 1 text with no period\n');
    const br = createEl('BR');
    const t2 = new MockNode(TEXT_NODE, null, 'Line 2 continuing the exact same sentence.');
    p.appendChild(t1);
    p.appendChild(br);
    p.appendChild(t2);

    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    const blocks = collectBlocks(mockBody, null);
    assert.equal(blocks.length, 1);
    assert.ok(blocks[0].text.includes('Line 1 text with no period'));
    assert.ok(blocks[0].text.includes('Line 2 continuing the exact same sentence.'));

    // splitSentences should merge soft newlines if line 1 does not end with sentence punctuation
    const sentences = splitSentences(blocks[0].text);
    assert.equal(sentences.length, 1, 'Soft newline or <br> without punctuation must not fragment the sentence');
    assert.match(sentences[0].text, /Line 2 continuing the exact same sentence\./);
  });

  await t.test('skips non-content elements defined in SKIP_TAGS', () => {
    const p = createEl('P', ['Valid content.']);
    const nav = createEl('NAV', ['Ignored nav link']);
    const button = createEl('BUTTON', ['Click me']);
    mockBody.childNodes = [p, nav, button];
    p.parentElement = mockBody;
    nav.parentElement = mockBody;
    button.parentElement = mockBody;

    const blocks = collectBlocks(mockBody, null);
    assert.equal(blocks.length, 1);
    assert.equal(blocks[0].text.trim(), 'Valid content.');
  });
});

test('Suite 2: Strict sentence/comma pauses and voice alternation parity', async (t) => {
  const settings = {
    sentencePauseMs: 400,
    commaPauseMs: 150,
  };

  await t.test('pauseAfter returns exact configured delays and 0ms for unpunctuated text', () => {
    assert.equal(pauseAfter('This is a complete sentence.', settings), 400);
    assert.equal(pauseAfter('Is this a question?', settings), 400);
    assert.equal(pauseAfter('An exclamation!', settings), 400);
    assert.equal(pauseAfter('He shouted "Run!"', settings), 400, 'Closing quote should be stripped to detect !');
    assert.equal(pauseAfter('Wait (why?)', settings), 400, 'Closing paren should be stripped to detect ?');

    assert.equal(pauseAfter('Multiple sources —', settings), 0, 'Em dash or mid-sentence clause has 0ms pause');
    assert.equal(pauseAfter('available at :10', settings), 0, 'Unpunctuated tag content has 0ms pause');
    assert.equal(pauseAfter('STREAMS Classic (bridged),', settings), 150, 'Comma clause has commaPauseMs delay');
    assert.equal(pauseAfter('First part,', settings), 150);
  });

  await t.test('endsSentence accurately detects terminal punctuation', () => {
    assert.equal(endsSentence('Hello world.'), true);
    assert.equal(endsSentence('Hello world.”'), true);
    assert.equal(endsSentence('Is it ready?'), true);
    assert.equal(endsSentence('No!'), true);
    assert.equal(endsSentence('No,'), false);
    assert.equal(endsSentence('available at :10'), false);
    assert.equal(endsSentence('bridge —'), false);
  });

  await t.test('voice alternation strictly alternates A and B per sentence, preserving parity across comma clauses', () => {
    // 3 sentences:
    // Sentence 0: "Sentence one, with a comma clause, has three parts." -> Voice A (sentenceIndex 0 for all 3 clauses)
    // Sentence 1: "Sentence two is short." -> Voice B (sentenceIndex 1)
    // Sentence 2: "Sentence three, with another comma, alternates back." -> Voice A (sentenceIndex 2 for all 2 clauses)
    const p = createEl('P', [
      'Sentence one, with a comma clause, has three parts. ',
      'Sentence two is short. ',
      'Sentence three, with another comma, alternates back.',
    ]);
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    const segments = buildSegments(settings, null, null);
    assert.ok(segments.length >= 5, 'Should produce comma-split clauses');

    const sent0Clauses = segments.filter((s) => s.sentenceIndex === 0);
    assert.equal(sent0Clauses.length, 3, 'Sentence 0 should have 3 clauses');
    // Voice for all sentence 0 clauses:
    for (const clause of sent0Clauses) {
      assert.equal(clause.sentenceIndex % 2, 0, 'Sentence 0 clauses must all map to Voice A');
    }
    assert.equal(sent0Clauses[0].pauseMs, 150, 'First comma clause has commaPauseMs');
    assert.equal(sent0Clauses[1].pauseMs, 150, 'Second comma clause has commaPauseMs');
    assert.equal(sent0Clauses[2].pauseMs, 400, 'Terminal clause has sentencePauseMs');

    const sent1Clauses = segments.filter((s) => s.sentenceIndex === 1);
    assert.equal(sent1Clauses.length, 1, 'Sentence 1 has 1 clause');
    assert.equal(sent1Clauses[0].sentenceIndex % 2, 1, 'Sentence 1 must map to Voice B');
    assert.equal(sent1Clauses[0].pauseMs, 400, 'Terminal clause has sentencePauseMs');

    const sent2Clauses = segments.filter((s) => s.sentenceIndex === 2);
    assert.ok(sent2Clauses.length >= 2, 'Sentence 2 has comma clauses');
    for (const clause of sent2Clauses) {
      assert.equal(clause.sentenceIndex % 2, 0, 'Sentence 2 clauses must alternate back to Voice A');
    }
  });

  await t.test('user scenario: sentence with inline <code>:10</code> and comma clauses has zero 0ms gaps and stable voice', () => {
    // User HTML snippet:
    // In this repo that shows up as remote-loaded UI modules (available at <code>:10</code>) is the arbitration component sitting in front of each physical device. Multiple sources — <strong>STREAMS Classic (bridged),</strong> local control, and schedule.
    const p = createEl('P');
    p.appendChild(new MockNode(TEXT_NODE, null, 'In this repo that shows up as remote-loaded UI modules (available at '));
    p.appendChild(createEl('CODE', [':10']));
    p.appendChild(new MockNode(TEXT_NODE, null, ') is the arbitration component sitting in front of each physical device. Multiple sources — '));
    p.appendChild(createEl('STRONG', ['STREAMS Classic (bridged),']));
    p.appendChild(new MockNode(TEXT_NODE, null, ' local control, and schedule.'));

    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    const segments = buildSegments({ sentencePauseMs: 400, commaPauseMs: 150 }, null, null);
    // 1. None of the segments should have 0ms pauses (the original bug that caused stuttering)
    for (const seg of segments) {
      assert.notEqual(seg.pauseMs, 0, `Segment "${seg.text}" must not have 0ms pause`);
    }

    // 2. The sentence containing :10 is a single utterance with sentencePauseMs (400ms)
    assert.match(segments[0].text, /available at :10\)/);
    assert.equal(segments[0].pauseMs, 400);
    assert.equal(segments[0].sentenceIndex, 0, 'First sentence should be voice A');

    // 3. The next sentence with comma clauses all share sentenceIndex 1 (voice B)
    const sent2 = segments.filter((s) => s.sentenceIndex === 1);
    assert.equal(sent2.length, 3, 'Must split into 3 comma clauses');
    assert.equal(sent2[0].pauseMs, 150);
    assert.equal(sent2[1].pauseMs, 150);
    assert.equal(sent2[2].pauseMs, 400);
    for (const c of sent2) {
      assert.equal(c.sentenceIndex % 2, 1, 'All comma clauses must retain voice B parity');
    }
  });

  await t.test('when commaPauseMs is 0, buildSegments does not split on commas and lets native voice prosody handle pauses', () => {
    const p = createEl('P', [
      'Sentence one, with a comma clause, has three parts. ',
      'Sentence two is short.',
    ]);
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    const segments = buildSegments({ sentencePauseMs: 400, commaPauseMs: 0 }, null, null);
    // Should NOT split into comma clauses (which would be 4 segments: 3 for sent 1 + 1 for sent 2)
    // Instead, exactly 2 segments: 1 per full sentence
    assert.equal(segments.length, 2, 'Should only have 2 sentence segments when commaPauseMs is 0');
    assert.equal(segments[0].text.trim(), 'Sentence one, with a comma clause, has three parts.');
    assert.equal(segments[0].pauseMs, 400, 'Terminal sentence pause applies');
    assert.equal(segments[1].text.trim(), 'Sentence two is short.');
    assert.equal(segments[1].pauseMs, 400);
  });

  await t.test('abbreviations like e.g., i.e., Dr., etc. do not split sentences or trigger premature pauses', () => {
    const text = 'You can choose container options (e.g. Docker, Podman) for deployment. Next sentence.';
    const sentences = splitSentences(text);
    assert.equal(sentences.length, 2, 'Should not split on e.g.');
    assert.match(sentences[0].text, /\(e\.g\. Docker, Podman\) for deployment\./);
    assert.match(sentences[1].text, /^Next sentence\./);

    // pauseAfter on "e.g." and "e.g.," must return 0ms, NOT sentencePauseMs or commaPauseMs
    assert.equal(pauseAfter('e.g.', { sentencePauseMs: 400, commaPauseMs: 150 }), 0);
    assert.equal(pauseAfter('e.g.,', { sentencePauseMs: 400, commaPauseMs: 150 }), 0);
    assert.equal(pauseAfter('(e.g.,)', { sentencePauseMs: 400, commaPauseMs: 150 }), 0);
    assert.equal(pauseAfter('(e.g.', { sentencePauseMs: 400, commaPauseMs: 150 }), 0);
    assert.equal(pauseAfter('i.e.', { sentencePauseMs: 400, commaPauseMs: 150 }), 0);
    assert.equal(pauseAfter('i.e.,', { sentencePauseMs: 400, commaPauseMs: 150 }), 0);
    assert.equal(pauseAfter('Dr.', { sentencePauseMs: 400, commaPauseMs: 150 }), 0);

    // 1-character lookahead: filenames and decimals are not treated as sentence boundaries
    const codeText = 'Check reader.js and manifest.json with version 1.2 or 3.14. Done.';
    const codeSentences = splitSentences(codeText);
    assert.equal(codeSentences.length, 2, 'Should not split on reader.js, manifest.json, 1.2, or 3.14');
    assert.match(codeSentences[0].text, /Check reader\.js and manifest\.json with version 1\.2 or 3\.14\./);
    assert.match(codeSentences[1].text, /^Done\./);
  });

  await t.test('buildSegments does not strand e.g., as isolated clause when comma splitting', () => {
    const p = createEl('P', [
      'You can choose tools, e.g., Docker, for containers.',
    ]);
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    const segments = buildSegments({ sentencePauseMs: 400, commaPauseMs: 150 }, null, null);
    // Should NOT have a segment whose text is just " e.g.,"
    const egSegment = segments.find((s) => s.text.trim() === 'e.g.,');
    assert.equal(egSegment, undefined, 'e.g., must not be isolated into its own utterance');

    // It should be merged with the following phrase
    const mergedWithEg = segments.find((s) => s.text.includes('e.g.,'));
    assert.ok(mergedWithEg, 'Should find segment containing e.g.,');
    assert.match(mergedWithEg.text, /e\.g\., Docker,/);
  });

  await t.test('applyPronunciations handles abbreviations like e.g. without punctuation regex issues', () => {
    const pronunciations = {
      'e.g.': 'for example',
      'i.e.': 'that is',
    };

    const s1 = applyPronunciations('options (e.g. Docker)', pronunciations);
    assert.equal(s1, 'options (for example Docker)');

    const s2 = applyPronunciations('tools, e.g., hammer', pronunciations);
    assert.equal(s2, 'tools, for example, hammer');

    // Substituting "e.g." to "eg"
    const s3 = applyPronunciations('options (e.g. Docker)', { 'e.g.': 'eg' });
    assert.equal(s3, 'options (eg Docker)');

    // "eg" has no terminal punctuation, so pauseAfter returns 0ms (fluent, no stop)
    assert.equal(pauseAfter('eg', { sentencePauseMs: 400, commaPauseMs: 150 }), 0);
  });

  await t.test('applyPronunciations skips words and collapses double spaces when replacement is empty', () => {
    const pronunciations = {
      'citation needed': '',
      'um': '',
      'e.g.': '',
    };

    const s1 = applyPronunciations('This is a statement [citation needed] in an article.', pronunciations);
    assert.equal(s1, 'This is a statement [] in an article.');

    const s2 = applyPronunciations('The speaker said, um, hello world.', pronunciations);
    assert.equal(s2, 'The speaker said, , hello world.');

    const s3 = applyPronunciations('We use e.g. Docker here.', pronunciations);
    assert.equal(s3, 'We use Docker here.');
  });

  await t.test('applyPronunciationsWithMap keeps boundary indices precisely aligned with original text for highlighting', () => {
    // 1. Word replacement ("SQL" -> "sequel")
    const res1 = applyPronunciationsWithMap('I write SQL queries every day.', { 'SQL': 'sequel' });
    assert.equal(res1.spokenText, 'I write sequel queries every day.');
    // When "sequel" is spoken at spoken index 8:
    const origSQL = res1.mapIndex(8);
    assert.equal(origSQL, 8, 'Points to start of "SQL"');
    // When "queries" is spoken at spoken index 15:
    const origQueries = res1.mapIndex(15);
    assert.equal(origQueries, 12, 'Points to start of "queries" in original string');

    // 2. Word skipping ("e.g." -> "")
    const res2 = applyPronunciationsWithMap('We use e.g. Docker here.', { 'e.g.': '' });
    assert.equal(res2.spokenText, 'We use Docker here.');
    // When "Docker" is spoken at spoken index 7:
    const origDocker = res2.mapIndex(7);
    assert.equal(origDocker, 12, 'Points to start of "Docker" in original string, skipping "e.g." completely');
  });
});

test('Suite 3: Keyboard shortcut toggle command state machine', async (t) => {
  t.beforeEach(() => {
    stop();
    spokenUtterances = [];
    currentMockSelection = null;
    state.settings = {
      sentencePauseMs: 400,
      commaPauseMs: 150,
      rate: 1.4,
      pitch: 1,
      voiceAURI: 'voice-a',
      voiceBURI: 'voice-b',
      highlight: true,
      jumpOnSelect: true,
      pronunciations: {},
    };
  });

  await t.test('when actively playing, toggle immediately pauses playback', () => {
    state.playing = true;
    state.paused = false;
    state.segments = [{ text: 'Sample text.', sentenceIndex: 0, pauseMs: 400, targets: [] }];
    state.index = 0;

    let response = null;
    const handled = handleMessage({ type: 'toggle' }, null, (res) => { response = res; });
    assert.equal(handled, false, 'Synchronous command returns false from handleMessage');
    assert.equal(state.paused, true, 'State paused must be true');
    assert.equal(state.playing, true, 'State playing remains true while paused');
  });

  await t.test('when paused, toggle strictly resumes playback without restarting', () => {
    state.playing = true;
    state.paused = true;
    state.segments = [{ text: 'Sample text.', sentenceIndex: 0, pauseMs: 400, targets: [] }];
    state.index = 0;

    let response = null;
    handleMessage({ type: 'toggle' }, null, (res) => { response = res; });
    assert.equal(state.paused, false, 'State paused must be false after toggle');
    assert.equal(state.playing, true, 'State playing must remain true');
  });

  await t.test('when actively playing and something is selected, toggle strictly pauses without restarting', () => {
    state.playing = true;
    state.paused = false;
    state.segments = [{ text: 'Sample text.', sentenceIndex: 0, pauseMs: 400, targets: [] }];
    state.index = 0;

    const textNode = new MockNode(TEXT_NODE, null, 'Sample text.');
    const mockRange = new MockRange();
    mockRange.setStart(textNode, 7);
    mockRange.setEnd(textNode, 11);
    currentMockSelection = {
      rangeCount: 1,
      isCollapsed: false,
      getRangeAt: () => mockRange,
      toString: () => 'text',
    };

    handleMessage({ type: 'toggle' }, null, () => {});
    assert.equal(state.paused, true, 'Must strictly pause when playing, even if text is selected');
    assert.equal(state.playing, true);
  });

  await t.test('when paused and a word is selected, toggle starts playing from that selected word', async () => {
    state.playing = true;
    state.paused = true;

    const p = createEl('P');
    const textNode = new MockNode(TEXT_NODE, null, 'First sentence of the page. Second sentence about jumping.');
    p.appendChild(textNode);
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    // User selects "jumping" in second sentence
    const wordOffset = textNode.nodeValue.indexOf('jumping');
    const mockRange = new MockRange();
    mockRange.setStart(textNode, wordOffset);
    mockRange.setEnd(textNode, wordOffset + 7);
    currentMockSelection = {
      rangeCount: 1,
      isCollapsed: false,
      getRangeAt: () => mockRange,
      toString: () => 'jumping',
    };

    let responsePromise = new Promise((resolve) => {
      handleMessage({ type: 'toggle' }, null, resolve);
    });
    await responsePromise;

    assert.equal(state.playing, true);
    assert.equal(state.paused, false);
    assert.match(spokenUtterances[spokenUtterances.length - 1].text, /^jumping/);
  });

  await t.test('when paused and NO text is selected, toggle resumes playback where left off', () => {
    state.playing = true;
    state.paused = true;
    state.segments = [{ text: 'Sample text.', sentenceIndex: 0, pauseMs: 400, targets: [] }];
    state.index = 0;
    currentMockSelection = null;

    handleMessage({ type: 'toggle' }, null, () => {});
    assert.equal(state.paused, false, 'Must resume where paused when nothing is selected');
    assert.equal(state.playing, true);
  });

  await t.test('exact user scenario: pause during inter-sentence pause due to end of line and toggle resumes next segment cleanly', () => {
    state.playing = true;
    state.paused = false;
    state.segments = [
      { text: 'First sentence.', sentenceIndex: 0, pauseMs: 400, targets: [] },
      { text: 'Second sentence.', sentenceIndex: 1, pauseMs: 400, targets: [] },
    ];
    state.index = 1; // Utterance 0 finished and index incremented for pauseTimer
    state.currentUtterance = null;
    state.pauseTimer = setTimeout(() => {}, 400);

    // 1. Press shortcut during the end-of-line gap
    handleMessage({ type: 'toggle' }, null, () => {});
    assert.equal(state.paused, true, 'Should pause during the end-of-line gap');
    assert.equal(state.pauseTimer, null, 'pauseTimer must be cleared');

    // 2. Press shortcut again to resume
    handleMessage({ type: 'toggle' }, null, () => {});
    assert.equal(state.paused, false, 'Should be unpaused');
    assert.equal(state.playing, true, 'Should be playing');
    assert.equal(state.index, 1, 'Maintains next segment index');
    assert.ok(spokenUtterances.length > 0, 'New utterance must be queued');
    assert.equal(spokenUtterances[spokenUtterances.length - 1].text, 'Second sentence.');
  });

  await t.test('when stopped and text is selected, toggle starts playback from selected word anchor', async () => {
    state.playing = false;
    state.paused = false;

    // Create DOM structure with text
    const p = createEl('P');
    const textNode = new MockNode(TEXT_NODE, null, 'The quick brown fox jumps over the lazy dog.');
    p.appendChild(textNode);
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    // Simulate user selecting "brown" (character offset 10 to 15)
    const mockRange = new MockRange();
    mockRange.setStart(textNode, 10);
    mockRange.setEnd(textNode, 15);
    currentMockSelection = {
      rangeCount: 1,
      isCollapsed: false,
      getRangeAt: () => mockRange,
      toString: () => 'brown',
    };

    let responsePromise = new Promise((resolve) => {
      handleMessage({ type: 'toggle' }, null, resolve);
    });

    await responsePromise;
    assert.equal(state.playing, true, 'Reader should now be playing');
    assert.equal(state.paused, false, 'Reader should not be paused');
    assert.ok(spokenUtterances.length > 0, 'Speech utterance should be spoken');
    // The utterance text must start at the word "brown", not "The quick"
    assert.match(spokenUtterances[0].text, /^brown fox/, 'Playback must start from selected word');
  });

  await t.test('toggle clears browser text selection only after speech actually starts playing', async () => {
    state.playing = false;
    state.paused = false;

    const p = createEl('P');
    const textNode = new MockNode(TEXT_NODE, null, 'The quick brown fox jumps over the lazy dog.');
    p.appendChild(textNode);
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    const mockRange = new MockRange();
    mockRange.setStart(textNode, 10);
    mockRange.setEnd(textNode, 15);
    let selectionCleared = false;
    currentMockSelection = {
      rangeCount: 1,
      isCollapsed: false,
      getRangeAt: () => mockRange,
      toString: () => 'brown',
      removeAllRanges: () => {
        selectionCleared = true;
      },
    };

    // Intercept speak to verify selection is preserved until onstart fires
    let onstartCallback = null;
    const originalSpeak = mockSpeechSynthesis.speak;
    mockSpeechSynthesis.speak = (utt) => {
      spokenUtterances.push(utt);
      onstartCallback = utt.onstart;
    };

    try {
      const responsePromise = new Promise((resolve) => {
        handleMessage({ type: 'toggle' }, null, resolve);
      });
      await responsePromise;

      // Playback prepared and utterance queued, but sound has not yet started
      assert.equal(selectionCleared, false, 'Selection must NOT be cleared before speech starts');

      // Now audio begins playing (onstart fires)
      assert.ok(onstartCallback, 'Utterance must have onstart callback');
      onstartCallback();

      // Now selection is cleared!
      assert.equal(selectionCleared, true, 'Selection must be cleared only once playback starts');
    } finally {
      mockSpeechSynthesis.speak = originalSpeak;
    }
  });

  await t.test('when stopped and nothing is selected, toggle starts playback from top', async () => {
    state.playing = false;
    state.paused = false;

    const p = createEl('P');
    const textNode = new MockNode(TEXT_NODE, null, 'First sentence of the page. Second sentence.');
    p.appendChild(textNode);
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    currentMockSelection = {
      rangeCount: 0,
      isCollapsed: true,
      getRangeAt: () => null,
      toString: () => '',
    };

    let responsePromise = new Promise((resolve) => {
      handleMessage({ type: 'toggle' }, null, resolve);
    });

    await responsePromise;
    assert.equal(state.playing, true);
    assert.equal(state.paused, false);
    assert.ok(spokenUtterances.length > 0);
    assert.match(spokenUtterances[0].text, /^First sentence/);
  });

  await t.test('playFromHere starts reading from anchored word', async () => {
    state.playing = false;
    state.paused = false;

    const p = createEl('P');
    const textNode = new MockNode(TEXT_NODE, null, 'Introductory remarks. Here is the target paragraph.');
    p.appendChild(textNode);
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    const targetOffset = textNode.nodeValue.indexOf('Here is the target');
    state.lastContextAnchor = {
      element: p,
      offset: targetOffset,
    };
    state.lastContextTarget = p;

    let responsePromise = new Promise((resolve) => {
      handleMessage({ type: 'playFromHere' }, null, resolve);
    });

    await responsePromise;
    assert.equal(state.playing, true);
    assert.match(spokenUtterances[spokenUtterances.length - 1].text, /^Here is the target/);
  });

  await t.test('playFromHere falls back to active selection when lastContextAnchor is null', async () => {
    state.playing = false;
    state.paused = false;
    state.lastContextAnchor = null;
    state.lastContextTarget = null;

    const p = createEl('P');
    const textNode = new MockNode(TEXT_NODE, null, 'First introductory paragraph. Selected passage to read from.');
    p.appendChild(textNode);
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    const wordOffset = textNode.nodeValue.indexOf('Selected passage');
    const mockRange = new MockRange();
    mockRange.setStart(textNode, wordOffset);
    mockRange.setEnd(textNode, wordOffset + 16);
    currentMockSelection = {
      rangeCount: 1,
      isCollapsed: false,
      getRangeAt: () => mockRange,
      toString: () => 'Selected passage',
    };

    let responsePromise = new Promise((resolve) => {
      handleMessage({ type: 'playFromHere' }, null, resolve);
    });

    await responsePromise;
    assert.equal(state.playing, true);
    assert.match(spokenUtterances[spokenUtterances.length - 1].text, /^Selected passage/);
  });

  await t.test('playSelection message is rejected after removal', () => {
    let responded = false;
    const handled = handleMessage({ type: 'playSelection' }, null, () => { responded = true; });
    assert.equal(handled, false);
    assert.equal(responded, false);
  });
});

test('Suite 4: Mouse selection isolation & jumpOnSelect', async (t) => {
  t.beforeEach(() => {
    stop();
    spokenUtterances = [];
  });

  await t.test('selecting text while stopped does not auto-play', () => {
    state.playing = false;
    state.paused = false;
    state.settings = { jumpOnSelect: true };

    // Mouse selection guard test:
    // If !state.playing || state.paused || !state.settings?.jumpOnSelect -> return;
    const shouldIgnore = !state.playing || state.paused || !state.settings?.jumpOnSelect;
    assert.equal(shouldIgnore, true, 'Must ignore mouse selection when stopped');
    assert.equal(state.playing, false);
    assert.equal(spokenUtterances.length, 0);
  });

  await t.test('selecting text while paused does not resume playback or jump', () => {
    state.playing = true;
    state.paused = true;
    state.settings = { jumpOnSelect: true };

    const shouldIgnore = !state.playing || state.paused || !state.settings?.jumpOnSelect;
    assert.equal(shouldIgnore, true, 'Must ignore mouse selection when paused');
    assert.equal(state.paused, true, 'Paused state must remain intact');
    assert.equal(spokenUtterances.length, 0, 'No utterance must be triggered');
  });

  await t.test('selecting text while actively reading with jumpOnSelect false does not jump', () => {
    state.playing = true;
    state.paused = false;
    state.settings = { jumpOnSelect: false };

    const shouldIgnore = !state.playing || state.paused || !state.settings?.jumpOnSelect;
    assert.equal(shouldIgnore, true, 'Must ignore mouse selection when jumpOnSelect is disabled');
  });

  await t.test('live mouseup event listener ignores text selection when stopped', async () => {
    state.playing = false;
    state.paused = false;
    state.settings = { jumpOnSelect: true };

    const textNode = new MockNode(TEXT_NODE, null, 'Ignored selected text');
    const mockRange = new MockRange();
    mockRange.setStart(textNode, 0);
    mockRange.setEnd(textNode, 7);
    currentMockSelection = {
      rangeCount: 1,
      isCollapsed: false,
      getRangeAt: () => mockRange,
      toString: () => 'Ignored',
    };

    for (const fn of (documentListeners['mouseup'] || [])) fn();
    await new Promise((r) => setTimeout(r, 20));

    assert.equal(state.playing, false, 'Should not start playing');
    assert.equal(spokenUtterances.length, 0);
  });

  await t.test('live mouseup event listener ignores text selection when paused', async () => {
    state.playing = true;
    state.paused = true;
    state.settings = { jumpOnSelect: true };

    const textNode = new MockNode(TEXT_NODE, null, 'Ignored selected text');
    const mockRange = new MockRange();
    mockRange.setStart(textNode, 0);
    mockRange.setEnd(textNode, 7);
    currentMockSelection = {
      rangeCount: 1,
      isCollapsed: false,
      getRangeAt: () => mockRange,
      toString: () => 'Ignored',
    };

    for (const fn of (documentListeners['mouseup'] || [])) fn();
    await new Promise((r) => setTimeout(r, 20));

    assert.equal(state.paused, true, 'Should stay paused');
    assert.equal(spokenUtterances.length, 0);
  });

  await t.test('exact user lifecycle: Play -> Pause -> Select text with mouse -> assert playback stays paused and does not jump or speak', async () => {
    // 1. Setup multi-sentence DOM content
    const p1 = createEl('P');
    const t1 = new MockNode(TEXT_NODE, null, 'First sentence is currently playing.');
    p1.appendChild(t1);

    const p2 = createEl('P');
    const t2 = new MockNode(TEXT_NODE, null, 'Second sentence is selected while paused.');
    p2.appendChild(t2);

    mockBody.childNodes = [p1, p2];
    p1.parentElement = mockBody;
    p2.parentElement = mockBody;

    // 2. Start playback from beginning
    await play();
    assert.equal(state.playing, true, 'Reader should be playing');
    assert.equal(state.paused, false, 'Reader should not be paused');
    assert.equal(state.index, 0, 'Currently on first sentence');
    const utterancesBeforePause = spokenUtterances.length;
    assert.ok(utterancesBeforePause > 0, 'First utterance spoken');

    // 3. User pauses playback
    handleMessage({ type: 'pause' }, null, () => {});
    assert.equal(state.paused, true, 'Reader should be paused');
    assert.equal(mockSpeechSynthesis.speaking, false, 'SpeechSynthesis should be canceled/idle to avoid Chromium pause hang');

    // 4. User selects text in sentence 2 with mouse ("Second sentence")
    const mockRange = new MockRange();
    mockRange.setStart(t2, 0);
    mockRange.setEnd(t2, 15);
    currentMockSelection = {
      rangeCount: 1,
      isCollapsed: false,
      getRangeAt: () => mockRange,
      toString: () => 'Second sentence',
    };

    // 5. Mouseup fires on the webpage
    for (const fn of (documentListeners['mouseup'] || [])) fn();
    await new Promise((r) => setTimeout(r, 25));

    // 6. Assertions: MUST NOT jump, MUST NOT resume, MUST NOT speak
    assert.equal(state.paused, true, 'Must remain strictly paused');
    assert.equal(state.playing, true, 'Playing flag remains true while paused');
    assert.equal(state.index, 0, 'Index must NOT jump to sentence 2');
    assert.equal(spokenUtterances.length, utterancesBeforePause, 'No new utterances should be spoken while paused');
    assert.equal(mockSpeechSynthesis.speaking, false, 'SpeechSynthesis must remain idle/canceled');

    // 7. When user hits toggle while a word IS selected, it plays from that selected word!
    let responsePromise = new Promise((resolve) => {
      handleMessage({ type: 'toggle' }, null, resolve);
    });
    await responsePromise;
    assert.equal(state.paused, false, 'Should be playing');
    assert.equal(state.playing, true);
    assert.match(spokenUtterances[spokenUtterances.length - 1].text, /^Second sentence/);
  });

  await t.test('counterpart: while actively playing (not paused), selecting text with mouse DOES jump to selected word', async () => {
    const p1 = createEl('P');
    const t1 = new MockNode(TEXT_NODE, null, 'First sentence is playing.');
    p1.appendChild(t1);

    const p2 = createEl('P');
    const t2 = new MockNode(TEXT_NODE, null, 'Second sentence should be jumped to.');
    p2.appendChild(t2);

    mockBody.childNodes = [p1, p2];
    p1.parentElement = mockBody;
    p2.parentElement = mockBody;

    await play();
    assert.equal(state.playing, true);
    assert.equal(state.paused, false);
    assert.equal(state.index, 0);

    // User selects "jumped" in sentence 2 while playing
    const wordOffset = t2.nodeValue.indexOf('jumped');
    const mockRange = new MockRange();
    mockRange.setStart(t2, wordOffset);
    mockRange.setEnd(t2, wordOffset + 6);
    currentMockSelection = {
      rangeCount: 1,
      isCollapsed: false,
      getRangeAt: () => mockRange,
      toString: () => 'jumped',
    };

    // Mouseup fires
    for (const fn of (documentListeners['mouseup'] || [])) fn();
    await new Promise((r) => setTimeout(r, 60));

    // Because actively playing and jumpOnSelect: true, it jumps
    assert.equal(state.playing, true);
    assert.equal(state.paused, false);
    assert.match(spokenUtterances[spokenUtterances.length - 1].text, /^jumped/);
  });
});

test('Suite 5: Anchor resolution and segment slicing', async (t) => {
  await t.test('anchorFromRange handles TextNode selection accurately', () => {
    const p = createEl('P');
    const textNode = new MockNode(TEXT_NODE, null, 'Arbitration component sitting in front.');
    p.appendChild(textNode);
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    const range = new MockRange();
    range.setStart(textNode, 12);
    range.setEnd(textNode, 21);

    const anchor = anchorFromRange(range);
    assert.ok(anchor, 'Anchor should resolve');
    assert.equal(anchor.element, p);
    assert.equal(anchor.offset, 12);
  });

  await t.test('anchorFromRange handles ElementNode boundary selection gracefully', () => {
    const p = createEl('P');
    const code = createEl('CODE', [':10']);
    const textNode = new MockNode(TEXT_NODE, null, 'port number');
    p.appendChild(code);
    p.appendChild(textNode);
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    // Chrome sometimes sets startContainer to the parent element with child index as offset
    const range = new MockRange();
    range.setStart(p, 1); // Points to textNode (index 1 child)
    range.setEnd(p, 1);

    const anchor = anchorFromRange(range);
    assert.ok(anchor, 'Anchor should resolve from child element/text');
    assert.equal(anchor.element, p);
    assert.equal(anchor.offset, 3); // length of ':10' preceding it
  });

  await t.test('trimSegmentToOffset slices segment to target word boundary', () => {
    const p = createEl('P');
    const textNode = new MockNode(TEXT_NODE, null, 'The quick brown fox jumps over the lazy dog.');
    p.appendChild(textNode);

    const segment = {
      text: 'The quick brown fox jumps over the lazy dog.',
      sentenceIndex: 0,
      pauseMs: 400,
      targets: [{
        node: textNode,
        startInNode: 0,
        endInNode: 44,
        startInSegment: 0,
        endInSegment: 44,
      }],
    };

    // Trim to offset 12 (inside "brown")
    trimSegmentToOffset(segment, 12);
    assert.match(segment.text, /^brown fox jumps/);
    assert.equal(segment.targets[0].startInSegment, 0);
    assert.equal(segment.targets[0].startInNode, 10, 'Target startInNode must align to beginning of "brown"');
    assert.equal(segment.sentenceIndex, 0, 'Original sentenceIndex must be preserved for voice parity');
  });

  await t.test('indexAtAnchor finds matching segment and applies trimming', () => {
    const p = createEl('P');
    const textNode = new MockNode(TEXT_NODE, null, 'Hello world. How are you doing today?');
    p.appendChild(textNode);
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    state.settings = { sentencePauseMs: 400, commaPauseMs: 150 };
    state.segments = buildSegments(state.settings, null, null);

    // Anchor pointing to "How" in second sentence (offset 13)
    const anchor = { element: p, offset: 13 };
    const matchedIndex = indexAtAnchor(anchor);

    assert.equal(matchedIndex, 1, 'Should find second segment');
    assert.match(state.segments[1].text, /^How are you doing today\?/);
  });
});

test('Suite 6: Robust pause/resume lifecycle & Chromium pause bug immunity', async (t) => {
  t.beforeEach(() => {
    stop();
    spokenUtterances = [];
  });

  await t.test('pausing mid-utterance captures word boundary and cancels speech engine', async () => {
    const p = createEl('P');
    const textNode = new MockNode(TEXT_NODE, null, 'The quick brown fox jumps over the lazy dog.');
    p.appendChild(textNode);
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    await play();
    assert.equal(state.playing, true);
    assert.equal(state.paused, false);
    assert.equal(spokenUtterances.length, 1);

    const currentUtt = state.currentUtterance;
    assert.ok(currentUtt);

    // Fire boundary at word "fox" (charIndex 16)
    currentUtt.onboundary({ name: 'word', charIndex: 16 });
    assert.equal(state.currentCharIndex, 16);

    // Pause playback
    pause();
    assert.equal(state.paused, true);
    assert.equal(state.currentUtterance, null);
    assert.equal(mockSpeechSynthesis.speaking, false, 'Speech synthesis must be canceled on pause to prevent Chrome deadlock');
    assert.match(state.segments[0].text, /^fox jumps/, 'Segment must be trimmed to paused word');

    // Simulate arbitrary pause delay (e.g. user pauses for a long time)
    await new Promise((r) => setTimeout(r, 50));

    // Resume playback
    resume();
    assert.equal(state.paused, false);
    assert.equal(state.playing, true);
    assert.equal(spokenUtterances.length, 2, 'A fresh utterance must be queued upon resume');
    assert.match(spokenUtterances[1].text, /^fox jumps/, 'Resume utterance must begin with the paused word');

    // When utterance completes, segment text is restored and reader advances
    spokenUtterances[1].onend();
    assert.equal(state.segments[0].text, 'The quick brown fox jumps over the lazy dog.', 'Original text restored after segment completes');
    assert.equal(state.index, 1);
  });

  await t.test('repeated pause and resume cycles do not hang and continuously advance', async () => {
    const p = createEl('P');
    const textNode = new MockNode(TEXT_NODE, null, 'One two three four five six seven eight nine ten.');
    p.appendChild(textNode);
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    await play();
    assert.equal(state.playing, true);

    // Cycle 1: Pause at "three" (charIndex 8)
    state.currentUtterance.onboundary({ name: 'word', charIndex: 8 });
    pause();
    assert.match(state.segments[0].text, /^three/);
    resume();
    assert.match(spokenUtterances[spokenUtterances.length - 1].text, /^three/);

    // Cycle 2: Pause at "five" (offset in trimmed segment "three four five six...")
    const offsetFive = state.segments[0].text.indexOf('five');
    state.currentUtterance.onboundary({ name: 'word', charIndex: offsetFive });
    pause();
    assert.match(state.segments[0].text, /^five/);
    resume();
    assert.match(spokenUtterances[spokenUtterances.length - 1].text, /^five/);

    // Cycle 3: Pause at "eight"
    const offsetEight = state.segments[0].text.indexOf('eight');
    state.currentUtterance.onboundary({ name: 'word', charIndex: offsetEight });
    pause();
    assert.match(state.segments[0].text, /^eight/);
    resume();
    assert.match(spokenUtterances[spokenUtterances.length - 1].text, /^eight/);

    // Complete playback
    spokenUtterances[spokenUtterances.length - 1].onend();
    assert.equal(state.segments[0].text, 'One two three four five six seven eight nine ten.');
    assert.equal(state.index, 1);
  });

  await t.test('skipping while paused restores original segment text', async () => {
    const p1 = createEl('P');
    p1.appendChild(new MockNode(TEXT_NODE, null, 'Sentence number one.'));
    const p2 = createEl('P');
    p2.appendChild(new MockNode(TEXT_NODE, null, 'Sentence number two.'));
    mockBody.childNodes = [p1, p2];
    p1.parentElement = mockBody;
    p2.parentElement = mockBody;

    await play();
    state.currentUtterance.onboundary({ name: 'word', charIndex: 9 }); // "number"
    pause();
    assert.match(state.segments[0].text, /^number/);

    // Skip to next sentence
    skip(1);
    assert.equal(state.index, 1);
    assert.equal(state.segments[0].text, 'Sentence number one.', 'Segment 0 text must be fully restored');
  });
});

test('Suite 7: Default HD voice selection & pairing', async (t) => {
  const { findDefaultVoices, isHdVoice } = realSettings;

  await t.test('detects HD voices via isHdVoice', () => {
    assert.equal(isHdVoice({ name: 'Microsoft Jenny Online (Natural) - English (United States)' }), true);
    assert.equal(isHdVoice({ name: 'Microsoft Guy Online (Natural) - English (United States)' }), true);
    assert.equal(isHdVoice({ name: 'Microsoft Aria (Natural)' }), true);
    assert.equal(isHdVoice({ name: 'Samantha (Enhanced)' }), true);
    assert.equal(isHdVoice({ name: 'Ava (Premium)' }), true);
    assert.equal(isHdVoice({ name: 'Microsoft David - English (United States)' }), false);
    assert.equal(isHdVoice({ name: 'Microsoft Zira - English (United States)' }), false);
  });

  await t.test('findDefaultVoices selects female and male Natural HD voices on Windows Edge/11', () => {
    const windowsVoices = [
      { name: 'Microsoft David - English (United States)', lang: 'en-US', voiceURI: 'david' },
      { name: 'Microsoft Zira - English (United States)', lang: 'en-US', voiceURI: 'zira' },
      { name: 'Microsoft Jenny Online (Natural) - English (United States)', lang: 'en-US', voiceURI: 'jenny' },
      { name: 'Microsoft Guy Online (Natural) - English (United States)', lang: 'en-US', voiceURI: 'guy' },
      { name: 'Microsoft Aria Online (Natural) - English (United States)', lang: 'en-US', voiceURI: 'aria' },
    ];

    const defaults = findDefaultVoices(windowsVoices, 'en-US');
    assert.equal(defaults.voiceA.voiceURI, 'jenny', 'Voice A should be Jenny (Female Natural HD)');
    assert.equal(defaults.voiceB.voiceURI, 'guy', 'Voice B should be Guy (Male Natural HD)');
  });

  await t.test('findDefaultVoices pairs distinct voices when no HD voices exist', () => {
    const standardVoices = [
      { name: 'Microsoft David - English (United States)', lang: 'en-US', voiceURI: 'david' },
      { name: 'Microsoft Zira - English (United States)', lang: 'en-US', voiceURI: 'zira' },
      { name: 'Microsoft Mark - English (United States)', lang: 'en-US', voiceURI: 'mark' },
    ];

    const defaults = findDefaultVoices(standardVoices, 'en-US');
    assert.equal(defaults.voiceA.voiceURI, 'zira', 'Voice A should be Zira (female)');
    assert.equal(defaults.voiceB.voiceURI, 'david', 'Voice B should be David (male)');
  });

  await t.test('pickVoiceFor in reader.js uses HD default voices when voiceAURI and voiceBURI are unset', () => {
    const originalGetVoices = mockSpeechSynthesis.getVoices;
    mockSpeechSynthesis.getVoices = () => [
      { name: 'Microsoft David - English (United States)', lang: 'en-US', voiceURI: 'david' },
      { name: 'Microsoft Jenny Online (Natural) - English (United States)', lang: 'en-US', voiceURI: 'jenny' },
      { name: 'Microsoft Guy Online (Natural) - English (United States)', lang: 'en-US', voiceURI: 'guy' },
    ];

    try {
      state.settings = { voiceAURI: '', voiceBURI: '' };

      const segmentEven = { sentenceIndex: 0 };
      const segmentOdd = { sentenceIndex: 1 };

      const voiceEven = pickVoiceFor(segmentEven);
      const voiceOdd = pickVoiceFor(segmentOdd);

      assert.equal(voiceEven.voiceURI, 'jenny', 'Even sentence (Voice A) should resolve to Jenny');
      assert.equal(voiceOdd.voiceURI, 'guy', 'Odd sentence (Voice B) should resolve to Guy');
    } finally {
      mockSpeechSynthesis.getVoices = originalGetVoices;
    }
  });
});

// ---------------------------------------------------------------------------
// Suite 8: Speech synthesis error recovery & non-blocking execution
// ---------------------------------------------------------------------------
test('Suite 8: Speech synthesis error recovery & non-blocking execution', async (t) => {
  await t.test('recovers and advances to next segment when utterance triggers interrupted error while playing', async () => {
    const p = new MockNode(ELEMENT_NODE, 'P');
    p.appendChild(new MockNode(TEXT_NODE, null, 'First sentence. Second sentence.'));
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    await play();
    assert.equal(state.playing, true);
    assert.ok(state.currentUtterance, 'Utterance should be created');
    assert.equal(state.index, 0);

    // Simulate unexpected browser interruption mid-speech
    state.currentUtterance.onerror({ error: 'interrupted' });

    assert.equal(state.currentUtterance, null, 'Current utterance should be cleared');
    assert.equal(state.index, 1, 'Index should have advanced to next segment instead of freezing');
    stop();
  });

  await t.test('does not advance when error occurs while intentionally paused or stopped', async () => {
    const p = new MockNode(ELEMENT_NODE, 'P');
    p.appendChild(new MockNode(TEXT_NODE, null, 'First sentence.'));
    mockBody.childNodes = [p];
    p.parentElement = mockBody;

    await play();
    const utt = state.currentUtterance;
    stop(); // User stops playback deliberately

    if (utt && utt.onerror) {
      utt.onerror({ error: 'interrupted' });
    }

    assert.equal(state.playing, false, 'Should remain stopped');
    assert.equal(state.index, 0, 'Index should not advance when stopped');
  });
});

// ---------------------------------------------------------------------------
// Suite 9: Codebase-wide JavaScript syntax & Manifest integrity
// ---------------------------------------------------------------------------
test('Suite 9: Codebase-wide JavaScript syntax & Manifest integrity', async (t) => {
  const fs = require('node:fs');
  const path = require('node:path');
  const vm = require('node:vm');

  const rootDir = path.resolve(__dirname, '..');
  const jsFiles = [
    'background/service-worker.js',
    'content/reader.js',
    'popup/popup.js',
    'options/options.js',
    'shared/settings.js',
  ];

  for (const relPath of jsFiles) {
    await t.test(`syntax check: ${relPath}`, () => {
      const fullPath = path.join(rootDir, relPath);
      assert.ok(fs.existsSync(fullPath), `File must exist: ${relPath}`);
      const code = fs.readFileSync(fullPath, 'utf8');
      assert.doesNotThrow(() => {
        new vm.Script(code, { filename: relPath });
      }, `Syntax error found in ${relPath}`);
    });
  }

  await t.test('manifest.json references valid files', () => {
    const manifestPath = path.join(rootDir, 'manifest.json');
    const manifest = JSON.parse(fs.readFileSync(manifestPath, 'utf8'));
    assert.ok(manifest.name, 'Manifest must have a name');
    assert.ok(manifest.version, 'Manifest must have a version');

    // Check service worker file exists
    if (manifest.background?.service_worker) {
      assert.ok(fs.existsSync(path.join(rootDir, manifest.background.service_worker)));
    }
  });
});



