# Test and hardware status

## Automated coverage

The staged project contains unit tests for:

- JLBT version-query frame bytes, including header and sequence.
- Master volume/mute packet layout.
- Five-band speaker EQ packet bytes and ten-to-five-band interpolation.
- RGB command encoding.
- XDA94RB front/rear crossover selector and filter bytes.
- Rejection of a channel group absent from the selected profile.
- Explicitly unsupported gain, PEQ transfer, remote-bass-level transfer, RGB speed, and protocol readback.
- Serialized BLE writer ordering and error propagation.

Command run from the project root:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain
```

Result: **BUILD SUCCESSFUL**; 10 tests, 0 failures, 0 errors, and 0 skipped. The APK includes the new adaptive launcher icon and legal-notice assets.

| Artifact detail | Verified value |
|---|---|
| Output | `app/build/outputs/apk/debug/app-debug.apk` |
| Package / version | `com.bigrzz.xdadsp` / `0.1` (version code 1) |
| Android API | min 23, target 35 |
| Size | 9,929,209 bytes |
| SHA-256 | `D380339E41817E9B9590897BB0F16BA343003757E976E4ECF791E1E4F2589F6F` |
| Signature | APK Signature v1 and v2 verify; signer is Android Debug, certificate SHA-256 `382686084AC2A1B81E8B710B9692BD460DD0EA86E1AB7618929531DEF3664C5E` |
| Launcher icon | `aapt` confirmed the adaptive icon resource is the packaged application icon |

This is a **debug-signed, debuggable APK**, not a production or Play Store signing build. It uses the machine's existing Android debug keystore at `%USERPROFILE%\.android\debug.keystore`; that key remains local and was not added to the staged project. Future debug APKs made with that same keystore can update this installation; builds on other machines will use a different key unless the owner manages a release keystore separately. No release keystore or private signing key was created or committed.

## Physical validation

No Android phone/tablet or Jensen amplifier was connected during this staging build. No physical-device validation is claimed for any profile, including XDA94RB.

Still required on real hardware:

1. BLE discovery, permissions, connection, MTU negotiation, AE00/AE01/AE02 discovery, and notification enablement.
2. Verify callback/pacing behavior for all encoded multi-frame control sequences.
3. Confirm audible master/mute and EQ behavior.
4. Confirm distinct XDA94RB front and rear crossovers and verify no unsupported gain claim.
5. Confirm bass boost and each available RGB mode/color.
6. Exercise disconnect, reconnect, failed writes, and safe state retention.
7. Test other listed model profiles separately before calling them hardware-supported.
