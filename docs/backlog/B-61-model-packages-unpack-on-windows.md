---
id: B-61
title: "A model package unpacks on Windows: the system's tar is found, not assumed at /usr/bin/tar"
status: done
priority: P1
size: S
stage: stage-7-windows
---

# B-61 — A model package unpacks on Windows: the system's tar is found, not assumed at /usr/bin/tar

Found on 2026-12-01: 8 of `pipeline`'s 58 tests fail on Windows, every one in `ModelStoreTest`, with
`Cannot run program "/usr/bin/tar": CreateProcess error=2`. `ModelStore` unpacks a `.tar.bz2` model
package with `File("/usr/bin/tar")` (`Models.kt`), and the test packs its fixtures the same way. In
the app this is the first processing of a recording: the model downloads, then cannot be unpacked.

- **The decision and its reason.** `ModelStore` takes the system's `tar` by OS: `/usr/bin/tar` on
  macOS as now, `%SystemRoot%\System32\tar.exe` on Windows. That one is bsdtar, ships with Windows 10
  1803 and later, and reads bzip2 (`-xjf`) as the macOS one does. One code path, the archive format
  unchanged, and no new dependency.
  - **Rejected:** unpacking in the JVM with Apache Commons Compress. It removes the process, but it
    is a new dependency and a second unpacker to trust where the system one already works. It is the
    fallback if bsdtar on Windows turns out not to read the release's archives.
- Not covered: running the pipeline on Windows, which needs the native library
  ([B-67](B-67-pipeline-on-windows.md)).

- AC: `ModelStoreTest` is green on Windows and on macOS.
- AC: on Windows, a real package from the manifest (the 7 MB pyannote segmentation one) downloads,
  unpacks and installs through `ModelStore`.
- Anchors: `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Models.kt`,
  `pipeline/src/test/kotlin/io/github/youndie/pisar/pipeline/ModelStoreTest.kt`.

## Done, 2026-12-01

- **The fix.** `systemTar(os, env)` in `Models.kt` gives `/usr/bin/tar`, or on Windows
  `%SystemRoot%\System32\tar.exe` (`C:\Windows` when the variable is not set). It is `ModelStore`'s
  default, and `ModelStoreTest` packs its fixtures with it. The bsdtar here is `bsdtar 3.8.9 -
  libarchive 3.8.9 ... bz2lib/1.0.8`, and it reads and writes `-j`.
- **The test.** `ModelStoreTest.the system's tar is macOS's own, or Windows' bsdtar under SystemRoot`
  states the choice for both systems. All 9 cases are green on Windows 11.
- **Mutation.** With the default back at `File("/usr/bin/tar")`, 4 of 9 fail on Windows: every case that
  reaches the unpack.
- **A real package.** `ModelManifest.pyannoteSegmentation` (5,992,913 bytes of `model.onnx`) was
  installed on Windows through `ModelStore` with its defaults, from GitHub's release, called from
  `jshell`. `isInstalled` is true, every file passed its digest, and nothing was left in the staging
  directory.
- **On macOS** the default is the same `/usr/bin/tar` as before. CI's `build` job runs the tests there.
