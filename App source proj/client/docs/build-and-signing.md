# Reproducible Build & Production Signing Guide — GamalTankCalc V4

## 1. Toolchain Requirements

- **JDK:** OpenJDK 17 or OpenJDK 21 (`jvmTarget = "17"` configured across all modules)
- **Gradle:** `8.11.1` (included via `./gradlew` wrapper)
- **Android SDK:** `platforms;android-36` and `build-tools;36.0.0`
- **No Private Credentials Required for Build/Test:** Zero API keys, Maven tokens, or proprietary SDKs are used.

## 2. Building Debug & Unsigned Release Artifacts

```bash
export ANDROID_HOME=/path/to/android-sdk
./gradlew test :data:repositories:testDebugUnitTest :app:testDebugUnitTest
./gradlew :app:assembleDebug :app:assembleRelease
```

Outputs:
- Installable Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- R8-Minified Unsigned Release APK: `app/build/outputs/apk/release/app-release-unsigned.apk`

## 3. Signing the Release APK with Owner's Private Keystore

Never commit production `.jks` / `.keystore` files or passwords into Git. To sign `GamalTankCalc-v4.0.0-release-unsigned.apk` for distribution using Android SDK `zipalign` and `apksigner`:

```bash
# 1. Verify 4-byte / 16-KB page alignment
$ANDROID_HOME/build-tools/36.0.0/zipalign -p -f -v 4 \
  GamalTankCalc-v4.0.0-release-unsigned.apk \
  GamalTankCalc-v4.0.0-release-aligned.apk

# 2. Sign with V2 + V3 APK Signature Schemes using owner's upload/release key
$ANDROID_HOME/build-tools/36.0.0/apksigner sign \
  --ks /secure/path/owner-release-key.jks \
  --ks-key-alias gamaltankcalc_upload \
  --out GamalTankCalc-v4.0.0-release-signed.apk \
  GamalTankCalc-v4.0.0-release-aligned.apk

# 3. Verify signature
$ANDROID_HOME/build-tools/36.0.0/apksigner verify --verbose GamalTankCalc-v4.0.0-release-signed.apk
```

Alternatively, for Google Play App Bundle (`.aab`) submission, configure `signingConfigs.create("release")` reading environment variables (`GAMAL_KEYSTORE_PATH`, `GAMAL_KEYSTORE_PASSWORD`, `GAMAL_KEY_ALIAS`, `GAMAL_KEY_PASSWORD`) locally and run `./gradlew :app:bundleRelease`.
