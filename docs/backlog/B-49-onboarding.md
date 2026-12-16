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

## The question, 2026-11-14

Onboarding is the one screen whose states are about what the system allowed, and the app cannot know that
yet.

- **The microphone** the companion can ask about (`AVCaptureDevice.authorizationStatus`, and a request
  that shows the system's prompt); it reports only `permissionDenied` today
  (`docs/api/endpoint-companion-protocol.md`).
- **The system's audio** has no status to ask: a denied tap delivers zeros and no error. The one check the
  research found is Daisy's — play an 18 kHz tone at −50 dBFS and tap the app's own output; heard is
  granted, zeros are denied (research §1.4, consequence 3) — and it is a hypothesis for pisar until RQ1
  runs it on a real call ([B-03](B-03-rq1-capture.md), a question waiting on a recorded call). Which
  process the prompt names is RQ2's ([B-04](B-04-rq2-packaging-and-permissions.md)).
- Neither can be verified from here: every state turns on a system prompt answered by a person, on the
  signed, installed app.

What the owner decides:

1. **Wait for B-03 and B-04**, then build onboarding on what they measured. Recommended: the probe and the
   prompt's owner are exactly what they measure, and a screen built on a guess would have to be redone.
2. **Build it now on the probe as a hypothesis**: the companion gains `permissions` (microphone status and
   request) and `probeCapture` (the tone), the screen its six states with fixtures, and B-03 confirms or
   refutes the probe later. Settings' `PermissionMissing` (B-48) comes with it.

## Answer, 2026-12-16

**Build now (option 2).** The premise changed after the question was written. The call is no longer a
Core Audio tap but ScreenCaptureKit's audio (B-03, 2026-11-14), and that permission has a status:
`CGPreflightScreenCaptureAccess` and `CGRequestScreenCaptureAccess`, macOS 10.15
(`$SDKROOT/System/Library/Frameworks/CoreGraphics.framework/Headers/CGWindow.h`). The tone probe is
therefore not needed.

- The companion gains a `permissions` command: microphone and screen-recording status, and requests for
  each. The screen's states get fixtures, and Settings' `PermissionMissing` (B-48) comes with it.
- A trap seen on 2026-12-16: the companion logs `screen recording preflight 0` (its TCC preflight,
  `Permission.preflight("kTCCServiceScreenCapture")`) on runs where the call was captured, both before
  and after the system asked. Which value means granted has to be read in the code and checked on the
  installed app before the screen trusts it.
- The prompts themselves are checked by the owner on the installed app.
