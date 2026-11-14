---
id: B-55
title: "A processed recording keeps its audio as Ogg Opus at 96 kbit/s"
status: done
priority: P1
size: M
stage: stage-3-store-search
---

# B-55 — A processed recording keeps its audio as Ogg Opus at 96 kbit/s

A recording was kept as the recorder wrote it: 16-bit PCM WAV at 48 kHz, the call in stereo, about 1 GB
an hour. The first real two-hour call took 2 GB (live test, 2026-11-14).

- **The decision and its reason.** The owner's, 2026-11-15: Ogg Opus at 96 kbit/s, encoded in the
  cross-platform part of the app. Opus is the open codec that holds speech best at a low bitrate, and
  Ogg its open container; 96 kbit/s rather than the 24–32 that speech needs, so the audio is kept
  close to what was heard. The codec is Concentus, the pure-Java port of libopus (BSD-3), vendored as
  source at lostromb/concentus@3885c4e because it is not published to Maven Central; the Ogg container
  (RFC 3533, RFC 7845) is written and read by the app's own code.
- **Rejected:** macOS's `afconvert` (it lists Ogg Opus but refused to write it, `fmt?`, and ties the
  codec to the Mac); `opus-java` (JNA over libopus, untouched since 2021, its macOS library likely
  Intel-only); MP3 (free since 2017, but worse for speech at any given bitrate, and only LAME ports for
  the JVM, LGPL); FLAC (lossless, but only about 3.5 times smaller).
- The recorder keeps writing WAV: it appends as the call goes, and the pipeline reads it. A recording is
  compressed once it is a meeting, each channel checked whole before its WAV is deleted; a recording that
  failed to process keeps its WAV for the retry. Meetings made before are compressed at start.
- Not covered: transcribing a compressed recording again. Nothing does that today; the effect of the
  codec on a re-run is measured below, not built for.

- AC: a processed recording's directory holds `call.opus` and `mic.opus` and no WAV; the library plays it
  from any second; `Settings` counts its new size.
- AC: the meetings stored before are compressed at the next start.
- Anchors: `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/OggOpus.kt`,
  `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/RecordingCompression.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/processing/Processor.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/playback/MeetingPlayer.kt`.

## Findings, 2026-11-15

On the two-hour call (`OpusSpeedStudyTest`, by hand):

| Channel | WAV | Ogg Opus | Encode | Decode whole | Open and seek to the last minute |
|---|---|---|---|---|---|
| call, stereo | 1,341 MB | 84.7 MB | 57 s | 21 s | 0.026 s |
| microphone, mono | 671 MB | 84.7 MB | 41 s | 16 s | 0.022 s |

Every sample comes back (335,313,600 frames each way); macOS's `afinfo` reads both files as Opus at
96 kbit/s, 6,985.7 s. 

The two channels decoded back to WAV and transcribed again (`./gradlew :pipeline:transcribe`), against the
same recording transcribed from its WAV: the same six voices (the podcast's two at 1,651 and 3,513 s
against 1,664 and 3,503 s), the same voice on 99.6 % of the 6,787 seconds both runs attribute; 18,374
words against 18,379, the word sequences 95.6 % alike; no segment of `me` in either, 821 microphone
pieces dropped as echo against 832. So a recording kept as Opus would transcribe again as it did the
first time, give or take what the recognizer's own run-to-run spread is — not measured apart here.
