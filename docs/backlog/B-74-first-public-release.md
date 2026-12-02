---
id: B-74
title: "The first public release: a GitHub release with the disk image and the MSI"
status: done
priority: P2
size: S
stage: stage-6-ship
---

# B-74 — The first public release: a GitHub release with the disk image and the MSI

The repository has been public since 2026-12-01 (B-57), and nothing in it can be downloaded. A tester
gets a disk image the owner built and handed over (`make dmg`, B-30), and on Windows an MSI is built by
hand (B-70). The README tells a visitor how to build both, not where to get them.

- **The decision and its reason.** A tag `v<version>` makes a GitHub release with both installers, built
  from the commit the tag names. The MSI is built by CI on windows-2025: nothing on it is the owner's.
  The disk image is built on the owner's Mac by `make release-dmg` and attached to the same release,
  because its signature is the owner's Apple Development identity: a signed bundle keeps its permission
  grants across an update, and that path is the one checked on another Mac (docs/services/app.md §3b).
  The release stays a draft until both are attached; the owner's choice, 2026-12-02.
- **Rejected:** the disk image built by CI, ad-hoc signed. macOS would forget the microphone and capture
  grants at every update, and an ad-hoc image was never checked on another Mac. Also rejected for now:
  the Apple Development certificate in the repository's secrets, which is the owner's to put there.
- **The installers' version.** jpackage on macOS refuses a first number of 0, so the installers carry
  the product's version with its first number one higher (0.1.0 is 1.1.0). It only grows, which an MSI
  upgrade needs (B-70), and 1.1.0 is above the 1.0.1 that B-70 installed.
- Not covered: notarization, a signed MSI, an update check in the app.

- AC: pushing `v0.1.0` makes a draft release with `pisar-0.1.0-windows-x64.msi`, whose extracted
  contents hold the app, its companion and the Windows native library of the pipeline.
- AC: `make release-dmg` on the tagged commit attaches `pisar-0.1.0-macos-arm64.dmg`, and refuses on any
  other commit or a dirty tree.
- AC: the README says where to download pisar and how to install and update it on each system.
- Anchors: `.github/workflows/release.yaml`, `scripts/release-dmg.sh`, `app/build.gradle.kts`,
  `app/macos/make-dmg.sh`, `README.md`.

## Done, 2026-12-02

- **The rehearsal found that Temurin 25 cannot build the MSI.** It ships no jmods (JEP 493), and jlink
  from such a JDK refuses `jdk.jlink`, which `includeAllModules` asks for: `createRuntimeImage` failed on
  windows-2025, and the Windows host's Temurin 25.0.1 printed the same refusal. B-70's MSI had been built
  with Microsoft's JDK 25, the host's `JAVA_HOME`, which ships them; the release job now sets that one up
  (#20). The macOS build uses the Mac's own JDK and is not affected.
- **`v0.1.0` was released** on 2026-12-02 from `f9a93c1`:
  [the release](https://github.com/youndie/pisar/releases/tag/v0.1.0).
  - `pisar-0.1.0-windows-x64.msi`, 137,953,984 bytes, built by the tag's run. Extracted with
    `msiexec /a`, it held `pisar\pisar.exe`, `pisar\app\resources\pisar-companion.exe` and
    `sherpa-onnx-native-lib-win-x64-2.0.1-….jar`.
  - `pisar-0.1.0-macos-arm64.dmg`, 157,641,490 bytes, attached by `make release-dmg`. Mounted, its bundle
    verified with `codesign --verify --deep --strict`, carried version 1.1.0 and an executable companion.
  - `make release-dmg` refused a dirty tree before building anything.
- **Not checked:** the released MSI installed on a Windows machine, and the released image on a Mac
  that has never seen pisar. Both are the same builds as B-70's and B-30's paths, from the tagged commit.
