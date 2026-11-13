---
id: B-20
title: "The store: meetings, segments, speakers, voice profiles, audio files"
status: done
priority: P1
size: M
stage: stage-3-store-search
epic: feature-library-and-search
---

# B-20 — The store: meetings, segments, speakers, voice profiles, audio files

Seed. One SQLite file owns everything but the audio, with the driver RQ9 chose.

- **The decision and its reason.** Every segment carries the meeting id, start and end time, the
  speaker id, the speaker's name or `unnamed`, and the text: attribution is the product, and the MCP
  contract returns exactly this.
- Not covered: search (B-21); retention (B-22).

- AC: a processed meeting survives a restart and reads back segment for segment.
- Anchors: `store/`.

Unblocked from its research item on 2026-11-12 by research D17: it is built now on the evidence of research §1, and the measurement overturns it later if it must.

## Done, 2026-11-13

- **The store** is `MeetingStore` over one SQLite file: meetings, the expected participants, speakers
  with their embeddings, profiles (empty until B-19), segments and the audio files, the schema at
  version 1 in `user_version`. A processed recording is imported from its `meta.json` and
  `transcript.json`; segments read back in the contract's shape, the speaker's name or `unnamed`.
- **The AC** is a test: a meeting imported, the store closed and opened again, every segment the same
  as the transcript's. The transcript in that test is written by the real pipeline, with fake models, so
  a change to the pipeline's file that the store cannot read fails here.
- **The driver** is `org.xerial:sqlite-jdbc` 3.54.1.0, taken now under research D17; its SQLite has
  FTS5, which a test holds (research §1.5, amended). RQ9 (B-11) keeps the tokenizer question.
- **Decided on the way:** the owner's speaker is named "me", so an agent does not read the owner as
  `unnamed`; call speech with no voice is the speaker `unattributed`; a meeting is imported once and a
  second import leaves it alone unless asked to replace it, so a name given since is not lost.
- 9 mutants, each killed by a named test.
- **Not here:** the app opening the store and importing after transcription — added to
  [B-36](B-36-the-app-transcribes-what-it-records.md); search (B-21); retention (B-22).
