---
id: B-65
title: "CI builds and tests on Windows, beside the macOS build"
status: done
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

## Done, 2026-12-01

- **The job.** `build.yaml` has a `windows` job on `windows-2025`, with Temurin 25 and Gradle's action,
  that runs `.\gradlew.bat build`. When it fails, the screenshot diffs are uploaded as
  `windows-screenshots`. It runs on every push to `main` and every pull request, beside the macOS `build`.
- **Before it:** on `main` at B-63, `gradlew.bat build` on this machine was green throughout (every test,
  152 of 152 screenshots).
- **The first run (PR #12) was red on Windows alone.** macOS `build` passed and `windows` failed 97 of 152
  screenshots. Every one was an InkGouache fixture, with 0.6 % of the pixels off by a channel delta of
  3 or 4 of 255, in the paper texture; no BrightCel fixture and nothing else failed. That run is the
  second AC shown: a change that fails on Windows only turns the `windows` check red. Here the change was
  the runner itself.
- **The decision.** On Windows `channelTolerance` is 4, so a pixel within 4 levels of its golden counts as
  the same.
  - I measured it before setting it. With the runner's 97 renders put in as goldens, this machine's
    renders pass at a tolerance of 4. With the set restored, adding one period to «Пока тихо» still fails
    all 6 `Library_Empty` fixtures (max delta 221).
  - `floorChannelDelta`, tried first, is another threshold and did not help.
  - **Rejected:** recording the Windows set on the runner. Then every Windows machine but the runner is
    red, by the same 4 levels.
  - **Rejected:** a wider tolerance or a percentage. The gap between the noise (≤ 4) and every real change
    seen (≥ 48) is wide; 4 is the narrowest that holds.
  - The Mac's verification is untouched.
- **The second run** was green on `windows` (3 min 30 s) and on `check`.
- **The companion joins the job through Gradle** once B-68 is merged: `check` runs its tests there.
