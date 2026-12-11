/**
 * GamalTankCalc — Authentication Backend
 * FILE: 01_Errors.gs
 * Purpose: the single error type and the response-envelope builders.
 *
 * Every handler returns the exact JSON shape the Android client parses:
 *   success -> {"ok": true,  "message": "...", "session": {...}}
 *   failure -> {"ok": false, "code":  "...", "message": "..."}
 * No extra keys are added; the client treats unknown keys as harmless but the
 * contract is fixed and this file is the only place that decides the shape.
 */

/**
 * Domain error carrying a wire code from ERROR_CODES.
 * @param {string} code one of ERROR_CODES values
 * @param {string=} message human-readable, safe for the client
 * @param {Object=} meta internal diagnostics, never sent to the client
 * @constructor
 */
function BackendError(code, message, meta) {
  this.name = 'BackendError';
  this.code = code || ERROR_CODES.SERVER_ERROR;
  this.message = message || 'Request failed.';
  this.meta = meta || {};
  if (Error.captureStackTrace) {
    Error.captureStackTrace(this, BackendError);
  } else {
    this.stack = new Error(message).stack;
  }
}
BackendError.prototype = Object.create(Error.prototype);
BackendError.prototype.constructor = BackendError;

/**
 * Builds a success envelope.
 * @param {string} message
 * @param {Object=} session optional session payload
 * @return {Object}
 */
function successResponse(message, session) {
  var body = { ok: true, message: message || 'OK' };
  if (session) {
    body.session = session;
  }
  return body;
}

/**
 * Builds a failure envelope.
 * @param {string} code
 * @param {string} message
 * @return {Object}
 */
function failureResponse(code, message) {
  return {
    ok: false,
    code: code || ERROR_CODES.SERVER_ERROR,
    message: message || 'Request failed.'
  };
}

/**
 * Normalises anything thrown during a request into a failure envelope.
 * Internal diagnostics are logged, never returned: the client must not learn
 * whether a username exists, which sheet failed, or what the stack looked like.
 * @param {*} err
 * @param {string} requestId
 * @return {Object}
 */
function errorToResponse(err, requestId) {
  if (err instanceof BackendError) {
    if (err.code === ERROR_CODES.SERVER_ERROR) {
      logInternal(requestId, 'backend_error', err.message, err.meta);
    }
    return failureResponse(err.code, err.message);
  }
  logInternal(requestId, 'unhandled_exception', String(err && err.message ? err.message : err), {
    stack: err && err.stack ? String(err.stack).substring(0, 900) : ''
  });
  // Never leak internal failure detail to the caller.
  return failureResponse(ERROR_CODES.SERVER_ERROR, 'The server could not complete the request.');
}

/**
 * Writes a diagnostic line to the execution log. Deliberately excludes tokens,
 * passwords, and full request bodies.
 * @param {string} requestId
 * @param {string} event
 * @param {string} detail
 * @param {Object=} extra
 */
function logInternal(requestId, event, detail, extra) {
  try {
    var line = '[gtc-auth] ' + requestId + ' ' + event + ' ' + String(detail || '');
    if (extra) {
      line += ' ' + JSON.stringify(extra);
    }
    console.log(line.substring(0, 1800));
  } catch (e) {
    // Logging must never break a request.
  }
}
