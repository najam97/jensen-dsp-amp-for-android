# Test and hardware status

## Automated coverage

The v0.4 project contains unit tests for:

- JLBT version-query frame bytes, including header and sequence.
- Master volume/mute packet layout.
- Five-band speaker EQ packet bytes and ten-to-five-band interpolation.
- RGB command encoding.
- XDA94RB front/rear crossover selector and filter bytes.
- Rejection of a channel group absent from the selected profile.
- XDA-only model selection/detection and safe migration from removed JA/BOA profiles.
- Bass-boost on/off golden frames and the absence of a numeric boost-level transfer.
- Explicitly unsupported gain, independent pair EQ, parametric EQ transfer, remote-bass-level transfer, RGB speed, and protocol readback.
- Hue-wheel geometry, v0.2 PEQ settings ignored during migration, and serialized BLE-writer ordering/error propagation.
- Centered control-panel and compact lighting layouts are represented by 360 dp and 320 dp Compose previews.

Command run from the project root:

```powershell
.\gradlew.bat :app:clean :app:testDebugUnitTest :app:assembleDebug --console=plain
```

Version 0.4 result: **BUILD SUCCESSFUL**; 18 unit tests, 0 failures, 0 errors, and 0 skipped. The new negative protocol case verifies that X-OVER frames do not encode the upstream `gainMv` field. `adb devices` reported no connected device, so the Compose previews compiled but were not rendered on an emulator/device.

| Artifact detail | Verified value |
|---|---|
| Output | `app/build/outputs/apk/debug/app-debug.apk` |
| Package / version | `com.bigrzz.xdadsp` / `0.4` (version code 4) |
| Android API | min 23, target 35 |
| Size | 9,961,978 bytes |
| SHA-256 | `B54AA54300A67944A7E4AD3EE6A7EF2D3768BB90F73573791FB3A0D5AE6219FA` |
| Signature | Android Debug certificate SHA-256 `382686084AC2A1B81E8B710B9692BD460DD0EA86E1AB7618929531DEF3664C5E`, matching the released v0.3 APK and the previously verified v0.1/v0.2 signer |

This is a **debug-signed, debuggable APK**, not a production or Play Store signing build. It uses the machine's existing Android debug keystore at `%USERPROFILE%\.android\debug.keystore`; that key remains local and was not added to the staged project. The verified certificate continuity means this APK can update v0.1–v0.3 installs signed with that key. Builds on other machines use a different debug key unless the owner manages a release keystore separately. No release-signing key was created or committed.

## Physical validation

No Android phone/tablet or Jensen amplifier was connected during this build. No physical-device validation is claimed for any profile, including XDA94RB.

Still required on real hardware:

1. BLE discovery, permissions, connection, MTU negotiation, AE00/AE01/AE02 discovery, and notification enablement.
2. Verify callback/pacing behavior for all encoded multi-frame control sequences.
3. Confirm audible master/mute and EQ behavior.
4. Confirm distinct XDA94RB front and rear crossovers and verify no unsupported gain claim.
5. Confirm bass boost and each available RGB mode/color.
6. Exercise disconnect, reconnect, failed writes, and safe state retention.
7. Test each XDA profile before calling it physically validated.
