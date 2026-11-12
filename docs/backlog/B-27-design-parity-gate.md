---
id: B-27
title: "A screenshot test per designed state, checked in CI"
status: open
priority: infra
size: S
stage: stage-5-ui
blocked_by: [B-02, B-28]
---

# B-27 — A screenshot test per designed state, checked in CI

Seed. The names are already one vocabulary: the artboard, the reference PNG and the fixture are all
`<Screen>_<State>_<Theme>`.

- **The decision and its reason.** A state with a reference and no test fails the gate, so "every
  designed state has a passing screenshot test" (stage 5's exit) is checked by a machine, not
  counted by hand.
- AC: removing one fixture turns CI red and names the state.
- Anchors: `app/`.
