---
id: store
title: store
type: service
module: store
tech_stack: [Kotlin/JVM, SQLite, sqlite-jdbc]
owner: unassigned
depends_on: []
publishes: []
---

# store

## 1. Responsibility

Owns everything about a meeting but its audio, in one SQLite file: the meeting, who was expected, who
spoke — the owner, the call's voices, their embeddings and later their profiles — what each said and
when, and where the audio files are. It is what the MCP tools will read (B-23) and what search will
index (B-21).

It deliberately does **not**: hold audio — a recording's WAV files stay in its directory, and the store
lists them; transcribe or diarize (`pipeline`); search (B-21); expire or delete audio (B-22); decide when a
recording is imported (the app, B-36).

**What exists** ([B-20](../backlog/B-20-schema-and-store.md)): the schema at version 1, the import of a
processed recording, and the reads — meetings, segments in the contract's shape, speakers with their
embeddings, audio files. **What is target:** search, retention, profiles filled by naming (B-19).
**Not yet observed:** a meeting the app recorded, processed and imported end to end (B-36).

## 2. API contracts

* **Reads:** a processed recording's directory — `meta.json` (the app's, B-14 and B-16) and
  `transcript.json` (the pipeline's, B-17 and B-18) — as the files they are, unknown fields ignored. The
  test that guards the contract has the real pipeline write the transcript the store then reads.
* **Gives:** `Segment` — meeting id, start, end, speaker id, speaker name or `unnamed`, text — the shape
  every MCP tool returns.
* **Speaker ids:** `me`, the owner, named "me"; `voice-<n>`, a voice of the call, unnamed until named;
  `unattributed`, call speech the diarizer gave no voice.
* **Auth tiers:** none; a library inside the app's process.

## 2a. Code anchors

| File | What is there |
|---|---|
| `store/src/main/kotlin/io/github/youndie/pisar/store/MeetingStore.kt` | opening, the import, the reads; `Meeting`, `Speaker`, `AudioFile` |
| `store/src/main/kotlin/io/github/youndie/pisar/store/Schema.kt` | the migrations, counted in `user_version` |
| `store/src/main/kotlin/io/github/youndie/pisar/store/RecordingFiles.kt` | `meta.json` and `transcript.json` as the store reads them |
| `store/src/main/kotlin/io/github/youndie/pisar/store/Segment.kt` | the segment as the MCP contract has it |
| `store/src/test/kotlin/io/github/youndie/pisar/store/MeetingStoreTest.kt` | a restart, the speakers, a second import, the schema, FTS5 in the driver |

## 3. How it is built

`./gradlew :store:check`; `make build` runs it with the rest. The file is `pisar.db` under the app's data
directory once the app opens it (B-36); tests use a temporary one.

**The schema, version 1:**

| Table | One row per | Key |
|---|---|---|
| `meetings` | processed recording: title, start, source, length, directory, models | `id`, the recording directory's name |
| `participants` | expected other, in the setup sheet's order | `meeting_id`, `position` |
| `speakers` | speaker of a meeting: name, seconds, embedding, profile | `meeting_id`, `id` |
| `profiles` | voice carried across meetings (B-19) | `id` |
| `segments` | segment, in order | `meeting_id`, `position` |
| `audio_files` | channel's WAV: path and size | `meeting_id`, `channel` |

Deleting a meeting deletes its rows (`ON DELETE CASCADE`, foreign keys on); deleting a profile leaves its
voices unnamed (`ON DELETE SET NULL`).

## 4. Dependencies

| Kind | Name | What for |
|---|---|---|
| Library | `org.xerial:sqlite-jdbc:3.54.1.0` | the driver, with its own SQLite, built with FTS5 (research §1.5) |
| Library | kotlinx.serialization JSON | the recording's files |
| Module, tests only | `pipeline` | the contract test: the transcript the pipeline writes |

## 8. Quirks

* **A meeting is imported once.** A second import of the same recording leaves it as it is, so a voice
  named since is not lost; `replace = true` rebuilds it from the files and forgets those names.
* **The owner's name is "me"**, so an agent reads the owner's words as `me`, not as `unnamed`.
* **One connection, calls serialised on it**, in WAL mode: the MCP server's reads (B-23) will not block
  the writer once they come.
* **Embeddings are little-endian float32 blobs**; a voice too short to embed has none.
