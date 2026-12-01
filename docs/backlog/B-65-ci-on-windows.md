---
id: B-65
title: "CI builds and tests on Windows, beside the macOS build"
status: open
priority: P1
size: S
stage: stage-7-windows
blocked_by: [B-60, B-61, B-62, B-63, B-64]
---

# B-65 — CI builds and tests on Windows, beside the macOS build

`build.yaml` runs `make build` on `macos-26` only. Everything B-60 to B-64 makes work on Windows is held
by nothing once it lands: the next change that assumes a POSIX path breaks Windows silently.

- **The decision and its reason.** `build.yaml` gets a second job, `windows`, on a GitHub Windows
  runner with Temurin 25, that runs `gradlew.bat build` (the four modules, their tests and
  `viddikVerify` against the Windows goldens). It runs on every push to `main` and every pull
  request, as the macOS job does, so a change is red where it breaks. The companion for Windows joins
  that job when it exists ([B-68](B-68-the-app-records-through-companion-windows.md)).
  - **Rejected:** a Windows job that is allowed to fail. A check nobody has to make green is read by
    nobody.
- AC: a pull request shows `build` and `windows` checks, and both are green on the commit that adds
  the job.
- AC: a change that fails on Windows only turns the `windows` check red (shown once, on a branch, and
  reverted).
- Anchors: `.github/workflows/build.yaml`.
