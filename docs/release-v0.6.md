# Jensen DSP Amp for Android v0.6

## Changes

- Changed master volume to the OEM app's 0–20 range, including persisted settings and preset normalization.
- Added latest-value realtime writes for master volume/mute, graphic EQ, crossover and bass boost, and RGB controls while connected and after profile confirmation.
- Separated filter changes from bass-boost writes; filter type and slope mappings are validated before frame encoding.
- Added an EQ response preview derived from the app's configured EQ values and crossover setting.
- Reduced the size of the master/profile cards, sliders, and RGB wheel.

## Limitations

- The available protocol evidence does not establish a DSP settings readback command/parser. Connection still sends version, firmware, and mode-count queries only; local values are not represented as hardware-read settings.
- GATT write callbacks confirm only Android transport status, not DSP acceptance or audible output.
- Crossover transitions, persistence, and audible behavior have not been tested on a physical XDA amplifier. Do not treat the crossover changes as physically verified.
- The `0x83` output-level path still rewrites the complete output vector and requires explicit initialization and confirmation.
- The v0.5 APK is signed with the local Android debug certificate. This v0.6 APK uses the same certificate so it can update v0.5 installations; it is still a debug-signed APK, not a production signing identity.
- The `release` build variant is non-debuggable, but must not be described as production-signed. Confirm the APK certificate matches v0.5 before publishing.
- Release signing supports `ANDROID_RELEASE_USE_DEBUG_KEY=true` as an explicit opt-in for the local debug key. A production key can instead be supplied with `ANDROID_RELEASE_STORE_FILE`, `ANDROID_RELEASE_STORE_PASSWORD`, `ANDROID_RELEASE_KEY_ALIAS`, and `ANDROID_RELEASE_KEY_PASSWORD`; keep key material outside the repository and never send credentials in chat.

## Artifact

| Detail | Value |
|---|---|
| APK | `jensen-dsp-amp-android-v0.6-release.apk` |
| Application ID | `com.bigrzz.xdadsp` |
| Version | `0.6` (version code 7) |
| Android | Minimum API 23; target API 35 |
| Size | 7,471,696 bytes |
| SHA-256 | `F45E879DD767818EE01744DD68F276F914B20088F68138DAE8F592818561A55C` |
| Signing certificate SHA-256 | `382686084AC2A1B81E8B710B9692BD460DD0EA86E1AB7618929531DEF3664C5E` |

The certificate matches v0.5, so this release can update installations signed with the same local debug key. It is not a production-signed APK.

## Version

| Detail | Value |
|---|---|
| Application ID | `com.bigrzz.xdadsp` |
| Version | `0.6` (version code 7) |
| Android | Minimum API 23; target API 35 |
