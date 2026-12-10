# DEVICE_VERIFICATION_RUNBOOK — CM-07

**Status: DEFERRED.** No APK was built and no device or emulator was available. What
follows is the exact sequence that closes this defect, and the release does not claim
any of it has been run.

## Android

```bash
# copy release/android/res into your app module, then
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
# long-press the launcher icon -> Themed icons on (Android 13+)
```

No APK builder ships here: there is no `aapt2` in this environment, and a file merely
named `.apk` would be exactly the false claim this release is built to avoid.

What to look for: the liquid level is still visible with the system tint applied, and
the aperture does not close under the circle, squircle or rounded-square OEM mask.

## iOS

```bash
xcrun assetutil --info /path/to/Assets.car > release/EVIDENCE/assetutil.json
```

Confirm Default and Dark are opaque, and Tinted is a single channel with 256 alpha
levels — `tools/checks/g6_android.py` already asserts the same properties from the
shipped PNGs, but only a device closes the criterion.
