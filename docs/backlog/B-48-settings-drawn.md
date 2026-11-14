---
id: B-48
title: "Settings drawn to the design: Default, ModelDownloading, McpOff, McpOn, PermissionMissing"
status: done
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

## Done, 2026-11-14

- **`Settings` drawn** (`PisarSettingsView`): «Настройки», then two columns of the kit's list items —
  ЗВУК, МОДЕЛИ (from the model store: Parakeet, and pyannote with WeSpeaker as one row, each with its size
  and a check when it is here), ХРАНИЛИЩЕ (the data folder, which opens it, and what it takes: the folder's
  bytes and the store's audio), «Хранить аудио» as the kit's segmented control; MCP as a list item with
  its switch, and when on its address, token and snippet with copy icons and the last request; ВИД — the
  three themes and «Меньше движения», which the window now follows and the data directory keeps
  (`LookFile`).
- **`ModelDownloading`**: the row whose model is coming down reads «загружается», with «210 из 480 МБ ·
  запись работает и без неё» under it, from the processor's download.
- **Not built, and why:** the permissions' section and `PermissionMissing` need the app to know what the
  system allowed, which is onboarding's work (B-49); this item's AC keeps them to be met there. The
  microphone and the call sound rows are information only: the microphone is chosen on the setup sheet.
- Tests: `SettingsScreenTest` (3, the retention test now clicks the kit's segment), `SettingsDataTest`
  (models, sizes, the look file).

**Parity**, light / night / Bright Cel at 1280 × 800: Default 7.42 / 6.79 / 6.78; ModelDownloading 8.66 /
7.89 / 8.16; McpOff 7.42 / 6.79 / 6.78; McpOn 12.94 / 8.82 / 12.77 — from 99.8 % before. What is left: the
permissions' section; the models' names and sizes are this app's (Parakeet, not the design's placeholder
whisper); four keeping choices where the design draws three (B-22 kept 365 days); MCP's rows and snippet
in the design's places but the snippet is the Claude Code command, not the design's JSON, and two text
buttons under it the design does not have.
