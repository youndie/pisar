---
id: B-63
title: "The app's tests hold on Windows: a path with a drive, and no executable bit"
status: done
priority: P1
size: XS
stage: stage-7-windows
---

# B-63 — The app's tests hold on Windows: a path with a drive, and no executable bit

Found on 2026-12-01: three `app` tests fail on Windows for what they assume, not for what the app does.

- `SourcesTest` (two cases) builds the expected companion path from `File("/work/pisar")` and
  compares it with what `AppPaths` resolves. On Windows that is `\work\...` against the absolute
  `C:\work\...` that `absoluteFile` gives.
- `BundledCompanionTest` takes the executable bit away from a bundled companion and expects it to be
  run from an executable copy under the data directory. Windows has no executable bit:
  `setExecutable(false)` does nothing and `canExecute()` stays true, so the bundled file is used where
  it is and the test fails on the path.

- **The decision and its reason.** The tests say what they mean on each system. The expected path
  is built with the same `absoluteFile` as the code. The executable-bit case runs where the file
  system has the bit and is skipped, with the reason stated, where it has not: the copy exists only
  because a macOS bundle can lose the bit, which cannot happen on Windows.
  - **Rejected:** changing `AppPaths` or `BundledCompanion` to satisfy the tests. Both already do
    the right thing on Windows.
- AC: `SourcesTest` and `BundledCompanionTest` are green on Windows and on macOS, and the
  executable-bit case still runs on macOS.
- Anchors: `app/src/test/kotlin/io/github/youndie/pisar/app/recording/SourcesTest.kt`,
  `app/src/test/kotlin/io/github/youndie/pisar/app/BundledCompanionTest.kt`.

## Done, 2026-12-01

- **`SourcesTest`.** The expected development companion is `File("/work/pisar").absoluteFile.resolve(...)`,
  which is what `AppPaths` makes of it: `/work/pisar/...` on macOS, `C:\work\pisar\...` on Windows. 5 of 5
  are green on Windows.
- **`BundledCompanionTest`.** The three cases about the copy (lost bit, regained bit, updated bundle)
  begin with `assumeAnExecutableBit()`, a JUnit assumption on the `posix` view. On Windows they are
  reported as skipped with "no executable bit on this file system" (3 of 4 skipped; the case "an
  executable companion is run where it is" runs). On macOS all four run, as before.
- **Mutation.** With `AppPaths` resolving the development build from `workingDirectory.parentFile`, not
  made absolute, both `SourcesTest` cases fail on Windows. `BundledCompanion`'s mutations only show where
  the bit exists, which is CI's macOS job.
- `ktlintCheck` is green.
