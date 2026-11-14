---
id: feature-retention
title: Deleting meetings and keeping audio
type: feature
status: active
owner: unassigned
involved_services:
  - store
  - app
client_entries:
  - screen-settings
api: []
tags: [store]
---

# Deleting meetings and keeping audio

**What exists** ([B-22](../backlog/B-22-retention.md)): a meeting is deleted whole or its audio alone, and
the owner may choose a number of days after which audio expires; by default it is kept, the owner's
answer (research §3). Since [B-44](../backlog/B-44-meeting-playback.md) the
store remembers when a meeting's audio went and why — the owner, or the retention days — and the meeting
says it (`Meeting_AudioDeleted`). **Target:** the buttons on the meeting screen to delete a meeting or its
audio, which the design's states do not draw; until then deletion is the store's call.

## 1. Overview

A meeting is someone else's voice as much as the owner's. The owner can delete one, and then nothing of
it is left on the Mac; or delete just its audio, keeping the transcript to read and search; or let audio
go by itself after a while.

## 2. Business rules

* Raw audio is kept for good unless the owner chooses otherwise.
* Deleting a meeting removes its rows and its search entries in one transaction, then its recording's
  directory, audio and all.
* A voice profile made of a deleted meeting's voices is made again from the voices people named in other
  meetings; one with none left is deleted, with the names it gave.
* A recording is written as WAV and kept, once it is a meeting, as Ogg Opus at 96 kbit/s, the WAV deleted
  after the Opus file is checked whole (B-55): two hours of a call, 2 GB as WAV, are 170 MB. A recording
  that failed to process keeps its WAV.
* Deleting a meeting's audio removes its audio files and their rows; the transcript, the speakers and search
  stay. Its MCP `get_meeting` then lists no audio.
* When the owner chooses a number of days — 30, 90, 365 — the audio of meetings that started earlier is
  deleted, at once and at every launch.

## 3. Flow

1. The owner deletes a meeting, deletes its audio, or chooses how long audio is kept in `Settings`.
2. The store does it; the files go from the data directory.

## 4. Code anchors

| Service | Code |
|---|---|
| store | `store/src/main/kotlin/io/github/youndie/pisar/store/MeetingStore.kt` — `deleteMeeting`, `deleteAudio`, `expireAudio` |
| app | `app/src/main/kotlin/io/github/youndie/pisar/app/storage/AudioRetention.kt` — the chosen days, applied at launch |
| app | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/SettingsScreen.kt` — the storage section |

## 5. Scenarios (BDD / test cases)

### Scenario: A deleted meeting leaves nothing behind
* **Given:** a processed meeting with audio, found by a search
* **When:** the owner deletes it
* **Then:** no row of any table names it, the search finds nothing, and its directory is gone
* **Automated:** `RetentionTest.after a deletion nothing of the meeting is left in the data directory or in a search result`

### Scenario: A profile made of a deleted meeting's voice goes with it
* **Given:** a voice named in one meeting, and that profile naming a voice in the next
* **When:** the first meeting is deleted
* **Then:** the profile is gone and the next meeting's voice is unnamed again
* **Automated:** `RetentionTest.a profile made only of a deleted meeting's voice goes with it, and so do its guesses`, `RetentionTest.a profile with voices in other meetings is made again from them`

### Scenario: Deleting the audio keeps the transcript
* **Given:** a processed meeting
* **When:** the owner deletes only its audio
* **Then:** the audio files are gone, and the transcript is read and searched as before
* **Automated:** `RetentionTest.deleting only the audio keeps the transcript, the speakers and the search`

### Scenario: Old audio expires when the owner chooses so
* **Given:** the owner chose 30 days
* **When:** the app applies it
* **Then:** the audio of meetings older than 30 days is deleted, and newer audio stays
* **Automated:** `AudioRetentionTest.audio is kept for good until a number of days is chosen, then what is older goes`, `SettingsScreenTest.the audio's keeping is chosen from the storage section`

## 6. Out of scope

* Expiring transcripts: they are small, and they are the product.
* A trash to undo a deletion.

## 7. Quirks

* **The directory goes after the transaction.** If it cannot be deleted whole, the meeting is already gone
  from the store and the error names what is left on disk.
