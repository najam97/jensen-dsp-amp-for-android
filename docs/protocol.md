# BLE protocol and capability notes

## Evidence boundary

This note records packet formats encoded by the Android app and compared against the upstream TypeScript and iOS implementations, plus static analysis of the user-provided OEM APK. The APK was not run. This is not a vendor protocol specification; capability statements are limited to observed source encoders and APK behavior and are not a substitute for physical amplifier testing.

## GATT transport

| Role | UUID |
|---|---|
| Service | `0000AE00-0000-1000-8000-00805F9B34FB` |
| Write characteristic | `0000AE01-0000-1000-8000-00805F9B34FB` |
| Notification characteristic | `0000AE02-0000-1000-8000-00805F9B34FB` |
| Client Characteristic Configuration Descriptor | `00002902-0000-1000-8000-00805F9B34FB` |

The Android transport requests ATT MTU 64 and requires a negotiated MTU of at least 33. The largest encoded frame currently used by the app is 30 bytes (15-byte header plus 15-byte EQ payload), so the default ATT payload is insufficient for an unfragmented write. Each frame is sent through a serialized writer and waits for the Android GATT write callback. A callback is not an amplifier-level acknowledgement.

Notifications from AE02 are displayed as raw bytes. No verified parser for DSP state readback exists in the inspected implementations.

## JLBT frame

The frame is a 15-byte header followed by the command payload:

| Byte offsets | Meaning |
|---|---|
| 0-3 | ASCII `JLBT` (`4A 4C 42 54`) |
| 4-7 | Incrementing sequence number, unsigned big-endian; current encoder starts at 1 |
| 8-12 | Reserved/zero in the compared encoders |
| 13 | `01` in the compared encoders |
| 14 | Payload length in bytes |
| 15 onward | Payload |

Golden frame for the version query: `4A4C4254000000010000000000010180`. It represents sequence 1, a one-byte payload, and opcode `80`.

The Android implementation does not fragment frames. If the required MTU is unavailable, the connection is not marked ready for control writes.

## Commands used by the app

| Opcode | Use | Known payload shape / limits |
|---|---|---|
| `80` | Query version | One-byte command payload. |
| `83` | Master volume/mute and per-output levels | Eight-byte command payload. Master value is limited to 0-20; mute is represented in the high bit. The OEM app exposes per-channel output values as 0-10 and writes matching values to adjacent channel pairs. Android only writes this full output vector after the user initializes every profile channel and confirms the all-output apply; no partial-write semantics are established. |
| `85` | Query mode count | One-byte command payload. |
| `88` | EQ family | Subcommand `00` selects a built-in EQ preset; subcommand `01` sends five encoded EQ gains; subcommand `04` toggles bass boost. |
| `89` | RGB | Existing flags encode off/solid/cycle/breathe; color and brightness are included. No verified animation-speed field is sent. |
| `8B` | Filter setting | Filter type followed by 16-bit big-endian frequency. Type mapping: HPF `01/02/03`, LPF `04/05/06`; full-range uses type `00` and 20 Hz. |
| `8C` | Channel selection | Selects the channel/group before filter or sub-EQ commands. |
| `90` | Query firmware | One-byte command payload. |

## EQ and crossovers

The app exposes ten graphic EQ points at 31, 62, 125, 250, 500, 1,000, 2,000, 4,000, 8,000, and 16,000 Hz. The existing encoder accepts five speaker-EQ points at 63, 240, 1,000, 6,500, and 12,000 Hz. Android interpolates the app values logarithmically to those five centers and clamps encoded gain to +/-9 dB. Profiles with a sub group use the existing sub centers 45, 63, 100, 200, and 320 Hz.

The upstream EQ UI keeps one `eqGains` array and uses the selected output group to calculate/display its crossover response context. The inspected `encodeGraphic` implementation sends one shared speaker-EQ payload; it does not select front/rear channels before that write. Android follows this behavior and labels the group selector as crossover context only. Independent speaker EQ per channel pair is not established by the available source protocol and is not claimed.

For XDA94RB, the profile routes the front pair CH1/2 to protocol channel selector 1 and the rear pair CH3/4 to selector 3 for filter/crossover commands. Those selectors are not evidence of independent EQ routing. The OEM APK separately writes per-channel output levels through `0x83`; the Android app stores 0–10 values for mapped pairs and single-channel outputs. These local levels are cleared when the selected amplifier profile changes. Because neither the OEM evidence nor the supplied XDA94RB diagnostic log establishes partial-write semantics or hardware readback, Android requires an explicit value for every output channel and a confirmation before writing the full vector. The diagnostic log contains master writes mirrored across outputs, not a pair adjustment, so it does not verify physical pair-level persistence or audible effect.

## X-OVER input gain and sync actions

The upstream TypeScript model has `gainMv` in its channel-group state. The X-OVER slider displays 200 mV–6.0 V in 50 mV increments and defaults each group to 500 mV. However, the Bluetooth encoder never reads that field: `encodeMaster` serializes master volume/mute only, and `encodeXover` emits channel selection (`0x8C`), crossover filter/frequency (`0x8B`), and bass-boost on/off (`0x88 0x04`). The full `encodeSession` sync therefore does not transfer `gainMv`. The OEM APK's `0x83` output-level controls are a separate feature and do not establish support for this X-OVER input-gain field.

The protocol file declares `channelSync` (`0x8E`), `filterReset` (`0x8F`), and `EQ_SUB.allSync` (`0x05`), but those constants have no call sites or payload implementation in the inspected source. The upstream X-OVER component has no per-group Sync or Default handler. Its only DSP reset recreates local defaults (including 500 mV input-gain state); the upstream general BLE sync path still omits that field. The `0x8E` channel-sync payload concerns crossover/EQ masks, not gain. The iOS app has no `gainMv` state or gain encoder; its sync writes master, shared EQ, channel-1 filter/bass boost, and RGB only. Android's output levels are stored separately from crossover and EQ state and transferred only through the dedicated, confirmed full-vector action after every output channel has been initialized. Ordinary master and preset writes retain the existing master-mirrors-outputs behavior and do not transfer these saved output levels. No separate gain Sync/Default command is added; no hardware default is asserted.

The `88 04` bass-boost command carries a single boolean value (`00` off, `01` on). The upstream TypeScript UI shows a 0–12 dB amount in `src/components/app/xover-view.tsx`, but `src/lib/dsp/response.ts` uses that value only for its local response curve; `src/lib/bluetooth/protocol.ts` encodes only the boolean. The iOS `ios-app/XDADSP/Jlbt.swift` encoder likewise sends only on/off. Therefore a 0–10 (or 0–12) dB hardware control is not established by the available source. Android exposes only the verified toggle and does not include a local-only PEQ editor. The documented evidence also does not establish a hardware readback mechanism, independent pair EQ, X-OVER input-gain transfer, remote-bass-level transfer, or RGB speed transfer.

Only XDA91RB, XDA92RB, XDA94RB, and XDA95RB profiles are available in v0.4. JA and BOA profiles remain excluded. The XDA profile definitions preserve the upstream channel groups; their real-device applicability remains unverified.

## Connection synchronization

On connection, the app sends only the version, firmware, and mode-count queries. The inspected protocol has no verified DSP settings readback parser, so the app cannot retrieve all current amplifier settings or assert that saved local values match the device. After the user confirms the correct model profile, supported master, graphic EQ, crossover/bass-boost, and RGB edits are sent in realtime as serialized GATT writes. The app does not automatically push saved defaults on connection. Output levels stay local while edited; the dedicated Apply all output levels action requires initialized values for every channel and an additional confirmation because the `0x83` write replaces the full vector. Ordinary master and preset writes retain the existing master-mirrors-outputs behavior. GATT callbacks report transport status, not confirmed DSP state.
