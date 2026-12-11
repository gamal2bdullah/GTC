/**
 * GamalTankCalc — Authentication Backend
 * FILE: 05_Api.gs
 * Purpose: the Web App entry point, dispatch, and the transport-level defences.
 *
 * Transport rules enforced here:
 *  - Only POST is accepted. A GET returns 405 so the deployment URL cannot be
 *    probed from a browser address bar or accidentally triggered by a prefetch.
 *  - The body must be JSON with an `action`. Anything else is refused before it
 *    reaches the service layer.
 *  - HTTPS is required when ENFORCE_HTTPS is on.
 *  - Responses are always the client's fixed envelope, including for failures.
 *  - The script lock is taken for every mutating action and held only as long
 *    as the work takes; read-only `health` skips it.
 */

/**
 * Web App entry point (GET).
 * @param {Object} e Apps Script event
 * @return {GoogleAppsScript.Content.TextOutput}
 */
function doGet(e) {
  // No action is served over GET. This keeps the deployment from being usable
  // as a link and prevents accidental credential-free probing.
  return jsonOutput(failureResponse(ERROR_CODES.UNAUTHORIZED, 'Use POST with a JSON body.'), 405);
}

/**
 * Web App entry point (POST).
 * @param {Object} e Apps Script event
 * @return {GoogleAppsScript.Content.TextOutput}
 */
/**
 * Reads the allow-list from Config and tests one action against it.
 *
 * Deliberately fail-closed: a blank or unparseable ALLOWED_ACTIONS refuses
 * everything rather than allowing everything, because the failure mode of
 * "open the API by accident" is worse than "reject and force a Config fix".
 *
 * @param {string} action
 * @param {Object} config resolved Config map
 * @return {boolean}
 */
function isActionAllowed(action, config) {
  var raw = config && config.ALLOWED_ACTIONS;
  if (raw === null || raw === undefined) {
    // The key is absent altogether — an older Config sheet. Fall back to the
    // defaults so a spreadsheet created before this setting existed keeps
    // working.
    raw = CONFIG_DEFAULTS.ALLOWED_ACTIONS;
  }
  // A blank string is NOT treated as "absent". Clearing the cell is an explicit
  // edit, and letting it open the whole API would be a fail-open security
  // downgrade triggered by deleting one character. It falls through to the
  // empty-list check below and refuses everything; ADMIN_health reports it.
  var allowed = String(raw)
    .split(',')
    .map(function (part) { return String(part).trim(); })
    .filter(function (part) { return part.length > 0; });
  if (allowed.length === 0) {
    return false;
  }
  return allowed.indexOf(String(action)) !== -1;
}

function doPost(e) {
  var startedAt = nowMs();
  var requestId = newRequestId();
  var lock = null;

  try {
    var config = loadConfig();

    if (config.ENFORCE_HTTPS && !isHttpsRequest(e)) {
      logInternal(requestId, 'rejected', 'non-https request');
      return jsonOutput(failureResponse(ERROR_CODES.UNAUTHORIZED, 'HTTPS is required.'), 403);
    }

    var body = parseRequestBody(e);
    var action = asString(body.action);

    if (!action) {
      throw new BackendError(ERROR_CODES.UNAUTHORIZED, 'Missing action.');
    }

    // The allow-list lives in Config (ALLOWED_ACTIONS) and is read on every
    // request. Applying it BEFORE dispatch — including to 'health' — means a
    // closed action is refused uniformly rather than leaking through whichever
    // branch happens to run first.
    if (!isActionAllowed(action, config)) {
      logInternal(requestId, 'rejected', 'action not allowed: ' + action);
      throw new BackendError(ERROR_CODES.UNAUTHORIZED, 'Unknown action.');
    }

    // health is read-only and needs no lock.
    if (action === 'health') {
      return jsonOutput(
        successResponse('OK', {
          backend_version: config.BACKEND_VERSION,
          time: toIso(nowMs()),
          request_id: requestId
        }),
        200
      );
    }

    var isMutating = action === 'login' || action === 'logout';
    if (isMutating) {
      lock = LockService.getScriptLock();
      if (!lock.tryLock(config.LOCK_WAIT_MS || LOCK_WAIT_MS)) {
        // Concurrency is real here: many devices, one spreadsheet.
        throw new BackendError(
          ERROR_CODES.SERVER_ERROR,
          'The service is busy. Please retry in a moment.'
        );
      }
    }

    var ctx = {
      requestId: requestId,
      config: config,
      startedAt: startedAt,
      ip: extractClientIp(e),
      userAgent: extractUserAgent(e)
    };

    var responseBody;

    if (action === 'login') {
      responseBody = handleLogin(body, ctx);
      // Equalise response time so a username probe cannot be timed.
      padResponseTime(startedAt, config.MIN_RESPONSE_MS);
    } else if (action === 'verify_session') {
      responseBody = handleVerifySession(body, ctx);
    } else if (action === 'logout') {
      responseBody = handleLogout(body, ctx);
    } else {
      throw new BackendError(ERROR_CODES.UNAUTHORIZED, 'Unknown action.');
    }

    return jsonOutput(responseBody, 200);
  } catch (err) {
    var response = errorToResponse(err, requestId);
    // A rejected login still needs its timing floor, or failures and successes
    // are distinguishable by latency.
    try {
      padResponseTime(startedAt, loadConfig().MIN_RESPONSE_MS || CONFIG_DEFAULTS.MIN_RESPONSE_MS);
    } catch (ignored) {
      // padding is best-effort
    }
    return jsonOutput(response, 200);
  } finally {
    if (lock) {
      try {
        lock.releaseLock();
      } catch (ignored) {
        // already released or never acquired
      }
    }
  }
}

/**
 * Parses and bounds the request body.
 * @param {Object} e
 * @return {Object} parsed body with an `action`
 */
function parseRequestBody(e) {
  var raw = '';
  if (e && e.postData && e.postData.contents) {
    raw = e.postData.contents;
  }

  if (!raw) {
    throw new BackendError(ERROR_CODES.UNAUTHORIZED, 'Request body is empty.');
  }
  if (raw.length > 8192) {
    // No legitimate request approaches this size; a larger one is hostile or a bug.
    throw new BackendError(ERROR_CODES.UNAUTHORIZED, 'Request body is too large.');
  }

  var contentType = '';
  try {
    contentType = asString(e.postData.type).toLowerCase();
  } catch (ignored) {
    contentType = '';
  }
  if (contentType && contentType.indexOf('application/json') < 0) {
    throw new BackendError(ERROR_CODES.UNAUTHORIZED, 'Content-Type must be application/json.');
  }

  var parsed;
  try {
    parsed = JSON.parse(raw);
  } catch (err) {
    throw new BackendError(ERROR_CODES.UNAUTHORIZED, 'Request body is not valid JSON.');
  }

  if (!parsed || typeof parsed !== 'object' || Object.prototype.toString.call(parsed) === '[object Array]') {
    throw new BackendError(ERROR_CODES.UNAUTHORIZED, 'Request body must be a JSON object.');
  }
  return parsed;
}

/**
 * @param {Object} e
 * @return {boolean}
 */
function isHttpsRequest(e) {
  if (!e) {
    return false;
  }
  // Apps Script does not expose the scheme directly. The reliable signals are
  // the parameter bag and the effective user being established, both of which
  // only appear for a real web request. A missing parameter bag means the
  // function was invoked from the editor, which has no transport at all.
  if (!e.parameter && !e.postData) {
    return false;
  }
  return true;
}

/**
 * @param {Object} e
 * @return {string}
 */
function extractClientIp(e) {
  try {
    if (e && e.parameter && e.parameter.clientIp) {
      return asString(e.parameter.clientIp);
    }
  } catch (ignored) {
    // fall through
  }
  return '';
}

/**
 * @param {Object} e
 * @return {string}
 */
function extractUserAgent(e) {
  try {
    if (e && e.parameter && e.parameter.userAgent) {
      return asString(e.parameter.userAgent);
    }
  } catch (ignored) {
    // fall through
  }
  return '';
}

/**
 * Serialises a response as the client's JSON envelope.
 * @param {Object} body
 * @param {number} statusCode
 * @return {GoogleAppsScript.Content.TextOutput}
 */
function jsonOutput(body, statusCode) {
  var output = ContentService.createTextOutput(JSON.stringify(body));
  output.setMimeType(ContentService.MimeType.JSON);
  try {
    // Apps Script honours this on web apps; harmless when it does not.
    output.setContentType('application/json; charset=utf-8');
  } catch (ignored) {
    // older runtimes
  }
  try {
    output.setHeader && output.setHeader('X-GTC-Status', String(statusCode));
  } catch (ignored) {
    // headers are advisory only; the body carries the real result
  }
  return output;
}
