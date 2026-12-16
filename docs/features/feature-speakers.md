---
id: feature-speakers
title: Tell the speakers apart
type: feature
status: active
owner: unassigned
involved_services:
  - pipeline
  - store
client_entries: [screen-speakers]
api: []
tags: [pipeline]
---

# Tell the speakers apart

**What exists** ([B-18](../backlog/B-18-diarization-and-voice-matching.md)): the transcript's segments
carry a speaker — `me` on the microphone, a voice of the call (`voice-1`, `voice-2`, …) elsewhere —
and each voice an embedding to be matched later; the microphone's echo of the call is dropped. On two
public meetings 81–94 % of the call segments' time goes to the right speaker
(`docs/research/rq4/b18/README.md`).
Naming a voice makes a voice profile, and a later meeting's voice that matches it is named by itself,
marked so the owner can undo it ([B-19](../backlog/B-19-voice-profiles.md)). The people screen
(`Speakers_*`, B-46) and the naming sheet (B-52) are drawn. **Target:** `Meeting_AutoNamed`, the banner over
a transcript a profile named (B-51).
**Not yet observed:** the owner's meetings — RQ4's rate is B-06 — and a call heard through loudspeakers,
which only the owner can record (B-03).

## 1. Overview

A transcript is only useful if it says who said what. pisar knows one speaker for certain: the owner,
whose microphone is a channel of its own. Everyone else arrives mixed on the call channel, and is told
apart by voice: each distinct voice in a meeting is a numbered voice until somebody names it.

## 2. Business rules

* Three words stay apart: a **participant** is a named person; a **voice** is one cluster of the call
  channel in one meeting; a **voice profile** carries a voice across meetings (B-19).
* Everything on the microphone channel is the owner's — `me` — unless it is the call heard through the
  loudspeakers.
* A microphone piece is the call's echo when the call, from 2 s before it to 0.5 s after it, said at least
  60 % of its words. An echo is dropped, not attributed. The call's reply after the owner's answer is not
  counted: an echo's source starts before the echo ends (research D19, B-83).
* The call channel is diarized. When the setup sheet listed the expected others, their number is the
  number of voices; otherwise the diarizer finds it by its threshold (research §1.2, consequence 7).
* A call piece is split where the voice changes, word by word. A word in no turn goes to the nearest
  turn within a second, else to its neighbours' voice; a piece with no turn near it has no speaker.
* Voices are numbered in the order they are first heard, so `voice-1` is whoever spoke first.
* Each voice keeps an embedding of up to 20 s of its longest turns, on the Mac only (D5).
* A person naming a voice makes a profile of that name, or folds the voice into the profile of that name:
  its embedding is the mean of the voices named after it.
* A new meeting's voice takes a profile's name when it is at least 0.6 near it by cosine and at least 0.1
  nearer than to any other profile; one profile names at most one voice of a meeting, the nearest.
* A name a profile gave is marked so, and the owner can take it back; a name a person gave is theirs.
* Deleting a profile takes back the names it gave and leaves the names people gave.

## 3. Flow

1. The recording is transcribed per channel (feature-transcribe).
2. The microphone's pieces that repeat the call are dropped.
3. The call channel is resampled to 16 kHz and diarized into turns; the turns become voices.
4. Each call piece's words are given to the voices their times fall in; the microphone's pieces are `me`.
5. `transcript.json` holds the segments with their speakers, the voices with their embeddings, and the
   turns themselves.

## 4. Code anchors

| Service | Code |
|---|---|
| pipeline | `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Attribution.kt` — the echo rule, the split by voice, crumbs folded and clusters merged, the numbering |
| pipeline | `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Diarizer.kt` — pyannote segmentation and TitaNet small behind sherpa-onnx |
| pipeline | `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Resampler.kt` — the call channel at the diarizer's 16 kHz |
| pipeline | `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/TranscriptionPipeline.kt` — the stages in order |
| store | `store/src/main/kotlin/io/github/youndie/pisar/store/VoiceMatching.kt` — the cosine, the profile's mean, the match and its thresholds |
| store | `store/src/main/kotlin/io/github/youndie/pisar/store/MeetingStore.kt` — `nameSpeaker`, the match on import, `undoAutoName`, `deleteProfile` |

## 5. Scenarios (BDD / test cases)

### Scenario: The owner and the call's voices are told apart
* **Given:** a recording with speech on both channels, and two participants expected
* **When:** it is transcribed
* **Then:** the microphone's segments are `me`, and the call's are `voice-1` and `voice-2`
* **And:** the diarizer was not told the participants' count (told two, it gave a place to a crumb and put
  host and guest together, B-06), and each voice has an embedding
* **Automated:** `TranscriptionPipelineTest.the call's voices come from the diarizer, which is not told the participants' count`

### Scenario: A piece with two voices in it is two segments
* **Given:** a call piece whose words fall in two voices' turns
* **When:** the speakers are attributed
* **Then:** it is two segments, split where the voice changes
* **Automated:** `AttributionTest.a call piece is split where the voice changes`

### Scenario: The call heard through the loudspeakers is not the owner's
* **Given:** the microphone repeats what the call said, within two seconds
* **When:** the recording is transcribed
* **Then:** no segment of the owner's holds it
* **Automated:** `AttributionTest.the microphone's copy of what the call said is its echo, and is dropped`, `TranscriptionPipelineTest.the microphone's echo of the call is no segment of the owner's`

### Scenario: The owner talking over the call is kept
* **Given:** the owner says something else while the call speaks
* **When:** the recording is transcribed
* **Then:** the owner's words are a segment of `me`
* **Automated:** `AttributionTest.the owner's own words are kept, over the call or not`

### Scenario: The owner's answer that reuses the call's words is kept
* **Given:** the owner answers with words from the question before and from the reply after
* **When:** the recording is transcribed
* **Then:** the answer is a segment of `me`; the reply's words, which start after it, do not make it an echo
* **Automated:** `AttributionTest.the owner's answer made of the question's words and the reply's is kept`

### Scenario: A named voice is named by itself in the next meeting
* **Given:** the owner named a voice "Анна" in one meeting
* **When:** the next meeting has a voice near hers, and one that is nobody's
* **Then:** the first is "Анна", marked as named by her profile, and the other stays unnamed
* **Automated:** `ProfilesTest.a voice named in one meeting is named by itself in the next, and a stranger stays unnamed`

### Scenario: A guess between two voices names nobody
* **Given:** two profiles of similar voices
* **When:** a voice is about as near one as the other
* **Then:** it is named by neither
* **Automated:** `ProfilesTest.a voice as near one profile as another is named by neither`, `ProfilesTest.the thresholds are the measured ones, 0_6 near and 0_1 clear`

### Scenario: The owner takes a profile's name back
* **Given:** a voice named by a profile
* **When:** the owner undoes it, or deletes the profile
* **Then:** the voice is unnamed again, and names people gave are untouched
* **Automated:** `ProfilesTest.a name a profile gave can be undone, one a person gave cannot be undone that way`, `ProfilesTest.deleting a profile takes the names it gave, and leaves the ones people gave`

### Scenario: With no participants expected, the number of voices is found
* **Given:** a recording whose setup sheet named nobody
* **When:** it is diarized
* **Then:** the diarizer finds the number of voices by its threshold
* **Automated:** `TranscriptionPipelineTest.with no participants expected the diarizer finds the number of voices itself`

## 6. Out of scope

* Merging two profiles by hand (`Speakers_Merge`), as B-19 left it.
* Echo cancellation on the signal; the rule here works on the text alone.
* Telling apart voices on the microphone channel — several people in the owner's room.

## 7. Quirks

* **The echo rule needs both channels to be heard.** If the call's words were not recognized — too
  quiet, or cut by the level — their echo on the microphone stays the owner's.
* **A short shared word is an echo by the rule.** "Yes" from the owner within 2 s after "yes" on the call
  is dropped; a one-word reply is the price of a rule that works on text.
* **The threshold does not carry over between meetings** (research §1.2): without expected participants,
  meetings are split into too many voices or merged into too few.
