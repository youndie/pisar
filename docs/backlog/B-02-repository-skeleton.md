---
id: B-02
title: "Repository skeleton: five modules that build, and a gate that runs them"
status: open
priority: infra
size: M
stage: stage-0-risks
blocked_by: [B-32]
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
