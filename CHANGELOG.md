# Changelog

## 0.6

- Corrected master volume to the OEM 0–20 range and clamp persisted/profile values to that range.
- Added latest-value realtime transmission for master, graphic EQ, crossover/bass boost, and RGB edits after the amplifier profile is confirmed and the BLE connection is ready.
- Separated crossover-only frames from bass-boost frames so a filter edit no longer retransmits bass boost; crossover types/slopes are validated before encoding.
- Added an EQ response preview with the configured crossover cutoff and made the master/profile cards, sliders, and RGB wheel more compact.
- No DSP settings readback is established. Connection still sends identity/version queries only, and GATT callbacks do not confirm DSP acceptance.
- Physical crossover behavior, persistence, and audible effects remain unverified on an XDA amplifier.
- See [v0.6 release notes](docs/release-v0.6.md).

## 0.5

- Added per-output-level controls using the OEM 0–10 steps for mapped channel pairs and single-channel outputs.
- Output values remain local until every output is initialized for the selected amplifier profile and the user confirms an explicit full-vector `0x83` write; profile changes clear the local output values.
- Added warnings that the write replaces all channel outputs and that partial-write behavior, device readback, XDA94RB persistence, and audible effect are unverified.
- See [v0.5 release notes](docs/release-v0.5.md).

## 0.4.1 — diagnostic debug companion

- Adds an opt-in, debug-only diagnostics screen for this app's own GATT traffic; the standard v0.4 APK remains unchanged.
- Captures timestamped connection/discovery/write/notification/callback/error events, with raw and parsed JLBT frames where valid.
- Logs stay in a bounded local buffer, Bluetooth addresses are omitted by default, and export/share is user-initiated.
- This is not a passive BLE sniffer and does not capture Bluetooth LE Explorer or another app's traffic.
- See [diagnostic build instructions](docs/diagnostic-build-v0.4.1.md).

## 0.4

- Centered master volume and active-profile controls and reflowed the profile chips for narrow phones.
- Reduced the RGB hue-wheel footprint, constrained it to available width, and centered a selected-color swatch inside the ring.
- Re-audited the upstream gain path: the 200 mV–6.0 V per-group `gainMv` slider is not included in `encodeMaster` or `encodeXover`; the general Sync and Reset paths do not transfer it. No gain slider or gain-specific Sync/Default controls are presented as hardware-backed.
- Added compact layout previews and a protocol regression test proving X-OVER packets contain no input-gain transfer.
- Retained XDA-only profiles and the existing explicit GATT-write/readback limitation.
- Updated package version to `0.4` (version code `4`).
- No physical amplifier testing was performed.

## 0.3

- Restricted selectable amplifier profiles to XDA91RB, XDA92RB, XDA94RB, and XDA95RB; JA and BOA profiles are no longer included.
- Removed the six-band parametric EQ editor because no hardware transfer command is established; old locally saved PEQ values are ignored during settings migration.
- Kept bass boost as an on/off control only. The verified command is a boolean and does not transfer the upstream numeric boost amount.
- Added XDA-only profile, removed-model migration, and bass-boost on/off golden tests.
- Preserved honest synchronization status: GATT write callbacks do not establish amplifier readback or confirm applied state.
- Updated package version to `0.3` (version code `3`).
- No physical amplifier testing was performed.

## 0.2

- Moved Bluetooth scanning, connection, device selection, and disconnect controls into a left-side navigation drawer.
- Added persisted light/dark mode and accent choices, including Android 12+ Material You system colors, plus a Quit app action.
- Added a mobile-focused EQ screen with selectable 10-band graphic and 6-band parametric views, logarithmic parametric frequency control, and selected-channel crossover context.
- Reworked RGB color selection into a touch-friendly hue wheel with saturation and brightness controls; the preview uses the same color conversion as the protocol encoder.
- Added built-in graphic EQ presets to the Presets tab and a status for the latest preset write.
- Kept hardware limits explicit: independent channel-pair EQ and amplifier gain are not established by the inspected protocol. The experimental input-gain switch remains disabled; PEQ remains local-only, and preset write callbacks do not confirm active amplifier state.
- Added tests for hue-wheel mapping, backward-compatible appearance defaults, RGB preview/packet consistency, and unsupported independent-EQ capability.
- Updated package version to `0.2` (version code `2`).

## 0.1

- Initial Android-only release. See [the v0.1 release notes](docs/release-v0.1.md).
