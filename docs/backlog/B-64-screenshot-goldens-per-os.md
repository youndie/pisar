---
id: B-64
title: "Screenshot goldens per OS: Windows draws its own glyph edges"
status: done
priority: P1
size: M
stage: stage-7-windows
---

# B-64 — Screenshot goldens per OS: Windows draws its own glyph edges

Found on 2026-12-01: `viddikVerify` fails 150 of its 152 fixtures on Windows. The goldens in
`app/src/test/snapshots/` were recorded on the owner's Mac (B-27). The diffs on Windows are the edges
of glyphs, 0.5–3 % of the pixels per fixture, with channel deltas up to about 200: the layout, the
colours and the drawings match, the anti-aliasing of text does not. The tolerance is 0.05 % with at
most 16 pixels past a delta of 96.

- **The decision and its reason.** Each OS family has its own set of goldens: the Mac's stay where
  they are, and Windows records its own into `app/src/test/snapshots-windows/` through viddik's
  `snapshotsDir`, chosen by the OS the build runs on. A golden is a statement about what a renderer
  draws, and two renderers draw two sets. The Windows set is looked at against the Mac's before it
  is committed: a fixture whose diff is more than glyph edges is a finding, not a golden.
  - **Rejected:** raising the tolerance until Windows passes against the Mac's goldens. Around 3 %
    of the pixels with deltas near 200 is wider than most of the changes the gate exists to catch.
  - **Rejected:** verifying only on macOS. Then a Windows build has no screen test at all, and CI on
    Windows ([B-65](B-65-ci-on-windows.md)) checks nothing visual.
- The price: about 23 MB more PNGs in the repository, and a screen change re-records two sets. A
  change recorded on one OS only leaves the other set red, which is what tells its author.
- Not covered: design parity (`viddikDesignParity`), which is a report against the frozen
  references and stays as it is.

- AC: on Windows, `gradlew.bat :app:viddikVerify` is green against the Windows set; on macOS it is
  green against the Mac's, which no commit of this item changes.
- AC: the Windows set's diffs against the Mac's are looked at, and the pull request says which
  fixtures were opened and what differed.
- Anchors: `app/build.gradle.kts`, `app/src/test/snapshots-windows/`, `docs/services/app.md`.

## Done, 2026-12-01

- **The switch.** `viddik { snapshotsDir }` is `src/test/snapshots-windows` when `os.name` starts with
  `Windows`; on macOS it stays viddik's default, `src/test/snapshots`. `viddikRecord` on Windows 11
  wrote 150 goldens there (23 MB). No Mac golden changed.
- **Verified:** `viddikVerify` on Windows, 152 of 152 green (two shards of 76).
- **Looked at.** Every Windows golden was compared with its Mac twin, pixel by pixel:
  - 0.5–4.3 % of the pixels differ per fixture, at most a channel delta of 220.
  - A filter for text that moved, not just anti-aliased (8 × 8 blocks more than half changed by a delta
    over 48), flagged dense bold text in most fixtures. Opened side by side (`Library_Content`,
    `Settings_McpOn`'s retention row, the title strip's texture), it is the same layout with different
    edges, and the texture's grain at low deltas.
  - **One real difference:** `Settings_McpOn` sets the MCP address, token and snippet in
    `FontFamily.Monospace`, the platform's face. On Windows it is narrower, and the snippet wraps at
    another word. Recorded as [B-71](B-71-mcp-snippet-in-the-platforms-monospace.md), which is the
    owner's to decide. The Windows golden records what Windows draws today.
- **Not done:** the Windows set is recorded on this machine. Whether a GitHub Windows runner draws the
  same pixels is [B-65](B-65-ci-on-windows.md)'s first run.
