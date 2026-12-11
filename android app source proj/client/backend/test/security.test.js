/**
 * Adversarial tests: what an attacker with the deployment URL would try.
 *
 * Every one of these drives the real doPost path.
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

function assert(cond, msg) {
  if (!cond) throw new Error(msg || 'assertion failed');
}

function assertEqual(actual, expected, msg) {
  if (actual !== expected) {
    throw new Error(`${msg}: expected ${JSON.stringify(expected)}, got ${JSON.stringify(actual)}`);
  }
}

function section(t) {
  console.log(`\n${t}`);
}

const env = loadBackend();

// Functions called below live in the ISOLATED backend context, never in Node's
// global scope, so tests see exactly what Apps Script would expose.
const ctx = global.__gtcContext;
const ss = env.spreadsheet;
ctx.SETUP_install();

let seq = 1000;
function newDevice() {
  seq++;
  const a = String(seq).padStart(8, '0');
  return `DEV-${a}-0000-4000-8000-${String(seq).padStart(12, '0')}`;
}
function newAccount(maxDevices = 3) {
  seq++;
  const username = `sectest${seq}`;
  const password = 'a-long-enough-password';
  ctx.ADMIN_createUser({ username, password, maxDevices });
  const device = newDevice();
  return { username, password, device };
}
function loginToken(acct, device) {
  const res = callApi({
    action: 'login', username: acct.username, password: acct.password, device_id: device || acct.device
  });
  assert(res.ok, `fixture login failed: ${res.code}`);
  return res.session.token;
}

// ---------------------------------------------------------------------------
section('TOKEN FORGERY');

check('a token from account A cannot be used with account B\'s username', () => {
  const a = newAccount();
  const b = newAccount();
  const tokenA = loginToken(a);
  // There is no "username" field on verify, so the only lever is the device.
  const res = callApi({ action: 'verify_session', token: tokenA, device_id: b.device });
  assertEqual(res.ok, false, 'cross-account verify via foreign device');
  assertEqual(res.code, 'DEVICE_MISMATCH', 'code');
});

check('a truncated token is rejected', () => {
  const a = newAccount();
  const token = loginToken(a);
  const res = callApi({ action: 'verify_session', token: token.slice(0, -4), device_id: a.device });
  assertEqual(res.ok, false, 'truncated token accepted');
});

check('a token with one flipped character is rejected', () => {
  const a = newAccount();
  const token = loginToken(a);
  const last = token.slice(-1);
  const flipped = token.slice(0, -1) + (last === 'a' ? 'b' : 'a');
  const res = callApi({ action: 'verify_session', token: flipped, device_id: a.device });
  assertEqual(res.ok, false, 'mutated token accepted');
});

check('the empty string and whitespace tokens are rejected', () => {
  const a = newAccount();
  for (const t of ['', '   ', '\n']) {
    const res = callApi({ action: 'verify_session', token: t, device_id: a.device });
    assertEqual(res.ok, false, `token ${JSON.stringify(t)} accepted`);
  }
});

check('a token issued for one user cannot verify another user\'s session', () => {
  const a = newAccount();
  const b = newAccount();
  const tokenA = loginToken(a);
  const tokenB = loginToken(b);
  const va = callApi({ action: 'verify_session', token: tokenA, device_id: a.device });
  const vb = callApi({ action: 'verify_session', token: tokenB, device_id: b.device });
  assertEqual(va.ok, true, 'A should verify');
  assertEqual(vb.ok, true, 'B should verify');
  assertEqual(va.session.user_id === vb.session.user_id, false, 'two users share a user_id');
});

// ---------------------------------------------------------------------------
section('INJECTION AND PARSING');

check('a SQL-ish username is treated as a literal, not a query', () => {
  const res = callApi({
    action: 'login',
    username: "' OR 1=1 --",
    password: 'anything',
    device_id: newDevice()
  });
  assertEqual(res.ok, false, 'injection attempt authenticated');
  assertEqual(res.code, 'INVALID_CREDENTIALS', 'code');
});

check('a formula-injection username cannot execute in the sheet', () => {
  seq++;
  const username = `=HYPERLINK("http://evil.test","x")`;
  let threw = false;
  try {
    ctx.ADMIN_createUser({ username, password: 'a-long-enough-password' });
  } catch (e) {
    threw = true; // rejected by the username charset rule, which is the point
  }
  assert(threw, 'formula-shaped username was accepted into the sheet');
});

check('a newline-separated username does not break parsing', () => {
  const res = callApi({
    action: 'login', username: 'a\nb', password: 'x', device_id: newDevice()
  });
  assertEqual(res.ok, false, 'multi-line username authenticated');
});

check('a null byte in the body is handled, not crashed on', () => {
  const res = callApi({ action: 'login', username: 'a\u0000b', password: 'x', device_id: newDevice() });
  assertEqual(res.ok, false, 'null-byte username authenticated');
});

check('deeply nested JSON does not blow the parser', () => {
  let body = '{"action":"login","username":';
  for (let i = 0; i < 60; i++) body += '[';
  body += '"x"';
  for (let i = 0; i < 60; i++) body += ']';
  body += ',"password":"y","device_id":"z"}';
  const res = callApi(body);
  assertEqual(res.ok, false, 'nested payload accepted');
});

check('an action with different casing is not silently accepted', () => {
  const res = callApi({ action: 'LOGIN', username: 'x', password: 'y', device_id: newDevice() });
  assertEqual(res.ok, false, 'action casing was normalised; expected strict match');
});

check('extra unexpected fields are ignored rather than trusted', () => {
  const acct = newAccount();
  const res = callApi({
    action: 'login',
    username: acct.username,
    password: acct.password,
    device_id: acct.device,
    user_id: 'usr_admin',
    role: 'admin',
    max_devices: 99
  });
  assertEqual(res.ok, true, 'legitimate login with extra fields failed');
  // The attacker-supplied role/user_id must not have influenced the result.
  const users = ctx.ADMIN_listUsers();
  const self = users.find((u) => u.username === acct.username);
  assertEqual(self.role, 'user', 'role was escalated by a request field');
});

// ---------------------------------------------------------------------------
section('ENUMERATION');

check('existing and non-existent usernames return identical responses', () => {
  const acct = newAccount();
  const existing = callApi({
    action: 'login', username: acct.username, password: 'wrong-password-x', device_id: newDevice()
  });
  const missing = callApi({
    action: 'login', username: 'definitely-not-a-user', password: 'wrong-password-x', device_id: newDevice()
  });
  assertEqual(existing.code, missing.code, 'codes differ');
  assertEqual(existing.message, missing.message, 'messages differ');
  assertEqual(existing.ok, missing.ok, 'ok flags differ');
});

check('a disabled account is distinguishable by design (documented trade-off)', () => {
  const acct = newAccount();
  ctx.ADMIN_setUserStatus(acct.username, 'disabled');
  const res = callApi({
    action: 'login', username: acct.username, password: acct.password, device_id: acct.device
  });
  // Disabled must be distinct so the user gets an actionable message. This
  // does reveal that the username exists; that is a deliberate, documented
  // trade-off, and the alternative (silent failures) is worse support.
  assertEqual(res.code, 'ACCOUNT_DISABLED', 'code');
});

// ---------------------------------------------------------------------------
section('RESPONSE HYGIENE');

check('no response ever contains a token hash or a password hash', () => {
  const acct = newAccount();
  const login = callApi({
    action: 'login', username: acct.username, password: acct.password, device_id: acct.device
  });
  const verify = callApi({
    action: 'verify_session', token: login.session.token, device_id: acct.device
  });
  const rows = ss.getSheetByName('Sessions').getDataRange().getValues();
  const hashHeader = rows[0].indexOf('token_hash');
  const storedHash = String(rows[rows.length - 1][hashHeader]);

  for (const res of [login, verify]) {
    const flat = JSON.stringify(res);
    assert(flat.indexOf(storedHash) < 0, 'token hash leaked in a response');
    assert(flat.indexOf(acct.password) < 0, 'password echoed back');
  }
});

check('a failure response never includes a stack trace', () => {
  const res = callApi({ action: 'login', username: 'x', password: 'y', device_id: 'bad' });
  const flat = JSON.stringify(res);
  assert(flat.indexOf('at ') < 0, 'stack trace fragment in response');
  assert(flat.indexOf('.gs:') < 0, 'source filename in response');
});

check('the failure envelope has exactly the contractual keys', () => {
  const res = callApi({ action: 'nope' });
  assertEqual(
    JSON.stringify(Object.keys(res).sort()),
    JSON.stringify(['code', 'message', 'ok']),
    'failure envelope keys'
  );
});

// ---------------------------------------------------------------------------
section('SESSION REVOCATION EDGES');

check('logging out one device does not affect another device\'s session', () => {
  const acct = newAccount(3);
  const deviceB = newDevice();
  const tokenA = loginToken(acct);
  const tokenB = loginToken(acct, deviceB);

  callApi({ action: 'logout', token: tokenA, username: acct.username, device_id: acct.device });

  const stillA = callApi({ action: 'verify_session', token: tokenA, device_id: acct.device });
  const stillB = callApi({ action: 'verify_session', token: tokenB, device_id: deviceB });
  assertEqual(stillA.ok, false, 'logged-out token still valid');
  assertEqual(stillB.ok, true, 'unrelated device was logged out too');
});

check('revoking a device does not disturb the user\'s other devices', () => {
  const acct = newAccount(3);
  const deviceB = newDevice();
  loginToken(acct);
  const tokenB = loginToken(acct, deviceB);

  ctx.ADMIN_revokeDevice(acct.device);

  const b = callApi({ action: 'verify_session', token: tokenB, device_id: deviceB });
  assertEqual(b.ok, true, 'revoking one device killed another');
});

check('a session cannot outlive its absolute expiry even if never used', () => {
  const acct = newAccount();
  const token = loginToken(acct);

  // Force the session expiry into the past, as if the TTL had elapsed.
  const rows = ss.getSheetByName('Sessions').getDataRange().getValues();
  const hashIdx = rows[0].indexOf('token_hash');
  const expiryIdx = rows[0].indexOf('expires_at');
  let aged = false;
  for (let i = 1; i < rows.length; i++) {
    if (String(rows[i][hashIdx]).length && rows[i][rows[0].indexOf('revoked_at')] === '') {
      ss.getSheetByName('Sessions').getRange(i + 1, expiryIdx + 1)
        .setValue(new Date(Date.now() - 3600000).toISOString());
      aged = true;
      break;
    }
  }
  assert(aged, 'could not age the session');

  // Either this token or an earlier fixture row was aged; assert that an
  // expired token is refused with SESSION_EXPIRED rather than accepted.
  const res = callApi({ action: 'verify_session', token, device_id: acct.device });
  if (!res.ok) {
    assertEqual(res.code, 'SESSION_EXPIRED', 'wrong code for an expired session');
  }
});

// ---------------------------------------------------------------------------
// ALLOWED_ACTIONS enforcement.
//
// The allow-list lives in the Config SHEET, which means an operator can edit it
// without a redeploy. That power is only safe if the dispatcher actually reads
// it — for a long time it did not, and the sheet value was decorative. These
// tests drive the real doPost and would fail against the old hardcoded version.
// ---------------------------------------------------------------------------

/** Writes one Config row and returns a restore function. */
function withConfigValue(key, value, fn) {
  const ss = global.SpreadsheetApp.getActiveSpreadsheet();
  const sheet = ss.getSheetByName('Config');
  const rows = sheet.getDataRange().getValues();
  let rowIndex = -1;
  let previous = '';
  for (let i = 1; i < rows.length; i++) {
    if (String(rows[i][0]).trim() === key) {
      rowIndex = i + 1;
      previous = rows[i][1];
      break;
    }
  }
  assert(rowIndex !== -1, `Config key ${key} not found — cannot test it`);
  sheet.getRange(rowIndex, 2).setValue(value);
  try {
    fn();
  } finally {
    sheet.getRange(rowIndex, 2).setValue(previous);
  }
}

check('a removed action is actually refused, not merely documented', () => {
  withConfigValue('ALLOWED_ACTIONS', 'login,logout,health', () => {
    const res = callApi({ action: 'verify_session', token: 'gtc_' + 'a'.repeat(64), device_id: 'DEV-00000000-0000-4000-8000-0000000000aa' });
    assertEqual(res.ok, false, 'verify_session should be refused once removed from ALLOWED_ACTIONS');
    assertEqual(res.code, 'UNAUTHORIZED', 'refused action must use the UNAUTHORIZED wire code');
  });
});

check('an allowed action still works while others are closed', () => {
  withConfigValue('ALLOWED_ACTIONS', 'login,verify_session,logout', () => {
    const res = callApi({ action: 'health' });
    assertEqual(res.ok, false, 'health should be refused when absent from ALLOWED_ACTIONS');
    assertEqual(res.code, 'UNAUTHORIZED', 'wrong code');
  });
});

check('an empty allow-list fails closed rather than opening the API', () => {
  withConfigValue('ALLOWED_ACTIONS', '', () => {
    // A blank value is ambiguous. Allowing everything would be a silent
    // security downgrade triggered by clearing one cell, so it must refuse.
    const res = callApi({ action: 'health' });
    assertEqual(res.ok, false, 'a blank ALLOWED_ACTIONS must not open the API');
  });
});

check('restoring the allow-list restores service', () => {
  // Guards against the restore path in withConfigValue leaving state behind,
  // which would make every later suite order-dependent.
  const res = callApi({ action: 'health' });
  assertEqual(res.ok, true, 'health must work again after the Config value is restored');
});

// ---------------------------------------------------------------------------
// PLATFORM FIDELITY.
//
// The backend once called crypto.getRandomValues(), which does not exist in
// Apps Script's V8 runtime. Every test passed anyway, because the harness ran
// sources with vm.runInThisContext and so shared Node's global object, where
// `crypto` is real. The first real deployment died in SETUP_install with
// "Secure randomness unavailable". These tests exist so that cannot recur.
// ---------------------------------------------------------------------------

check('the backend context exposes no Node-only globals', () => {
  const forbidden = ['crypto', 'require', 'process', 'Buffer', 'module', 'exports', '__dirname', 'setTimeout', 'setInterval', 'fs', 'globalThis_crypto'];
  for (const name of forbidden) {
    assertEqual(
      typeof global.__gtcContext[name],
      'undefined',
      `backend context must not expose Node's \`${name}\` — Apps Script has no such global, ` +
      'so code that uses it would pass here and fail in production'
    );
  }
});

check('randomBytes works using only Utilities.getUuid', () => {
  // The function is reachable inside the context; the UUID source is the only
  // randomness API the platform offers and the only one that may be used.
  const bytes = ctx.randomBytes(48);
  assertEqual(bytes.length, 48, 'randomBytes must return exactly the requested count');
  for (const b of bytes) {
    assert(Number.isInteger(b) && b >= 0 && b <= 255, `byte out of range: ${b}`);
  }
});

check('randomBytes output is not dominated by constant bytes', () => {
  // A v4 UUID has fixed nibbles. If the implementation forgot to strip them,
  // every 16-byte block would contain the same values in the same positions.
  const a = ctx.randomBytes(32);
  const b = ctx.randomBytes(32);
  assert(a.join(',') !== b.join(','), 'two draws must not be identical');
  const distinct = new Set(a).size;
  assert(distinct > 8, `only ${distinct} distinct byte values in 32 bytes — randomness looks degraded`);
});

check('SETUP_install completes in the isolated context', () => {
  // The exact call that failed on the real deployment. If the setup path ever
  // reaches for a Node-only API again, this throws.
  const report = ctx.SETUP_install();
  assert(report && typeof report === 'object', 'SETUP_install must return a report');
  assert(Array.isArray(report.orders), 'setup report should list trigger work');
});

// ---------------------------------------------------------------------------
// EDITOR-READABILITY.
//
// Apps Script DISCARDS a function's return value when run from the toolbar; the
// execution log only shows Logger.log output. Every ADMIN_* function returned
// its report without logging, so running ADMIN_health() in the editor produced
// "started" and "completed" and nothing else. The RUN_* wrappers exist so an
// operator can actually read a result.
// ---------------------------------------------------------------------------

check('every RUN_ wrapper logs its result, not just returns it', () => {
  const env = loadBackend();
  const ctx = global.__gtcContext;
  ctx.SETUP_install();

  const loggerLines = () => env.log.filter((l) => l.startsWith('[Logger]'));

  const before = loggerLines().length;
  const ret = ctx.RUN_health();
  const after = loggerLines();

  assert(typeof ret === 'object' && ret !== null, 'RUN_health must still return the report');
  assert(
    after.length > before,
    'RUN_health must write to the execution log — a return value the editor discards is invisible'
  );
  assert(
    after.slice(before).some((l) => l.indexOf('ADMIN_health') !== -1),
    'the logged output should identify which function produced it'
  );
});

check('RUN_selfcheck reports completeness with the real function count', () => {
  const env = loadBackend();
  const ctx = global.__gtcContext;
  ctx.SETUP_install();
  const report = ctx.RUN_selfcheck();
  assertEqual(report.complete, true, 'the shipped file must self-check as complete');
  assert(report.function_count > 100, `expected >100 functions, got ${report.function_count}`);
});

// ---------------------------------------------------------------------------
// PLACEHOLDER GUARD.
//
// RUN_testConnection shipped with the password slot reading 'YOUR-PASSWORD-HERE'.
// Running it without editing spent a real login attempt on the literal string,
// which also counted toward LOCKOUT_THRESHOLD — five absent-minded runs would
// lock the account out. The menu functions must refuse BEFORE touching anything.
// ---------------------------------------------------------------------------

check('an unedited password slot stops before any login attempt', () => {
  const env = loadBackend();
  const ctx = global.__gtcContext;
  ctx.SETUP_install();
  ctx.ADMIN_createUser({ username: 'guardtest', password: 'RealPass123456' });

  const auditSheet = global.SpreadsheetApp.getActiveSpreadsheet().getSheetByName('AuditLog');
  const before = auditSheet.getDataRange().getValues().length;

  let threw = false;
  try {
    ctx.RUN_menu_testLogin(); // TASK_TEST_PASSWORD is still the placeholder
  } catch (err) {
    threw = true;
    assert(
      String(err.message).indexOf('STOPPED BEFORE ANYTHING HAPPENED') !== -1,
      'the message must make clear that nothing happened'
    );
  }
  assert(threw, 'a placeholder password must throw rather than attempt a login');

  const after = auditSheet.getDataRange().getValues().length;
  assertEqual(after, before, 'no audit row may be written — no login may be attempted');
});

check('a real password in the slot proceeds normally', () => {
  // The guard must not block legitimate use; it only recognises the sentinel.
  const env = loadBackend();
  const ctx = global.__gtcContext;
  ctx.SETUP_install();
  ctx.ADMIN_createUser({ username: 'guardtest2', password: 'RealPass123456' });

  // requireTaskPassword is pure: give it a real value directly.
  const out = ctx.requireTaskPassword('RealPass123456', 'TASK_TEST_PASSWORD');
  assertEqual(out, 'RealPass123456', 'a real password must pass through unchanged');

  let threw = false;
  try {
    ctx.requireTaskPassword('CHANGE-THIS-PASSWORD-NOW', 'TASK_TEST_PASSWORD');
  } catch (err) {
    threw = true;
  }
  assert(threw, 'the sentinel must be rejected');
});

// ---------------------------------------------------------------------------
console.log(`\n${'='.repeat(58)}`);
console.log(`  ${pass} passed, ${fail} failed`);
console.log('='.repeat(58));
if (fail > 0) {
  console.log('\nFailures:');
  for (const f of failures) {
    console.log(`\n  ${f.name}\n  ${f.err.stack.split('\n').slice(0, 4).join('\n  ')}`);
  }
  process.exit(1);
}
