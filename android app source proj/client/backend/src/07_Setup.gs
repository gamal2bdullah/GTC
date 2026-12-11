/**
 * GamalTankCalc — Authentication Backend
 * FILE: 07_Setup.gs
 * Purpose: one-shot, idempotent installation.
 *
 * Run SETUP_install() once from the Apps Script editor after pasting the files.
 * It is safe to re-run: it creates only what is missing and never overwrites
 * existing data.
 */

/** @const {Array<Object>} the sheets this backend owns */
var REQUIRED_SHEETS = [
  { name: 'README', columns: null, frozen: 0, color: '#7f8c8d' },
  { name: 'Dashboard', columns: null, frozen: 0, color: '#2980b9' },
  { name: 'Users', columns: COLUMNS.Users, frozen: 1, color: '#27ae60' },
  { name: 'Sessions', columns: COLUMNS.Sessions, frozen: 1, color: '#8e44ad' },
  { name: 'Devices', columns: COLUMNS.Devices, frozen: 1, color: '#d35400' },
  { name: 'AuditLog', columns: COLUMNS.AuditLog, frozen: 1, color: '#c0392b' },
  { name: 'Config', columns: COLUMNS.Config, frozen: 1, color: '#16a085' }
];

/**
 * Installs or repairs the backend structure. Idempotent.
 * @return {Object} a report of what was done
 */
function SETUP_install() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var report = { created: [], repaired: [], pepperGenerated: false, orders: [] };

  // --- 1. sheets, headers, formatting --------------------------------------
  for (var i = 0; i < REQUIRED_SHEETS.length; i++) {
    var spec = REQUIRED_SHEETS[i];
    var sheet = ss.getSheetByName(spec.name);
    if (!sheet) {
      sheet = ss.insertSheet(spec.name, i);
      report.created.push(spec.name);
    }
    if (spec.columns) {
      var needsHeaders = sheet.getLastRow() === 0;
      if (needsHeaders) {
        sheet.getRange(1, 1, 1, spec.columns.length).setValues([spec.columns]);
        report.repaired.push(spec.name + ' headers');
      }
      sheet.getRange(1, 1, 1, spec.columns.length)
        .setFontWeight('bold')
        .setBackground('#1f2937')
        .setFontColor('#ffffff');
      if (spec.frozen > 0) {
        sheet.setFrozenRows(spec.frozen);
      }
      sheet.setColumnWidths(1, spec.columns.length, 150);
    }
    try {
      sheet.setTabColor(spec.color);
    } catch (ignored) {
      // cosmetic only
    }
  }

  // --- 2. remove the default empty sheet -----------------------------------
  var defaultSheet = ss.getSheetByName('Sheet1');
  if (defaultSheet && ss.getSheets().length > 1) {
    ss.deleteSheet(defaultSheet);
    report.repaired.push('removed default Sheet1');
  }

  // --- 3. Config defaults ---------------------------------------------------
  var configSheet = ss.getSheetByName('Config');
  if (configSheet.getLastRow() < 2) {
    var rows = [['key', 'value', 'type', 'notes']];
    var keys = Object.keys(CONFIG_DEFAULTS);
    for (var k = 0; k < keys.length; k++) {
      var key = keys[k];
      var value = CONFIG_DEFAULTS[key];
      var type = typeof value === 'number' ? 'int' : (typeof value === 'boolean' ? 'bool' : 'string');
      rows.push([key, String(value).toUpperCase() === 'TRUE' ? 'TRUE' : String(value), type, '']);
    }
    configSheet.getRange(1, 1, rows.length, 4).setValues(rows);
    report.repaired.push('Config defaults');
  }

  // --- 4. TOKEN_PEPPER ------------------------------------------------------
  var props = PropertiesService.getScriptProperties();
  var pepper = props.getProperty('TOKEN_PEPPER');
  if (!pepper || pepper.length < 32) {
    props.setProperty('TOKEN_PEPPER', bytesToHex(randomBytes(48)));
    report.pepperGenerated = true;
  }

  // --- 5. README + Dashboard ------------------------------------------------
  writeReadmeSheet(ss);
  writeDashboardSheet(ss);

  // --- 6. housekeeping trigger ---------------------------------------------
  report.orders.push(installDailyPurgeTrigger());

  SpreadsheetApp.flush();
  return report;
}

/**
 * Writes the operator-facing README.
 * @param {GoogleAppsScript.Spreadsheet.Spreadsheet} ss
 */
function writeReadmeSheet(ss) {
  var sheet = ss.getSheetByName('README');
  if (!sheet) {
    return;
  }
  sheet.clear();

  var lines = [
    ['GamalTankCalc — Authentication Backend', ''],
    ['', ''],
    ['What this is', 'The server half of the GamalTankCalc Android authentication subsystem. ' +
                     'It stores users, sessions and devices in this spreadsheet and is reached over HTTPS ' +
                     'through an Apps Script Web App.'],
    ['Client contract', 'POST JSON with an `action` of login | verify_session | logout. ' +
                        'Success: {ok:true,message,session{...}}  Failure: {ok:false,code,message}'],
    ['', ''],
    ['SHEETS', ''],
    ['Users', 'One row per account. Contains ONLY a salted iterated hash — never a password.'],
    ['Sessions', 'One row per issued token. Stores an HMAC of the token, never the token itself.'],
    ['Devices', 'One row per install id that has held a slot. status=revoked frees the slot.'],
    ['AuditLog', 'Append-only security event log. Never edit by hand.'],
    ['Config', 'Tunable parameters. Edit the value column; types are declared in column C.'],
    ['Dashboard', 'Live counters built from formulas. Read-only.'],
    ['', ''],
    ['FIRST-TIME SETUP', ''],
    ['1', 'Run SETUP_install() from the Apps Script editor. It is idempotent and safe to re-run.'],
    ['2', 'Run ADMIN_createUser({username:"admin", password:"<at least 10 chars>"}).'],
    ['3', 'Deploy > New deployment > Web app. Execute as: Me. Who has access: Anyone.'],
    ['4', 'Copy the /exec URL. It is your AUTH_ENDPOINT_URL for the Android build.'],
    ['5', 'Build the app with: ./gradlew assembleRelease -PauthEndpointUrl="<that URL>"'],
    ['6', 'Run ADMIN_health() to confirm everything is wired.'],
    ['', ''],
    ['OPERATIONS', ''],
    ['ADMIN_createUser({username,password,maxDevices,role})', 'Create an account.'],
    ['ADMIN_setPassword(username, newPassword)', 'Change a password. Revokes all that user\'s sessions.'],
    ['ADMIN_setUserStatus(username, "active"|"disabled")', 'Enable or disable an account.'],
    ['ADMIN_setDeviceLimit(username, n)', 'Change the device allowance (1-20).'],
    ['ADMIN_revokeDevice(deviceId)', 'Kill one device and its sessions.'],
    ['ADMIN_releaseAllDeviceSlots(username)', 'Free every slot (lost-phone recovery).'],
    ['ADMIN_purge()', 'Delete old sessions and audit rows. Runs nightly via a trigger.'],
    ['ADMIN_health()', 'Self-diagnostic.'],
    ['', ''],
    ['SECURITY NOTES', ''],
    ['-', 'These ADMIN_ functions are NOT reachable over HTTP. They run only from the editor or a trigger. ' +
          'Exposing them through the web app would turn the deployment URL into account takeover.'],
    ['-', 'TOKEN_PEPPER lives in Script Properties, not in a cell, so a shared spreadsheet does not leak it. ' +
          'Rotating it invalidates every existing session, which is the intended panic button.'],
    ['-', 'The spreadsheet owner can read hashes but not passwords. Hashes are iterated and salted per user. ' +
          'A stolen sheet still allows offline guessing — use long, unique passwords.'],
    ['-', 'Do not share this spreadsheet with anyone who should not be able to disable accounts.']
  ];

  sheet.getRange(1, 1, lines.length, 2).setValues(lines);
  sheet.getRange(1, 1, 1, 2).merge().setFontSize(16).setFontWeight('bold');
  sheet.setColumnWidth(1, 320);
  sheet.setColumnWidth(2, 760);
  sheet.getRange(1, 1, lines.length, 2).setWrapStrategy(SpreadsheetApp.WrapStrategy.WRAP);
  sheet.setFrozenRows(1);
}

/**
 * Writes the Dashboard sheet: live counters, all formula-driven so they cannot
 * drift out of sync with the data.
 * @param {GoogleAppsScript.Spreadsheet.Spreadsheet} ss
 */
function writeDashboardSheet(ss) {
  var sheet = ss.getSheetByName('Dashboard');
  if (!sheet) {
    return;
  }
  sheet.clear();

  var rows = [
    ['GamalTankCalc — Auth Backend Dashboard', '', ''],
    ['Refreshed', '=TEXT(NOW(),"yyyy-mm-dd hh:mm:ss")', ''],
    ['', '', ''],
    ['USERS', '', ''],
    ['Total accounts', '=COUNTA(Users!A2:A)', ''],
    ['Active accounts', '=COUNTIF(Users!H2:H,"active")', ''],
    ['Disabled accounts', '=COUNTIF(Users!H2:H,"disabled")', ''],
    ['', '', ''],
    ['DEVICES', '', ''],
    ['Slots in use', '=COUNTIF(Devices!H2:H,"active")', ''],
    ['Slots revoked', '=COUNTIF(Devices!H2:H,"revoked")', ''],
    ['Distinct devices ever', '=COUNTA(Devices!A2:A)', ''],
    ['', '', ''],
    ['SESSIONS', '', ''],
    ['Total sessions issued', '=COUNTA(Sessions!A2:A)', ''],
    ['Live sessions', '=COUNTIFS(Sessions!H2:H,"",Sessions!G2:G,">"&TEXT(NOW(),"yyyy-mm-dd"&"T"&"hh:mm:ss"))', ''],
    ['Revoked sessions', '=COUNTIF(Sessions!H2:H,"<>")', ''],
    ['', '', ''],
    ['SECURITY (last 24h)', '', ''],
    ['Successful logins', '=COUNTIFS(AuditLog!C2:C,"login",AuditLog!G2:G,"success",AuditLog!B2:B,">"&TEXT(NOW()-1,"yyyy-mm-dd"&"T"&"hh:mm:ss"))', ''],
    ['Failed logins', '=COUNTIFS(AuditLog!C2:C,"login",AuditLog!G2:G,"failure",AuditLog!B2:B,">"&TEXT(NOW()-1,"yyyy-mm-dd"&"T"&"hh:mm:ss"))', ''],
    ['Device-limit refusals', '=COUNTIF(AuditLog!I2:I,"DEVICE_LIMIT_REACHED")', ''],
    ['Audit rows retained', '=COUNTA(AuditLog!A2:A)', ''],
    ['', '', ''],
    ['CONFIG SNAPSHOT', '', ''],
    ['Session TTL (days)', '=IFERROR(VLOOKUP("SESSION_TTL_SECONDS",Config!A:B,2,FALSE)/86400,"?")', ''],
    ['Default device limit', '=IFERROR(VLOOKUP("MAX_DEVICES_DEFAULT",Config!A:B,2,FALSE),"?"', ''],
    ['Lockout threshold', '=IFERROR(VLOOKUP("LOCKOUT_THRESHOLD",Config!A:B,2,FALSE),"?"', '']
  ];

  sheet.getRange(1, 1, rows.length, 3).setValues(rows);
  sheet.getRange(1, 1, 1, 3).merge().setFontSize(15).setFontWeight('bold');
  sheet.getRange(4, 1, 1, 3).setFontWeight('bold').setBackground('#eef2f7');
  sheet.getRange(9, 1, 1, 3).setFontWeight('bold').setBackground('#eef2f7');
  sheet.getRange(13, 1, 1, 3).setFontWeight('bold').setBackground('#eef2f7');
  sheet.getRange(18, 1, 1, 3).setFontWeight('bold').setBackground('#eef2f7');
  sheet.getRange(24, 1, 1, 3).setFontWeight('bold').setBackground('#eef2f7');
  sheet.setColumnWidth(1, 240);
  sheet.setColumnWidth(2, 220);
  sheet.setFrozenRows(1);
}

/**
 * Installs (or replaces) a daily purge trigger.
 * @return {string} human-readable result
 */
function installDailyPurgeTrigger() {
  try {
    var existing = ScriptApp.getProjectTriggers();
    for (var i = 0; i < existing.length; i++) {
      if (existing[i].getHandlerFunction() === 'ADMIN_purge') {
        ScriptApp.deleteTrigger(existing[i]);
      }
    }
    ScriptApp.newTrigger('ADMIN_purge')
      .timeBased()
      .everyDays(1)
      .atHour(3)
      .create();
    return 'daily purge trigger installed (03:00)';
  } catch (err) {
    return 'purge trigger not installed: ' + err;
  }
}
