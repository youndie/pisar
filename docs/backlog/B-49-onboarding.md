---
id: B-49
title: "Onboarding: Welcome to TestCapture, and Denied"
status: open
priority: P2
size: L
stage: stage-5-ui
blocked_by: []
---

# B-49 — Onboarding: Welcome to TestCapture, and Denied

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

The first run, the one window without the sidebar (`PisarOnboardingView`): welcome, the microphone permission, the system-audio permission, the models' download, a test capture, and a permission refused. It asks what the system asks for and checks what it got; what the companion can report about permissions is read first.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Onboarding_Welcome`, `Onboarding_Microphone`, `Onboarding_SystemAudio`, `Onboarding_ModelDownload`, `Onboarding_TestCapture`, `Onboarding_Denied` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: a new `docs/screens/screen-onboarding.md`; `docs/services/companion-macos.md`.
- Anchors: `app/`.
