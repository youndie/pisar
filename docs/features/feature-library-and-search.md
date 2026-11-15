---
id: feature-library-and-search
title: The library and search
type: feature
status: active
owner: unassigned
involved_services:
  - store
client_entries: [screen-library, screen-meeting]
api: []
tags: [store]
---

# The library and search

**What exists:** meetings are kept in one SQLite file with their speakers and segments
([B-20](../backlog/B-20-schema-and-store.md)), and a phrase is found across them in any of its forms
([B-21](../backlog/B-21-full-text-search.md)). The app imports what it processes ([B-36](../backlog/B-36-the-app-transcribes-what-it-records.md));
the library and meeting screens show it (B-40, B-41), the MCP tools serve it to agents (B-23), and audio
is deletable and expires (B-22). **Not yet observed:** the owner's queries — RQ9's twenty are B-11's, measured in use (research
D17).

## 1. Overview

Every processed call becomes a meeting in the library: its title, when it was, who was expected, who
spoke and what each said. A search finds the place in any meeting where a phrase was said, whatever
form the words took — Russian is inflected, and a search for "перенос релиза" has to find "переносим
релиз на пятницу" — and says who said it, in which meeting and when.

## 2. Business rules

* One SQLite file holds every meeting but its audio; the audio stays in the recording's directory and
  the store lists it (research §1.5; B-11, "one file … is what makes retention and deletion one
  transaction").
* A segment carries its meeting, start, end, speaker id, speaker name or `unnamed`, and text — the shape
  the MCP tools return.
* The owner is the speaker `me`, named "me"; call speech with no voice is `unattributed`.
* A search finds the segments that hold every word of the query, in any form Snowball reduces to the same
  stem; a stem of four letters or more also matches longer stems that begin with it.
* Results come best first by FTS5's bm25, and among equals the newer meeting first.
* A search is words only: quotes, operators and stars in it are never the index's syntax.
* A meeting is imported once; importing it again leaves it, so a voice named since keeps its name.

## 3. Flow

1. A recording is processed (feature-transcribe, feature-speakers).
2. The app imports it (B-36, `app/src/main/kotlin/io/github/youndie/pisar/app/processing/Processor.kt`).
3. On import, each segment's words are stemmed — Russian or English by their script — into the index.
4. A search stems its words the same way and asks the index for segments holding all of them.

## 4. Code anchors

| Service | Code |
|---|---|
| store | `store/src/main/kotlin/io/github/youndie/pisar/store/MeetingStore.kt` — import, reads, `search`, `nameSpeaker` |
| store | `store/src/main/kotlin/io/github/youndie/pisar/store/Stems.kt` — words and their Snowball stems |
| store | `store/src/main/kotlin/io/github/youndie/pisar/store/Schema.kt` — the tables and the index |

## 5. Scenarios (BDD / test cases)

### Scenario: A phrase from last week's call is found, inflected or not
* **Given:** last week Anna said "Переносим релиз на пятницу.", and her voice was named
* **When:** the owner searches for "перенос релиза"
* **Then:** the first result is that segment, with "Анна", the meeting's id and the time she said it
* **Automated:** `SearchTest.a search for перенос релиза finds Anna moving the release, with her name, the meeting and the time`

### Scenario: Every word of the query has to be there
* **Given:** one segment speaks of the release and another of the migration
* **When:** the search is for both
* **Then:** nothing is found
* **Automated:** `SearchTest.every word of the query must be in the segment`

### Scenario: English terms are found in their other forms
* **Given:** a segment says "The releases are out"
* **When:** the search is for "release" or "released"
* **Then:** it is found
* **Automated:** `SearchTest.English words are found in their other forms, and a stem cut short still meets its longer form`

### Scenario: A processed meeting survives a restart
* **Given:** a meeting was imported
* **When:** the store is closed and opened again
* **Then:** it reads back segment for segment
* **Automated:** `MeetingStoreTest.a processed meeting survives a restart and reads back segment for segment`

### Scenario: A query that looks like the index's syntax is only words
* **Given:** a query with quotes, a minus, a star, `OR` or `NEAR(`
* **When:** it is searched
* **Then:** nothing fails, and `OR` is a word that has to be there, not an operator
* **Automated:** `SearchTest.what looks like FTS5 syntax in a query is only words`

## 6. Out of scope

* Ranking beyond FTS5's bm25 and the date; synonyms; a search by speaker or date range (B-23 may add the
  filters its tools need).
* Search in the audio itself.

## 7. Quirks

* **Russian vowel alternation is not reduced.** Snowball stems "переносим" to "перенос" but "перенесли" to
  "перенесл": a search for "перенос" does not find "перенесли". Whether that loses the owner's queries is
  RQ9's to see (B-11).
* **Snowball cuts some pairs of forms differently** — "деплой" to "депл", "деплоя" to "депло". The prefix
  rule makes the shorter meet the longer, not the other way round.
* **The index folds diacritics**: ё is е, and й may be и, in the index and the query alike.
