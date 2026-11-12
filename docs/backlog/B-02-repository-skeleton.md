---
id: B-02
title: "Repository skeleton: five modules that build, and a gate that runs them"
status: done
priority: infra
size: M
stage: stage-0-risks
---

# B-02 — Repository skeleton: five modules that build, and a gate that runs them

The repository holds documentation and a documentation gate (`make check`) and nothing that
compiles. The research items need somewhere to put a spike, and stage 1 needs a build.

- **The decision and its reason.** Lay out the five modules of the brief as empty, building units:
  `companion-macos` as a Swift package, `pipeline`, `store`, `mcp` and `app` as Gradle modules, with
  the owner's build conventions (`youndie/sborka`) and the screenshot plugin (`youndie/viddik`)
  applied where they belong. Neither was read for the research; this item reads both at a commit and
  writes what it took into research §1.
- It is the one item of stage 0 that is not a research question, and the one that may run while the
  others do. The module split is a candidate (the brief says so); a research result may change it,
  and the skeleton is cheap to change.
- Checks: the compiler the conventions bring is not older than kotlin-stdlib 2.4.21, which the MCP
  SDK pulls (research §1.3, consequence 3); appframe's floor of Java 21 and Compose Multiplatform
  1.12 is met (research §1.4).
- Rejected: writing the build by hand per module. The owner's conventions exist so that this is one
  line per decision.
- Not covered: any product code; packaging (RQ2 and stage 6).

- AC: a clean clone builds all five modules with one command, and CI runs that command next to
  `make check`.
- AC: the Swift package builds with the Xcode named in research §1.1 and a test target runs.
- AC: research §1 gains a section on the build conventions, with the commit that was read.
- Anchors: `settings.gradle.kts`, `companion-macos/Package.swift`, `.github/workflows/check.yaml`.

## Result, 2026-11-12

- Four Gradle modules — `pipeline`, `store`, `mcp`, `app` — on sborka 0.5.0.135 with `sborka.jvm` and
  `sborka.lint`, floor 25; `app` opens the AppFrame window on toon-ui's stage with the title bar RQ8
  settled. The companion is a Swift package with a library, an executable and a Swift Testing target.
- `make build` runs `./gradlew build` and `swift build && swift test`; `.github/workflows/build.yaml`
  runs it on `macos-26`. Verified here from a fresh clone of the branch; the workflow has not run,
  because the repository has no remote.
- Six tests, four in Gradle and two in Swift, each seen to fail on a mutant of what it guards.
- Research §1.7 records what was read in sborka and appframe, and settles §1.3's stdlib question.
- Not covered: the modules' layer documents. They are drafts on `docs/feature-capture-call` and say
  *target* for behaviour that is still not built.
