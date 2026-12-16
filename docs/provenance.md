# Source and dependency provenance

## Permission and project license

The project owner relayed written rights-holder permission covering use of the original repository and source to develop, modify, extend, and publish derivative applications and compiled binaries, including commercial availability, with credit and attribution. The rights-holder specifically allowed publication of the derivative Android project under MIT, Apache-2.0, or another suitable open-source license. The project is distributed under Apache-2.0; see the root `LICENSE` and `NOTICE`.

The original repository itself still has no declared license (`license: null` in GitHub repository metadata and a 404 from its license endpoint). The permission applies to the derivative materials used here; it does not change the status of original-repository content that is not included in this Android project.

## Android source

The Kotlin Android implementation and Android BLE transport are a native port. Protocol and model behavior were derived by comparing the existing repository's:

- `src/lib/bluetooth/protocol.ts`
- `src/lib/dsp/models.ts`
- `ios-app/XDADSP/Jlbt.swift`
- `ios-app/XDADSP/BleManager.swift`
- `ios-app/XDADSP/DSPState.swift`

GitHub contributor metadata listed `bigrzz` as the sole contributor (two contributions). The relevant model and TypeScript protocol file history is by `bigrzz`; the iOS JLBT implementation history is also by `bigrzz`. No iOS or web project files are included in this Android repository. The original repository's copyright and attribution are recorded in `NOTICE`.

The vector README logo and Android launcher icon were newly drawn for this project from the user's supplied artwork reference. No upstream image files, third-party fonts, or other third-party visual assets are bundled.

## Build dependencies

The staged Android module declares the following direct dependencies in `app/build.gradle.kts`:

- AndroidX Core KTX 1.15.0
- AndroidX Activity Compose 1.10.1
- AndroidX Lifecycle Runtime/ViewModel Compose 2.8.7
- AndroidX DataStore Preferences 1.1.3
- Kotlinx Serialization JSON 1.7.3
- Kotlinx Coroutines Android and test 1.9.0
- AndroidX Compose BOM 2025.02.00 and Compose UI, Material 3, and Foundation artifacts
- JUnit 4.13.2 for unit tests

The resolved debug runtime contained 107 components. Maven POM metadata identified the AndroidX/Jetpack, Kotlin, Kotlinx, Okio, and related runtime components as Apache-2.0, with one AndroidX DataStore external Protobuf component marked BSD-3-Clause. The Guava `listenablefuture:1.0` POM does not include license metadata; Maven Central reports Apache-2.0 and its Guava parent/source project is Apache-2.0. No embedded NOTICE/LICENSE files were found in the resolved runtime archives. The debug test runtime also includes JUnit 4.13.2 under EPL-1.0 and Hamcrest Core 1.3 under its bundled BSD license; these are test-only and are not packaged in the APK. Third-party notices and the applicable BSD text are in `THIRD_PARTY_NOTICES.md`.

This audit covers the dependency graph resolved by the staged debug build. Recheck it when dependencies change.
