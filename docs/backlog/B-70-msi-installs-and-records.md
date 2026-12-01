---
id: B-70
title: "An MSI installs pisar on Windows, and the installed app records a call"
status: done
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

## Done, 2026-12-01

- **The MSI.** `nativeDistributions` targets `Dmg` and `Msi`. On Windows the settings are:
  - per-user install (no administrator), a Start menu entry in `pisar`, no desktop shortcut;
  - a fixed `upgradeUuid`;
  - `pisar.packageVersion` builds another version.

  `gradlew.bat :app:packageMsi` wrote `pisar-1.0.0.msi` (137.8 MB; WiX came with Compose's own
  `downloadWix`). Extracted without installing (`msiexec /a`), it holds `pisar.exe`, the runtime,
  `app/resources/pisar-companion.exe` (B-68) and `sherpa-onnx-native-lib-win-x64-2.0.1.jar` (B-67).
- **Found and fixed: the upgrade deleted the meetings.** jpackage installs a per-user MSI into
  `%LOCALAPPDATA%\pisar`, which was B-67's data directory. Its MSI also carries `WixRemoveFoldersEx` on
  that folder. The upgrade from 1.0.0 to 1.0.1 logged `Removing foreign folder:
  C:\Users\…\AppData\Local\pisar\data\` and took the store with it. That was with the data already moved
  into `pisar\data`. Compose sets no install directory, so on Windows the data moves out instead, to
  `%LOCALAPPDATA%\pisar-data` (`defaultDataDirectory`, `SourcesTest`, `docs/services/app.md`).
  - **Rejected:** a per-machine install into Program Files, which keeps B-67's directory but needs an
    administrator for every install and upgrade.
- **Checked on this machine, which had no pisar installed** (the earlier test data was removed first):
  - the 1.0.0 MSI installed silently (exit 0) and created `Start Menu\Programs\pisar\pisar.lnk`, pointing
    at `%LOCALAPPDATA%\pisar\pisar.exe`;
  - started from that shortcut, the window opened and the store appeared in `%LOCALAPPDATA%\pisar-data`;
  - the installed `app\resources\pisar-companion.exe` captured `app:powershell.exe` playing a 1 kHz
    tone: 3.89 s, energy at 1 kHz 1.000 (B-66's isolation check against the installed binary);
  - with a marker file in the data, the 1.0.1 MSI upgraded in place: one product named pisar, version
    1.0.1, the store and the marker still there;
  - uninstalling removed `%LOCALAPPDATA%\pisar` and the Start menu entry and left `pisar-data` as it was.
    That test data was deleted afterwards.
- **The README** says how to build and install on Windows, and that the MSI is not signed (SmartScreen
  warns once).
- **Not checked through the installed window:** «Записать», the models' download on consent, and the
  transcript. The window is a Java process that computer use cannot address. The same path was run
  through the app's `Recorder` and `Processor` in B-68, and the installed companion's capture above.
  A recording made by hand in the installed app is the owner's to make.
- **The MSI checked here was built from this branch,** without B-69's words; the one built from `main`
  after both are merged says «на этом компьютере».
