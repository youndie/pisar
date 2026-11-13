---
id: B-30
title: "A build signed for this Mac installs and records here"
status: done
priority: P2
size: M
stage: stage-6-ship
---

# B-30 — A build signed for this Mac installs and records here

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

## The owner's follow-up, 2026-11-13: is the certificate needed without publishing?

**No, not for this Mac.** `Developer ID` and notarization exist for Gatekeeper, which assesses an app
that arrived quarantined — downloaded, or copied from a mounted image someone sent. A bundle built
here and run here carries no quarantine flag, and nothing asks for either.

**What signing still decides is whether the permissions survive a rebuild.** Read with `codesign -d
-r-` on 2026-11-13:

| Signed with | Designated requirement | So a rebuild is |
|---|---|---|
| nothing given — the bundle as `make package` builds it now, `Signature=adhoc` | `cdhash H"3b4d97be…"` | a different program to the system: its own hash |
| the `Apple Development` identity this Mac already holds, on a copy of the companion | `identifier "io.github.youndie.pisar.companion" and anchor apple generic and certificate leaf[subject.CN] = "Apple Development: …"` | the same program: the bundle id and the certificate, not the bytes |

The permission grants are kept against that requirement. *Expected, not observed:* with the ad-hoc
bundle each `make package` is asked for the microphone and audio capture again, and with the
`Apple Development` identity it is not. Whether a grant survives a rebuild is RQ2's own question
([B-04](B-04-rq2-packaging-and-permissions.md)) and B-31's acceptance, so the claim is theirs to
settle. What a renewed `Apple Development` certificate does to the requirement was not checked.

**The wiring as it stands cannot sign with that identity.** Compose 1.12.1 puts
`Developer ID Application: ` in front of any identity that does not start with it or with the App
Store's prefix (`compose-gradle-plugin-1.12.1.jar!/org/jetbrains/compose/desktop/application/internal/validation/ValidatedMacOSSigningSettings.class`,
`getFullDeveloperID`), so `-Ppisar.sign.identity="Apple Development: …"` would look for an identity
that does not exist. Signing for own use is a `codesign` pass of its own over the finished bundle — the
companion, the runtime's libraries, then the app, each with its entitlements — after Compose builds
it unsigned.

**What that changes in the question above:** for the owner's own use, point 1 becomes that pass with
the `Apple Development` identity — no notarization, no credentials, built and checked here — and
point 2 a new user account on this Mac. Notarization stays wired for the day the app is given to
someone else.

## Answer, 2026-11-13

**Rescoped by the owner: a build for this Mac, signed with an `Apple Development` identity, no
notarization.** The app is not given to anyone, so Gatekeeper never assesses it; what signing has to buy
is permissions that outlive a rebuild. Notarization stays wired (`make package`, `:app:notarizeDmg`)
for the day that changes. "From CI" goes with it: there is nothing to release.

- AC: `make app` builds the bundle and signs every executable in it — the runtime's, the companion, the
  app — with an `Apple Development` identity, and `codesign --verify --deep --strict` passes.
- AC: a rebuild satisfies the previous build's designated requirement; an ad-hoc build does not.
- AC: the signed app starts under the hardened runtime, and the companion copy it makes runs.
- The prompts under the app's own name, and a recording, are observed by the owner installing it —
  RQ2's run ([B-04](B-04-rq2-packaging-and-permissions.md)), as before.

## Done, 2026-11-13

- **`make app`** runs `:app:createDistributable`, then `app/macos/sign-for-this-mac.sh`: every Mach-O
  file of the runtime with `runtime-entitlements.plist`, the runtime bundle, the companion in the
  resources with `companion-entitlements.plist`, then the app with `entitlements.plist`; hardened
  runtime, `--timestamp=none`, so nothing goes to the network. The identity is `PISAR_SIGN_IDENTITY`, or
  the `Apple Development` one that expires last; this Mac holds two of the same name, both until
  2027-10-11. About 4 s on top of the build. Installing is the owner's:
  `ditto app/build/compose/binaries/main/app/pisar.app /Applications/pisar.app`.
- **Verified**: `codesign --verify --deep --strict` passes; the companion and `libjvm.dylib` carry the
  identity and the runtime flag. Started with a scratch `PISAR_DATA`, the signed app was alive after
  12 s, loaded its unsigned native libraries from the jars (the entitlement for that is in
  `entitlements.plist`), and copied the companion to `bin`, where the copy, signed by the same
  certificate, answered `pisar-companion protocol 0.2` and exited 0 when its input closed.
- **The requirement across rebuilds**, `codesign --verify -R` on copies of the bundle, a resource changed
  between builds, each signature also checked against its own requirement as a control:

  | Build | Signed | Satisfies the requirement of |
  |---|---|---|
  | 2 | ad-hoc | not build 1's (ad-hoc): each ad-hoc build is its own `cdhash` |
  | 4 | `Apple Development` | build 3's, the same certificate |
  | 5 | the other certificate of the same name | build 3's — so a renewed certificate should keep the grants, as long as its common name is the same |
  | 6 | ad-hoc | not build 3's |

- **Found on the way**: `codesign -R <text>` reads the text as a file path; a requirement given as text
  starts with `=`.
- What stays the owner's: installing, both prompts, a recording, and whether a rebuild asks again — the
  grant's half of the table above, which only the system's own store can confirm (B-04, B-31).

