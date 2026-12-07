# Corresponding source for Connecso Android releases

Each release must provide a source archive built from the same commit as its
APK/AAB. The archive is named `Connecso-Android-<version>-source.zip` and is
published beside the binaries. It contains the preferred source form for
modification, including the embedded Aether connection engine, Android bridge,
application source, legal notices, lockfiles, and native build scripts.

## Rebuilding bundled components

Run the instructions in `.github/workflows/release.yml` on the checked-out
release source. `native/chain/setup.ps1`, `native/psiphon/setup.ps1`, and
`native/tor/setup.ps1` retrieve the pinned source/data inputs recorded by their
scripts; their build scripts compile the corresponding native artifacts.
Gradle lockfiles and Cargo/Go dependency metadata pin additional dependencies.

## License and modification records

- The application and embedded Aether connection engine are under AGPL-3.0;
  the engine's upstream revision and Android changes are documented in
  `native/aether/UPSTREAM.md` and `docs/AETHER_2_4_MERGE.md`.
- The exit-chain source modification is recorded in
  `native/chain/patches/0001-reality-client-version.patch`.
- Other component licenses, source revisions, and notices are listed in
  `THIRD_PARTY_NOTICES.md`.
- The complete AGPL text is in `LICENSE`; associated component license texts
  are in `licenses/` and `native/`.

Releases must not be published without the matching source archive and legal
notices. This document is release-process guidance and is not legal advice.
