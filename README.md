<p align="center">
  <img src="assets/jensen-dsp-amp.svg" alt="Jensen DSP Amp for Android" width="720">
</p>

<h1 align="center">Jensen DSP Amp for Android</h1>

<p align="center">A native Android Bluetooth controller for Jensen XDA DSP amplifiers.</p>

<p align="center"><strong>Version 0.5</strong> · <a href="LICENSE">Apache-2.0</a></p>
<p align="center"><a href="https://github.com/najam97/jensen-dsp-amp-for-android/releases/tag/v0.5">Download the v0.5 APK</a></p>

> Independent community project. Jensen and XDA names are used only to describe compatibility; this project is not affiliated with or endorsed by Jensen or ASA Electronics.

## Previous diagnostic debug companion

The [v0.4.1 diagnostic build](https://github.com/najam97/jensen-dsp-amp-for-android/releases/tag/v0.4.1) is an opt-in debugging companion. It records only this app's own BLE operations, keeps logs local until explicitly exported/shared, and is not a passive Bluetooth sniffer. See [diagnostic build instructions](docs/diagnostic-build-v0.4.1.md).

## What it does

The app is written in Kotlin with Jetpack Compose. It discovers nearby BLE devices, connects to the Jensen DSP GATT service, and sends the protocol-backed controls listed below. App settings and user presets are stored on the device. A left navigation drawer holds Bluetooth connection controls, dark/light mode, accent colors (including Android 12+ Material You), and an app-exit action.

The XDA94RB is the primary four-channel profile. Its front and rear crossover groups select different DSP channels. The app EQ view follows the selected pair's crossover context, but the verified speaker-EQ packet is shared; it does **not** establish independent front/rear EQ routing or calibrated amplifier gain. The separate output-level control follows the OEM 0–10 channel-value path, but its physical effect remains unverified.

## Amplifier profiles

Only Jensen XDA profiles are selectable in this release. These are app profiles, not a claim of manufacturer certification or physical validation. The app asks the user to confirm a profile when it cannot identify a known model name. JA and BOA models are not supported.

| Model | App channel groups |
|---|---|
| XDA91RB | Sub / CH1 |
| XDA92RB | Front / CH1-2 |
| **XDA94RB** | **Front / CH1-2; Rear / CH3-4** |
| XDA95RB | Front / CH1-2; Rear / CH3-4; Sub / CH5 |

Profiles and protocol behavior are covered by automated unit tests. No Android device or Jensen amplifier has been connected for physical validation; all model profiles remain unverified on hardware.

## Controls and limits

| Capability | Status |
|---|---|
| Master volume and mute | Sent using the existing volume command; volume is clamped to 0-40. A successful Android GATT write callback is transport status, not proof the DSP applied it. |
| Graphic EQ | Ten app bands are sampled onto the existing five DSP speaker-EQ centers. The encoded DSP gains are clamped to +/-9 dB. This is a shared speaker-EQ write, not separately routed front/rear EQ. Sub-equipped profiles use the existing five sub-EQ centers. |
| Crossover | HPF, LPF, and full-range selection with the existing filter-type mapping. XDA94RB front and rear crossover settings use protocol channel selectors 1 and 3. |
| Output levels | OEM-referenced 0–10 steps for mapped channel pairs and single outputs. Values stay local until every output is initialized and an explicit confirmation sends the complete `0x83` output vector; this is not a dB scale. Partial writes and readback are unverified, and XDA94RB persistence/audible effect have not been tested. |
| Bass boost | On/off only. No user-adjustable boost amount is transferred. |
| RGB | Existing off, solid, cycle, and breathe flags, with hue-wheel color selection, saturation, and brightness. An RGB animation-speed command is not established. |
| Parametric EQ | Not included. The inspected encoders do not establish a PEQ transfer format, so v0.3 removes the local-only editor. |
| Channel input gain | Not implemented. The original 200 mV–6.0 V `gainMv` slider updates local state, but `encodeMaster`/`encodeXover` omit it; no verified XDA gain command, per-group Sync, or Default handler exists. |
| Remote-bass level | Not implemented as a hardware control; no verified transfer command was found. |
| DSP readback | Not available in the app. AE02 notifications are shown as raw bytes; there is no verified response parser or state mapping. |
| Presets | Built-in graphic EQ profiles and user snapshots. Applying one sends only verified controls; the UI reports the latest successful GATT write callbacks, not a confirmed active amplifier preset. |

See [protocol and capability notes](docs/protocol.md) for packet framing and the evidence boundary.

The original repository's EQ view uses one shared `eqGains` array and renders the selected channel group's crossover context on its response curve. The inspected command encoder does not demonstrate separate speaker-EQ writes per channel pair. This release intentionally keeps that limitation explicit instead of claiming unsupported independent routing.

## Bluetooth and synchronization

- Scanning is user initiated. Android 12+ uses the runtime `BLUETOOTH_SCAN` and `BLUETOOTH_CONNECT` permissions; older supported versions request fine location for BLE scanning.
- The app looks for service `AE00`, writes to `AE01`, and enables notifications on `AE02` when the characteristic and descriptor support them.
- It requests a 64-byte ATT MTU and requires at least 33 bytes before sending the existing unfragmented JLBT frames.
- GATT writes are serialized, callback-checked, and timed. Errors are surfaced in the app.
- On connection, the app sends version, firmware, and mode-count query frames only. It does not push saved control defaults automatically.
- Output levels are cleared when changing amplifier profiles. Their dedicated apply action explicitly rewrites every output; ordinary master and preset writes retain the existing master-mirrors-outputs behavior.
- There is no verified DSP state readback. A GATT callback confirms only Android's transport operation; it does not confirm amplifier acceptance or audible effect.

## Build and install

Requirements: JDK 17, Android SDK Platform 35, and Android SDK Build-Tools 34.0.0. The Gradle wrapper is included (Gradle 8.9).

From the repository root in PowerShell:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

The installable debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Gradle signs this debug build with the machine's Android debug key. It is suitable for local installation/testing, not a production release signature. A release-signing key must be managed separately and must never be committed to this repository.

To install the APK downloaded from Releases, allow your browser or file manager to install unknown apps in Android Settings, open the downloaded APK, and confirm the install. Disable that permission again afterward if it is no longer needed.

## Tests and hardware validation

The test suite includes JLBT frame and command golden cases, EQ and full output-vector mapping, XDA94RB front/rear crossover-channel selection, XDA-only model and migration checks, unsupported-capability assertions, hue-wheel geometry, settings migration defaults, and serialized BLE-writer behavior. Compact Compose previews cover the centered control panels at 360 dp and the color bar/wheel at 320 dp. See [test and hardware status](docs/testing.md) for current build and artifact details.

Physical acceptance testing remains necessary for BLE discovery, negotiation, command pacing, audible control behavior, each amplifier profile, and disconnect/reconnect behavior. No physical-device results are claimed.

## License and attribution

This Android derivative is licensed under Apache-2.0. It is based on protocol and model work from [bigrzz/xda-dsp](https://github.com/bigrzz/xda-dsp), authored by `@bigrzz`, with rights-holder permission for derivative source and binary distribution relayed by the project owner. The original repository has no declared license; this project's permission and license do not change the terms of material not included here. See [NOTICE](NOTICE) and [provenance and dependency notes](docs/provenance.md).

Third-party runtime and test dependency terms are summarized in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Copyright and license terms for those dependencies remain with their respective owners.
