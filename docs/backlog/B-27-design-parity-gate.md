---
id: B-27
title: "A screenshot test per designed state, checked in CI"
status: done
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

## Iteration 1, 2026-11-13

**What a "designed state" is, decided here.** A state its screen document ticks in section 1 — built —
and names in its `design:` block. Requiring a fixture for every one of the 189 references would hold the
gate red until stage 5 ends; requiring it for nothing would check nothing. A state not built yet needs no
fixture; the item that builds it ticks it, and from then on the gate holds it. Stage 5's exit is this set
growing to every state, with `viddikVerify` green and parity within tolerance over it.

**Built, on the branch `feat/b-27-design-parity-gate`:**

- viddik 0.7.0 on `:app` (KSP from sborka's catalog), `designDir` at `reference/design/references`,
  `verifyOnCheck`, parity reported and not gated (`designStrict` off) until stage 5 draws the screens.
- `app/src/test/kotlin/io/github/youndie/pisar/app/ui/DesignFixtures.kt` — the nine built states with
  a reference: `Recording_` Setup, SetupNoSource, Starting, StartFailed, Recording, Silent, Stopping and
  `Settings_` McpOff, McpOn, each `_InkGouacheLight` at 1280 × 800 under reduced motion, as their
  references are; the timer stands at 12:07 and the times are Moscow's.
- `scripts/design-coverage.py` in `make check`'s gate: a ticked state with a reference and no fixture
  fails, and is named. **AC checked**: with the `Silent` fixture removed, `make check` exits 2 with
  `docs/screens/screen-recording.md: Silent is built and has the reference Recording_Silent_InkGouacheLight,
  but no fixture`; restored, it passes with nine.
- Seven goldens recorded on this Mac and looked at.

**What stops it.** `Recording_Starting` and `Recording_Stopping` show the kit's busy button, whose spinner
turns on a `withFrameMillis` loop for as long as it is busy — reduced motion or not, as the design's engine
spins it too. viddik 0.7.0 captures after `waitForIdle()`, which an endless animation never reaches: each
of the two times out after 120 s, so their goldens cannot be recorded and `make build`'s `viddikVerify`
would fail. The cure belongs in viddik — capturing a fixture at a fixed moment of the test clock when it
does not settle — not in a fixture that hides the spinner or a gate that skips the two. The item resumes
when a viddik build that captures them is out; the parity numbers are measured then, with every fixture.


## Done, 2026-11-13

viddik `0.8.1.67` (reposilite `/snapshots`, youndie/viddik#75) captures a fixture that never settles at a
fixed moment of the test clock: `captureAtMillis` on the annotation stops the clock, sets the content,
advances it by whole 16 ms frames and captures, in a scene of its own. `Recording_Starting` and
`Recording_Stopping` carry `captureAtMillis = 500`; the other seven capture on idle as before. The two
goldens are recorded on this Mac and looked at: the line and the busy button with its spinner, as the
app draws them today.

- **The gate**: `viddikVerify` passes all nine fixtures, the two new goldens included, from a run separate
  from the one that recorded them. Without `captureAtMillis` the two hang (Iteration 1).
- **AC** (Iteration 1): a removed fixture fails `make check` and names the state.
- **Parity, reported and not gated**: every fixture is `MISMATCH` against its reference, 97.2–100.0 % of
  pixels at viddik's defaults (5 %, ±16 per channel). Nothing is wrong with that number: a reference is the
  whole designed window (sidebar, transcript, the sheet over them), and the app draws the state alone on a
  plain background until stage 5 builds those screens. The numbers are where stage 5 starts, not a
  tolerance to calibrate on.
