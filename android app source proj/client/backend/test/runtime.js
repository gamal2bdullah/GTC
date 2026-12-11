/**
 * Apps Script runtime emulation for local testing.
 *
 * This is NOT a mock of the backend logic — it is a mock of the *platform*
 * (SpreadsheetApp, Utilities, LockService, ContentService, PropertiesService).
 * Every line of backend logic in src/*.gs runs unmodified, so a bug in login,
 * hashing, device accounting or parsing shows up here.
 *
 * HARD RULE: the harness runs sources with vm.runInThisContext, which SHARES
 * Node's global object. Anything the backend reaches for that Node happens to
 * provide (crypto, Buffer, process, require, setTimeout) therefore appears to
 * work here and fails in Apps Script. `crypto` did exactly that once. Anything
 * the backend is allowed to see must be defined in installRuntime() below, and
 * test/backend.test.js asserts that the forbidden globals are unreachable.
 *
 * Fidelity notes:
 *  - Utilities.computeDigest returns SIGNED bytes (-128..127), exactly like the
 *    real runtime, so digestToBytes() is exercised rather than bypassed.
 *  - Sheet.appendRow / deleteRow shift row numbers like the real thing.
 *  - LockService is single-threaded here; the lock's job in production is
 *    serialisation, which a single-threaded harness gets for free.
 */

const crypto = require('crypto');
const vm = require('vm');

/** Captured once, before anything can replace global.console. */
let REAL_CONSOLE = null;

class FakeRange {
  constructor(sheet, row, col, numRows, numCols) {
    this.sheet = sheet;
    this.row = row;
    this.col = col;
    this.numRows = numRows;
    this.numCols = numCols;
  }
  getValues() {
    const out = [];
    for (let r = 0; r < this.numRows; r++) {
      const rowValues = [];
      for (let c = 0; c < this.numCols; c++) {
        rowValues.push(this.sheet._get(this.row + r, this.col + c));
      }
      out.push(rowValues);
    }
    return out;
  }
  setValues(matrix) {
    if (matrix.length !== this.numRows) {
      throw new Error(
        `setValues row count mismatch: range ${this.numRows} vs data ${matrix.length}`
      );
    }
    for (let r = 0; r < matrix.length; r++) {
      if (matrix[r].length !== this.numCols) {
        throw new Error(
          `setValues column mismatch at row ${r}: range ${this.numCols} vs data ${matrix[r].length}`
        );
      }
      for (let c = 0; c < this.numCols; c++) {
        this.sheet._set(this.row + r, this.col + c, matrix[r][c]);
      }
    }
    return this;
  }
  setValue(v) {
    this.sheet._set(this.row, this.col, v);
    return this;
  }
  getValue() {
    return this.sheet._get(this.row, this.col);
  }
  setFontWeight() { return this; }
  setBackground() { return this; }
  setFontColor() { return this; }
  setFontSize() { return this; }
  setWrapStrategy() { return this; }
  merge() { return this; }
}

class FakeSheet {
  constructor(name) {
    this.name = name;
    this.cells = new Map(); // "r,c" -> value (1-based)
    this.frozenRows = 0;
  }
  getName() { return this.name; }
  _get(r, c) {
    const v = this.cells.get(`${r},${c}`);
    return v === undefined ? '' : v;
  }
  _set(r, c, v) {
    if (v === undefined || v === null) {
      this.cells.set(`${r},${c}`, '');
    } else {
      this.cells.set(`${r},${c}`, v);
    }
  }
  getLastRow() {
    let max = 0;
    for (const key of this.cells.keys()) {
      const [r] = key.split(',').map(Number);
      if (r > max) max = r;
    }
    return max;
  }
  getLastColumn() {
    let max = 0;
    for (const key of this.cells.keys()) {
      const [, c] = key.split(',').map(Number);
      if (c > max) max = c;
    }
    return max;
  }
  getRange(row, col, numRows, numCols) {
    return new FakeRange(this, row, col, numRows || 1, numCols || 1);
  }
  getDataRange() {
    return new FakeRange(this, 1, 1, Math.max(1, this.getLastRow()), Math.max(1, this.getLastColumn()));
  }
  appendRow(values) {
    const target = Math.max(1, this.getLastRow()) + 1;
    for (let c = 0; c < values.length; c++) {
      this._set(target, c + 1, values[c]);
    }
  }
  deleteRow(rowNumber) {
    const shiftUp = (startR) => {
      const next = new Map();
      for (const [key, value] of this.cells.entries()) {
        const [r, c] = key.split(',').map(Number);
        if (r === startR) continue;
        const newR = r > startR ? r - 1 : r;
        next.set(`${newR},${c}`, value);
      }
      this.cells = next;
    };
    shiftUp(rowNumber);
  }
  clear() { this.cells = new Map(); }
  setFrozenRows(n) { this.frozenRows = n; }
  setColumnWidth() { return this; }
  setColumnWidths() { return this; }
  setTabColor() { return this; }
}

class FakeSpreadsheet {
  constructor() {
    this.sheets = new Map();
  }
  getSheetByName(name) {
    return this.sheets.get(name) || null;
  }
  insertSheet(name) {
    const s = new FakeSheet(name);
    this.sheets.set(name, s);
    return s;
  }
  getSheets() { return Array.from(this.sheets.values()); }
  deleteSheet(sheet) { this.sheets.delete(sheet.getName()); }
  getSheetId() { return 0; }
}

function toSignedBytes(buffer) {
  const out = [];
  for (let i = 0; i < buffer.length; i++) {
    const b = buffer[i];
    out.push(b > 127 ? b - 256 : b);
  }
  return out;
}

function installRuntime() {
  const spreadsheet = new FakeSpreadsheet();
  const scriptProps = new Map();
  const log = [];

  global.SpreadsheetApp = {
    getActiveSpreadsheet: () => spreadsheet,
    WrapStrategy: { WRAP: 'WRAP', OVERFLOW_CELL: 'OVERFLOW_CELL' },
    flush: () => {}
  };

  global.Utilities = {
    DigestAlgorithm: { SHA_256: 'SHA_256' },
    Charset: { UTF_8: 'UTF_8' },
    /**
     * v4 UUID from the real CSPRNG. The backend's randomBytes() is built on this
     * and ONLY on this: Apps Script exposes no `crypto` global, and an earlier
     * backend version called crypto.getRandomValues — which passed here purely
     * because the harness shares Node's global scope, and then failed on the
     * first real deployment.
     */
    getUuid: () => crypto.randomUUID(),
    computeDigest: (algorithm, value, charset) => {
      const buf = crypto.createHash('sha256').update(String(value), 'utf8').digest();
      return toSignedBytes(buf);
    },
    computeHmacSha256Signature: (value, key) => {
      const buf = crypto.createHmac('sha256', String(key)).update(String(value), 'utf8').digest();
      return toSignedBytes(buf);
    },
    sleep: () => {} // timing padding is exercised separately
  };

  global.PropertiesService = {
    getScriptProperties: () => ({
      getProperty: (k) => (scriptProps.has(k) ? scriptProps.get(k) : null),
      setProperty: (k, v) => { scriptProps.set(k, v); },
      deleteProperty: (k) => { scriptProps.delete(k); }
    })
  };

  global.LockService = {
    getScriptLock: () => ({
      tryLock: () => true,
      releaseLock: () => {},
      waitLock: () => {}
    })
  };

  global.ContentService = {
    MimeType: { JSON: 'JSON' },
    createTextOutput: (text) => ({
      _text: text,
      getContent: () => text,
      setMimeType() { return this; },
      setContentType() { return this; },
      setHeader() { return this; }
    })
  };

  // Logger is a real Apps Script service. It was missing from this emulation,
  // which meant any code using it crashed only in tests — the mirror image of
  // the crypto bug. Log lines are appended to env.log with the rest.
  global.Logger = {
    log: (message) => { log.push('[Logger] ' + String(message)); },
    getLog: () => log.join('\n')
  };

  global.ScriptApp = {
    getProjectTriggers: () => [],
    newTrigger: () => ({
      timeBased: () => ({ everyDays: () => ({ atHour: () => ({ create: () => {} }) }) })
    }),
    deleteTrigger: () => {}
  };

  // Capture backend logging WITHOUT clobbering the test runner's console.
  //
  // The real console must be captured ONCE, at module load, or a second call to
  // installRuntime() would capture the capture object and every later log line
  // would vanish into the array. That is exactly what happened when the harness
  // started building an isolated context per suite.
  if (!REAL_CONSOLE) {
    REAL_CONSOLE = global.console;
  }
  const realConsole = REAL_CONSOLE;
  global.console = {
    log: (...a) => log.push(a.join(' ')),
    error: (...a) => log.push(a.join(' ')),
    warn: (...a) => log.push(a.join(' '))
  };

  return { spreadsheet, scriptProps, log, realConsole };
}

/**
 * Builds the context the backend sources execute in.
 *
 * Only what Apps Script genuinely exposes is present. Everything Node would
 * hand over for free — crypto, Buffer, process, require, setTimeout, fs — is
 * deliberately ABSENT, so code that leans on it fails HERE instead of on a
 * deployed Web App. This is the structural defence against the class of bug
 * that shipped crypto.getRandomValues().
 *
 * @param {Object} env value returned by installRuntime()
 * @return {Object} a vm context object
 */
function buildIsolatedContext(env) {
  const sandbox = {
    // Apps Script platform services
    SpreadsheetApp: global.SpreadsheetApp,
    Utilities: global.Utilities,
    PropertiesService: global.PropertiesService,
    LockService: global.LockService,
    ContentService: global.ContentService,
    ScriptApp: global.ScriptApp,
    Logger: global.Logger,

    // Language built-ins the V8 runtime does provide
    console: global.console,
    JSON,
    Math,
    Date,
    Array,
    Object,
    String,
    Number,
    Boolean,
    RegExp,
    Error,
    TypeError,
    RangeError: typeof RangeError !== 'undefined' ? RangeError : Error,
    isNaN,
    parseInt,
    parseFloat,
    encodeURIComponent,
    decodeURIComponent,
    Uint8Array,
    Map,
    Set,
    Promise,
    Symbol,
    Intl
  };

  const context = vm.createContext(sandbox);
  // Make the context reachable for callApi/callBackend without polluting tests.
  global.__gtcContext = context;
  return context;
}

module.exports = { installRuntime, buildIsolatedContext, FakeSheet, FakeSpreadsheet };
