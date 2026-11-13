---
id: B-22
title: "Audio is deletable per meeting, and old audio expires"
status: done
priority: P2
size: S
stage: stage-3-store-search
epic: feature-retention
blocked_by: [B-20]
---

# B-22 — Audio is deletable per meeting, and old audio expires

Seed. The default is to keep raw audio, deletable per meeting (open question in B-01).

- **The decision and its reason.** Deleting a meeting removes its audio, its segments and its index
  entries in one transaction; deleting only the audio leaves the transcript (`Meeting_AudioDeleted`).
- AC: after a deletion nothing of the meeting is left in the data directory or in a search result.
- Anchors: `store/`.

## Done, 2026-11-13

- **The AC is a test:** after `deleteMeeting` no row of any table names the meeting, its search entries are
  gone, the search finds nothing, and its directory is deleted (`RetentionTest`).
- **Deleting the audio** (`deleteAudio`) removes the WAV files and their rows and keeps the transcript, the
  speakers and the search — `Meeting_AudioDeleted`, whose screen is stage 5's; MCP's `get_meeting` lists
  the channels whose audio is kept.
- **Expiry:** the owner's answer keeps audio for good (research §3); `Settings`' storage section offers 30,
  90 or 365 days, applied at once and at every launch (`AudioRetention`, `expireAudio`).
- **Found on the way:** a profile's mean included the voices of a meeting that was then deleted — something
  of the meeting left in `pisar.db`. A profile is now made again from the voices people named after it
  whenever one joins or leaves, and deleted with its guesses when none is left; the same remaking
  replaces B-19's running mean, and takes a renamed voice out of its old profile.
- 9 mutants, each killed by a named test.
