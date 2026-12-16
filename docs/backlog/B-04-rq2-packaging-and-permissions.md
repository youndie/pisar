---
id: B-04
title: "RQ2: a jpackage-built, signed app gets both permission prompts under its own name"
status: question
priority: P0
size: M
stage: stage-0-risks
blocked_by: [B-01, B-03]
---

# B-04 — RQ2: a jpackage-built, signed app gets both permission prompts under its own name

Decision D2 puts a JVM between the user and a Swift helper. The system decides which of them it
holds responsible for a permission, and it shows that name in the prompt. A prompt that says `java`
is not shippable, and a grant lost on every update is not usable.

- **Method.** The companion of B-03 inside a `.app` built by jpackage, signed and notarized, with
  `NSAudioCaptureUsageDescription` and the microphone usage description in its Info.plist. First
  launch on a Mac that has never seen the bundle id; then an update signed with the same identity.
- **Green.** Both prompts name the app; the grant survives the update.
- **Red.** A prompt names `java` or the terminal, or the grant is lost on every update.
- **Consequence of red.** Stop the JVM-shell architecture and reopen D2 as a deviation. Not a
  project kill.
- Rejected: testing an unsigned or ad-hoc signed bundle. Attribution follows the signature, so the
  result would not transfer.
- Time box: two working days.
- Not covered: the release pipeline (B-30); an update mechanism (B-31).

- AC: `docs/research/rq2/` holds the method, the bundle layout, the signing commands and screenshots
  of both prompts before and after the update.
- AC: research is amended: lead L3's attribution claim becomes a fact or a refutation; D2 stands or
  is reopened.
- Anchors: `app/`, `companion-macos/`, `docs/research/rq2/`.

## Answer, 2026-11-12

**Build to the end (research D17):** packaging is built as B-30; the prompts and the grant across an
update are observed when the owner installs a signed build. Until then this item is `question`.

*2026-11-13:* the bundle exists ([B-30](B-30-signed-notarized-build.md), `make package`); what is left is
the owner's signed and notarized build installed on a Mac that has never seen it — B-30's question.

*2026-11-13, later:* the owner dropped notarization (B-30's answer): the app is used on this Mac only, so
the build measured is `make app`'s, signed with the owner's `Apple Development` identity. The run: install
it from a new user account on this Mac (the grants are per user), start a recording, read both prompts,
then change something, `make install` again ([B-31](B-31-updates-keep-the-grant.md)) and record again.

*2026-12-16:* the update half was run as [B-31](B-31-updates-keep-the-grant.md). An update in place keeps
the screen-recording grant; a copy at another path with the same designated requirement is asked again.
Still to run: the install from a new user account on this Mac, and the name each prompt carries.

*2026-12-16, later:* the owner deferred the new-user install as not essential. When it is run, a build
from `main` with the first-run screen (B-49) raises both prompts from its permissions step. The item stays
`question` until then.
