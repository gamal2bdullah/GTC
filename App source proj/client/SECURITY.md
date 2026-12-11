# Security Policy — GamalTankCalc V4

## Security Posture

GamalTankCalc V4 is engineered as a **100% offline, zero-network Android engineering application**:
- **Zero Network Permissions:** Neither `INTERNET` nor `ACCESS_NETWORK_STATE` is requested in `AndroidManifest.xml` or merged from dependencies (verified via `aapt2 dump permissions`).
- **Zero Legacy Broad Storage Permissions:** No `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, or `MANAGE_EXTERNAL_STORAGE` permissions are requested. User exports share strictly through scoped `androidx.core.content.FileProvider` (`content://`) URIs or Storage Access Framework (`ActivityResultContracts`).
- **Hardened `.gtcproj` Archive Import:**
  - Rejects relative parent traversal (`..`), absolute paths (`/`, `\`), and unexpected entry paths before extraction.
  - Enforces entry-count ceiling (`<= 64` entries) and uncompressed byte ceiling (`<= 32 MiB`) to block zip-bomb DoS archives.
  - Verifies `manifest.json` format identifier, major schema version compatibility, and cryptographic SHA-256 digests of `project.json` and `calculations.json` before touching SQLite.
- **Parameterized SQLite Access:** All local database queries execute via compile-time verified Room DAOs; no string-concatenated SQL is used.

## Reporting Vulnerabilities

Report suspected mathematical, archive-parsing, or Android security issues directly to the repository owner with:
1. Affected app version (`4.0.0`) and engine version (`gamaltankcalc-engine-4.0.0`).
2. Minimal reproduction steps or non-confidential `.gtcproj` test fixture.
3. Expected vs observed behavior.
