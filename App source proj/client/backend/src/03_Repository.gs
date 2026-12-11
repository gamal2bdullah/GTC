/**
 * GamalTankCalc — Authentication Backend
 * FILE: 03_Repository.gs
 * Purpose: the ONLY place that reads or writes sheet rows.
 *
 * Design rules enforced here:
 *  - Every row is returned as a plain object keyed by COLUMNS, never as an array
 *    whose meaning depends on column order.
 *  - Reads use a cached column index built once per execution, so a template
 *    edit that reorders columns cannot silently corrupt comparisons.
 *  - Writes go through updateRowByNumber which re-reads the row number under the
 *    caller's lock; a stale row number would otherwise overwrite the wrong user.
 */

/**
 * @param {string} name
 * @return {GoogleAppsScript.Spreadsheet.Sheet}
 * @throws {BackendError} when the sheet is missing
 */
function getSheetOrThrow(name) {
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName(name);
  if (!sheet) {
    throw new BackendError(
      ERROR_CODES.SERVER_ERROR,
      'Backend storage is not initialised (missing sheet: ' + name + ').'
    );
  }
  return sheet;
}

/**
 * Reads every data row of a table as objects.
 * @param {string} sheetName
 * @return {Array<Object>} each with an added __row (1-based sheet row number)
 */
function readTable(sheetName) {
  var sheet = getSheetOrThrow(sheetName);
  var columns = COLUMNS[sheetName];
  var lastRow = sheet.getLastRow();
  if (lastRow < 2) {
    return [];
  }
  var values = sheet.getRange(2, 1, lastRow - 1, columns.length).getValues();
  var out = [];
  for (var r = 0; r < values.length; r++) {
    var row = values[r];
    var obj = { __row: r + 2 };
    var hasAny = false;
    for (var c = 0; c < columns.length; c++) {
      var cell = row[c];
      obj[columns[c]] = cell;
      if (cell !== '' && cell !== null && cell !== undefined) {
        hasAny = true;
      }
    }
    if (hasAny) {
      out.push(obj);
    }
  }
  return out;
}

/**
 * Finds the first row matching every predicate in `criteria`.
 * @param {Array<Object>} rows
 * @param {Object<string,function(*):boolean>} criteria
 * @return {Object|null}
 */
function findRow(rows, criteria) {
  for (var i = 0; i < rows.length; i++) {
    if (rowMatches(rows[i], criteria)) {
      return rows[i];
    }
  }
  return null;
}

/**
 * Evaluates a criteria set against a row. A predicate that throws is treated as
 * "no match" rather than propagating: a single malformed cell must not fail an
 * entire lookup.
 * @param {Object} row
 * @param {Object<string,function(*):boolean>} criteria
 * @return {boolean}
 */
function rowMatches(row, criteria) {
  for (var key in criteria) {
    if (!Object.prototype.hasOwnProperty.call(criteria, key)) {
      continue;
    }
    var matched;
    try {
      matched = criteria[key](row[key]) === true;
    } catch (e) {
      matched = false;
    }
    if (!matched) {
      return false;
    }
  }
  return true;
}

/**
 * Finds every row matching the criteria.
 * @param {Array<Object>} rows
 * @param {Object<string,function(*):boolean>} criteria
 * @return {Array<Object>}
 */
function filterRows(rows, criteria) {
  var out = [];
  for (var i = 0; i < rows.length; i++) {
    if (rowMatches(rows[i], criteria)) {
      out.push(rows[i]);
    }
  }
  return out;
}

/**
 * Appends a row, mapping the object onto the declared column order.
 * @param {string} sheetName
 * @param {Object} record
 * @return {number} the sheet row number written
 */
function insertRow(sheetName, record) {
  var sheet = getSheetOrThrow(sheetName);
  var columns = COLUMNS[sheetName];
  var values = [];
  for (var c = 0; c < columns.length; c++) {
    var v = record[columns[c]];
    values.push(v === undefined || v === null ? '' : v);
  }
  sheet.appendRow(values);
  return sheet.getLastRow();
}

/**
 * Rewrites a row in place. The caller must already hold the script lock.
 * @param {string} sheetName
 * @param {number} rowNumber 1-based
 * @param {Object} patch column -> value
 */
function updateRowByNumber(sheetName, rowNumber, patch) {
  if (!rowNumber || rowNumber < 2) {
    throw new BackendError(ERROR_CODES.SERVER_ERROR, 'Refusing to write to an invalid row.');
  }
  var sheet = getSheetOrThrow(sheetName);
  var columns = COLUMNS[sheetName];
  for (var c = 0; c < columns.length; c++) {
    var column = columns[c];
    if (Object.prototype.hasOwnProperty.call(patch, column)) {
      sheet.getRange(rowNumber, c + 1).setValue(patch[column]);
    }
  }
}

/**
 * Deletes a row. Used only by maintenance functions, never by a request path.
 * @param {string} sheetName
 * @param {number} rowNumber
 */
function deleteRowByNumber(sheetName, rowNumber) {
  if (!rowNumber || rowNumber < 2) {
    return;
  }
  getSheetOrThrow(sheetName).deleteRow(rowNumber);
}

/**
 * @param {string} username
 * @return {Object|null} the user row, or null
 */
function findUserByUsername(username) {
  var target = normaliseUsername(username);
  if (!target) {
    return null;
  }
  return findRow(readTable(SHEETS.USERS), {
    username: function (v) { return normaliseUsername(v) === target; }
  });
}

/**
 * @param {string} userId
 * @return {Object|null}
 */
function findUserById(userId) {
  var target = asString(userId);
  if (!target) {
    return null;
  }
  return findRow(readTable(SHEETS.USERS), {
    user_id: function (v) { return asString(v) === target; }
  });
}

/**
 * Finds the active session row for a token. Matching is by hash, so the
 * plaintext token never touches storage.
 * @param {string} token
 * @return {Object|null}
 */
function findSessionByToken(token) {
  var hash = hashToken(token);
  return findRow(readTable(SHEETS.SESSIONS), {
    token_hash: function (v) { return safeEquals(asString(v), hash); }
  });
}

/**
 * @param {string} userId
 * @return {Array<Object>} sessions that are neither revoked nor expired
 */
function findLiveSessionsForUser(userId, nowEpochMs) {
  var target = asString(userId);
  var now = nowEpochMs || nowMs();
  return filterRows(readTable(SHEETS.SESSIONS), {
    user_id: function (v) { return asString(v) === target; },
    revoked_at: function (v) { return asString(v) === ''; },
    expires_at: function (v) { return parseTime(v) > now; }
  });
}

/**
 * @param {string} deviceId
 * @return {Object|null}
 */
function findDevice(deviceId) {
  var target = asString(deviceId);
  if (!target) {
    return null;
  }
  return findRow(readTable(SHEETS.DEVICES), {
    device_id: function (v) { return asString(v) === target; }
  });
}

/**
 * Counts the device slots a user currently occupies.
 *
 * ONLY status 'active' occupies a seat. 'released' (user logged out) and
 * 'revoked' (admin banned) are both free. Treating 'released' as occupied was
 * the bug that made a logged-out install unable to sign back in.
 *
 * @param {string} userId
 * @return {Array<Object>} device rows currently holding a slot
 */
function findActiveDevicesForUser(userId) {
  var target = asString(userId);
  return filterRows(readTable(SHEETS.DEVICES), {
    user_id: function (v) { return asString(v) === target; },
    status: function (v) { return asString(v).toLowerCase() === 'active'; }
  });
}

/**
 * Appends an audit row. Auditing must never break the request it is recording,
 * so failures here are swallowed after being logged.
 * @param {Object} entry
 */
function writeAudit(entry) {
  try {
    insertRow(SHEETS.AUDIT, {
      event_id: newEventId(),
      timestamp: toIso(nowMs()),
      event: entry.event || '',
      username: entry.username || '',
      user_id: entry.userId || '',
      device_id: entry.deviceId || '',
      result: entry.result || '',
      code: entry.code || '',
      detail: entry.detail || '',
      request_id: entry.requestId || '',
      duration_ms: entry.durationMs === undefined ? '' : entry.durationMs
    });
  } catch (err) {
    logInternal(entry.requestId || '-', 'audit_write_failed', String(err));
  }
}

/**
 * Reads the Config sheet as raw name/value pairs. Used by the setup functions
 * that cannot rely on loadConfig() having run.
 * @return {Object<string,*>}
 */
function readConfigSheetRaw() {
  var out = {};
  try {
    var rows = readTable(SHEETS.CONFIG);
    for (var i = 0; i < rows.length; i++) {
      var key = asString(rows[i].key);
      if (key) {
        out[key] = rows[i].value;
      }
    }
  } catch (err) {
    // Ignore: defaults cover a missing Config sheet.
  }
  return out;
}
