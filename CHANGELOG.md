# Changelog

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
