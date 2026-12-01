---
id: B-70
title: "An MSI installs pisar on Windows, and the installed app records a call"
status: open
priority: P2
size: M
stage: stage-7-windows
blocked_by: [B-67, B-68, B-69]
---

# B-70 — An MSI installs pisar on Windows, and the installed app records a call

The bundle is a DMG only: `nativeDistributions` names `TargetFormat.Dmg`, and `make dmg` signs it for
the owner's Mac (B-30). A tester on Windows has nothing to install.

- **The decision and its reason.** Compose's `packageMsi` builds an MSI with jpackage, carrying the
  runtime, the app and `pisar-companion.exe` in its resources ([B-68](B-68-the-app-records-through-companion-windows.md)).
  It installs per user, with a Start menu entry and an upgrade code fixed once, so that a later MSI
  upgrades it in place. An MSI is what jpackage makes on Windows and what an administrator can
  deploy.
  - The MSI is not signed: there is no code-signing certificate, and SmartScreen warns once. The
    tester's note says so, as the DMG's says how to pass Gatekeeper.
  - **Rejected:** an EXE installer (the same jpackage output behind a wrapper that adds nothing
    here); a ZIP of `createDistributable` (no Start menu entry, no upgrade, no uninstall).
- Not covered: signing (a certificate is the owner's to buy), and auto-update (not done on macOS
  either).

- AC: `gradlew.bat :app:packageMsi` on Windows writes `app/build/compose/binaries/main/msi/pisar-*.msi`.
- AC: on a Windows machine where pisar was never installed, the MSI installs it. The app starts from
  the Start menu, downloads the models on consent, records 30 s of a browser playing a video, and the
  meeting gets its transcript. Uninstalling removes the app and leaves `%LOCALAPPDATA%\pisar`.
- AC: a second MSI with a higher version upgrades the first in place, and the meetings are still
  there.
- Anchors: `app/build.gradle.kts`, `docs/services/app.md`, `README.md`.
