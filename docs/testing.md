# Test and hardware status

## Automated coverage

The staged project contains unit tests for:

- JLBT version-query frame bytes, including header and sequence.
- Master volume/mute packet layout.
- Five-band speaker EQ packet bytes and ten-to-five-band interpolation.
- RGB command encoding.
- XDA94RB front/rear crossover selector and filter bytes.
- Rejection of a channel group absent from the selected profile.
- Explicitly unsupported gain, independent pair EQ, PEQ transfer, remote-bass-level transfer, RGB speed, and protocol readback.
- Hue-wheel cardinal directions/range and migration defaults for v0.1 saved settings.
- Serialized BLE writer ordering and error propagation.

Command run from the project root:

```powershell
.\gradlew.bat :app:clean :app:testDebugUnitTest :app:assembleDebug --console=plain
```

Version 0.2 result: **BUILD SUCCESSFUL**; 14 unit tests, 0 failures, 0 errors, and 0 skipped. The generated APK includes the existing adaptive launcher icon and legal-notice assets. No Android emulator was installed and `adb devices` reported no connected device, so UI instrumentation could not be run in this environment.

| Artifact detail | Verified value |
|---|---|
| Output | `app/build/outputs/apk/debug/app-debug.apk` |
| Package / version | `com.bigrzz.xdadsp` / `0.2` (version code 2) |
| Android API | min 23, target 35 |
| Size | 9,961,976 bytes |
| SHA-256 | `36946040C99B0FFDF41AC2381BCF0860100AE6D373B48916BBB9F842D9C33AC8` |
| Signature | Android Debug certificate SHA-256 `382686084AC2A1B81E8B710B9692BD460DD0EA86E1AB7618929531DEF3664C5E`, matching the v0.1 release APK |
| Launcher icon | `aapt` confirmed the adaptive icon resource is the packaged application icon |

This is a **debug-signed, debuggable APK**, not a production or Play Store signing build. It uses the machine's existing Android debug keystore at `%USERPROFILE%\.android\debug.keystore`; that key remains local and was not added to the staged project. The v0.2 APK certificate was verified and matches v0.1, so it can update v0.1 installations signed with that key. Builds on other machines use a different debug key unless the owner manages a release keystore separately. No release keystore or private signing key was created or committed.

## Physical validation

No Android phone/tablet or Jensen amplifier was connected during this build. No physical-device validation is claimed for any profile, including XDA94RB.

Still required on real hardware:

1. BLE discovery, permissions, connection, MTU negotiation, AE00/AE01/AE02 discovery, and notification enablement.
2. Verify callback/pacing behavior for all encoded multi-frame control sequences.
3. Confirm audible master/mute and EQ behavior.
4. Confirm distinct XDA94RB front and rear crossovers and verify no unsupported gain claim.
5. Confirm bass boost and each available RGB mode/color.
6. Exercise disconnect, reconnect, failed writes, and safe state retention.
7. Test other listed model profiles separately before calling them hardware-supported.
