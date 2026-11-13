---
id: B-19
title: "A named voice is recognised in the next meeting"
status: done
priority: P2
size: M
stage: stage-2-pipeline
epic: feature-speakers
blocked_by: [B-18]
---

# B-19 — A named voice is recognised in the next meeting

Seed. Naming a voice creates a voice profile; a later meeting names that voice by itself, and the
user can undo it per person (`Meeting_AutoNamed`).

- **The decision and its reason.** Profiles are embeddings kept in the store, deletable, never
  leaving the machine (D5).
- Not covered: merging two profiles by hand.

- AC: a voice named in one meeting is named automatically in the next, at RQ4's rate.
- Anchors: `pipeline/`, `store/`.

Unblocked from its research item on 2026-11-12 by research D17: it is built now on the evidence of research §1, and the measurement overturns it later if it must.

## Done, 2026-11-13

- **Profiles** are in the store, schema 3: naming a voice (`nameSpeaker`) makes the profile of that name
  or folds the voice into it, its embedding the mean of the voices people named after it. Kept on the
  Mac only, deletable (`deleteProfile`).
- **The AC is a test:** a voice named in one meeting, a near voice in the next is named by itself and
  marked `auto_named`; a stranger stays unnamed (`ProfilesTest`). The owner can undo it per voice
  (`undoAutoName`) — `Meeting_AutoNamed`'s action, the screen being stage 5's.
- **The thresholds were measured,** not chosen: at least 0.6 near and 0.1 clear of the next profile, which
  on AMI's halves named 7 of 8 later voices right and none wrong (`docs/research/rq4/b19/README.md`).
  RQ4's rate, 9 of 10 on the owner's meetings, stays B-06's.
- **Decided on the way:** a profile names at most one voice of a meeting, the nearest; a voice a profile
  named does not change the profile, only a person's naming does; deleting a profile takes back its
  guesses and leaves people's names. `list_speakers` says `auto_named`, so an agent knows a name is a guess.
- 10 mutants: 9 killed by named tests, one equivalent — only call voices carry embeddings, so the voice
  check before making a profile repeats the embedding check.
