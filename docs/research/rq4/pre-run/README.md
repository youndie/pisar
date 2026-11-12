# RQ4 pre-run on AMI: method

[B-34](../../../backlog/B-34-pre-run-on-public-corpora.md). **An early warning, not RQ4's verdict:**
RQ4 is measured on the owner's meetings, on the call channel alone, with names; AMI is English, four
people in one room, recorded as a headset mix.

## Data

Three meetings of the AMI corpus (CC-BY-4.0), `ES2004a`, `IS1009a`, `TS3003a`, the `Mix-Headset`
audio from the corpus mirror. The reference is `only_words` from
`pyannote/AMI-diarization-setup@67c2d53` (Apache-2.0), the setup the diarization literature scores
against. Audio is not committed.

## Runtime

sherpa-onnx `v2.0.1` `OfflineSpeakerDiarization`: pyannote segmentation 3.0 (int8) and the 3D-Speaker
CAM++ English embedding, fast clustering. Two arms per meeting: the number of speakers found by a
threshold of 0.5, and the number given (4).

## Measures

DER by `spikes/pre-run/score.py`: 10 ms frames over the reference's span, a 0.25 s collar around every
reference boundary, overlap scored, the best one-to-one speaker mapping; its parts — missed speech,
false alarm, confusion — reported apart. RTF and peak memory as in RQ3's pre-run.

For comparison, the one public figure read so far: Daisy reports 15.68 % DER on `ES2004a` with a
different pipeline (research §1.6). It is the only number of this kind that is not this repository's own.

## Results, 2026-11-12/13

**The first configuration was wrong, and the pre-run says so rather than reporting it.** With the
3D-Speaker CAM++ English embedding the diarizer put most of each meeting into two clusters: DER 54 %
with the number of speakers given, 68–77 % with it found by a threshold, nearly all of it speaker
confusion (files at the top of this directory). Three arms on `ES2004a` with four speakers given
(`arms/`) separated the cause:

| Arm | DER | Confusion | RTF |
|---|---|---|---|
| CAM++, float segmentation | 53.2 % | 43.0 % | 0.153 |
| TitaNet small, int8 segmentation | 29.3 % | 16.4 % | 0.162 |
| **WeSpeaker ResNet34-LM, int8 segmentation** | **16.6 %** | **3.9 %** | 0.410 |

The embedding decides it; the segmentation's quantisation does not. WeSpeaker's 16.6 % on `ES2004a`
is beside the one public figure for the same meeting, Daisy's 15.68 % (research §1.6) — which is also
the scorer's positive control.

**WeSpeaker on all three meetings** (`wespeaker/`). The clustering threshold was tuned on `ES2004a`
alone (0.6, 0.75, 0.9; 0.9 was best) and applied to the other two, which took no part in choosing it:

| Meeting | DER, 4 speakers given | DER, found at 0.9 | Speakers found | Missed speech | RTF | Peak memory |
|---|---|---|---|---|---|---|
| ES2004a (tuning) | 16.6 % | 24.5 % | 12 | 9.4 % | 0.30–0.41 | 0.45–0.47 GB |
| IS1009a (held out) | 24.6 % | 32.2 % | 2 | 5.3 % | 0.30–0.41 | 0.41 GB |
| TS3003a (held out) | 16.0 % | 27.8 % | 15 | 9.2 % | 0.36–0.43 | 0.52–0.59 GB |

**How to read it.**

- **With the number of speakers known, 16–25 %**: between RQ4's green (15 %) and red (30 %) on a
  corpus that is not the owner's. An early warning of amber, not of red.
- **The threshold does not carry over.** The one best on `ES2004a` splits `TS3003a` into 15 speakers
  and merges `IS1009a` into 2. A number of speakers estimated from the audio alone costs 8–12 points of
  DER here. The setup sheet's expected participants (D9) are therefore an input to diarization, not a
  courtesy: their count, the owner included, is the clustering's first guess.
- **About 9 % of speech is missed** in every arm, whatever the embedding: it is the segmentation's, and
  overlapped speech is where it goes. RQ4's metric counts it.
- **Diarization is slower than transcription.** RTF 0.30–0.43 is 18–26 minutes for a 60-minute call on
  this Mac, against 4 minutes for Parakeet. If RQ3's "a 60-minute call processed in at most 10 minutes"
  means the whole pipeline, this embedding breaks it alone; CAM++ is three times faster and useless here.
