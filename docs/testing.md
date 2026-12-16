# v0.6 test and hardware status

## Automated coverage

The v0.5 project contains unit tests for:

- JLBT version-query frame bytes, including header and sequence.
- Master volume/mute packet layout and the OEM 0–20 range.
- Five-band speaker EQ packet bytes and ten-to-five-band interpolation.
- RGB command encoding.
- XDA94RB front/rear crossover selector and filter bytes.
- Supported crossover modes/slopes and filter-only writes that do not retransmit bass boost.
- EQ response points and the configured full-range/HPF/LPF cutoff behavior.
- OEM 0–10 output values encoded into both channels of a pair via `0x83` only when every profile output has an explicit local value.
- Output values are cleared when switching amplifier profiles, so a full vector must be initialized for the selected profile.
- Missing legacy output levels remain uninitialized; edited levels are retained in presets.
- Channel-pair and single-channel profile mappings; incomplete or ambiguous output vectors are not encoded.
- Rejection of a channel group absent from the selected profile.
- XDA-only model selection/detection and safe migration from removed JA/BOA profiles.
- Bass-boost on/off golden frames and the absence of a numeric boost-level transfer.
- Explicitly unsupported X-OVER input gain, independent pair EQ, parametric EQ transfer, remote-bass-level transfer, RGB speed, partial `0x83` writes, and protocol readback; full-vector output-level encoding is supported by source evidence but has not been physically verified.
- Hue-wheel geometry, v0.2 PEQ settings ignored during migration, and serialized BLE-writer ordering/error propagation.
- Centered control-panel and compact lighting layouts are represented by 360 dp and 320 dp Compose previews.

Run from the project root:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain
```

Result: **BUILD SUCCESSFUL**; 37 unit tests, 0 failures, 0 errors, and 0 skipped. The v0.6 release APK was built with `ANDROID_RELEASE_USE_DEBUG_KEY=true`, is non-debuggable, and is signed by the same certificate as v0.5. It is update-compatible with v0.5 installations using that local debug key, but it is not production-signed.

| v0.6 artifact detail | Verified value |
|---|---|
| Output | `jensen-dsp-amp-android-v0.6-release.apk` |
| Package / version | `com.bigrzz.xdadsp` / `0.6` (version code 7) |
| Android API | min 23, target 35 |
| Size | 7,471,696 bytes |
| SHA-256 | `F45E879DD767818EE01744DD68F276F914B20088F68138DAE8F592818561A55C` |
| Signature | Android Debug certificate SHA-256 `382686084AC2A1B81E8B710B9692BD460DD0EA86E1AB7618929531DEF3664C5E`, matching the v0.5 APK |

`adb devices` reported no connected device, so the Compose previews were compiled but not rendered on an emulator/device. No Jensen amplifier was connected.

## Previous v0.5 release artifact and signing

| Artifact detail | Verified value |
|---|---|
| Output | `jensen-dsp-amp-android-v0.5-debug-signed.apk` |
| Package / version | `com.bigrzz.xdadsp` / `0.5` (version code 6) |
| Android API | min 23, target 35 |
| Size | 9,995,461 bytes |
| SHA-256 | `3646BECCC2C5FE30EEE90BC4B2333C45D8286B9D6CA704061DC1E70D74D1F15B` |
| Signature | Android Debug certificate SHA-256 `382686084AC2A1B81E8B710B9692BD460DD0EA86E1AB7618929531DEF3664C5E`, matching the released v0.4.1 APK |

This is a **debug-signed, debuggable APK**, not a production or Play Store signing build. It uses the machine's existing Android debug keystore at `%USERPROFILE%\.android\debug.keystore`; that key remains local and was not added to the repository. The matching v0.4.1 certificate and higher version code allow it to install as an update to that release on devices signed with the same key. Builds on other machines use a different debug key unless the owner manages a release keystore separately. No release-signing key was created or committed.

## Physical validation

No Android phone/tablet or Jensen amplifier was connected during this build. No physical-device validation is claimed for any profile, including XDA94RB.

Still required on real hardware:

1. BLE discovery, permissions, connection, MTU negotiation, AE00/AE01/AE02 discovery, and notification enablement.
2. Verify callback/pacing behavior for all encoded multi-frame control sequences.
3. Confirm audible master/mute and EQ behavior.
4. Confirm XDA94RB output-pair persistence and audible effect; the required full-vector apply and explicit confirmation do not prove partial-write behavior.
5. Confirm bass boost and each available RGB mode/color.
6. Exercise disconnect, reconnect, failed writes, and safe state retention.
7. Test each XDA profile before calling it physically validated.
