# Connecso Aether Client for Android

Connecso Aether is an Android connectivity client with a full-device VPN, per-app split tunneling, connection-method and transport settings, destination subscriptions, LAN proxy sharing, and connection status controls.

## Version 0.1.7

This is a signed **pre-release for testing**, not a stable release. It was built offline with version code `25` and application ID `com.connecso.aether.preview`.

The 0.1.7 build includes updated connection-route search ordering, remembered-endpoint retry timing, subscription destination refresh handling, LAN-sharing controls, expanded route/transport settings, and in-app open-source notices. See the release notes and build manifest for the exact build details.

### Known issues under verification

During device testing, two behaviors still need confirmation and correction before treating this build as stable:

- Adding an activation code while Aether is connected did not automatically refresh the destination list in the full 0.1.7 build.
- A subsequent connection attempt returned to the `Preparing` state. The behavior needs repeatable testing and diagnosis.

Please use the 0.1.7 package for testing only. The previous stable release remains available in the releases list.

## Downloads

Download the architecture-specific APK for your device, or use the universal APK. The Android App Bundle is provided for store or bundle-based installation workflows. The source archive, build manifest, and SHA-256 checksums are included with the release assets.

- [All releases](https://github.com/SocalledTaha/Connecso-Aether-Client/releases)
- [0.1.7 pre-release](https://github.com/SocalledTaha/Connecso-Aether-Client/releases/tag/v0.1.7)

Available package variants:

- `arm64-v8a` — most modern Android phones
- `armeabi-v7a` — 32-bit ARM devices
- `x86_64` — x86-64 Android devices and compatible emulators
- `universal` — contains the supported native ABIs
- `.aab` — Android App Bundle

Verify a downloaded file against `SHA256SUMS.txt` attached to the same release.

## Main capabilities

- Full-device VPN connection and per-app split tunneling
- Aether connection methods and transport configuration
- Destination selection through subscriptions and manual configurations
- LAN HTTP/SOCKS proxy sharing with configurable port, QR codes, and connection details
- Connection status, traffic, and diagnostics
- Light and dark themes and supported interface languages
- In-app licenses and third-party notices

Availability of an option can depend on the Android version, device, and configured connection method.

## Build from source

Use the source archive attached to the release or check out its corresponding source revision. Build requirements and native component setup are documented in [`SOURCE_CODE.md`](SOURCE_CODE.md) and [`.github/workflows/release.yml`](.github/workflows/release.yml). The release build uses Android Gradle tooling and locally supplied native dependencies; a fully offline rebuild requires those pinned inputs to be present in the local build cache.

## Licenses and source

The application and embedded Aether engine are distributed under AGPL-3.0. Third-party components, required notices, license texts, and modification records are collected in [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md), [`licenses/`](licenses/), and the in-app **Settings → Open source licenses** screen.

The corresponding source archive is attached to each release. For questions about the release source, consult [`SOURCE_CODE.md`](SOURCE_CODE.md).
