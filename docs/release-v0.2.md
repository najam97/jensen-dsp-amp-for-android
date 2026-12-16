# Jensen DSP Amp for Android v0.2

## Highlights

- Left drawer for Bluetooth connection controls, appearance settings, and app exit.
- Persisted light/dark themes and orange, blue, teal, purple, or Android 12+ Material You accents.
- Improved mobile EQ controls with 10-band graphic / 6-band parametric selection and channel-pair crossover context.
- Hue-wheel RGB selection with saturation and brightness adjustment.
- Built-in graphic EQ presets and accurate most-recent-write status.

## Capability limits

The upstream UI and encoders show one shared graphic EQ values list and one shared speaker-EQ write; the selected group supplies crossover response context. Independent graphic EQ transfer per front/rear pair is not established by the inspected protocol and is not claimed. XDA94RB front/rear selectors remain specific to crossover/filter settings. Input gain remains unavailable because there is no verified gain command; the experimental switch is disabled. PEQ remains local-only. There is no decoded amplifier readback, so successful GATT callbacks cannot confirm an active hardware preset.

## Validation and artifact

- Build/test command: `.\gradlew.bat :app:clean :app:testDebugUnitTest :app:assembleDebug --console=plain`
- Unit tests: 14 passed.
- UI instrumentation: not run; no Android emulator or connected device was available.
- Physical amplifier validation: none; no hardware was connected.
- APK package/version: `com.bigrzz.xdadsp` / `0.2` (version code 2), minimum API 23.
- APK size: 9,961,976 bytes.
- SHA-256: `36946040C99B0FFDF41AC2381BCF0860100AE6D373B48916BBB9F842D9C33AC8`.
- Signing: debug-signed with the existing local Android Debug key. The verified v0.2 signer matches the v0.1 certificate: `382686084AC2A1B81E8B710B9692BD460DD0EA86E1AB7618929531DEF3664C5E`.
