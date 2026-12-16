# Jensen DSP Amp for Android v0.4

## Changes

- Centered the master volume and active-profile panels, including profile chips, for narrow phone layouts.
- Resized the RGB hue wheel to fit available width, shortened the top color preview bar, and centered the selected-color swatch inside the wheel.
- Audited the original per-group `gainMv` slider, its range (200 mV–6.0 V), protocol encoders, Sync/reset declarations, handlers, and iOS implementation. The value is local-only in the inspected TypeScript UI and is not included in any verified XDA payload. No misleading gain slider or gain Sync/Default controls are shown in Android.
- Added a negative protocol regression case and compact Compose previews for the Control and Lights panels.

## Validation and APK

- Command: `.\gradlew.bat :app:clean :app:testDebugUnitTest :app:assembleDebug --console=plain`
- Result: `BUILD SUCCESSFUL`; 18 unit tests passed, with 0 failures, errors, or skipped tests.
- Package/version: `com.bigrzz.xdadsp` / `0.4`, version code 4; minimum Android API 23, target API 35.
- APK: `jensen-dsp-amp-android-v0.4-debug-signed.apk` (9,961,978 bytes).
- SHA-256: `B54AA54300A67944A7E4AD3EE6A7EF2D3768BB90F73573791FB3A0D5AE6219FA`.
- Signature: Android Debug certificate SHA-256 `382686084AC2A1B81E8B710B9692BD460DD0EA86E1AB7618929531DEF3664C5E`; verified identical to the released v0.3 APK signer.
- Compose previews compile. No connected Android device/emulator was available for rendered UI or instrumentation testing.
- No Jensen amplifier was connected. Physical BLE/control validation remains outstanding; see [test and hardware status](testing.md).
