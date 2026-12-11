/**
 * GamalTankCalc — Authentication Backend
 * FILE: 06_Admin.gs
 * Purpose: user lifecycle, device revocation, maintenance, and the health check.
 *
 * SECURITY NOTE: none of these functions is reachable from the web app. They
 * are run by hand from the Apps Script editor by the spreadsheet owner, or from
 * a time-driven trigger. Adding an admin `action` to the HTTP dispatcher would
 * turn a leaked deployment URL into full account takeover, so it is deliberately
 * not done.
 */

/**
 * Creates a user. Run from the editor.
 *
 * @param {Object} options
 *        username        {string} required, case-insensitively unique
 *        password        {string} required, plaintext, hashed and discarded
 *        displayName     {string=} defaults to username
 *        role            {string=} 'user' (default) or 'admin'
 *        maxDevices      {number=} defaults to Config MAX_DEVICES_DEFAULT
 *        sessionTtlSeconds {number=} defaults to Config SESSION_TTL_SECONDS
 *        notes           {string=}
 * @return {Object} {created:boolean, user_id, username, message}
 */
function ADMIN_createUser(options) {
  var opts = options || {};
  var config = loadConfig();
  var lock = LockService.getScriptLock();
  if (!lock.tryLock(LOCK_WAIT_MS)) {
    throw new Error('Could not acquire the script lock. Try again.');
  }
  try {
    var username = asString(opts.username);
    var password = opts.password === null || opts.password === undefined ? '' : String(opts.password);

    if (!username) {
      throw new Error('username is required.');
    }
    if (username.length < 3) {
      throw new Error('username must be at least 3 characters.');
    }
    if (!/^[A-Za-z0-9._-]+$/.test(username)) {
      throw new Error('username may contain letters, digits, dot, underscore and hyphen only.');
    }
    var minLength = asInt(config.PASSWORD_MIN_LENGTH, CONFIG_DEFAULTS.PASSWORD_MIN_LENGTH);
    if (password.length < minLength) {
      throw new Error('password must be at least ' + minLength + ' characters.');
    }
    if (findUserByUsername(username)) {
      throw new Error('A user named "' + username + '" already exists.');
    }

    var salt = newSaltHex();
    var iterations = DEFAULT_PBKDF2_ITERATIONS;
    var now = toIso(nowMs());

    var record = {
      user_id: 'usr_' + newUuid(),
      username: username,
      display_name: asString(opts.displayName) || username,
      password_hash: hashPassword(password, salt, iterations),
      password_salt: salt,
      password_iterations: iterations,
      role: asString(opts.role) || 'user',
      status: 'active',
      max_devices: opts.maxDevices === undefined ? config.MAX_DEVICES_DEFAULT : asInt(opts.maxDevices, 1),
      session_ttl_seconds: opts.sessionTtlSeconds === undefined
        ? config.SESSION_TTL_SECONDS
        : asInt(opts.sessionTtlSeconds, config.SESSION_TTL_SECONDS),
      created_at: now,
      updated_at: now,
      last_login_at: '',
      notes: asString(opts.notes)
    };

    insertRow(SHEETS.USERS, record);
    writeAudit({ event: 'admin_create_user', username: username, userId: record.user_id, result: 'success' });
    invalidateLookupCache();

    return {
      created: true,
      user_id: record.user_id,
      username: username,
      message: 'User created. Password was hashed with ' + iterations + ' iterations and never stored.'
    };
  } finally {
    lock.releaseLock();
  }
}

/**
 * Sets a new password, invalidating every existing session for that user.
 * @param {string} username
 * @param {string} newPassword
 * @return {Object}
 */
function ADMIN_setPassword(username, newPassword) {
  var config = loadConfig();
  var lock = LockService.getScriptLock();
  if (!lock.tryLock(LOCK_WAIT_MS)) {
    throw new Error('Could not acquire the script lock. Try again.');
  }
  try {
    var user = findUserByUsername(username);
    if (!user) {
      throw new Error('No such user: ' + username);
    }
    var minLength = asInt(config.PASSWORD_MIN_LENGTH, CONFIG_DEFAULTS.PASSWORD_MIN_LENGTH);
    if (!newPassword || String(newPassword).length < minLength) {
      throw new Error('password must be at least ' + minLength + ' characters.');
    }

    var salt = newSaltHex();
    var iterations = DEFAULT_PBKDF2_ITERATIONS;
    updateRowByNumber(SHEETS.USERS, user.__row, {
      password_hash: hashPassword(String(newPassword), salt, iterations),
      password_salt: salt,
      password_iterations: iterations,
      updated_at: toIso(nowMs()),
      notes: clearLockoutNotes(user.notes)
    });

    var revoked = revokeAllSessionsForUser(user.user_id, 'password_changed');
    writeAudit({
      event: 'admin_set_password', username: asString(user.username), userId: asString(user.user_id),
      result: 'success', detail: 'sessions_revoked=' + revoked
    });
    return { updated: true, sessions_revoked: revoked };
  } finally {
    lock.releaseLock();
  }
}

/**
 * Enables or disables an account. Disabling also revokes live sessions.
 * @param {string} username
 * @param {string} status 'active' | 'disabled' | 'suspended'
 * @return {Object}
 */
function ADMIN_setUserStatus(username, status) {
  var desired = asString(status).toLowerCase();
  if (desired !== 'active' && desired !== 'disabled' && desired !== 'suspended') {
    throw new Error("status must be 'active', 'disabled' or 'suspended'.");
  }
  var lock = LockService.getScriptLock();
  if (!lock.tryLock(LOCK_WAIT_MS)) {
    throw new Error('Could not acquire the script lock. Try again.');
  }
  try {
    var user = findUserByUsername(username);
    if (!user) {
      throw new Error('No such user: ' + username);
    }
    updateRowByNumber(SHEETS.USERS, user.__row, {
      status: desired,
      updated_at: toIso(nowMs())
    });
    var revoked = 0;
    if (desired !== 'active') {
      revoked = revokeAllSessionsForUser(user.user_id, 'account_' + desired);
    }
    writeAudit({
      event: 'admin_set_status', username: asString(user.username), userId: asString(user.user_id),
      result: 'success', detail: 'status=' + desired + ' sessions_revoked=' + revoked
    });
    return { updated: true, status: desired, sessions_revoked: revoked };
  } finally {
    lock.releaseLock();
  }
}

/**
 * Changes the device allowance.
 * @param {string} username
 * @param {number} maxDevices
 * @return {Object}
 */
function ADMIN_setDeviceLimit(username, maxDevices) {
  var limit = asInt(maxDevices, -1);
  if (limit < 1 || limit > 20) {
    throw new Error('maxDevices must be between 1 and 20.');
  }
  var lock = LockService.getScriptLock();
  if (!lock.tryLock(LOCK_WAIT_MS)) {
    throw new Error('Could not acquire the script lock. Try again.');
  }
  try {
    var user = findUserByUsername(username);
    if (!user) {
      throw new Error('No such user: ' + username);
    }
    updateRowByNumber(SHEETS.USERS, user.__row, {
      max_devices: limit,
      updated_at: toIso(nowMs())
    });
    writeAudit({
      event: 'admin_set_device_limit', username: asString(user.username),
      userId: asString(user.user_id), result: 'success', detail: 'max=' + limit
    });
    return { updated: true, max_devices: limit };
  } finally {
    lock.releaseLock();
  }
}

/**
 * Revokes one device and every session bound to it, freeing the slot.
 * @param {string} deviceId
 * @param {string=} reason
 * @return {Object}
 */
function ADMIN_revokeDevice(deviceId, reason) {
  var lock = LockService.getScriptLock();
  if (!lock.tryLock(LOCK_WAIT_MS)) {
    throw new Error('Could not acquire the script lock. Try again.');
  }
  try {
    var id = asString(deviceId);
    var device = findDevice(id);
    if (!device) {
      throw new Error('No such device: ' + id);
    }
    var why = asString(reason) || 'admin_revoked';
    updateRowByNumber(SHEETS.DEVICES, device.__row, {
      status: 'revoked',
      revoked_at: toIso(nowMs()),
      revoked_reason: why
    });

    var sessions = readTable(SHEETS.SESSIONS);
    var revoked = 0;
    for (var i = 0; i < sessions.length; i++) {
      var row = sessions[i];
      if (asString(row.device_id) === id && asString(row.revoked_at) === '') {
        updateRowByNumber(SHEETS.SESSIONS, row.__row, {
          revoked_at: toIso(nowMs()),
          revoked_reason: why
        });
        revoked++;
      }
    }
    writeAudit({
      event: 'admin_revoke_device', username: asString(device.username),
      userId: asString(device.user_id), deviceId: id, result: 'success',
      detail: 'sessions_revoked=' + revoked
    });
    return { revoked: true, device_id: id, sessions_revoked: revoked };
  } finally {
    lock.releaseLock();
  }
}

/**
 * Re-enables a previously revoked device as an empty slot.
 * @param {string} deviceId
 * @return {Object}
 */
function ADMIN_restoreDevice(deviceId) {
  var lock = LockService.getScriptLock();
  if (!lock.tryLock(LOCK_WAIT_MS)) {
    throw new Error('Could not acquire the script lock. Try again.');
  }
  try {
    var device = findDevice(deviceId);
    if (!device) {
      throw new Error('No such device: ' + deviceId);
    }
    updateRowByNumber(SHEETS.DEVICES, device.__row, {
      status: 'active',
      revoked_at: '',
      revoked_reason: ''
    });
    writeAudit({
      event: 'admin_restore_device', username: asString(device.username),
      userId: asString(device.user_id), deviceId: asString(deviceId), result: 'success'
    });
    return { restored: true, device_id: asString(deviceId) };
  } finally {
    lock.releaseLock();
  }
}

/**
 * Frees every device slot for a user (the "I lost all my phones" case).
 * @param {string} username
 * @return {Object}
 */
function ADMIN_releaseAllDeviceSlots(username) {
  var lock = LockService.getScriptLock();
  if (!lock.tryLock(LOCK_WAIT_MS)) {
    throw new Error('Could not acquire the script lock. Try again.');
  }
  try {
    var user = findUserByUsername(username);
    if (!user) {
      throw new Error('No such user: ' + username);
    }
    var devices = findActiveDevicesForUser(user.user_id);
    for (var i = 0; i < devices.length; i++) {
      updateRowByNumber(SHEETS.DEVICES, devices[i].__row, {
        status: 'revoked',
        revoked_at: toIso(nowMs()),
        revoked_reason: 'admin_released_slots'
      });
    }
    var sessionsRevoked = revokeAllSessionsForUser(user.user_id, 'slots_released');
    writeAudit({
      event: 'admin_release_slots', username: asString(user.username),
      userId: asString(user.user_id), result: 'success',
      detail: 'devices=' + devices.length + ' sessions=' + sessionsRevoked
    });
    return { released: devices.length, sessions_revoked: sessionsRevoked };
  } finally {
    lock.releaseLock();
  }
}

/**
 * Revokes every live session for a user.
 * @param {string} userId
 * @param {string} reason
 * @return {number} how many were revoked
 */
function revokeAllSessionsForUser(userId, reason) {
  var sessions = readTable(SHEETS.SESSIONS);
  var target = asString(userId);
  var now = toIso(nowMs());
  var count = 0;
  for (var i = 0; i < sessions.length; i++) {
    var row = sessions[i];
    if (asString(row.user_id) === target && asString(row.revoked_at) === '') {
      updateRowByNumber(SHEETS.SESSIONS, row.__row, {
        revoked_at: now,
        revoked_reason: reason
      });
      count++;
    }
  }
  return count;
}

/**
 * Lists users without exposing any hash material.
 * @return {Array<Object>}
 */
function ADMIN_listUsers() {
  var rows = readTable(SHEETS.USERS);
  var out = [];
  for (var i = 0; i < rows.length; i++) {
    var r = rows[i];
    out.push({
      user_id: asString(r.user_id),
      username: asString(r.username),
      display_name: asString(r.display_name),
      role: asString(r.role),
      status: asString(r.status),
      max_devices: asInt(r.max_devices, 0),
      active_devices: findActiveDevicesForUser(r.user_id).length,
      last_login_at: asString(r.last_login_at)
    });
  }
  return out;
}

/**
 * Lists the devices a user currently holds slots for.
 * @param {string} username
 * @return {Array<Object>}
 */
function ADMIN_listDevices(username) {
  var user = findUserByUsername(username);
  if (!user) {
    throw new Error('No such user: ' + username);
  }
  var rows = filterRows(readTable(SHEETS.DEVICES), {
    user_id: function (v) { return asString(v) === asString(user.user_id); }
  });
  var out = [];
  for (var i = 0; i < rows.length; i++) {
    out.push({
      device_id: asString(rows[i].device_id),
      status: asString(rows[i].status),
      first_seen_at: asString(rows[i].first_seen_at),
      last_login_at: asString(rows[i].last_login_at),
      login_count: asInt(rows[i].login_count, 0)
    });
  }
  return out;
}

/**
 * Maintenance: deletes expired/revoked sessions and old audit rows.
 * Safe to run on a time-driven trigger.
 * @return {Object} counts
 */
function ADMIN_purge() {
  var config = loadConfig();
  var lock = LockService.getScriptLock();
  if (!lock.tryLock(LOCK_WAIT_MS)) {
    throw new Error('Could not acquire the script lock. Try again.');
  }
  try {
    var now = nowMs();
    var sessionCutoff = now - config.SESSION_PURGE_AFTER_DAYS * 86400000;

    // Delete bottom-up: deleting a row shifts every row below it.
    var sessions = readTable(SHEETS.SESSIONS);
    var deletedSessions = 0;
    for (var i = sessions.length - 1; i >= 0; i--) {
      var s = sessions[i];
      var expired = parseTime(s.expires_at) < sessionCutoff;
      var revokedLongAgo = asString(s.revoked_at) !== '' && parseTime(s.revoked_at) < sessionCutoff;
      if (expired || revokedLongAgo) {
        deleteRowByNumber(SHEETS.SESSIONS, s.__row);
        deletedSessions++;
      }
    }

    var deletedAudit = 0;
    if (config.AUDIT_RETENTION_DAYS > 0) {
      var auditCutoff = now - config.AUDIT_RETENTION_DAYS * 86400000;
      var audit = readTable(SHEETS.AUDIT);
      for (var j = audit.length - 1; j >= 0; j--) {
        if (parseTime(audit[j].timestamp) < auditCutoff) {
          deleteRowByNumber(SHEETS.AUDIT, audit[j].__row);
          deletedAudit++;
        }
      }
    }

    invalidateLookupCache();
    writeAudit({
      event: 'admin_purge', result: 'success',
      detail: 'sessions=' + deletedSessions + ' audit=' + deletedAudit
    });
    return { sessions_deleted: deletedSessions, audit_deleted: deletedAudit };
  } finally {
    lock.releaseLock();
  }
}

/**
 * Health check used by the editor and by the app's troubleshoot screen.
 * @return {Object}
 */
function ADMIN_health() {
  var config = loadConfig();
  var checks = {};
  var problems = [];

  checks.sheets = {};
  var names = [SHEETS.USERS, SHEETS.SESSIONS, SHEETS.DEVICES, SHEETS.AUDIT, SHEETS.CONFIG];
  for (var i = 0; i < names.length; i++) {
    var present = !!SpreadsheetApp.getActiveSpreadsheet().getSheetByName(names[i]);
    checks.sheets[names[i]] = present;
    if (!present) {
      problems.push('missing sheet: ' + names[i]);
    }
  }

  var pepper = getScriptProperty('TOKEN_PEPPER', '');
  checks.token_pepper_present = pepper.length >= 32;
  if (!checks.token_pepper_present) {
    problems.push('TOKEN_PEPPER script property is missing or shorter than 32 characters');
  }

  var userCount = 0;
  try {
    userCount = readTable(SHEETS.USERS).length;
  } catch (err) {
    problems.push('Users sheet unreadable: ' + err);
  }
  checks.user_count = userCount;
  if (userCount === 0) {
    problems.push('no users exist yet — run ADMIN_createUser()');
  }

  // A Config edit that removes a required action would lock every client out
  // while the service still answers 'health' — report it here, loudly.
  var allowedList = String(config.ALLOWED_ACTIONS || CONFIG_DEFAULTS.ALLOWED_ACTIONS)
    .split(',')
    .map(function (part) { return String(part).trim(); })
    .filter(function (part) { return part.length > 0; });
  checks.allowed_actions = allowedList;
  for (var r = 0; r < REQUIRED_ACTIONS.length; r++) {
    if (allowedList.indexOf(REQUIRED_ACTIONS[r]) === -1) {
      problems.push('ALLOWED_ACTIONS is missing required action: ' + REQUIRED_ACTIONS[r]);
    }
  }

  checks.backend_version = config.BACKEND_VERSION;
  checks.config = {
    session_ttl_seconds: config.SESSION_TTL_SECONDS,
    session_ttl_max_seconds: config.SESSION_TTL_MAX_SECONDS,
    max_devices_default: config.MAX_DEVICES_DEFAULT,
    lockout_threshold: config.LOCKOUT_THRESHOLD,
    enforce_https: config.ENFORCE_HTTPS
  };

  return {
    healthy: problems.length === 0,
    problems: problems,
    checks: checks,
    time: toIso(nowMs())
  };
}

/**
 * Placeholder so the repository's cache invalidation hook has a home. Apps
 * Script gives no cross-execution cache that needs manual flushing beyond this.
 */
function invalidateLookupCache() {
  // Intentionally a no-op with the current per-execution read model.
}

/**
 * End-to-end smoke test, run from the editor.
 *
 * Drives the REAL doPost path with a real login / verify / logout so an operator
 * can confirm the deployment works before handing the URL to the Android build.
 * Requires an existing account; it does not create one.
 *
 * @param {string=} username defaults to the first user in the sheet
 * @param {string=} password optional; when omitted only the failure path is tested
 * @return {Object} a readable report
 */
function testConnection(username, password) {
  var report = { steps: [], ok: true };

  function step(name, detail) {
    report.steps.push({ step: name, detail: detail });
  }

  // jsonOutput() returns a TextOutput, not a string; unwrap it properly.
  function call(body) {
    var out = doPost({
      parameter: {},
      postData: { contents: JSON.stringify(body), type: 'application/json' }
    });
    return JSON.parse(out.getContent());
  }

  // 1. transport + dispatch, no credentials required
  var health = call({ action: 'health' });
  step('health', health);
  if (!health.ok) {
    report.ok = false;
    return report;
  }

  // 2. rejection path must be a clean envelope, not an exception
  var bad = call({
    action: 'login', username: '__nonexistent__', password: 'x', device_id: 'not-a-device'
  });
  step('rejection_envelope', bad);
  if (bad.ok !== false || !bad.code) {
    report.ok = false;
  }

  if (!username) {
    var users = readTable(SHEETS.USERS);
    if (users.length) {
      username = asString(users[0].username);
    }
  }
  if (!username || !password) {
    step('note', 'No password supplied, so the success path was not exercised. ' +
      'Re-run as testConnection("user","password") to test login/verify/logout.');
    return report;
  }

  var deviceId = 'DEV-00000000-0000-4000-8000-00000000beef';

  var login = call({
    action: 'login', username: username, password: password, device_id: deviceId
  });
  step('login', { ok: login.ok, code: login.code, has_session: !!login.session });
  if (!login.ok) {
    report.ok = false;
    return report;
  }

  var verify = call({
    action: 'verify_session', token: login.session.token, device_id: deviceId
  });
  step('verify_session', { ok: verify.ok, expires_in: verify.session && verify.session.expires_in });
  if (!verify.ok) {
    report.ok = false;
  }

  var logout = call({
    action: 'logout', token: login.session.token, username: username, device_id: deviceId
  });
  step('logout', { ok: logout.ok });
  if (!logout.ok) {
    report.ok = false;
  }

  // The token must be dead after logout.
  var after = call({
    action: 'verify_session', token: login.session.token, device_id: deviceId
  });
  step('verify_after_logout', { ok: after.ok, code: after.code });
  if (after.ok) {
    report.ok = false;
    step('FAILURE', 'token still valid after logout');
  }

  return report;
}
/**
 * Self-check for a partially pasted file.
 *
 * Pasting 2,700 lines on a phone goes wrong in one specific way: the editor
 * keeps a truncated region and the missing functions only surface later as
 * "something is not a function", which never says WHICH thing.
 *
 * Run this in the Apps Script editor after pasting. It names what is absent.
 * It is read-only and safe to run at any time, including in production.
 *
 * @return {Object} {complete: boolean, missing_functions: Array, missing_config: Array, function_count: number}
 */
function SELFCHECK_verifyPaste() {
  var expectedFunctions = [
    'ADMIN_createUser',
    'ADMIN_health',
    'ADMIN_listDevices',
    'ADMIN_listUsers',
    'ADMIN_purge',
    'ADMIN_releaseAllDeviceSlots',
    'ADMIN_restoreDevice',
    'ADMIN_revokeDevice',
    'ADMIN_setDeviceLimit',
    'ADMIN_setPassword',
    'ADMIN_setUserStatus',
    'BackendError',
    'RUN_createUser',
    'RUN_health',
    'RUN_install',
    'RUN_listDevices',
    'RUN_listUsers',
    'RUN_purge',
    'RUN_releaseAllDeviceSlots',
    'RUN_selfcheck',
    'RUN_setPassword',
    'RUN_testConnection',
    'SELFCHECK_verifyPaste',
    'SETUP_install',
    'asInt',
    'asString',
    'assertReasonableString',
    'buildSessionPayload',
    'bytesToHex',
    'clearLockoutNotes',
    'coerceConfigValue',
    'deleteRowByNumber',
    'digestToBytes',
    'doGet',
    'doPost',
    'errorToResponse',
    'extractClientIp',
    'extractUserAgent',
    'failureResponse',
    'filterRows',
    'findActiveDevicesForUser',
    'findDevice',
    'findLiveSessionsForUser',
    'findRow',
    'findSessionByToken',
    'findUserById',
    'findUserByUsername',
    'getScriptProperty',
    'getSheetOrThrow',
    'handleLogin',
    'handleLogout',
    'handleVerifySession',
    'hashCorrelator',
    'hashPassword',
    'hashToken',
    'hexToBytes',
    'hmacHex',
    'insertRow',
    'installDailyPurgeTrigger',
    'invalidateLookupCache',
    'isActionAllowed',
    'isHttpsRequest',
    'isValidDeviceId',
    'jsonOutput',
    'loadConfig',
    'logInternal',
    'logResult',
    'mergeNote',
    'newEventId',
    'newRequestId',
    'newSaltHex',
    'newSessionId',
    'newToken',
    'newUuid',
    'normaliseUsername',
    'nowMs',
    'padResponseTime',
    'parseRequestBody',
    'parseTime',
    'randomBytes',
    'readConfigSheetRaw',
    'readTable',
    'recordFailedLoginAttempt',
    'registerOrTouchDevice',
    'releaseDeviceSlot',
    'releaseDeviceSlotForUser',
    'remainingLockSeconds',
    'requireTokenPepper',
    'revokeAllSessionsForUser',
    'revokeSessionRow',
    'rowMatches',
    'safeEquals',
    'successResponse',
    'testConnection',
    'toBooleanLoose',
    'toIso',
    'updateRowByNumber',
    'verifyPassword',
    'writeAudit',
    'writeDashboardSheet',
    'writeReadmeSheet'
  ];

  var expectedConfig = [
    'COLUMNS',
    'CONFIG_DEFAULTS',
    'DEFAULT_PBKDF2_ITERATIONS',
    'DEVICE_ID_PATTERN',
    'ERROR_CODES',
    'LOCK_NAME',
    'LOCK_WAIT_MS',
    'MAX_FIELD_LENGTH',
    'MIN_PBKDF2_ITERATIONS',
    'REQUIRED_ACTIONS',
    'REQUIRED_SHEETS',
    'SETTINGS',
    'SHEETS',
    'TOKEN_BYTES',
    'TOKEN_PREFIX'
  ];

  var missingFunctions = [];
  var missingConfig = [];

  for (var i = 0; i < expectedConfig.length; i++) {
    var name = expectedConfig[i];
    var present;
    try {
      present = eval('typeof ' + name) !== 'undefined';
    } catch (err) {
      present = false;
    }
    if (!present) {
      missingConfig.push(name);
    }
  }

  for (var f = 0; f < expectedFunctions.length; f++) {
    var fn = expectedFunctions[f];
    if (typeof this[fn] !== 'function' && typeof globalThis[fn] !== 'function') {
      missingFunctions.push(fn);
    }
  }

  var complete = missingFunctions.length === 0 && missingConfig.length === 0;
  var report = {
    complete: complete,
    function_count: expectedFunctions.length,
    missing_functions: missingFunctions,
    missing_config: missingConfig
  };

  if (complete) {
    Logger.log('SELFCHECK: COMPLETE — all ' + expectedFunctions.length + ' functions and ' +
      expectedConfig.length + ' config objects are present. You can run SETUP_install.');
  } else {
    Logger.log('SELFCHECK: INCOMPLETE');
    if (missingFunctions.length) {
      Logger.log('Missing functions (' + missingFunctions.length + '): ' + missingFunctions.join(', '));
    }
    if (missingConfig.length) {
      Logger.log('Missing config (' + missingConfig.length + '): ' + missingConfig.join(', '));
    }
    Logger.log('The paste is truncated. Re-paste the whole Code.gs, or paste again from the ' +
      'first missing item onward.');
  }
  return report;
}

// ---------------------------------------------------------------------------
// Diagnostic wrappers.
//
// The Apps Script editor DISCARDS the return value of a function you run from
// the toolbar: the execution log shows only what was passed to Logger.log. All
// the ADMIN_* functions returned their reports without logging them, so running
// ADMIN_health() produced two lines — "started" and "completed" — and no result.
// A diagnostic you cannot read is not a diagnostic.
//
// These wrappers return the same value AND log it. Use RUN_* from the editor;
// keep calling ADMIN_* directly from your own code.
// ---------------------------------------------------------------------------

/** Logs any value as pretty JSON and returns it unchanged. */
function logResult(label, value) {
  try {
    Logger.log(label + '\n' + JSON.stringify(value, null, 2));
  } catch (err) {
    Logger.log(label + ' ' + String(value));
  }
  return value;
}

function RUN_health() { return logResult('ADMIN_health', ADMIN_health()); }
function RUN_listUsers() { return logResult('ADMIN_listUsers', ADMIN_listUsers()); }
function RUN_selfcheck() { return logResult('SELFCHECK_verifyPaste', SELFCHECK_verifyPaste()); }
function RUN_purge() { return logResult('ADMIN_purge', ADMIN_purge()); }

function RUN_createUser() {
  return logResult('ADMIN_createUser', ADMIN_createUser({
    username: 'admin',
    password: 'CHANGE-THIS-PASSWORD-NOW',
    displayName: 'Administrator',
    role: 'admin',
    maxDevices: 2
  }));
}

function RUN_setPassword() {
  // Edit the two values, then run.
  return logResult('ADMIN_setPassword', ADMIN_setPassword('admin', 'NEW-PASSWORD-HERE'));
}

function RUN_listDevices() {
  return logResult('ADMIN_listDevices', ADMIN_listDevices('admin'));
}

function RUN_releaseAllDeviceSlots() {
  return logResult('ADMIN_releaseAllDeviceSlots', ADMIN_releaseAllDeviceSlots('admin'));
}

function RUN_install() { return logResult('SETUP_install', SETUP_install()); }

function RUN_testConnection() {
  // Edit the password before running.
  return logResult('testConnection', testConnection('admin', 'YOUR-PASSWORD-HERE'));
}

// ---------------------------------------------------------------------------
// OPERATOR MENU — one task per function, no editing required.
//
// Apps Script has no runtime input: you cannot ask a function for a password.
// The only way to supply one is to type it into a file, and doing that on a
// phone is where the last failure came from — the password placeholder was left
// unchanged and RUN_testConnection spent a login attempt on the literal string
// 'YOUR-PASSWORD-HERE', which also counts toward the lockout threshold.
//
// So each task owns EXACTLY ONE password slot, in its own function, on its own
// line, next to the task name. One edit, one place to get right, no shared
// placeholder to leave stale.
//
// CHANGE THE PASSWORD LINE, THEN RUN THE FUNCTION. Nothing else.
// ---------------------------------------------------------------------------

/** @type {string} Password used by RUN_menu_createAdmin. */
var TASK_CREATE_ADMIN_PASSWORD = 'CHANGE-THIS-PASSWORD-NOW';

/** @type {string} Password used by RUN_menu_setPassword. */
var TASK_SET_PASSWORD_NEW = 'CHANGE-THIS-PASSWORD-NOW';

/** @type {string} Password used by RUN_menu_testLogin. */
var TASK_TEST_PASSWORD = 'CHANGE-THIS-PASSWORD-NOW';

/** Placeholder value that must never reach a real login attempt. */
var TASK_PLACEHOLDER = 'CHANGE-THIS-PASSWORD-NOW';

/**
 * Refuses to run a task whose password slot was left at the placeholder,
 * instead of burning a login attempt and eating into LOCKOUT_THRESHOLD.
 */
function requireTaskPassword(value, slotName) {
  var password = value === null || value === undefined ? '' : String(value);
  if (!password || password === TASK_PLACEHOLDER) {
    throw new Error(
      'STOPPED BEFORE ANYTHING HAPPENED: ' + slotName + ' still says the placeholder.\n' +
      'Open this file, change that line to your real password, save, then run again.\n' +
      'No login attempt was made and nothing was changed.'
    );
  }
  return password;
}

/** 1. Create the admin account. Change the password line above, then run. */
function RUN_menu_createAdmin() {
  var password = requireTaskPassword(TASK_CREATE_ADMIN_PASSWORD, 'TASK_CREATE_ADMIN_PASSWORD');
  return logResult('RUN_menu_createAdmin', ADMIN_createUser({
    username: 'admin',
    password: password,
    displayName: 'Administrator',
    role: 'admin',
    maxDevices: 2
  }));
}

/** 2. Set the admin password. Change the password line above, then run. */
function RUN_menu_setPassword() {
  var password = requireTaskPassword(TASK_SET_PASSWORD_NEW, 'TASK_SET_PASSWORD_NEW');
  return logResult('RUN_menu_setPassword', ADMIN_setPassword('admin', password));
}

/** 3. Test a real login/verify/logout. Change the password line above, then run. */
function RUN_menu_testLogin() {
  var password = requireTaskPassword(TASK_TEST_PASSWORD, 'TASK_TEST_PASSWORD');
  return logResult('RUN_menu_testLogin', testConnection('admin', password));
}
