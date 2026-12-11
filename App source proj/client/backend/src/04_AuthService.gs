/**
 * GamalTankCalc — Authentication Backend
 * FILE: 04_AuthService.gs
 * Purpose: login, verify_session, logout. All policy decisions live here.
 *
 * Contract (fixed by the Android client, do not change without a client release):
 *   login            {action, username, password, device_id}
 *   verify_session   {action, token, device_id}
 *   logout           {action, token, username, device_id}
 *   success -> {ok:true, message, session:{token, expires_in, user_id, username,
 *                                           device_id, max_devices}}
 *   failure -> {ok:false, code, message}
 *
 * POLICY SUMMARY
 *  - A device slot is consumed only by a successful login. Merely attempting a
 *    login never registers a device, so an attacker cannot exhaust a victim's
 *    slots by spraying attempts.
 *  - INVALID_CREDENTIALS and DEVICE_LIMIT_REACHED never revoke anything. They
 *    are login-time refusals.
 *  - verify_session distinguishes explicit revocation (session is destroyed)
 *    from a device-level block (ACCESS_REVOKED).
 *  - logout always succeeds locally on the client; the server releases the
 *    device slot even if the token was already dead, so a lost token cannot
 *    permanently occupy a slot.
 */

/**
 * Handles `login`.
 * @param {Object} body parsed request body
 * @param {Object} ctx {requestId, config, startedAt, ip, userAgent}
 * @return {Object} response envelope
 */
function handleLogin(body, ctx) {
  var config = ctx.config;
  var username = asString(body.username);
  var password = body.password === null || body.password === undefined ? '' : String(body.password);
  var deviceId = asString(body.device_id);

  // --- input validation (cheap, before any hashing) ------------------------
  if (!username || !password) {
    throw new BackendError(
      ERROR_CODES.INVALID_CREDENTIALS,
      'Incorrect username or password.'
    );
  }
  assertReasonableString(username, 'username');
  if (password.length > MAX_FIELD_LENGTH) {
    throw new BackendError(ERROR_CODES.INVALID_CREDENTIALS, 'Incorrect username or password.');
  }
  if (config.REQUIRE_DEVICE_ID && !isValidDeviceId(deviceId)) {
    // A missing device id is a client defect, not a credential problem.
    throw new BackendError(
      ERROR_CODES.UNAUTHORIZED,
      'A valid device_id is required.'
    );
  }

  var user = findUserByUsername(username);

  // Uniform failure for "no such user" and "wrong password". Same message, same
  // code, and the caller pads the response time so the two are indistinguishable.
  if (!user) {
    recordFailedLoginAttempt(username, 'no_such_user', ctx);
    throw new BackendError(ERROR_CODES.INVALID_CREDENTIALS, 'Incorrect username or password.');
  }

  var status = asString(user.status).toLowerCase();
  if (status === 'disabled' || status === 'suspended') {
    writeAudit({
      event: 'login', username: username, userId: user.user_id, deviceId: deviceId,
      result: 'denied', code: ERROR_CODES.ACCOUNT_DISABLED, requestId: ctx.requestId
    });
    throw new BackendError(
      ERROR_CODES.ACCOUNT_DISABLED,
      'This account is disabled. Contact your administrator.'
    );
  }

  // --- lockout check --------------------------------------------------------
  var lockRemaining = remainingLockSeconds(user, config);
  if (lockRemaining > 0) {
    writeAudit({
      event: 'login', username: username, userId: user.user_id, deviceId: deviceId,
      result: 'locked', code: ERROR_CODES.INVALID_CREDENTIALS, requestId: ctx.requestId,
      detail: 'lockout active'
    });
    throw new BackendError(
      ERROR_CODES.INVALID_CREDENTIALS,
      'Too many failed attempts. Try again in ' + Math.ceil(lockRemaining / 60) + ' minute(s).'
    );
  }

  // --- password -------------------------------------------------------------
  var iterations = asInt(user.password_iterations, DEFAULT_PBKDF2_ITERATIONS);
  var ok = verifyPassword(password, asString(user.password_salt), iterations, asString(user.password_hash));
  if (!ok) {
    recordFailedLoginAttempt(username, 'bad_password', ctx);
    throw new BackendError(ERROR_CODES.INVALID_CREDENTIALS, 'Incorrect username or password.');
  }

  // --- device slot ----------------------------------------------------------
  var maxDevices = asInt(user.max_devices, config.MAX_DEVICES_DEFAULT);
  if (maxDevices < 1) {
    maxDevices = 1;
  }
  var device = findDevice(deviceId);

  if (device && normaliseUsername(device.username) !== normaliseUsername(username)) {
    // The same physical install claiming a different account: refuse rather
    // than silently rebinding, which would let one install shadow another.
    writeAudit({
      event: 'login', username: username, userId: user.user_id, deviceId: deviceId,
      result: 'denied', code: ERROR_CODES.DEVICE_MISMATCH, requestId: ctx.requestId,
      detail: 'device bound to another account'
    });
    throw new BackendError(
      ERROR_CODES.DEVICE_MISMATCH,
      'This device is registered to a different account.'
    );
  }

  if (device && asString(device.status).toLowerCase() === 'revoked') {
    writeAudit({
      event: 'login', username: username, userId: user.user_id, deviceId: deviceId,
      result: 'denied', code: ERROR_CODES.ACCESS_REVOKED, requestId: ctx.requestId
    });
    throw new BackendError(
      ERROR_CODES.ACCESS_REVOKED,
      'Access for this device was revoked by an administrator.'
    );
  }

  // A 'released' device (previous logout) is a free, reusable slot: not a new
  // device, so it does not consume another seat, and not revoked, so it is
  // allowed back in. Everything else counts as a fresh registration.
  var isKnownDevice = !!device && asString(device.status).toLowerCase() === 'active';
  if (!isKnownDevice) {
    var active = findActiveDevicesForUser(user.user_id);
    if (active.length >= maxDevices) {
      writeAudit({
        event: 'login', username: username, userId: user.user_id, deviceId: deviceId,
        result: 'denied', code: ERROR_CODES.DEVICE_LIMIT_REACHED, requestId: ctx.requestId,
        detail: active.length + '/' + maxDevices
      });
      throw new BackendError(
        ERROR_CODES.DEVICE_LIMIT_REACHED,
        'This account has reached its device limit (' + maxDevices + ').'
      );
    }
  }

  // --- issue the session ----------------------------------------------------
  var ttl = asInt(user.session_ttl_seconds, config.SESSION_TTL_SECONDS);
  if (ttl <= 0) {
    ttl = config.SESSION_TTL_SECONDS;
  }
  if (ttl > config.SESSION_TTL_MAX_SECONDS) {
    ttl = config.SESSION_TTL_MAX_SECONDS;
  }

  var token = newToken();
  var now = nowMs();
  var sessionId = newSessionId();

  insertRow(SHEETS.SESSIONS, {
    session_id: sessionId,
    token_hash: hashToken(token),
    user_id: user.user_id,
    username: user.username,
    device_id: deviceId,
    issued_at: toIso(now),
    expires_at: toIso(now + ttl * 1000),
    revoked_at: '',
    revoked_reason: '',
    last_seen_at: toIso(now),
    ip_hash: hashCorrelator(ctx.ip),
    user_agent_hash: hashCorrelator(ctx.userAgent)
  });

  registerOrTouchDevice(device, user, deviceId, now);

  updateRowByNumber(SHEETS.USERS, user.__row, {
    last_login_at: toIso(now),
    updated_at: toIso(now),
    notes: clearLockoutNotes(user.notes)
  });

  writeAudit({
    event: 'login', username: user.username, userId: user.user_id, deviceId: deviceId,
    result: 'success', requestId: ctx.requestId,
    detail: 'new_device=' + (!isKnownDevice) + ' session=' + sessionId
  });

  return successResponse('Authenticated', buildSessionPayload(token, ttl, user, deviceId, maxDevices));
}

/**
 * Handles `verify_session`.
 * @param {Object} body
 * @param {Object} ctx
 * @return {Object}
 */
function handleVerifySession(body, ctx) {
  var config = ctx.config;
  var token = asString(body.token);
  var deviceId = asString(body.device_id);

  if (!token) {
    throw new BackendError(ERROR_CODES.UNAUTHORIZED, 'A session token is required.');
  }
  if (config.REQUIRE_DEVICE_ID && !isValidDeviceId(deviceId)) {
    throw new BackendError(ERROR_CODES.UNAUTHORIZED, 'A valid device_id is required.');
  }

  var session = findSessionByToken(token);
  if (!session) {
    // Unknown token: indistinguishable from a forged one.
    throw new BackendError(ERROR_CODES.UNAUTHORIZED, 'Session is not valid.');
  }

  // Device binding is checked before anything else: a token lifted from a
  // backup and replayed on another install must not verify.
  if (asString(session.device_id) !== deviceId) {
    writeAudit({
      event: 'verify_session', username: asString(session.username),
      userId: asString(session.user_id), deviceId: deviceId,
      result: 'denied', code: ERROR_CODES.DEVICE_MISMATCH, requestId: ctx.requestId,
      detail: 'device_id does not match session'
    });
    throw new BackendError(
      ERROR_CODES.DEVICE_MISMATCH,
      'This session belongs to a different device.'
    );
  }

  // ORDER MATTERS. Administrative blocks are diagnosed before the generic
  // "session revoked" case, because ADMIN_revokeDevice deliberately revokes the
  // device's sessions too. Checking revoked_at first would report every admin
  // ban as SESSION_EXPIRED and the client would tell the user to "sign in
  // again" instead of "access was revoked" — a materially wrong instruction.
  var device = findDevice(deviceId);
  if (device && asString(device.status).toLowerCase() === 'revoked') {
    if (asString(session.revoked_at) === '') {
      revokeSessionRow(session, 'device_revoked');
    }
    writeAudit({
      event: 'verify_session', username: asString(session.username),
      userId: asString(session.user_id), deviceId: deviceId,
      result: 'denied', code: ERROR_CODES.ACCESS_REVOKED, requestId: ctx.requestId
    });
    throw new BackendError(
      ERROR_CODES.ACCESS_REVOKED,
      'Access for this device was revoked by an administrator.'
    );
  }

  var user = findUserById(session.user_id);
  if (!user) {
    revokeSessionRow(session, 'user_deleted');
    throw new BackendError(ERROR_CODES.UNAUTHORIZED, 'Session is not valid.');
  }
  var status = asString(user.status).toLowerCase();
  if (status === 'disabled' || status === 'suspended') {
    if (asString(session.revoked_at) === '') {
      revokeSessionRow(session, 'account_disabled');
    }
    writeAudit({
      event: 'verify_session', username: asString(session.username),
      userId: asString(session.user_id), deviceId: deviceId,
      result: 'denied', code: ERROR_CODES.ACCOUNT_DISABLED, requestId: ctx.requestId
    });
    throw new BackendError(ERROR_CODES.ACCOUNT_DISABLED, 'This account is disabled.');
  }

  if (asString(session.revoked_at) !== '') {
    throw new BackendError(
      ERROR_CODES.SESSION_EXPIRED,
      'This session was revoked (' + (asString(session.revoked_reason) || 'revoked') + ').'
    );
  }

  var expiresAt = parseTime(session.expires_at);
  var now = nowMs();
  if (expiresAt <= now) {
    throw new BackendError(ERROR_CODES.SESSION_EXPIRED, 'This session has expired.');
  }

  updateRowByNumber(SHEETS.SESSIONS, session.__row, { last_seen_at: toIso(now) });
  if (device) {
    updateRowByNumber(SHEETS.DEVICES, device.__row, { last_seen_at: toIso(now) });
  }

  writeAudit({
    event: 'verify_session', username: asString(session.username),
    userId: asString(session.user_id), deviceId: deviceId,
    result: 'success', requestId: ctx.requestId
  });

  // ── Contract note (Assumption A1 in the client report) ────────────────────
  // The Android client accepts EITHER a bare {"ok":true} OR a full session
  // envelope from verify_session. This backend returns the full envelope so the
  // client can refresh its locally stored expiry and keep offline access
  // correctly bounded. The remaining lifetime is reported, never extended.
  var remainingSeconds = Math.max(1, Math.floor((expiresAt - now) / 1000));
  var maxDevices = asInt(user.max_devices, config.MAX_DEVICES_DEFAULT);
  return successResponse(
    'Session is valid',
    buildSessionPayload(token, remainingSeconds, user, deviceId, maxDevices)
  );
}

/**
 * Handles `logout`.
 *
 * Local cleanup on the client is unconditional; this handler tries hard to make
 * the server agree. A token that is already dead still releases its device slot,
 * because a user who lost their device (and therefore the token) must be able to
 * recover the slot by signing in again from elsewhere and signing out.
 *
 * @param {Object} body
 * @param {Object} ctx
 * @return {Object}
 */
function handleLogout(body, ctx) {
  var token = asString(body.token);
  var username = asString(body.username);
  var deviceId = asString(body.device_id);

  if (!token) {
    throw new BackendError(ERROR_CODES.UNAUTHORIZED, 'A session token is required.');
  }

  var session = findSessionByToken(token);
  var now = nowMs();

  if (session) {
    var boundDevice = asString(session.device_id);
    // A logout claiming a different device than the session is bound to is
    // either a bug or an attempt to revoke someone else's session.
    if (boundDevice && deviceId && boundDevice !== deviceId) {
      throw new BackendError(
        ERROR_CODES.DEVICE_MISMATCH,
        'This session belongs to a different device.'
      );
    }
    if (username && normaliseUsername(session.username) !== normaliseUsername(username)) {
      throw new BackendError(ERROR_CODES.DEVICE_MISMATCH, 'This session belongs to a different account.');
    }

    if (asString(session.revoked_at) === '') {
      revokeSessionRow(session, 'logout');
    }
    releaseDeviceSlot(session.device_id, 'logout');
    writeAudit({
      event: 'logout', username: asString(session.username),
      userId: asString(session.user_id), deviceId: deviceId,
      result: 'success', requestId: ctx.requestId
    });
    return successResponse('Signed out');
  }

  // Token not found. If the client can prove which device it is, release the
  // slot anyway so a stale token cannot permanently occupy a device seat.
  if (username && isValidDeviceId(deviceId)) {
    var user = findUserByUsername(username);
    if (user) {
      releaseDeviceSlotForUser(user.user_id, deviceId, 'logout_stale_token');
      writeAudit({
        event: 'logout', username: username, userId: user.user_id, deviceId: deviceId,
        result: 'success', requestId: ctx.requestId, detail: 'stale token, slot released'
      });
      return successResponse('Signed out');
    }
  }

  writeAudit({
    event: 'logout', username: username, deviceId: deviceId,
    result: 'noop', code: ERROR_CODES.UNAUTHORIZED, requestId: ctx.requestId
  });
  return successResponse('Signed out');
}

// ---------------------------------------------------------------------------
// internal helpers
// ---------------------------------------------------------------------------

/**
 * Builds the session object the client parses. Field names are contractual.
 * @param {string} token
 * @param {number} expiresInSeconds
 * @param {Object} user
 * @param {string} deviceId
 * @param {number} maxDevices
 * @return {Object}
 */
function buildSessionPayload(token, expiresInSeconds, user, deviceId, maxDevices) {
  return {
    token: token,
    expires_in: expiresInSeconds,
    user_id: asString(user.user_id),
    username: asString(user.username),
    device_id: deviceId,
    max_devices: maxDevices
  };
}

/**
 * Registers a brand-new device or refreshes an existing one.
 * @param {Object|null} device
 * @param {Object} user
 * @param {string} deviceId
 * @param {number} now
 */
function registerOrTouchDevice(device, user, deviceId, now) {
  if (device) {
    // Covers both the 'active' case and the 'released' case (returning after a
    // logout). A 'revoked' device never reaches here; login rejects it earlier.
    updateRowByNumber(SHEETS.DEVICES, device.__row, {
      status: 'active',
      revoked_at: '',
      revoked_reason: '',
      last_seen_at: toIso(now),
      last_login_at: toIso(now),
      username: user.username,
      user_id: user.user_id,
      login_count: asInt(device.login_count, 0) + 1
    });
    return;
  }
  insertRow(SHEETS.DEVICES, {
    device_id: deviceId,
    user_id: user.user_id,
    username: user.username,
    first_seen_at: toIso(now),
    last_seen_at: toIso(now),
    last_login_at: toIso(now),
    label: '',
    status: 'active',
    revoked_at: '',
    revoked_reason: '',
    login_count: 1
  });
}

/**
 * Releases a device slot held by a user-initiated logout.
 *
 * CRITICAL: this must NOT mark the device 'revoked'. Revocation is an
 * administrator action meaning "this install is banned" — a permanent block
 * that refuses every future login from that device_id. Logout is the user
 * exercising their own right to leave; the device must be free to sign in
 * again immediately. Conflating the two would permanently brick the install
 * after a single sign-out, which is exactly the bug this separation prevents.
 *
 * The row is retained (status 'released') so the device history survives for
 * auditing, while activeDevicesForUser() no longer counts it.
 *
 * @param {string} deviceId
 * @param {string} reason
 */
function releaseDeviceSlot(deviceId, reason) {
  var device = findDevice(deviceId);
  if (!device) {
    return;
  }
  var status = asString(device.status).toLowerCase();
  if (status === 'released' || status === 'revoked') {
    // An admin revocation must never be downgraded by a user logout.
    return;
  }
  updateRowByNumber(SHEETS.DEVICES, device.__row, {
    status: 'released',
    revoked_at: toIso(nowMs()),
    revoked_reason: reason
  });
}

/**
 * Releases a device slot only if it belongs to the given user.
 * @param {string} userId
 * @param {string} deviceId
 * @param {string} reason
 */
function releaseDeviceSlotForUser(userId, deviceId, reason) {
  var device = findDevice(deviceId);
  if (!device) {
    return;
  }
  if (asString(device.user_id) !== asString(userId)) {
    return;
  }
  releaseDeviceSlot(deviceId, reason);
}

/**
 * Marks a session row revoked.
 * @param {Object} session
 * @param {string} reason
 */
function revokeSessionRow(session, reason) {
  updateRowByNumber(SHEETS.SESSIONS, session.__row, {
    revoked_at: toIso(nowMs()),
    revoked_reason: reason
  });
}

/**
 * Counts recent failures and, past the threshold, stamps a lock into notes.
 * Failure history is kept in the AuditLog rather than a per-user counter column,
 * so the Users sheet stays a clean, human-editable table.
 * @param {string} username
 * @param {string} reason
 * @param {Object} ctx
 */
function recordFailedLoginAttempt(username, reason, ctx) {
  writeAudit({
    event: 'login', username: username, result: 'failure',
    code: ERROR_CODES.INVALID_CREDENTIALS, requestId: ctx.requestId, detail: reason
  });

  var config = ctx.config;
  var windowStart = nowMs() - config.LOCKOUT_WINDOW_SECONDS * 1000;
  var failures = 0;
  try {
    var rows = readTable(SHEETS.AUDIT);
    var target = normaliseUsername(username);
    for (var i = rows.length - 1; i >= 0; i--) {
      var row = rows[i];
      var ts = parseTime(row.timestamp);
      if (ts < windowStart) {
        break; // rows are append-only and therefore time-ordered
      }
      if (asString(row.event) !== 'login') {
        continue;
      }
      if (normaliseUsername(row.username) !== target) {
        continue;
      }
      if (asString(row.result) === 'failure') {
        failures++;
      }
    }
  } catch (err) {
    return; // auditing failure must not block the response
  }

  if (failures + 1 >= config.LOCKOUT_THRESHOLD) {
    var user = findUserByUsername(username);
    if (user) {
      var lockUntil = nowMs() + config.LOCKOUT_DURATION_SECONDS * 1000;
      var marker = 'LOCKED_UNTIL=' + toIso(lockUntil);
      updateRowByNumber(SHEETS.USERS, user.__row, {
        notes: mergeNote(asString(user.notes), marker)
      });
      logInternal(ctx.requestId, 'lockout_triggered', username, { until: toIso(lockUntil) });
    }
  }
}

/**
 * @param {Object} user
 * @param {Object} config
 * @return {number} seconds remaining on an active lock, 0 when not locked
 */
function remainingLockSeconds(user, config) {
  var notes = asString(user.notes);
  var marker = 'LOCKED_UNTIL=';
  var idx = notes.indexOf(marker);
  if (idx < 0) {
    return 0;
  }
  var tail = notes.substring(idx + marker.length);
  var end = tail.indexOf(';');
  var stamp = end >= 0 ? tail.substring(0, end) : tail;
  var until = parseTime(stamp);
  if (!until) {
    return 0;
  }
  var remaining = until - nowMs();
  if (remaining <= 0) {
    return 0;
  }
  // Cap so a corrupt timestamp cannot lock a user out indefinitely.
  return Math.min(remaining / 1000, config.LOCKOUT_DURATION_SECONDS);
}

/**
 * @param {string} notes
 * @return {string} notes with any lock marker removed
 */
function clearLockoutNotes(notes) {
  var s = asString(notes);
  var marker = 'LOCKED_UNTIL=';
  var idx = s.indexOf(marker);
  if (idx < 0) {
    return s;
  }
  var tail = s.substring(idx);
  var end = tail.indexOf(';');
  if (end >= 0) {
    return asString(s.substring(0, idx) + tail.substring(end + 1)).replace(/^;+|;+$/g, '');
  }
  return asString(s.substring(0, idx));
}

/**
 * Adds or replaces a semicolon-delimited marker in a notes cell.
 * @param {string} notes
 * @param {string} marker
 * @return {string}
 */
function mergeNote(notes, marker) {
  var key = marker.split('=')[0] + '=';
  var parts = asString(notes).split(';');
  var kept = [];
  for (var i = 0; i < parts.length; i++) {
    var part = asString(parts[i]);
    if (part && part.indexOf(key) !== 0) {
      kept.push(part);
    }
  }
  kept.push(marker);
  return kept.join(';');
}
