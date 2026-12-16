# Jensen DSP Amp for Android v0.3

## Changes

- Limits selectable profiles to XDA91RB, XDA92RB, XDA94RB, and XDA95RB.
- Removes JA and BOA profiles. Legacy settings for a removed model migrate to an unconfirmed XDA profile rather than being treated as verified; saved presets for removed models are discarded.
- Removes the local-only parametric EQ editor because no verified hardware transfer command is available.
- Retains bass boost as on/off only. The inspected TypeScript and Swift encoders send a boolean, not a numeric boost amount.
- Keeps GATT write status distinct from amplifier acknowledgement/readback.

## Validation and APK

- Clean build and unit test command: `.\gradlew.bat :app:clean :app:testDebugUnitTest :app:assembleDebug --console=plain`
- Result: build successful; 17 unit tests passed, with 0 failures, errors, or skipped tests.
- Package/version: `com.bigrzz.xdadsp` / `0.3`, version code 3; minimum Android API 23.
- APK: `jensen-dsp-amp-android-v0.3-debug-signed.apk` (9,961,976 bytes).
- SHA-256: `F33214B4CA28628B1EA78AA95F41172651463445CE442400116D8565E07A0860`.
- Signature: debug-signed; certificate matches the released v0.2 APK and previously verified v0.1 certificate, so it can update installations signed with that key.
- No Android device or Jensen amplifier was connected. Physical validation remains outstanding; see [test and hardware status](testing.md).
