---
id: B-15
title: "Capture reports silence instead of recording nothing"
status: done
priority: P1
size: S
stage: stage-1-capture
epic: feature-capture-call
blocked_by: [B-14]
---

# B-15 — Capture reports silence instead of recording nothing

A denied capture permission is silence, not an error (research risk 2). Without this item the app
records an empty meeting and reports success.

- **The decision and its reason.** On the companion's `silent` event the app enters
  `Recording_Silent`, which leads to the permission check, and fires the design's `captureSilent`
  event. A recording that never left silence stores no meeting.
- This is one of the two scenarios the brief names as setting the bar.
- Rejected: refusing to start when the permission looks missing. Nothing read says the app can ask
  the system whether it is granted; silence is the only signal known to exist until RQ1 says
  otherwise.
- Not covered: the onboarding flow that prevents the case.

- AC: with the audio-capture permission denied, a recording that has run for 10 seconds shows
  `Recording_Silent`, and stopping it leaves no meeting.
- Anchors: `app/`, `docs/features/feature-capture-call.md`.

## Result, 2026-11-13

- `RecordingController` holds the recording phase: the companion's `silent` on the call channel makes it
  `Silent` and fires `captureSilent`; `sound` brings it back; `recordStart` and `recordStop` fire once
  each. A silent microphone is not a silent call.
- The recorder stores no meeting whose call channel never rose above the companion's floor: the
  directory is deleted and the outcome is `discarded_silent`, whatever ended the recording.
- The brief's scenario is a test: `RecordingControllerTest` "capture reports silence instead of recording
  nothing" — ten seconds of zeros and `silent` from a companion over pipes, the real recorder; the state
  is `Silent`, and after stop nothing is stored. When the feature document comes to `main` it carries
  that test on its `**Automated:**` line.
- The screen that shows `Recording_Silent` and leads to the permission check is B-16's; this item gives
  it the state to show. Seen with a real denied permission only in use (B-03).
- 25 app tests; six mutants of the discard rule and the controller die.
