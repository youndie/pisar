---
id: B-71
title: "The MCP address, token and snippet are set in the platform's monospace, so they wrap differently on Windows"
status: done
priority: P3
size: S
stage: stage-7-windows
epic: feature-mcp-access
---

# B-71 — The MCP address, token and snippet are set in the platform's monospace, so they wrap differently on Windows

Found by [B-64](B-64-screenshot-goldens-per-os.md) on 2026-12-01, comparing the Windows goldens with the
Mac's. Every other difference between the two sets is the edges of glyphs. In `Settings_McpOn`, though,
the address, the token and the `claude mcp add …` snippet are drawn in another face: `SettingsScreen.kt`
sets them in `FontFamily.Monospace`, which is the platform's monospace (Menlo on the Mac, a narrower face
on Windows). The snippet breaks its lines at other words: «…"Authorization:» / «Bearer pisar_tk_…» on
the Mac, «…"Authorization: Bearer» / «pisar_tk_…» on Windows.

- **Not yet decided:** whether this is a defect. Research D16 and
  [B-39](B-39-the-apps-russian-in-the-kits-faces.md) set the app's text in the kit's faces so that it
  looks the same everywhere. The monospace text is Latin only, and the design draws a monospace there.
  The options:
  - a monospace face carried in the app's resources (or the kit's, if it has one), the same on both
    systems;
  - the platform's face kept, as now, with the two sets of goldens recording each.
- AC: the owner's choice is written here; if it is the carried face, both sets of `Settings_McpOn`
  goldens are re-recorded and the snippet wraps at the same word on both systems.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/ui/SettingsScreen.kt`,
  `app/src/test/snapshots/`, `app/src/test/snapshots-windows/`.

## Decided, 2026-12-01

The owner kept the platform's monospace. The text in question is Latin only: the MCP address, the token
and the `claude mcp add …` snippet. Each system's wrap reads as it should, and each set of goldens records
its own (`Settings_McpOn` in `app/src/test/snapshots/` and in `app/src/test/snapshots-windows/`). No code
changes; nothing to re-record.

