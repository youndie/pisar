---
id: B-30
title: "A notarized build installs and records on a clean Mac"
status: open
priority: P2
size: M
stage: stage-6-ship
blocked_by: [B-04]
---

# B-30 — A notarized build installs and records on a clean Mac

Seed. The release form of RQ2's bundle: jpackage, signing, notarization, from CI.

- AC: stage 6's exit — a notarized build installs on a Mac that has never seen it, asks for both
  permissions under its own name, and records a call.
- Anchors: `app/`, `.github/workflows/`.
