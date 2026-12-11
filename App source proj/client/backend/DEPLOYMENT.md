# GamalTankCalc — Backend Deployment Guide
## Apps Script + Google Sheets authentication service

**Backend version:** 1.0.0
**Sheet:** [GamalTankCalc Auth Backend](https://docs.google.com/spreadsheets/d/1F2X3s3qiXWrBH6Klgzwc2yEq9pjhpJb7FL-Im4jpTjs/edit)
**Spreadsheet ID:** `1F2X3s3qiXWrBH6Klgzwc2yEq9pjhpJb7FL-Im4jpTjs`
**Tested:** 95 backend tests, 0 failures (see §8)

---

## 1. What you have

The spreadsheet is already built with all seven sheets and the correct headers:

| Sheet | Purpose | Rows written by |
|---|---|---|
| `README` | Operator instructions | setup |
| `Dashboard` | Live counters, formula-driven | setup |
| `Users` | Accounts. Salted, iterated hashes only — **never passwords** | `ADMIN_createUser` |
| `Sessions` | Issued tokens, stored as HMAC digests | server |
| `Devices` | Install-id slots | server |
| `AuditLog` | Append-only security events | server |
| `Config` | Tunable parameters | setup |

The Apps Script code that reads and writes them is in this package:
- `dist/Code.gs` — **single file**, paste this (easiest)
- `src/*.gs` — the same code split into 8 modules (canonical, easier to review)

---

## 2. Deploy in six steps

### Step 1 — Open the script editor
In the spreadsheet: **Extensions → Apps Script**. Delete the default `Code.gs` content.

### Step 2 — Paste the backend
Copy **all** of `dist/Code.gs` into `Code.gs`. Save (Ctrl/Cmd+S).

> If you prefer modules: create eight files named `00_Config`, `01_Errors`, … and paste each
> `src/*.gs`. Apps Script shares one global scope, so order does not matter.

### Step 3 — Install
In the editor's function dropdown, select **`SETUP_install`**, press **Run**.

First run asks for authorisation — accept it. This is your own script acting on your own sheet.

`SETUP_install()` is **idempotent**: it creates only what is missing and never deletes data, so
running it twice is safe. It also:
- generates `TOKEN_PEPPER` into Script Properties (48 random bytes)
- removes the default empty `Sheet1`
- writes the README and Dashboard
- installs a nightly purge trigger at 03:00

### Step 4 — Create the first account
In the editor, run this with your own values:

```javascript
ADMIN_createUser({
  username: 'admin',
  password: 'choose-a-long-password',   // minimum 10 characters
  displayName: 'Administrator',
  role: 'admin',
  maxDevices: 2                          // how many phones this account may use
});
```

The password is hashed immediately and never stored. If you lose it, run
`ADMIN_setPassword('admin', 'a-new-password')`.

### Step 5 — Deploy the web app
**Deploy → New deployment → Web app**:

| Field | Value |
|---|---|
| Description | `GamalTankCalc auth v1` |
| Execute as | **Me** (the owner) |
| Who has access | **Anyone** |

"Anyone" is required: the Android app has no Google session, and authentication is
performed by the backend against your own Users sheet. The deployment URL is the only
credential the app holds.

Copy the **`/exec`** URL. It looks like:

```
https://script.google.com/macros/s/AKfycb..................../exec
```

> Security note: this URL is public. It is guarded by the credential check, the lockout,
> the device binding, and the fact that no admin function is reachable through it. Treat
> it as an endpoint, not a secret — but do not publish it either, since it is rate-limit
> visible and graphable.

### Step 6 — Wire the Android build

```bash
./gradlew assembleRelease \
  -PauthEndpointUrl="https://script.google.com/macros/s/<YOUR_ID>/exec"
```

A build **without** this property produces an app whose login button is disabled — a
deliberate fail-closed default so an unconfigured APK cannot authenticate against nothing.

---

## 3. Verify the deployment

Run `ADMIN_health()` in the editor. Expected:

```javascript
{
  healthy: true,
  problems: [],
  checks: {
    sheets: { Users: true, Sessions: true, Devices: true, AuditLog: true, Config: true },
    token_pepper_present: true,
    user_count: 1,
    backend_version: '1.0.0'
  }
}
```

Then run `testConnection()` — included in `06_Admin.gs` — which round-trips a real login,
verify and logout through `doPost` and prints the outcomes.

Finally, from the phone: launch the app, sign in with the account from Step 4.

---

## 4. The contract

### Requests (POST, `application/json`)

```json
{"action":"login",          "username":"…","password":"…","device_id":"DEV-…"}
{"action":"verify_session", "token":"…",                    "device_id":"DEV-…"}
{"action":"logout",         "token":"…","username":"…",     "device_id":"DEV-…"}
```

### Success

```json
{"ok":true,"message":"Authenticated",
 "session":{"token":"gtc_…","expires_in":604800,"user_id":"usr_…",
            "username":"admin","device_id":"DEV-…","max_devices":2}}
```

### Failure

```json
{"ok":false,"code":"INVALID_CREDENTIALS","message":"Incorrect username or password."}
```

Codes the client understands: `INVALID_CREDENTIALS`, `ACCOUNT_DISABLED`,
`DEVICE_LIMIT_REACHED`, `SESSION_EXPIRED`, `DEVICE_MISMATCH`, `ACCESS_REVOKED`,
`UNAUTHORIZED`, `NETWORK_ERROR`, `SERVER_ERROR`.

---

## 5. Operating it

All of these run **from the Apps Script editor**, never over HTTP.

| Function | What it does |
|---|---|
| `ADMIN_createUser({username,password,displayName,maxDevices,role})` | Add an account |
| `ADMIN_setPassword(username, newPassword)` | Change password; revokes that user's sessions |
| `ADMIN_setUserStatus(username, 'active'\|'disabled')` | Enable/disable; disabling revokes sessions |
| `ADMIN_setDeviceLimit(username, n)` | Change the device allowance (1–20) |
| `ADMIN_listUsers()` | Roster with live device counts, no secrets |
| `ADMIN_listDevices(username)` | Device history for one user |
| `ADMIN_revokeDevice(deviceId)` | Ban one install and kill its sessions |
| `ADMIN_restoreDevice(deviceId)` | Lift a device ban |
| `ADMIN_releaseAllDeviceSlots(username)` | Lost-phone recovery: free every seat |
| `ADMIN_purge()` | Delete stale sessions and audit rows (nightly trigger) |
| `ADMIN_health()` | Self-diagnostic |

### Device states — important distinction

| `status` | Occupies a seat? | Can log in? | Set by |
|---|---|---|---|
| `active` | **Yes** | Yes | login |
| `released` | No | **Yes** | user logout |
| `revoked` | No | **No** — admin ban | `ADMIN_revokeDevice` |

A logout must never ban the device, or the user could not sign back in from the same
phone. This distinction is enforced in code and covered by tests (`releaseDeviceSlot`
carries a comment explaining why).

---

## 6. Config knobs (the `Config` sheet)

Edit the value column; the type is declared in column C. The backend re-reads the sheet on
every request, so changes apply immediately — no redeploy.

| Key | Default | Meaning |
|---|---|---|
| `PASSWORD_MIN_LENGTH` | 10 | Minimum at account creation |
| `SESSION_TTL_SECONDS` | 604800 | Session lifetime (7 days) |
| `SESSION_TTL_MAX_SECONDS` | 34560000 | Hard ceiling (400 days) — matches the client clamp |
| `MAX_DEVICES_DEFAULT` | 1 | Seats when a user row leaves the field blank |
| `LOCKOUT_THRESHOLD` | 5 | Failed logins before a temporary lock |
| `LOCKOUT_WINDOW_SECONDS` | 900 | Rolling window for counting failures |
| `LOCKOUT_DURATION_SECONDS` | 900 | How long the lock lasts |
| `MIN_RESPONSE_MS` | 250 | Response-time floor (anti-enumeration) |
| `AUDIT_RETENTION_DAYS` | 90 | Audit purge age; 0 disables |
| `SESSION_PURGE_AFTER_DAYS` | 30 | Purge age for dead sessions |
| `ENFORCE_HTTPS` | TRUE | Reject non-HTTPS |
| `REQUIRE_DEVICE_ID` | TRUE | Reject missing/malformed device ids |

---

## 7. Security model — what is and is not protected

**Protected:**
- Passwords: per-user 32-byte salt + iterated SHA-256 chain (≥15 000 rounds). Never stored,
  never logged, never returned.
- Tokens: 256-bit random, stored only as HMAC-SHA256 under a pepper held in **Script
  Properties** — not in a cell — so sharing the sheet does not expose it.
- Enumeration: unknown user and wrong password return byte-identical responses, and login
  latency is padded to a floor.
- Rate limiting: per-account lockout driven by the AuditLog.
- Device binding: a token only verifies on the install that minted it.
- Concurrency: every mutating action takes `LockService`, so parallel phones cannot
  interleave writes.
- Response hygiene: internal errors never reach the client as codes or stack traces.

**Not protected — stated plainly:**
1. **The spreadsheet owner can read password hashes.** That is inherent to the design. A
   stolen copy permits offline guessing. Mitigate with long, unique passwords.
2. **A rooted phone can clone `install_id`.** Device identity is an audit/quota signal, not
   a hardware attestation. Fixing this needs server-side attestation.
3. **No rate limiting per IP.** Apps Script exposes no reliable client IP to the script.
   Lockout is per account only, so an attacker can spread guesses across usernames. Use
   strong passwords.
4. **Apps Script quotas apply** (≈20 000 script runtime seconds/day on consumer accounts).
   Fine for tens of users; not a fleet of thousands.
5. **Rotating `TOKEN_PEPPER` logs everyone out.** That is the intended panic button, but it
   is a blunt one.

---

## 8. Test results — actually executed

Run locally with `node test/run-all.js`. The suites drive the **real** handlers through
the **real** `doPost` dispatcher against a faithful emulation of the Apps Script platform
(including signed-byte digest returns and row-shifting `appendRow`).

| Suite | Tests | Result |
|---|---|---|
| Core behaviour (`backend.test.js`) | 58 | PASS |
| Security / adversarial (`security.test.js`) | 20 | PASS |
| Client–server conformance (`contract.test.js`) | 17 | PASS |
| **Total** | **95** | **0 failures** |

Both the modular sources and the single-file bundle pass identically
(`GTC_BUNDLE=1 node test/run-all.js`).

### The contract suite is the important one

`contract.test.js` re-implements the Android client's *strict* parser rules in JavaScript
and asserts that real backend output passes them. It caught a class of bug that unit tests
on either side alone cannot: a backend that works but returns `"ok":"true"` as a string, or
an `expires_in` outside `(0, 400 days]`, would make every login fail on the phone with
`MALFORMED_RESPONSE` while the server logs showed success.

### Bugs found during development (both real)

1. **Logout permanently banned the device.** `releaseDeviceSlot` marked the row `revoked`,
   and `findActiveDevicesForUser` counted anything not-`revoked` as occupying a seat — so
   after one sign-out the install could never sign back in, and the seat was never freed.
   Fixed by introducing the `released` state and counting only `active`.
2. **Admin revocation reported the wrong code.** `ADMIN_revokeDevice` revokes the device's
   sessions, so `verify_session` hit the generic `revoked_at` check first and returned
   `SESSION_EXPIRED`. The client would have told the user "sign in again" — an instruction
   that cannot work for a banned device. Fixed by diagnosing device/account blocks before
   the generic revocation case.

---

## 9. Troubleshooting

| Symptom | Likely cause |
|---|---|
| Login returns `UNAUTHORIZED` on every attempt | `REQUIRE_DEVICE_ID` is on and the client sent a malformed id — check the app version |
| `SERVER_ERROR` with "misconfigured" | `TOKEN_PEPPER` missing or < 32 chars; re-run `SETUP_install()` |
| Every login `DEVICE_LIMIT_REACHED` | Seats genuinely full: `ADMIN_releaseAllDeviceSlots(username)` |
| Login works, app immediately returns to sign-in | Verify failing — check `AuditLog` for `verify_session` rows |
| `ACCOUNT_DISABLED` unexpectedly | `Users.status` is not `active` |
| "The service is busy" | Lock contention under parallel logins; retry, or reduce client concurrency |
| Changes to Config not applying | Confirm the key name matches exactly (case-sensitive) |

---

## 10. Backend files in this package

```
backend/
  dist/Code.gs                  single-file bundle — paste this
  src/00_Config.gs              configuration, constants, script-property bridge
  src/01_Errors.gs              BackendError, response envelopes, internal logging
  src/02_Util.gs                ids, clock, hashing, validation
  src/03_Repository.gs          the only file that touches sheet rows
  src/04_AuthService.gs         login / verify_session / logout + all policy
  src/05_Api.gs                 doPost, dispatch, transport defences
  src/06_Admin.gs               user lifecycle, revocation, maintenance, health
  src/07_Setup.gs               idempotent install, README, Dashboard, trigger
  test/                         95 tests + platform emulation
```
