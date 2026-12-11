/**
 * GamalTankCalc — Authentication Backend
 * FILE: 02_Util.gs
 * Purpose: identifiers, clock, hashing, hashing-cost calibration, and validation.
 */

/** @const {number} PBKDF2 rounds used when a user row has no stored iteration count. */
var DEFAULT_PBKDF2_ITERATIONS = 15000;

/** @const {number} Lower guard so a tampered row cannot weaken the hash. */
var MIN_PBKDF2_ITERATIONS = 1000;

/** @const {string} Device ids must look like the client's DEV-<uuid>. */
var DEVICE_ID_PATTERN = /^DEV-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;

/** @const {number} Upper bound on any string the client may send. */
var MAX_FIELD_LENGTH = 320;

/**
 * @return {number} current epoch milliseconds
 */
function nowMs() {
  return new Date().getTime();
}

/**
 * @param {number=} ms epoch millis, defaults to now
 * @return {string} ISO-8601 UTC timestamp
 */
function toIso(ms) {
  var d = ms === undefined || ms === null ? new Date() : new Date(ms);
  return d.toISOString();
}

/**
 * @param {string|number|Date} value
 * @return {number} epoch millis, or 0 when unparseable
 */
function parseTime(value) {
  if (value === null || value === undefined || value === '') {
    return 0;
  }
  if (value instanceof Date) {
    return value.getTime();
  }
  if (typeof value === 'number') {
    return value;
  }
  var parsed = new Date(String(value)).getTime();
  return isNaN(parsed) ? 0 : parsed;
}

/**
 * Cryptographically random UUID v4.
 * @return {string}
 */
function newUuid() {
  var bytes = randomBytes(16);
  // RFC 4122 version 4 layout.
  bytes[6] = (bytes[6] & 0x0f) | 0x40;
  bytes[8] = (bytes[8] & 0x3f) | 0x80;
  var hex = bytesToHex(bytes);
  return hex.substring(0, 8) + '-' + hex.substring(8, 12) + '-' +
    hex.substring(12, 16) + '-' + hex.substring(16, 20) + '-' + hex.substring(20, 32);
}

/**
 * @return {string} a prefixed session id, never the token itself
 */
function newSessionId() {
  return 'sess_' + newUuid();
}

/**
 * @return {string} an opaque audit event id
 */
function newEventId() {
  return 'evt_' + newUuid();
}

/**
 * @return {string} a per-request correlation id
 */
function newRequestId() {
  return 'req_' + newUuid().substring(0, 13);
}

/**
 * Generates n cryptographically random bytes.
 *
 * Apps Script has NO global `crypto`. `crypto.getRandomValues` is a browser and
 * Node API and throws ReferenceError in the V8 runtime; an earlier version of
 * this function called it, and worked only because the Node test harness shares
 * the global scope with `vm.runInThisContext`, so Node's own `crypto` was
 * visible to it. That made SETUP_install fail on the very first real run.
 *
 * Utilities.getUuid() is the platform's CSPRNG and a v4 UUID carries 122 random
 * bits. Four UUIDs donate 60 random hex digits once the fixed version/variant
 * nibbles are dropped — 240 bits, well above the 128 bits the strongest caller
 * needs (TOKEN_PEPPER is 48 bytes).
 *
 * @param {number} n
 * @return {Array<number>} unsigned bytes, length n
 */
function randomBytes(n) {
  var count = parseInt(n, 10);
  if (isNaN(count) || count < 0) {
    throw new BackendError(ERROR_CODES.SERVER_ERROR, 'Invalid random byte count.');
  }

  var getUuid = (typeof Utilities !== 'undefined' && Utilities && Utilities.getUuid)
    ? Utilities.getUuid
    : null;
  if (!getUuid) {
    throw new BackendError(
      ERROR_CODES.SERVER_ERROR,
      'Secure randomness unavailable: Utilities.getUuid is missing.'
    );
  }

  var hex = '';
  var guard = 0;
  while (hex.length < count * 2) {
    if (guard++ > 64) {
      // Unreachable unless getUuid stops returning v4 UUIDs, but never spin forever.
      throw new BackendError(
        ERROR_CODES.SERVER_ERROR,
        'Secure randomness unavailable: UUID shape changed.'
      );
    }
    var uuid = String(getUuid()).replace(/-/g, '');
    if (uuid.length !== 32) {
      continue;
    }
    // Remove the two fixed nibbles (version '4' and the variant constraint) so
    // no constant bytes enter the output.
    hex += uuid.substring(0, 12) + uuid.substring(13, 16) + uuid.substring(17);
  }

  var bytes = [];
  for (var b = 0; b < count; b++) {
    bytes.push(parseInt(hex.substring(b * 2, b * 2 + 2), 16));
  }
  return bytes;
}

/**
 * @param {Array<number>} bytes
 * @return {string} lowercase hex
 */
function bytesToHex(bytes) {
  var out = '';
  for (var i = 0; i < bytes.length; i++) {
    var b = bytes[i] & 0xff;
    out += (b < 16 ? '0' : '') + b.toString(16);
  }
  return out;
}

/**
 * @param {string} hex
 * @return {Array<number>}
 */
function hexToBytes(hex) {
  var out = [];
  for (var i = 0; i + 1 < hex.length; i += 2) {
    out.push(parseInt(hex.substring(i, i + 2), 16));
  }
  return out;
}

/**
 * Constant-time-ish string comparison. Apps Script gives no true constant-time
 * primitive, so this at least avoids early-exit on the first differing byte.
 * @param {string} a
 * @param {string} b
 * @return {boolean}
 */
function safeEquals(a, b) {
  var sa = String(a == null ? '' : a);
  var sb = String(b == null ? '' : b);
  if (sa.length !== sb.length) {
    return false;
  }
  var diff = 0;
  for (var i = 0; i < sa.length; i++) {
    diff |= sa.charCodeAt(i) ^ sb.charCodeAt(i);
  }
  return diff === 0;
}

/**
 * Deterministic hash used for correlation values that must not be reversible
 * (IP address, user agent). Salted with the token pepper so the values cannot
 * be dictionary-matched against a known address list.
 * @param {string} value
 * @return {string}
 */
function hashCorrelator(value) {
  var v = String(value == null ? '' : value).trim();
  if (!v) {
    return '';
  }
  var pepper = getScriptProperty('TOKEN_PEPPER', '');
  var digest = Utilities.computeDigest(
    Utilities.DigestAlgorithm.SHA_256,
    pepper + '|' + v,
    Utilities.Charset.UTF_8
  );
  return bytesToHex(digestToBytes(digest)).substring(0, 32);
}

/**
 * Apps Script returns signed byte arrays; normalise to 0..255.
 * @param {Array<number>} digest
 * @return {Array<number>}
 */
function digestToBytes(digest) {
  var out = [];
  for (var i = 0; i < digest.length; i++) {
    var b = digest[i];
    out.push(b < 0 ? b + 256 : b);
  }
  return out;
}

/**
 * HMAC-SHA256 of a value under the token pepper.
 * @param {string} value
 * @param {string} pepper
 * @return {string} hex
 */
function hmacHex(value, pepper) {
  var mac = Utilities.computeHmacSha256Signature(
    String(value),
    String(pepper),
    Utilities.Charset.UTF_8
  );
  return bytesToHex(digestToBytes(mac));
}

/**
 * Hashes a bearer token for storage. Tokens are 256-bit random, so a fast keyed
 * hash is correct here: password-stretching is pointless against that much
 * entropy, and a slow hash would make every verify_session expensive.
 * @param {string} token
 * @return {string} hex digest
 */
function hashToken(token) {
  var pepper = requireTokenPepper();
  return hmacHex(String(token), pepper);
}

/**
 * Computes the storage hash for a password.
 * @param {string} password plaintext, never stored
 * @param {string} saltHex
 * @param {number} iterations
 * @return {string} hex digest
 */
function hashPassword(password, saltHex, iterations) {
  var rounds = Math.max(MIN_PBKDF2_ITERATIONS, parseInt(iterations, 10) || DEFAULT_PBKDF2_ITERATIONS);
  var derived = Utilities.computeDigest(
    Utilities.DigestAlgorithm.SHA_256,
    String(password) + ':' + String(saltHex),
    Utilities.Charset.UTF_8
  );
  var acc = digestToBytes(derived);
  // Iterated SHA-256. Apps Script exposes no PBKDF2 primitive; this construct
  // is the standard workaround. Iteration count is stored per user so it can be
  // raised later without invalidating existing rows.
  for (var i = 0; i < rounds; i++) {
    acc = digestToBytes(Utilities.computeDigest(
      Utilities.DigestAlgorithm.SHA_256,
      String(saltHex) + ':' + bytesToHex(acc) + ':' + i,
      Utilities.Charset.UTF_8
    ));
  }
  return bytesToHex(acc);
}

/**
 * Verifies a password against the stored hash.
 * @param {string} password
 * @param {string} saltHex
 * @param {number} iterations
 * @param {string} expectedHex
 * @return {boolean}
 */
function verifyPassword(password, saltHex, iterations, expectedHex) {
  if (!expectedHex) {
    return false;
  }
  var computed = hashPassword(password, saltHex, iterations);
  return safeEquals(computed, expectedHex);
}

/**
 * @return {string} 32 bytes of hex salt
 */
function newSaltHex() {
  return bytesToHex(randomBytes(32));
}

/**
 * @return {string} a fresh opaque bearer token
 */
function newToken() {
  return TOKEN_PREFIX + bytesToHex(randomBytes(TOKEN_BYTES));
}

/**
 * @param {*} value
 * @return {string} trimmed string, '' for null/undefined
 */
function asString(value) {
  if (value === null || value === undefined) {
    return '';
  }
  return String(value).trim();
}

/**
 * @param {*} value
 * @param {number} fallback
 * @return {number}
 */
function asInt(value, fallback) {
  var n = parseInt(value, 10);
  return isNaN(n) ? fallback : n;
}

/**
 * Normalises a username for lookup. Case-insensitive, trimmed.
 * The stored value keeps its original casing for display.
 * @param {string} username
 * @return {string}
 */
function normaliseUsername(username) {
  return asString(username).toLowerCase();
}

/**
 * @param {string} deviceId
 * @return {boolean} whether the id matches the client's DEV-<uuid> format
 */
function isValidDeviceId(deviceId) {
  return DEVICE_ID_PATTERN.test(asString(deviceId));
}

/**
 * Rejects absurd inputs before they reach hashing or sheet writes.
 * @param {string} value
 * @param {string} field
 * @param {boolean=} allowEmpty
 */
function assertReasonableString(value, field, allowEmpty) {
  var s = asString(value);
  if (!allowEmpty && !s) {
    throw new BackendError(ERROR_CODES.UNAUTHORIZED, field + ' is required.');
  }
  if (s.length > MAX_FIELD_LENGTH) {
    throw new BackendError(ERROR_CODES.UNAUTHORIZED, field + ' is too long.');
  }
  return s;
}

/**
 * @param {number} startMs
 * @param {number} floorMs how long the response should take at minimum
 */
function padResponseTime(startMs, floorMs) {
  var elapsed = nowMs() - startMs;
  var remaining = floorMs - elapsed;
  if (remaining > 0) {
    Utilities.sleep(remaining);
  }
}
