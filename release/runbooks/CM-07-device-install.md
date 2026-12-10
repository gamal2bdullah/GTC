# Runbook · CM-07 — install on devices, and the iOS asset check

**Status: DEFERRED.** No Android SDK, no Xcode, no physical device in the build environment.

## What *is* verified here

- Every vector parses, carries `android:width/height`, and the adaptive XML is well-formed
  (`tools/checks/g6_android.py`, 53 checks).
- Every density bitmap exists at the exact pixel size (`48 dp × density`).
- The monochrome layer keeps the liquid fill — measured on the path data, not eyeballed.
- The iOS `Contents.json` is machine-checked for every scale and both modern appearances.

## What is not, and how to close it

```bash
# Android
sdkmanager "platforms;android-35" "build-tools;35.0.0"
cd android && ./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell cmd uimode night yes          # night ground
adb shell settings put secure theme_customization_overlay_packages '{"android.theme.customization.accent_color":"#35E0BF"}'  # themed icon, API 33+
```

```bash
# iOS
xcodebuild -project GTC.xcodeproj -scheme GTC -destination 'generic/platform=iOS' build
xcrun assetutil --info Assets.car | jq '.[] | select(.Name=="AppIcon")'
```

Record the result as `EVIDENCE/device_report.json`:

```json
{"method": "Pixel 8, API 35, themed icons on", "generated": "YYYY-MM-DD",
 "checks": [{"name": "adaptive mask", "ok": true}, {"name": "themed level", "ok": true}]}
```

## Acceptance

The level must be legible in themed mode at 108 dp, and the icon must survive the circle,
squircle and rounded-square masks without the aperture closing. That is a five-minute look on a
device and it cannot be replaced by a rendering.

## The commands

There is no `adb` and no Android SDK in the environment that built this release, and an APK
cannot be produced without `aapt2`, so this runbook intentionally ships **no** APK builder: a
script that emitted something merely named `.apk` would be the kind of claim this release
refuses to make. Run these against your own app, which already consumes `res/`:

```bash
# with the shipped res/ tree copied into your app module
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell cmd overlay enable-exclusive --category com.android.theme.icon_pack.filled
```

Then record what you saw by hand in `EVIDENCE/device_report.json` (schema below). Xcode, for the
iOS side, is:

```bash
xcrun assetutil --info Assets.car > release/EVIDENCE/assetutil.json
```

Neither command has been run here: no emulator, no device and no Xcode exist in this
environment, and the release says so rather than describing a screenshot it does not have.
