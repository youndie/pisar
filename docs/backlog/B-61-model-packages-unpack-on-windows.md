---
id: B-61
title: "A model package unpacks on Windows: the system's tar is found, not assumed at /usr/bin/tar"
status: open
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
