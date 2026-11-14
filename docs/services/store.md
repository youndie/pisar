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
when, and where the audio files are; and the full-text index that finds a phrase in any of its forms.
It is what the MCP tools will read (B-23).

It deliberately does **not**: hold audio — a recording's audio files (WAV, then Ogg Opus once processed,
B-55) stay in its directory, and the store lists them; transcribe or diarize (`pipeline`); decide when a recording is imported or how long audio is
kept (the app, B-36, B-22).

**What exists:** the schema, the import of a processed recording, and the reads — meetings, segments in
the contract's shape, speakers with their embeddings, audio files ([B-20](../backlog/B-20-schema-and-store.md));
the search index, `search`, and naming a speaker of a meeting ([B-21](../backlog/B-21-full-text-search.md)).
voice profiles: made by naming a voice, matched on import, undone or deleted by the owner
([B-19](../backlog/B-19-voice-profiles.md)); deleting a meeting, deleting its audio, and expiring audio
older than a date ([B-22](../backlog/B-22-retention.md)).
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
| `store/src/main/kotlin/io/github/youndie/pisar/store/Stems.kt` | words and their Snowball stems, Russian or English by script |
| `store/src/main/kotlin/io/github/youndie/pisar/store/VoiceMatching.kt` | which profile a voice is: cosine, mean, the measured thresholds |
| `store/src/test/kotlin/io/github/youndie/pisar/store/ProfilesTest.kt` | naming, the next meeting, a guess between two, undo, delete, the thresholds |
| `store/src/test/kotlin/io/github/youndie/pisar/store/RetentionTest.kt` | a deleted meeting leaves no row, entry or file; profiles made again; audio deleted or expired |
| `store/src/test/kotlin/io/github/youndie/pisar/store/SearchTest.kt` | the brief's search, every word, English forms, the prefix, syntax, reindexing |
| `store/src/main/kotlin/io/github/youndie/pisar/store/Segment.kt` | the segment as the MCP contract has it |
| `store/src/test/kotlin/io/github/youndie/pisar/store/MeetingStoreTest.kt` | a restart, the speakers, a second import, the schema, FTS5 in the driver |

## 3. How it is built

`./gradlew :store:check`; `make build` runs it with the rest. The file is `pisar.db` under the app's data
directory once the app opens it (B-36); tests use a temporary one.

**The schema, version 3:**

| Table | One row per | Key |
|---|---|---|
| `meetings` | processed recording: title, start, source, length, directory, models | `id`, the recording directory's name |
| `participants` | expected other, in the setup sheet's order | `meeting_id`, `position` |
| `speakers` | speaker of a meeting: name, seconds, embedding, profile, whether a profile named it | `meeting_id`, `id` |
| `profiles` | voice carried across meetings (B-19): name, mean embedding, how many voices made it | `id` |
| `segments` | segment, in order | `meeting_id`, `position` |
| `audio_files` | channel's audio file, WAV or Ogg Opus: path and size | `meeting_id`, `channel` |
| `segment_index` | segment, its words' stems — an FTS5 table, `unicode61` with diacritics removed | `meeting_id`, `position`, unindexed |

Deleting a meeting deletes its rows (`ON DELETE CASCADE`, foreign keys on); deleting a profile leaves its
voices unnamed (`ON DELETE SET NULL`).

## 4. Dependencies

| Kind | Name | What for |
|---|---|---|
| Library | `org.xerial:sqlite-jdbc:3.54.1.0` | the driver, with its own SQLite, built with FTS5 (research §1.5) |
| Library | kotlinx.serialization JSON | the recording's files |
| Library | `org.apache.lucene:lucene-analysis-common:10.6.0`, with `lucene-core` | Snowball's Russian and English stemmers, 6.6 MB together, Apache-2.0 |
| Module, tests only | `pipeline` | the contract test: the transcript the pipeline writes |

## 8. Quirks

* **A meeting is imported once.** A second import of the same recording leaves it as it is, so a voice
  named since is not lost; `replace = true` rebuilds it from the files and forgets those names.
* **The owner's name is "me"**, so an agent reads the owner's words as `me`, not as `unnamed`.
* **One connection, calls serialised on it**, in WAL mode: the MCP server's reads (B-23) will not block
  the writer once they come.
* **Embeddings are little-endian float32 blobs**; a voice too short to embed has none, and is never matched.
* **A profile is made again from the voices people named after it** each time one joins or leaves it,
  so deleting a meeting takes its voices out of every profile; a profile with none left is deleted.
* **A profile learns only from people.** A voice a profile named is not folded into it; only a voice a
  person names is, so a wrong guess does not drift the profile towards the wrong voice.
* **The index is written in Kotlin, not by SQL**: a store at schema 1 has segments and no index, and is
  indexed when it is opened; the index is rebuilt whole whenever its count differs from the segments'.
* **A search ANDs its words.** A query of many words finds less; each word a stem of four letters or more
  matches as a prefix, which is how "деплой" ("депл") finds "деплоя" ("депло").
