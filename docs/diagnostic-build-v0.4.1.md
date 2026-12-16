# Diagnostic debug companion v0.4.1

The v0.4.1 APK is a local diagnostics companion for the standard v0.4 Jensen DSP Android app. It is debug-signed and not a production or Play Store build. It uses the same package and signing certificate as v0.4, with a higher version code, so it installs as an update to v0.4 installations signed with the project's debug key.

## Capture and export

1. Install the v0.4.1 diagnostic APK over the standard v0.4 app.
2. Open the left drawer and choose **Diagnostics · debug build**.
3. Start capture before scanning and connecting if service discovery should be included.
4. Connect to the supported XDA amplifier and perform actions in this diagnostic app. Starting capture does not send any Bluetooth command or change amplifier settings.
5. Stop capture, then choose **Export / share .txt** and explicitly select a save or share destination.

Capture is off by default. It records only operations from this app's own BLE connection; Android does not expose passive capture of Bluetooth LE Explorer or another app's GATT traffic. In particular, this build cannot capture a Sync action performed in the original app. Reproduce relevant controls in this diagnostic app instead. The build does not add unsupported gain controls or undocumented commands.

The bounded in-memory log includes UTC timestamps, app/API/profile context, connect/disconnect and error events, discovered GATT service/characteristic/descriptor UUIDs and characteristic properties, notification subscription state, user-driven apply operations, exact AE01 outgoing frame bytes, AE01 write callback status, and raw AE02 notifications. Complete JLBT frames are additionally decoded to sequence, opcode, and payload. GATT write callbacks confirm transport completion only, not amplifier acceptance or readback.

Logs are held in memory (maximum 512 KiB; oldest entries are discarded at the limit) and are lost when the app closes unless exported. Raw frames may reveal amplifier settings. Bluetooth addresses are omitted by default. The explicit **Include full Bluetooth address** switch opts in for subsequent events; switching it off redacts addresses already in the current buffer. Logs are not uploaded automatically.

## Artifact and validation

| Detail | Value |
|---|---|
| Application ID | `com.bigrzz.xdadsp` |
| Version | `0.4.1-debug` (version code 5) |
| Android | Minimum API 23; target API 35 |
| APK size | 9,995,522 bytes |
| SHA-256 | `B8524C18379F163487F15224F87C16D51F0EA43C406BC6A56C2EEE7002170785` |
| Debug signing certificate SHA-256 | `382686084ac2a1b81e8b710b9692bd460dd0ea86e1ab7618929531def3664c5e` |

The certificate matches the standard v0.4 APK signer. The local Android debug key is not included in the repository. Clean unit tests passed (25 tests, no failures or skips); debug and release builds completed. No Android device or Jensen amplifier was used for physical validation.

Build command:

```powershell
.\gradlew.bat :app:clean :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain
```
