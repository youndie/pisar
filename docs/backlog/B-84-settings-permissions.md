---
id: B-84
title: "Settings: the permissions' section and PermissionMissing"
status: done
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

## Done, 2026-12-16

- **The section.** The design's «Разрешения» in the right column, under the look: the microphone and the
  system's audio, ticked when granted. Otherwise «Нет доступа», or «Ещё не спрашивали» (a third word the
  design has no use for), with a chevron to that permission's own privacy pane.
- **The banner.** `Settings_PermissionMissing`'s banner over both columns when the system's audio is
  refused: the kit's `ToonPanel` filled with `warning`, 3 dp shadow, radii (10, 14, 9, 13) from
  `PisarSheet`'s `banner`, and «Открыть настройки».
- **The status** is read through `SystemAccess` (protocol 0.4) each time Settings opens. On Windows, or
  with a 0.3 companion, nothing is known and the section is left out.
- **Every Settings state now has the section**, as the design draws it, so all fourteen Settings goldens
  were re-recorded. Parity, light / night / Bright Cel (B-48's baseline was 6.8–8.7):

  | State | Light | Night | Bright Cel |
  |---|---|---|---|
  | Default | 7.71 | 7.07 | 7.19 |
  | McpOff | 7.71 | 7.07 | 7.19 |
  | McpOn | 13.17 | 9.04 | 13.00 |
  | ModelDownloading | 8.91 | 8.13 | 8.61 |
  | PermissionMissing | 7.71 | 7.18 | 9.57 |

  The residual is B-48's: the models' names and sizes (the app's own), the microphone's line, and the
  storage rows. In McpOn the MCP block (address, token, the snippet's box) runs about 20 px taller than the
  board's, which moves the look and the permissions below it down by as much; the section's rows are
  counted twice there.
- **Tests:** `SettingsScreenTest` (1 new: no section unknown; granted, unasked and refused; the banner
  only when refused; each way out opens its own pane). Four mutants were killed: a banner for any
  non-granted state, one pane for both rows, granted rows opening the pane, unasked read as refused.
- **Not verified here:** the panes opening on the installed app.
