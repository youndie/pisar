---
id: B-30
title: "A notarized build installs and records on a clean Mac"
status: question
priority: P2
size: M
stage: stage-6-ship
---

# B-30 — A notarized build installs and records on a clean Mac

Seed. The release form of RQ2's bundle: jpackage, signing, notarization, from CI.

- AC: stage 6's exit — a notarized build installs on a Mac that has never seen it, asks for both
  permissions under its own name, and records a call.
- Anchors: `app/`, `.github/workflows/`.

Unblocked from its research item on 2026-11-12 by research D17: it is built now on the evidence of research §1, and the measurement overturns it later if it must.

## Iteration 1, 2026-11-13

**Built.** `make package` builds `pisar.app` in a `.dmg` (155 MB; the bundle 266 MB, the whole Java
runtime in it) with the companion in its resources, the two usage strings, bundle id
`io.github.youndie.pisar` and macOS 26.0 as its floor ([app §3b](../services/app.md)). Signing and
notarization are wired to the owner's identity and credentials and run only when they are given:
`-Ppisar.sign.identity` signs the app and, by `signCompanion`, the companion with the hardened runtime;
`./gradlew :app:notarizeDmg` with `PISAR_NOTARY_APPLE_ID`, `PISAR_NOTARY_PASSWORD`, `PISAR_NOTARY_TEAM_ID`
submits it.

**Found on the way.** Compose drops the companion's executable bit when it copies the resources into the
bundle (`rw-r--r--` in the mounted `.dmg`), and a signed bundle cannot be fixed in place. The app now
copies the companion to its data directory's `bin`, executable, and runs the copy
(`BundledCompanion`; [app §8](../services/app.md)).

**Verified here.** The `.dmg` mounted: the companion inside, `Info.plist` with both strings and
`LSMinimumSystemVersion` 26.0, ad-hoc signed. The bundle launched from the build directory found its
companion in `bin` and the copy answered `pisar-companion protocol 0.1`. `BundledCompanionTest` and the
bundle case of `SourcesTest`: each of four mutants killed (an executable companion copied anyway; the
copy not made executable; an update not copied; the bundle's companion ignored); a fifth, the bit set
twice, was equivalent, and the duplicate line is gone.

**Not verified, and why.** This Mac holds only `Apple Development` identities: a bundle signed with one
cannot be notarized, so nothing was signed for real and nothing was submitted. "From CI" is not built:
the repository has no remote yet (the owner keeps it local), so a release job would be a workflow
that has never run, carrying a certificate as a secret that does not exist.

## Question, 2026-11-13

Stage 6's exit needs three things only the owner has:

1. **A `Developer ID Application` certificate** in this Mac's keychain, and for notarization an
   app-specific password and the team id. Then
   `PISAR_NOTARY_APPLE_ID=… PISAR_NOTARY_PASSWORD=… PISAR_NOTARY_TEAM_ID=… ./gradlew :app:notarizeDmg -Ppisar.sign.identity="Developer ID Application: … (TEAM)"`
   — run by the owner, or by the loop with the variables set in its environment (they are never
   printed).
2. **A Mac that has never seen the bundle id**: another Mac, or a new user account on this one
   (the permission grants are per user). Install from the `.dmg`, start a recording, and look at both
   prompts — that run also answers [B-04](B-04-rq2-packaging-and-permissions.md).
3. **Whether the release comes from CI** now or when the repository gets a remote; until then the
   `.dmg` is built here with `make package`.

