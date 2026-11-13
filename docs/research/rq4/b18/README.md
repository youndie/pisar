# B-18's check: speakers on the segments of a recording shaped like B-14's

[B-18](../../../backlog/B-18-diarization-and-voice-matching.md)'s acceptance is stage 2's exit — a
recorded call becomes a transcript with speakers. **Not RQ4's verdict**: RQ4 is the owner's meetings,
the call channel alone, with names (B-06). This is the pipeline as built, on public meetings, against
their reference.

## The recordings

The two AMI meetings of B-17's check (`../../rq3/b17/README.md`): `call.wav` the headset mix at 48 kHz
stereo, `mic.wav` the same mix at 48 kHz mono — the microphone hearing the whole call, the
loudspeaker case of research risk 4 at its purest. `meta.json` names four expected participants: the
four people of each meeting are all on the call channel.

## Measures

- **DER** of the diarizer's turns by `spikes/pre-run/score.py`, as in the pre-run (0.25 s collar, overlap
  scored), against the same reference.
- **Attribution** by `attribution.py` here: the share of the call segments' time given to the right
  speaker, the voices mapped one to one onto the reference's speakers by the mapping that maximises the
  overlap; a voice left without a speaker counts as wrong; time where the reference has nobody is left out.
  It scores what the product shows — segments split by voice — not the turns.
- **Echo**: how many of the microphone's pieces were dropped as the call's echo. Here every one of them
  is an echo, so all should be.
- **Speed and memory** as in B-17: `./gradlew :pipeline:transcribe`, the main class in its own JVM under
  `/usr/bin/time -l` for the memory. The stand is unchanged.

## Results, 2026-11-13, the pipeline as B-18 merges it

| Meeting | DER | Attribution right | Unattributed | Echo dropped | RTF, all stages | Transcription | Diarization | Peak memory |
|---|---|---|---|---|---|---|---|---|
| ES2004a | 16.4 % | 81.3 % | 0.7 % | 172 of 172 | 0.504 | 159 s | 370 s | 1.91 GB |
| TS3003a | 15.0 % | 94.1 % | 0 | 316 of 316 | 0.442 | 160 s | 505 s | 1.94 GB |

Raw files in `runs/2026-11-13/`: `<meeting>.pipeline.json` (the main's summary), `.pipeline.time.txt`,
`.pipeline.rttm` (the transcript's turns), `.pipeline.der.json`, `.attribution.json`.

**The filter decided four points of DER, and the controls show it.** The first full run, with the
resampler's first filter (cutoff 0.92 of the new Nyquist, 32 taps a side), scored TS3003a at 19.4 %
(`.pipeline-first-filter.*`). The diarizer alone, on the same meeting:

| Input | DER | Files |
|---|---|---|
| The corpus's own 16 kHz file, no resampling | 16.0 % — the pre-run's figure to the digit | `TS3003a.diarizer-16k.*` |
| The 48 kHz recording through the first filter | 19.4 % | `TS3003a.pipeline-first-filter.*` |
| The 48 kHz recording through the merged filter (0.96, 64 taps) | 15.0 % | `TS3003a.diarizer-48k.*` |

The round trip's signal changed by 1 dB of SNR between the two filters (33.3 → 34.3 dB against the
corpus file), and the DER by 4.4 points. On ES2004a the two filters gave 16.0 % and 16.4 %.

**How to read it.**

- **The pipeline reproduces the pre-run's diarization** (16.0 % on the untouched file) and stays within
  the pre-run's range on recordings shaped as the app writes them: 15–16 % with the number of speakers
  given, between RQ4's green (15 %) and red (30 %), on a corpus that is not the owner's.
- **The clustering is sensitive to its input far beyond what the signal's difference suggests.** One
  meeting moved four points for one decibel. RQ4's numbers can come only from audio recorded through the
  app; a corpus resampled some other way measures the resampling as much as the diarizer.
- **Attribution is what the reader sees, and it is 81–94 %.** It is higher than 1 − DER suggests on
  TS3003a, where one person speaks most of the meeting, and lower on ES2004a, where four speak in turn.
  About 1 % of segment time on ES2004a has no speaker: pieces with no turn within a second.
- **The echo rule dropped every echo** — but these echoes are the call's own audio, recognized into the
  same words. An echo through a real room is quieter and noisier, and recognized differently; that is
  the case the rule has to survive, and only the owner can record it (B-03, B-06).
- **The whole pipeline takes about half the call's length**: an hour in 26–30 minutes, three quarters
  of it diarization. Against the brief's "an hour in ten minutes", transcription alone passes and the
  pipeline does not; which one the bar means is the owner's reading (research §1.2, consequence 7).
