/**
 * CLIENT–SERVER CONTRACT CONFORMANCE
 *
 * The Android client (AuthResponseParser.kt) is deliberately strict: it rejects
 * `ok` that is not a JSON boolean, clamps expires_in to (0, 400 days], requires
 * a positive max_devices, and rejects any device_id that differs from the local
 * install id. A backend that "works" but violates one of those rules would make
 * every login fail on the device with MALFORMED_RESPONSE.
 *
 * This suite re-implements those client rules directly from the client source
 * and asserts the real backend output passes them.
 */

const { loadBackend, callApi } = require('./harness');

let pass = 0;
let fail = 0;
const failures = [];

function check(name, fn) {
  try {
    fn();
    pass++;
    console.log(`  \u2713 ${name}`);
  } catch (err) {
    fail++;
    failures.push({ name, err });
    console.log(`  \u2717 ${name}`);
    console.log(`      ${err.message}`);
  }
}
function assert(cond, msg) { if (!cond) throw new Error(msg); }
function section(t) { console.log(`\n${t}`); }

const env = loadBackend();

// Functions called below live in the ISOLATED backend context, never in Node's
// global scope, so tests see exactly what Apps Script would expose.
const ctx = global.__gtcContext;
ctx.SETUP_install();

const DEVICE = 'DEV-aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee';
ctx.ADMIN_createUser({ username: 'contract', password: 'a-long-enough-password' });
const loginRes = callApi({
  action: 'login', username: 'contract', password: 'a-long-enough-password', device_id: DEVICE
});

// ---------------------------------------------------------------------------
// The client's rules, transcribed from core/auth/.../AuthResponseParser.kt
// ---------------------------------------------------------------------------

const MAX_EXPIRES_IN_SECONDS = 400 * 24 * 60 * 60; // 34560000

/**
 * Mirrors AuthResponseParser.parseAuthenticated.
 * @returns {{ok:true, session:Object}|{ok:false, code:string, why:string}}
 */
function clientParseAuthenticated(raw, expectedDeviceId) {
  if (typeof raw.ok !== 'boolean') {
    return { ok: false, code: 'MALFORMED_RESPONSE', why: '`ok` is not a JSON boolean' };
  }
  if (raw.ok !== true) {
    return { ok: false, code: raw.code || 'UNKNOWN', why: 'ok:false' };
  }
  const s = raw.session;
  if (!s || typeof s !== 'object') {
    return { ok: false, code: 'MALFORMED_RESPONSE', why: 'missing session object' };
  }
  for (const field of ['token', 'user_id', 'username', 'device_id']) {
    if (typeof s[field] !== 'string' || s[field].trim() === '') {
      return { ok: false, code: 'MALFORMED_RESPONSE', why: `${field} missing or blank` };
    }
  }
  if (!Number.isInteger(s.expires_in) || s.expires_in <= 0 || s.expires_in > MAX_EXPIRES_IN_SECONDS) {
    return {
      ok: false, code: 'MALFORMED_RESPONSE',
      why: `expires_in out of range: ${s.expires_in}`
    };
  }
  if (s.max_devices !== undefined && s.max_devices !== null) {
    if (!Number.isInteger(s.max_devices) || s.max_devices <= 0) {
      return { ok: false, code: 'MALFORMED_RESPONSE', why: `max_devices invalid: ${s.max_devices}` };
    }
  }
  if (expectedDeviceId && s.device_id !== expectedDeviceId) {
    return { ok: false, code: 'LOCAL_DEVICE_MISMATCH', why: 'device_id mismatch' };
  }
  return { ok: true, session: s };
}

/** Mirrors parseVerifyResponse: accepts bare {ok:true} OR a full envelope. */
function clientParseVerify(raw, expectedDeviceId) {
  if (typeof raw.ok !== 'boolean') {
    return { ok: false, code: 'MALFORMED_RESPONSE' };
  }
  if (raw.ok === true) {
    if (!raw.session) return { ok: true, session: null };
    return clientParseAuthenticated(raw, expectedDeviceId);
  }
  return { ok: false, code: raw.code || 'UNKNOWN' };
}

/** Mirrors parseLogoutResponse. */
function clientParseLogout(raw) {
  if (typeof raw.ok !== 'boolean') return { ok: false, code: 'MALFORMED_RESPONSE' };
  if (raw.ok === true) return { ok: true };
  return { ok: false, code: raw.code || 'UNKNOWN' };
}

// ---------------------------------------------------------------------------
section('CLIENT PARSER ACCEPTS REAL BACKEND OUTPUT');

check('login response parses under the client\'s strict rules', () => {
  const parsed = clientParseAuthenticated(loginRes, DEVICE);
  assert(parsed.ok, `client would reject login: ${parsed.code} — ${parsed.why}`);
});

check('ok is a real boolean, not a string', () => {
  assert(typeof loginRes.ok === 'boolean', `ok was ${typeof loginRes.ok}`);
  assert(loginRes.ok === true, 'ok was not true');
});

check('expires_in is an integer within the client\'s clamp', () => {
  assert(Number.isInteger(loginRes.session.expires_in), 'expires_in is not an integer');
  assert(loginRes.session.expires_in > 0, 'expires_in <= 0');
  assert(loginRes.session.expires_in <= MAX_EXPIRES_IN_SECONDS, 'expires_in exceeds 400 days');
});

check('max_devices is a positive integer', () => {
  assert(Number.isInteger(loginRes.session.max_devices), 'max_devices is not an integer');
  assert(loginRes.session.max_devices > 0, 'max_devices <= 0');
});

check('device_id echoes the install id exactly', () => {
  assert(loginRes.session.device_id === DEVICE, 'device_id was altered in transit');
});

check('no field the client requires is null or absent', () => {
  for (const f of ['token', 'expires_in', 'user_id', 'username', 'device_id', 'max_devices']) {
    assert(loginRes.session[f] !== undefined && loginRes.session[f] !== null, `${f} is null`);
  }
});

check('verify_session output parses under the client\'s rules', () => {
  const verify = callApi({
    action: 'verify_session', token: loginRes.session.token, device_id: DEVICE
  });
  const parsed = clientParseVerify(verify, DEVICE);
  assert(parsed.ok, `client would reject verify: ${parsed.code}`);
});

check('logout output parses under the client\'s rules', () => {
  const acct = { username: 'contract2' };
  ctx.ADMIN_createUser({ username: 'contract2', password: 'a-long-enough-password' });
  const d2 = 'DEV-11111111-2222-4333-8444-555555555555';
  const l = callApi({ action: 'login', username: 'contract2', password: 'a-long-enough-password', device_id: d2 });
  const out = callApi({ action: 'logout', token: l.session.token, username: 'contract2', device_id: d2 });
  const parsed = clientParseLogout(out);
  assert(parsed.ok, `client would reject logout: ${parsed.code}`);
});

// ---------------------------------------------------------------------------
section('CLIENT ERROR-CODES MAP TO REAL BACKEND FAILURES');

const CODE_CASES = [
  {
    name: 'INVALID_CREDENTIALS',
    run: () => callApi({
      action: 'login', username: 'contract', password: 'wrong-pass', device_id: DEVICE
    })
  },
  {
    name: 'DEVICE_LIMIT_REACHED',
    run: () => callApi({
      action: 'login', username: 'contract', password: 'a-long-enough-password',
      device_id: 'DEV-22222222-2222-4333-8444-555555555555'
    })
  },
  {
    name: 'SESSION_EXPIRED',
    run: () => {
      ctx.ADMIN_createUser({ username: 'contract3', password: 'a-long-enough-password' });
      const d = 'DEV-33333333-2222-4333-8444-555555555555';
      const l = callApi({ action: 'login', username: 'contract3', password: 'a-long-enough-password', device_id: d });
      callApi({ action: 'logout', token: l.session.token, username: 'contract3', device_id: d });
      return callApi({ action: 'verify_session', token: l.session.token, device_id: d });
    }
  },
  {
    name: 'DEVICE_MISMATCH',
    run: () => callApi({
      action: 'verify_session', token: loginRes.session.token,
      device_id: 'DEV-44444444-2222-4333-8444-555555555555'
    })
  },
  {
    name: 'UNAUTHORIZED',
    run: () => callApi({
      action: 'verify_session', token: 'gtc_' + '0'.repeat(64),
      device_id: 'DEV-55555555-2222-4333-8444-555555555555'
    })
  },
  {
    name: 'ACCESS_REVOKED',
    run: () => {
      ctx.ADMIN_createUser({ username: 'contract4', password: 'a-long-enough-password' });
      const d = 'DEV-66666666-2222-4333-8444-555555555555';
      callApi({ action: 'login', username: 'contract4', password: 'a-long-enough-password', device_id: d });
      ctx.ADMIN_revokeDevice(d);
      return callApi({
        action: 'login', username: 'contract4', password: 'a-long-enough-password', device_id: d
      });
    }
  }
];

for (const c of CODE_CASES) {
  check(`${c.name} is produced by the backend and is a code the client knows`, () => {
    const res = c.run();
    assert(res.ok === false, 'expected a failure envelope');
    assert(typeof res.code === 'string', 'code missing');
    assert(res.code === c.name, `expected ${c.name}, got ${res.code}`);
    // The client's AuthErrorCode enum maps every one of these to distinct copy.
    const known = [
      'INVALID_CREDENTIALS', 'ACCOUNT_DISABLED', 'DEVICE_LIMIT_REACHED', 'SESSION_EXPIRED',
      'DEVICE_MISMATCH', 'ACCESS_REVOKED', 'UNAUTHORIZED', 'NETWORK_ERROR', 'SERVER_ERROR'
    ];
    assert(known.indexOf(res.code) >= 0, `client has no mapping for ${res.code}`);
  });
}

// ---------------------------------------------------------------------------
section('REQUEST SHAPE MATCHES THE CLIENT DTOs');

check('login request built exactly as the client sends it is accepted', () => {
  // Mirrors LoginRequest serialisation, including `action` (which the client
  // must emit because of encodeDefaults=true).
  const body = JSON.stringify({
    action: 'login',
    username: 'contract',
    password: 'a-long-enough-password',
    device_id: DEVICE
  });
  const res = callApi(body);
  assert(res.ok === true, `client-shaped login body was rejected: ${res.code}`);
});

check('a request missing `action` is refused (guards the encodeDefaults bug)', () => {
  // If the client ever regresses to omitting `action`, this is what happens.
  const res = callApi({
    username: 'contract', password: 'a-long-enough-password', device_id: DEVICE
  });
  assert(res.ok === false, 'actionless request was accepted');
});

check('verify request built exactly as the client sends it is accepted', () => {
  const body = JSON.stringify({
    action: 'verify_session',
    token: loginRes.session.token,
    device_id: DEVICE
  });
  const res = callApi(body);
  const parsed = clientParseVerify(res, DEVICE);
  assert(parsed.ok, `client-shaped verify body rejected: ${res.code}`);
});

// ---------------------------------------------------------------------------
console.log(`\n${'='.repeat(58)}`);
console.log(`  ${pass} passed, ${fail} failed`);
console.log('='.repeat(58));
if (fail > 0) {
  for (const f of failures) console.log(`\n  ${f.name}\n  ${f.err.message}`);
  process.exit(1);
}
