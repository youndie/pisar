---
id: B-28
title: "Freeze the design in the repository and export one reference PNG per artboard"
status: open
priority: P2
size: M
stage: stage-5-ui
blocked_by: [B-32]
---

# B-28 — Freeze the design in the repository and export one reference PNG per artboard

The design lives in a Claude Design project that can change under the code. The screen documents
point at a `references` directory that does not exist yet.

- **The decision and its reason.** A snapshot of the project under `reference/design/`, and 189
  PNGs rendered from it by the repository, named by the coverage table of the design's README.
- First, compare the design's Cyrillic font pairs with the kit's (research §1.4, consequence 4). If
  they differ, the owner chooses which side moves before anything is rendered.
- Note the designer's own list of what is not done: the state sheets of the nine components, the
  frames of the eight events, the icon page.
- Rejected: screenshots taken by hand from the design tool. They cannot be re-rendered when the
  design moves.
- AC: every row of the coverage table has its PNG, and re-running the export on an unchanged
  snapshot changes no file.
- Anchors: `reference/design/`, `app/`.

- Paused by [B-32](B-32-adopt-or-build.md) since 2026-11-12: the export is a script in this
  repository, and the references are worth nothing if the owner adopts another tool.
