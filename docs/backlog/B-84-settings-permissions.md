---
id: B-84
title: "Settings: the permissions' section and PermissionMissing"
status: open
priority: P2
size: M
stage: stage-5-ui
blocked_by: [B-49]
---

# B-84 — Settings: the permissions' section and PermissionMissing

Split from [B-49](B-49-onboarding.md) on 2026-12-16. The owner's answer there said that Settings'
`PermissionMissing` ([B-48](B-48-settings-drawn.md)) comes with onboarding. It is the same knowledge, what
the system allows the app, drawn on another screen. Its own pull request keeps both reviewable.

The design's `PisarSettingsView` in `PermissionMissing` has two parts:

- **The banner** at the top: «Нет доступа к звуку системы», the path through the system's settings, and
  «Открыть настройки».
- **The permissions' section** in the right column: the microphone («Разрешено» and a tick) and the system's
  audio («Нет доступа» and a chevron).

- **The decision and its reason.** Read the status through `SystemAccess` (protocol 0.4, B-49) when
  Settings opens, and from the recording's refusal (`Recording_StartFailed`, `Recording_Silent` lead here).
  The banner is the kit's `ToonPanel` filled with the warning colour, 3 dp shadow (toon-ui B-102).
- AC: `Settings_PermissionMissing` is built for the three themes, ticked in `docs/screens/screen-settings.md`
  section 1. `viddikDesignParity` reads `MATCH` at viddik's defaults, or the residual is named here. The
  permissions' rows show what the companion reported, and «Открыть настройки» opens the system's privacy
  pane.
- Read first: `docs/screens/screen-settings.md`, `docs/screens/screen-onboarding.md`.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/ui/SettingsScreen.kt`.
