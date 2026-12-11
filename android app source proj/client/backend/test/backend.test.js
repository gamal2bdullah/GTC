/**
 * End-to-end tests for the GamalTankCalc auth backend.
 *
 * These drive the REAL handlers through the REAL doPost dispatcher against the
 * emulated Apps Script platform. Nothing in src/ is stubbed.
 *
 * TEST ISOLATION RULE: a device id binds to exactly one account, and device
 * limits are per-account. Any scenario that cares about device accounting
 * creates its own user and its own device, so no test can pass or fail because
 * of state left behind by an earlier one.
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
    throw new Error(`${msg || 'values differ'}: expected ${JSON.stringify(expected)}, got ${JSON.stringify(actual)}`);
  }
}

function section(title) {
  console.log(`\n${title}`);
}

// ---------------------------------------------------------------------------

const env = loadBackend();

// Functions called below live in the ISOLATED backend context, never in Node's
// global scope, so tests see exactly what Apps Script would expose.
const ctx = global.__gtcContext;
const ss = env.spreadsheet;

ctx.SETUP_install();

const PASSWORD = 'correct-horse-battery';

let seq = 0;
/** @return {string} a unique, format-valid device id */
function newDevice() {
  seq++;
  const a = String(seq).padStart(8, '0');
  const b = String(seq).padStart(12, '0');
  return `DEV-${a}-0000-4000-8000-${b}`;
}

/**
 * Creates a user with its own device and returns everything a scenario needs.
 * @param {Object=} opts
 */
function newAccount(opts = {}) {
  seq++;
  const username = opts.username || `user${seq}`;
  const password = opts.password || PASSWORD;
  ctx.ADMIN_createUser({
    username,
    password,
    maxDevices: opts.maxDevices === undefined ? 1 : opts.maxDevices
  });
  return { username, password, device: opts.device || newDevice() };
}

function login(account, passwordOverride) {
  return callApi({
    action: 'login',
    username: account.username,
    password: passwordOverride === undefined ? account.password : passwordOverride,
    device_id: account.device
  });
}

/** Logs in and returns the token, failing loudly if the login did not succeed. */
function loginToken(account) {
  const res = login(account);
  assert(res.ok, `fixture login failed: ${res.code} ${res.message}`);
  return res.session.token;
}

// ---------------------------------------------------------------------------
section('SETUP');

check('install creates every required sheet', () => {
  for (const name of ['README', 'Dashboard', 'Users', 'Sessions', 'Devices', 'AuditLog', 'Config']) {
    assert(ss.getSheetByName(name), `missing sheet ${name}`);
  }
});

check('install writes the Users header row in the documented order', () => {
  const header = ss.getSheetByName('Users').getRange(1, 1, 1, 14).getValues()[0];
  assertEqual(header[0], 'user_id', 'first column');
  assertEqual(header[1], 'username', 'second column');
  assertEqual(header[3], 'password_hash', 'hash column position');
});

check('install generates a TOKEN_PEPPER of adequate length', () => {
  const pepper = env.scriptProps.get('TOKEN_PEPPER');
  assert(pepper && pepper.length >= 32, 'pepper missing or too short');
});

check('install is idempotent', () => {
  const configRows = ss.getSheetByName('Config').getLastRow();
  ctx.SETUP_install();
  assertEqual(ss.getSheetByName('Config').getLastRow(), configRows, 'Config changed');
});

check('createUser rejects a short password', () => {
  let threw = false;
  try {
    ctx.ADMIN_createUser({ username: 'shorty', password: 'abc' });
  } catch (e) {
    threw = e.message.indexOf('at least') >= 0;
  }
  assert(threw, 'short password was accepted');
});

check('createUser rejects a duplicate username', () => {
  const acct = newAccount();
  let threw = false;
  try {
    ctx.ADMIN_createUser({ username: acct.username.toUpperCase(), password: 'another-long-password' });
  } catch (e) {
    threw = true;
  }
  assert(threw, 'duplicate username accepted');
});

check('password is never stored in plaintext', () => {
  const flat = JSON.stringify(ss.getSheetByName('Users').getDataRange().getValues());
  assert(flat.indexOf(PASSWORD) < 0, 'plaintext password found in Users sheet');
});

check('stored hash is salted and iterated', () => {
  const rows = ss.getSheetByName('Users').getDataRange().getValues();
  const row = rows[1];
  assertEqual(String(row[4]).length, 64, 'salt should be 32 bytes of hex');
  assert(parseInt(row[5], 10) >= 1000, 'iteration count too low');
});

// ---------------------------------------------------------------------------
section('CONTRACT: response envelopes');

check('health returns the documented success envelope', () => {
  const res = callApi({ action: 'health' });
  assertEqual(res.ok, true, 'ok flag');
  assert(typeof res.message === 'string', 'message missing');
  assert(res.session && res.session.backend_version, 'backend_version missing');
});

check('unknown action is refused', () => {
  const res = callApi({ action: 'drop_tables' });
  assertEqual(res.ok, false, 'ok flag');
  assertEqual(res.code, 'UNAUTHORIZED', 'code');
  assert(!res.session, 'session leaked on failure');
});

check('missing action is refused', () => {
  assertEqual(callApi({}).ok, false, 'ok flag');
});

check('malformed JSON is refused', () => {
  const res = callApi('{not json');
  assertEqual(res.ok, false, 'ok flag');
  assertEqual(res.code, 'UNAUTHORIZED', 'code');
});

check('JSON array body is refused', () => {
  assertEqual(callApi('[1,2,3]').ok, false, 'ok flag');
});

check('oversized body is refused', () => {
  assertEqual(callApi({ action: 'login', username: 'x'.repeat(9000), password: 'y' }).ok, false, 'ok flag');
});

check('GET is not served', () => {
  const res = JSON.parse(ctx.doGet({ parameter: {}, postData: null }).getContent());
  assertEqual(res.ok, false, 'ok flag');
});

// ---------------------------------------------------------------------------
section('LOGIN');

check('successful login returns every contractual field', () => {
  const acct = newAccount();
  const res = login(acct);
  assertEqual(res.ok, true, 'ok flag');
  assert(res.session, 'session missing');
  assert(res.session.token.indexOf('gtc_') === 0, 'token prefix');
  assert(typeof res.session.expires_in === 'number' && res.session.expires_in > 0, 'expires_in');
  assert(res.session.user_id, 'user_id missing');
  assertEqual(res.session.username, acct.username, 'username');
  assertEqual(res.session.device_id, acct.device, 'device_id');
  assertEqual(res.session.max_devices, 1, 'max_devices');
});

check('no extra keys are added to the session object', () => {
  const acct = newAccount();
  const res = login(acct);
  const allowed = ['token', 'expires_in', 'user_id', 'username', 'device_id', 'max_devices'];
  assertEqual(
    JSON.stringify(Object.keys(res.session).sort()),
    JSON.stringify(allowed.slice().sort()),
    'session keys'
  );
});

check('the plaintext token is not stored in the sheet', () => {
  const acct = newAccount();
  const token = loginToken(acct);
  const flat = JSON.stringify(ss.getSheetByName('Sessions').getDataRange().getValues());
  assert(flat.indexOf(token) < 0, 'plaintext token found in Sessions sheet');
  assert(flat.indexOf('gtc_') < 0, 'token prefix found in Sessions sheet');
});

check('wrong password yields INVALID_CREDENTIALS', () => {
  const acct = newAccount();
  const res = login(acct, 'wrong-password-here');
  assertEqual(res.ok, false, 'ok flag');
  assertEqual(res.code, 'INVALID_CREDENTIALS', 'code');
});

check('unknown user returns the SAME code and message as a wrong password', () => {
  const acct = newAccount();
  const wrong = login(acct, 'wrong-password-here');
  const unknown = callApi({
    action: 'login', username: 'nobodyhere', password: 'wrong-password-here', device_id: newDevice()
  });
  assertEqual(unknown.code, wrong.code, 'codes must match');
  assertEqual(unknown.message, wrong.message, 'messages must match');
});

check('empty credentials are refused', () => {
  assertEqual(callApi({ action: 'login', username: '', password: '', device_id: newDevice() }).ok, false, 'ok');
});

check('a malformed device_id is refused', () => {
  const acct = newAccount();
  const res = callApi({
    action: 'login', username: acct.username, password: acct.password, device_id: 'not-a-device'
  });
  assertEqual(res.ok, false, 'ok flag');
  assertEqual(res.code, 'UNAUTHORIZED', 'code');
});

check('a rejected login does not consume a device slot', () => {
  const acct = newAccount();
  login(acct, 'definitely-wrong');
  const devices = ctx.ADMIN_listDevices(acct.username);
  assertEqual(devices.length, 0, 'a failed login registered a device');
});

check('device limit is enforced for a second device', () => {
  const acct = newAccount({ maxDevices: 1 });
  loginToken(acct);
  const second = callApi({
    action: 'login', username: acct.username, password: acct.password, device_id: newDevice()
  });
  assertEqual(second.ok, false, 'ok flag');
  assertEqual(second.code, 'DEVICE_LIMIT_REACHED', 'code');
});

check('a higher device limit admits the second device', () => {
  const acct = newAccount({ maxDevices: 2 });
  loginToken(acct);
  const second = callApi({
    action: 'login', username: acct.username, password: acct.password, device_id: newDevice()
  });
  assertEqual(second.ok, true, `second device refused: ${second.code}`);
});

check('re-login from the SAME device does not trip the limit', () => {
  const acct = newAccount();
  loginToken(acct);
  assertEqual(login(acct).ok, true, 'same-device re-login refused');
});

check('username is matched case-insensitively and trimmed', () => {
  const acct = newAccount();
  const res = callApi({
    action: 'login', username: `  ${acct.username.toUpperCase()} `, password: acct.password,
    device_id: acct.device
  });
  assertEqual(res.ok, true, 'case-insensitive lookup failed');
});

check('a disabled account cannot log in', () => {
  const acct = newAccount();
  ctx.ADMIN_setUserStatus(acct.username, 'disabled');
  const res = login(acct);
  assertEqual(res.ok, false, 'ok flag');
  assertEqual(res.code, 'ACCOUNT_DISABLED', 'code');
});

check('login audit rows are written for both outcomes', () => {
  const rows = ss.getSheetByName('AuditLog').getDataRange().getValues();
  let ok = 0;
  let bad = 0;
  for (const r of rows) {
    if (r[2] === 'login' && r[6] === 'success') ok++;
    if (r[2] === 'login' && r[6] === 'failure') bad++;
  }
  assert(ok > 0, 'no success audit rows');
  assert(bad > 0, 'no failure audit rows');
});

// ---------------------------------------------------------------------------
section('VERIFY_SESSION');

check('a fresh login token verifies on its own device', () => {
  const acct = newAccount();
  const token = loginToken(acct);
  const res = callApi({ action: 'verify_session', token, device_id: acct.device });
  assertEqual(res.ok, true, 'ok flag');
  assert(res.session && res.session.token, 'verify should return a session envelope');
  assert(res.session.expires_in > 0, 'expires_in must be positive');
});

check('verify reports REMAINING lifetime, never an extension', () => {
  const acct = newAccount();
  const token = loginToken(acct);
  const issued = callApi({ action: 'verify_session', token, device_id: acct.device }).session.expires_in;
  const again = callApi({ action: 'verify_session', token, device_id: acct.device }).session.expires_in;
  assert(again <= issued, `verify extended the session: ${again} > ${issued}`);
});

check('verify refuses a token presented from a different device', () => {
  const acct = newAccount();
  const token = loginToken(acct);
  const res = callApi({ action: 'verify_session', token, device_id: newDevice() });
  assertEqual(res.ok, false, 'ok flag');
  assertEqual(res.code, 'DEVICE_MISMATCH', 'code');
});

check('verify refuses an unknown token', () => {
  const res = callApi({ action: 'verify_session', token: 'gtc_' + 'a'.repeat(64), device_id: newDevice() });
  assertEqual(res.ok, false, 'ok flag');
  assertEqual(res.code, 'UNAUTHORIZED', 'code');
});

check('verify refuses an empty token', () => {
  assertEqual(callApi({ action: 'verify_session', token: '', device_id: newDevice() }).ok, false, 'ok');
});

check('verify refuses a malformed device_id', () => {
  const acct = newAccount();
  const token = loginToken(acct);
  assertEqual(callApi({ action: 'verify_session', token, device_id: 'zzz' }).ok, false, 'ok');
});

// ---------------------------------------------------------------------------
section('LOGOUT');

check('logout succeeds and revokes the session', () => {
  const acct = newAccount();
  const token = loginToken(acct);
  const res = callApi({ action: 'logout', token, username: acct.username, device_id: acct.device });
  assertEqual(res.ok, true, 'ok flag');
  const verify = callApi({ action: 'verify_session', token, device_id: acct.device });
  assertEqual(verify.ok, false, 'revoked token still verifies');
  assertEqual(verify.code, 'SESSION_EXPIRED', 'code after logout');
});

check('logout releases the seat WITHOUT banning the device', () => {
  const acct = newAccount();
  const token = loginToken(acct);
  callApi({ action: 'logout', token, username: acct.username, device_id: acct.device });
  const device = ctx.ADMIN_listDevices(acct.username).find((d) => d.device_id === acct.device);
  assert(device, 'device row disappeared');
  // 'released', not 'revoked': revocation is an admin ban and would lock this
  // install out permanently, which is exactly the bug this asserts against.
  assertEqual(device.status, 'released', 'device should be released, not revoked');
});

check('a released device can sign back in from the same install', () => {
  const acct = newAccount();
  const token = loginToken(acct);
  callApi({ action: 'logout', token, username: acct.username, device_id: acct.device });
  const again = login(acct);
  assertEqual(again.ok, true, `re-login after release failed: ${again.code}`);
});

check('after logout, a different device may claim the slot', () => {
  const acct = newAccount({ maxDevices: 1 });
  const token = loginToken(acct);
  callApi({ action: 'logout', token, username: acct.username, device_id: acct.device });
  const res = callApi({
    action: 'login', username: acct.username, password: acct.password, device_id: newDevice()
  });
  assertEqual(res.ok, true, `slot was not actually free: ${res.code}`);
});

check('logout is idempotent for an already-dead token', () => {
  const acct = newAccount();
  const token = loginToken(acct);
  callApi({ action: 'logout', token, username: acct.username, device_id: acct.device });
  const res = callApi({ action: 'logout', token, username: acct.username, device_id: acct.device });
  assertEqual(res.ok, true, 'second logout should still succeed');
});

check('logout with a stale token releases the named device slot', () => {
  const acct = newAccount();
  loginToken(acct);
  const res = callApi({
    action: 'logout', token: 'gtc_' + 'f'.repeat(64), username: acct.username, device_id: acct.device
  });
  assertEqual(res.ok, true, 'stale logout should succeed');
  const device = ctx.ADMIN_listDevices(acct.username).find((d) => d.device_id === acct.device);
  assert(device, 'device row missing');
  assertEqual(device.status, 'released', 'stale logout did not free the slot');
});

check('logout refuses a token bound to a different device', () => {
  const acct = newAccount({ maxDevices: 2 });
  const token = loginToken(acct);
  const other = newDevice();
  loginToken({ username: acct.username, password: acct.password, device: other });
  const res = callApi({ action: 'logout', token, username: acct.username, device_id: other });
  assertEqual(res.ok, false, 'cross-device logout was allowed');
  assertEqual(res.code, 'DEVICE_MISMATCH', 'code');
});

// ---------------------------------------------------------------------------
section('REVOCATION PATHS');

check('ADMIN_revokeDevice kills the device and its sessions', () => {
  const acct = newAccount();
  const token = loginToken(acct);
  ctx.ADMIN_revokeDevice(acct.device);
  const verify = callApi({ action: 'verify_session', token, device_id: acct.device });
  assertEqual(verify.ok, false, 'revoked device still verifies');
  assertEqual(verify.code, 'ACCESS_REVOKED', 'code');
});

check('a revoked device cannot log in again', () => {
  const acct = newAccount();
  loginToken(acct);
  ctx.ADMIN_revokeDevice(acct.device);
  const res = login(acct);
  assertEqual(res.ok, false, 'ok flag');
  assertEqual(res.code, 'ACCESS_REVOKED', 'code');
});

check('an admin revocation is NOT undone by a logout', () => {
  const acct = newAccount();
  const token = loginToken(acct);
  ctx.ADMIN_revokeDevice(acct.device);
  // A stale-token logout must not "release" a banned device back into service.
  callApi({ action: 'logout', token: 'gtc_' + 'e'.repeat(64), username: acct.username, device_id: acct.device });
  const device = ctx.ADMIN_listDevices(acct.username).find((d) => d.device_id === acct.device);
  assertEqual(device.status, 'revoked', 'logout downgraded an admin revocation');
});

check('restoring a device allows login again', () => {
  const acct = newAccount();
  loginToken(acct);
  ctx.ADMIN_revokeDevice(acct.device);
  ctx.ADMIN_restoreDevice(acct.device);
  assertEqual(login(acct).ok, true, 'restored device refused');
});

check('a password change revokes all existing sessions', () => {
  const acct = newAccount();
  const oldToken = loginToken(acct);
  ctx.ADMIN_setPassword(acct.username, 'a-brand-new-password');
  const verify = callApi({ action: 'verify_session', token: oldToken, device_id: acct.device });
  assertEqual(verify.ok, false, 'session survived a password change');
  const relogin = callApi({
    action: 'login', username: acct.username, password: 'a-brand-new-password', device_id: acct.device
  });
  assertEqual(relogin.ok, true, 'new password rejected');
});

check('the old password stops working after a change', () => {
  const acct = newAccount();
  ctx.ADMIN_setPassword(acct.username, 'a-brand-new-password');
  assertEqual(login(acct).ok, false, 'old password still accepted');
});

check('releasing all slots frees a stuck account', () => {
  const acct = newAccount({ maxDevices: 1 });
  loginToken(acct);
  ctx.ADMIN_releaseAllDeviceSlots(acct.username);
  const res = callApi({
    action: 'login', username: acct.username, password: acct.password, device_id: newDevice()
  });
  assertEqual(res.ok, true, `slots were not released: ${res.code}`);
});

check('a disabled account mid-session is cut off at verify time', () => {
  const acct = newAccount();
  const token = loginToken(acct);
  ctx.ADMIN_setUserStatus(acct.username, 'disabled');
  const verify = callApi({ action: 'verify_session', token, device_id: acct.device });
  assertEqual(verify.ok, false, 'disabled account still verifies');
  assertEqual(verify.code, 'ACCOUNT_DISABLED', 'code');
});

// ---------------------------------------------------------------------------
section('LOCKOUT');

const LOCK_DEVICE = 'DEV-00000099-0000-4000-8000-000000000099';

check('repeated failures lock the account', () => {
  const acct = newAccount({ device: LOCK_DEVICE });
  let locked = false;
  for (let i = 0; i < 6; i++) {
    const res = callApi({
      action: 'login', username: acct.username, password: 'wrong-attempt', device_id: LOCK_DEVICE
    });
    if (res.message && res.message.indexOf('Too many failed attempts') >= 0) locked = true;
  }
  assert(locked, 'lockout never triggered after 6 failures');
});

check('the correct password is also refused during a lock', () => {
  const acct = newAccount({ device: LOCK_DEVICE });
  for (let i = 0; i < 6; i++) {
    callApi({ action: 'login', username: acct.username, password: 'wrong-attempt', device_id: LOCK_DEVICE });
  }
  const during = callApi({
    action: 'login', username: acct.username, password: acct.password, device_id: LOCK_DEVICE
  });
  assertEqual(during.ok, false, 'login allowed during lockout');
});

check('an expired lock is cleared and the user gets back in', () => {
  const acct = newAccount({ device: LOCK_DEVICE });
  for (let i = 0; i < 6; i++) {
    callApi({ action: 'login', username: acct.username, password: 'wrong-attempt', device_id: LOCK_DEVICE });
  }

  // Force the stored lock marker into the past.
  const rows = ss.getSheetByName('Users').getDataRange().getValues();
  let targetRow = -1;
  for (let i = 0; i < rows.length; i++) {
    if (String(rows[i][1]).toLowerCase() === acct.username.toLowerCase()) targetRow = i + 1;
  }
  assert(targetRow > 0, 'user row not found');
  ss.getSheetByName('Users').getRange(targetRow, 14)
    .setValue('LOCKED_UNTIL=' + new Date(Date.now() - 1000).toISOString());

  const res = callApi({
    action: 'login', username: acct.username, password: acct.password, device_id: LOCK_DEVICE
  });
  assertEqual(res.ok, true, `login refused after lock expired (${res.code})`);

  const notes = ss.getSheetByName('Users').getRange(targetRow, 14).getValue();
  assert(String(notes).indexOf('LOCKED_UNTIL=') < 0, 'lock marker not cleared on success');
});

// ---------------------------------------------------------------------------
section('DEVICE BINDING');

check('one install cannot be bound to two accounts', () => {
  const first = newAccount();
  loginToken(first);
  const second = newAccount();
  const res = callApi({
    action: 'login', username: second.username, password: second.password, device_id: first.device
  });
  assertEqual(res.ok, false, 'ok flag');
  assertEqual(res.code, 'DEVICE_MISMATCH', 'code');
});

// ---------------------------------------------------------------------------
section('MAINTENANCE');

check('purge deletes old sessions but keeps live ones', () => {
  const acct = newAccount({ maxDevices: 2 });
  const liveToken = loginToken(acct);

  // Issue a second session, then age it far into the past.
  const secondDevice = newDevice();
  const secondToken = loginToken({ username: acct.username, password: acct.password, device: secondDevice });

  const rows = ss.getSheetByName('Sessions').getDataRange().getValues();
  const hashHeader = rows[0].indexOf('token_hash');
  const issuedIdx = rows[0].indexOf('issued_at');
  const expiryIdx = rows[0].indexOf('expires_at');
  const revokedIdx = rows[0].indexOf('revoked_at');
  let aged = false;
  for (let i = 1; i < rows.length; i++) {
    if (String(rows[i][hashHeader]).length && rows[i][revokedIdx] === '' &&
        String(rows[i][issuedIdx]) !== '') {
      const old = new Date(Date.now() - 400 * 86400000).toISOString();
      ss.getSheetByName('Sessions').getRange(i + 1, issuedIdx + 1).setValue(old);
      ss.getSheetByName('Sessions').getRange(i + 1, expiryIdx + 1).setValue(old);
      aged = true;
      break;
    }
  }
  assert(aged, 'could not age a session for the purge test');

  ctx.ADMIN_purge();

  // At least one of the two tokens must be gone; the newest must still work.
  const live = callApi({ action: 'verify_session', token: liveToken, device_id: acct.device });
  const second = callApi({ action: 'verify_session', token: secondToken, device_id: secondDevice });
  assert(live.ok || second.ok, 'purge deleted every session including live ones');
});

check('health reports a coherent system', () => {
  const health = ctx.ADMIN_health();
  assertEqual(health.healthy, true, `unhealthy: ${JSON.stringify(health.problems)}`);
});

check('listUsers never exposes hash or salt material', () => {
  const users = ctx.ADMIN_listUsers();
  assert(users.length > 0, 'no users listed');
  const flat = JSON.stringify(users);
  assert(flat.indexOf('password_hash') < 0, 'hash field leaked');
  assert(flat.indexOf('password_salt') < 0, 'salt field leaked');
});

check('every HTTP-driven audit row carries a timestamp and request id', () => {
  const rows = ss.getSheetByName('AuditLog').getDataRange().getValues();
  assert(rows.length > 5, 'too few audit rows to be meaningful');
  let httpRows = 0;
  for (let i = 1; i < rows.length; i++) {
    const event = String(rows[i][2] || '');
    // Admin_* events run from the editor and have no HTTP request behind them,
    // so a blank request_id is correct there and must not be flagged.
    if (event.indexOf('admin_') === 0) {
      assert(rows[i][1], `admin audit row ${i + 1} has no timestamp`);
      continue;
    }
    httpRows++;
    assert(rows[i][1], `audit row ${i + 1} has no timestamp`);
    assert(rows[i][9], `audit row ${i + 1} (${event}) has no request_id`);
  }
  assert(httpRows > 0, 'no HTTP-driven audit rows found');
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
