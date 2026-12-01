---
id: B-64
title: "Screenshot goldens per OS: Windows draws its own glyph edges"
status: open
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
