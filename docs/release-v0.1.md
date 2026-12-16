# Jensen DSP Amp for Android v0.1

Initial Android-only release of the native Jensen XDA DSP controller.

## Install

Download `jensen-dsp-amp-android-v0.1-debug-signed.apk` from this release and install it on Android 6.0 (API 23) or later. Android may ask you to allow your browser or file manager to install unknown apps. The same instructions and an ADB alternative are in the project README.

## Included

- Native Kotlin/Jetpack Compose app with BLE scanning and GATT controls.
- App profiles for XDA91RB, XDA92RB, XDA94RB, XDA95RB, JA1B, JA2B, JA4B, JA5B, and BOAUNO.
- XDA94RB front CH1/2 and rear CH3/4 crossover channel selection.
- Apache-2.0 project license and third-party notices.

## Compatibility and validation

This APK is debug-signed and debuggable, not signed with a production release key. Its signer is Android Debug; certificate SHA-256: `382686084AC2A1B81E8B710B9692BD460DD0EA86E1AB7618929531DEF3664C5E`. No private key or signing credential is included in this repository. The build machine's local debug keystore is retained for matching debug updates; other machines will use a different key unless a release keystore is separately configured.

Automated validation: 10 unit tests passed and the debug APK signature verified. No Android device or Jensen amplifier was connected. The profiles are not physically validated. DSP readback, independently controlled amplifier gain, PEQ transfer, remote-bass-level transfer, and RGB speed remain unsupported or unverified as described in the README and protocol notes.

## Integrity

APK SHA-256: `D380339E41817E9B9590897BB0F16BA343003757E976E4ECF791E1E4F2589F6F`
