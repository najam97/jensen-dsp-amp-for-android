# Jensen DSP Amp for Android v0.5

## Changes

- Added OEM-referenced 0–10 output-level controls for mapped channel pairs and single-channel outputs.
- Output levels remain local until every output for the selected profile has an explicit value. Applying them requires a separate confirmation and sends all output values in the existing `0x83` command.
- Changing amplifier profiles clears saved output levels so a vector configured for another profile is not reused.
- The UI explains that the full-vector write replaces all channel outputs and is not an output-pair-only update.

## Limitations

- Available OEM analysis supports the 0–10 values and pair mapping, but no partial-write semantics or device readback is established.
- XDA94RB physical persistence and audible effect remain unverified; no hardware validation is claimed.
- Ordinary master and preset writes still use the existing command that mirrors master volume to output channels; reapply the configured full vector afterward if needed.
- The debug-signed APK is for direct installation/testing, not a Play Store production release.

## Artifact

| Detail | Value |
|---|---|
| APK | `jensen-dsp-amp-android-v0.5-debug-signed.apk` |
| Application ID | `com.bigrzz.xdadsp` |
| Version | `0.5` (version code 6) |
| Android | Minimum API 23; target API 35 |
| Size | 9,995,461 bytes |
| SHA-256 | `3646BECCC2C5FE30EEE90BC4B2333C45D8286B9D6CA704061DC1E70D74D1F15B` |
| Debug signing certificate SHA-256 | `382686084AC2A1B81E8B710B9692BD460DD0EA86E1AB7618929531DEF3664C5E` |

The signer matches v0.4.1, so the APK can update installations of that release signed with the same local debug key. The installable APK and release notes are published with the [v0.5 GitHub release](https://github.com/najam97/jensen-dsp-amp-for-android/releases/tag/v0.5).
