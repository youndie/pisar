---
id: B-48
title: "Settings drawn to the design: Default, ModelDownloading, McpOff, McpOn, PermissionMissing"
status: open
priority: P2
size: M
stage: stage-5-ui
blocked_by: []
---

# B-48 — Settings drawn to the design: Default, ModelDownloading, McpOff, McpOn, PermissionMissing

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

The settings pane as the design draws it (`PisarSettingsView`), with the three states the app does not have yet: every section working (`Default`), the diarization model downloading with its progress (`ModelDownloading`), and no access to system audio, where `Recording_StartFailed` and `Recording_Silent` lead (`PermissionMissing`).

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Settings_Default`, `Settings_ModelDownloading`, `Settings_McpOff`, `Settings_McpOn`, `Settings_PermissionMissing` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `docs/screens/screen-settings.md`.
- Anchors: `app/`.
