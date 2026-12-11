/**
 * GamalTankCalc — Authentication Backend
 * Google Apps Script / Google Sheets
 *
 * FILE: 00_Config.gs
 * Purpose: configuration loading, constants, and the script-properties bridge.
 */

var LOCK_NAME = 'gtc_auth_backend_lock';
var LOCK_WAIT_MS = 25000;

var SHEETS = {
  USERS: 'Users',
  SESSIONS: 'Sessions',
  DEVICES: 'Devices',
  AUDIT: 'AuditLog',
  CONFIG: 'Config',
  DASHBOARD: 'Dashboard',
  README: 'README'
};

var COLUMNS = {
  Users: ['user_id', 'username', 'display_name', 'password_hash', 'password_salt',
          'password_iterations', 'role', 'status', 'max_devices', 'session_ttl_seconds',
          'created_at', 'updated_at', 'last_login_at', 'notes'],
  Sessions: ['session_id', 'token_hash', 'user_id', 'username', 'device_id',
             'issued_at', 'expires_at', 'revoked_at', 'revoked_reason',
             'last_seen_at', 'ip_hash', 'user_agent_hash'],
  Devices: ['device_id', 'user_id', 'username', 'first_seen_at', 'last_seen_at',
            'last_login_at', 'label', 'status', 'revoked_at', 'revoked_reason', 'login_count'],
  AuditLog: ['event_id', 'timestamp', 'event', 'username', 'user_id', 'device_id',
             'result', 'code', 'detail', 'request_id', 'duration_ms'],
  Config: ['key', 'value', 'type', 'notes']
};

var TOKEN_PREFIX = 'gtc_';
var TOKEN_BYTES = 32;

var ERROR_CODES = {
  INVALID_CREDENTIALS: 'INVALID_CREDENTIALS',
  ACCOUNT_DISABLED: 'ACCOUNT_DISABLED',
  DEVICE_LIMIT_REACHED: 'DEVICE_LIMIT_REACHED',
  SESSION_EXPIRED: 'SESSION_EXPIRED',
  DEVICE_MISMATCH: 'DEVICE_MISMATCH',
  ACCESS_REVOKED: 'ACCESS_REVOKED',
  UNAUTHORIZED: 'UNAUTHORIZED',
  NETWORK_ERROR: 'NETWORK_ERROR',
  SERVER_ERROR: 'SERVER_ERROR'
};

var CONFIG_DEFAULTS = {
  PASSWORD_MIN_LENGTH: 10,
  SESSION_TTL_SECONDS: 604800,
  SESSION_TTL_MAX_SECONDS: 34560000,
  MAX_DEVICES_DEFAULT: 1,
  LOCKOUT_THRESHOLD: 5,
  LOCKOUT_WINDOW_SECONDS: 900,
  LOCKOUT_DURATION_SECONDS: 900,
  MIN_RESPONSE_MS: 250,
  AUDIT_RETENTION_DAYS: 90,
  SESSION_PURGE_AFTER_DAYS: 30,
  ENFORCE_HTTPS: true,
  REQUIRE_DEVICE_ID: true,
  SETUP_COMPLETE: false,
  BACKEND_VERSION: '1.0.0',
  /**
   * The actions doPost will dispatch. This is the single source of truth: the
   * dispatcher reads it from Config on every request, so an operator can close
   * an action without a redeploy, and the value in the sheet can never drift
   * from the code that honours it.
   *
   * Both 'health' and 'verify_session' are required for the Android client to
   * work — removing them will silently break sign-in, so the dispatcher warns
   * in the audit log when they are missing rather than only refusing.
   */
  ALLOWED_ACTIONS: 'login,verify_session,logout,health'
};

/**
 * Actions that must remain dispatchable for the client to function. Used to
 * detect a Config edit that would lock everyone out.
 * @const {Array<string>}
 */
var REQUIRED_ACTIONS = ['login', 'verify_session', 'logout', 'health'];

var SETTINGS = {
  SHEET_NAMES: SHEETS,
  SCHEMA: {
    Users: { sheet: SHEETS.USERS, columns: COLUMNS.Users, key: 'user_id' },
    Sessions: { sheet: SHEETS.SESSIONS, columns: COLUMNS.Sessions, key: 'session_id' },
    Devices: { sheet: SHEETS.DEVICES, columns: COLUMNS.Devices, key: 'device_id' },
    AuditLog: { sheet: SHEETS.AUDIT, columns: COLUMNS.AuditLog, key: 'event_id' }
  },
  CONFIG_DEFAULTS: CONFIG_DEFAULTS,
  LOCK_NAME: LOCK_NAME,
  LOCK_WAIT_MS: LOCK_WAIT_MS
};

/**
 * Reads the whole Config sheet into a typed object, falling back to defaults
 * for anything missing or malformed.
 */
function loadConfig() {
  var resolved = {};
  for (var key in CONFIG_DEFAULTS) {
    if (Object.prototype.hasOwnProperty.call(CONFIG_DEFAULTS, key)) {
      resolved[key] = CONFIG_DEFAULTS[key];
    }
  }
  try {
    var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName(SHEETS.CONFIG);
    if (!sheet) {
      return resolved;
    }
    var rows = sheet.getDataRange().getValues();
    for (var i = 1; i < rows.length; i++) {
      var name = String(rows[i][0] || '').trim();
      if (!name) {
        continue;
      }
      resolved[name] = coerceConfigValue(rows[i][1], rows[i][2]);
    }
  } catch (err) {
    // A broken Config sheet must never take the whole backend down.
    return resolved;
  }
  return resolved;
}

function coerceConfigValue(raw, type) {
  var declared = String(type || '').trim().toLowerCase();
  if (declared === 'int' || declared === 'number') {
    var n = parseInt(raw, 10);
    return isNaN(n) ? 0 : n;
  }
  if (declared === 'bool' || declared === 'boolean') {
    return toBooleanLoose(raw);
  }
  return raw;
}

function toBooleanLoose(value) {
  if (typeof value === 'boolean') {
    return value;
  }
  if (typeof value === 'number') {
    return value !== 0;
  }
  var s = String(value == null ? '' : value).trim().toLowerCase();
  return s === 'true' || s === 'yes' || s === '1';
}

function getScriptProperty(name, fallback) {
  try {
    var value = PropertiesService.getScriptProperties().getProperty(name);
    if (value === null || value === undefined || value === '') {
      return fallback === undefined ? '' : fallback;
    }
    return value;
  } catch (err) {
    return fallback === undefined ? '' : fallback;
  }
}

/**
 * The token pepper must exist and be long. Running without it would make
 * leaked token hashes brute-forceable, so this throws rather than degrading.
 */
function requireTokenPepper() {
  var pepper = getScriptProperty('TOKEN_PEPPER', '');
  if (!pepper || pepper.length < 32) {
    throw new BackendError(
      ERROR_CODES.SERVER_ERROR,
      'Backend misconfigured: TOKEN_PEPPER script property must be set to at least 32 characters.'
    );
  }
  return pepper;
}
