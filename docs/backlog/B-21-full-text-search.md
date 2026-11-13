---
id: B-21
title: "A phrase from last week's call is found, inflected or not"
status: done
priority: P1
size: M
stage: stage-3-store-search
epic: feature-library-and-search
blocked_by: [B-20]
---

# B-21 — A phrase from last week's call is found, inflected or not

Seed. The tokenizer setup is RQ9's winner.

- AC: stage 3's exit, and the brief's scenario — a search for "перенос релиза" returns the segment
  where Anna says "переносим релиз на пятницу", with her name, the meeting id and the start time.
- Anchors: `store/`.

Unblocked from its research item on 2026-11-12 by research D17: it is built now on the evidence of research §1, and the measurement overturns it later if it must.

## Done, 2026-11-13

- **The AC is a test:** last week's meeting, Anna's voice named, a search for "перенос релиза" — the first
  result is "Переносим релиз на пятницу." with "Анна", the meeting's id and 12.5 s.
- **The setup** is the one RQ9's answer named (B-11): an FTS5 table of each segment's stems, Snowball's
  Russian stemmer for Cyrillic words and its English one for Latin words, from Lucene's
  `lucene-analysis-common` 10.6.0; a query is stemmed the same way and every word must be there. A stem
  of four letters or more matches as a prefix — added because Snowball cuts "деплой" to "депл" and
  "деплоя" to "депло".
- **Found on the way** (research §1.5, amended): Snowball does not reduce vowel alternation — "перенесли"
  does not meet "перенос" — and FTS5's tokenizer already folds ё into е, which made the code's own
  ё → е a mutant that survives, kept as a second guard. Both stay RQ9's to weigh with the owner's queries.
- **Also here,** because the AC asks for "her name": `nameSpeaker`, naming a voice of one meeting — what
  `Speakers_Naming` will call. Profiles across meetings stay B-19's.
- **The schema** is at version 2; a store at version 1 is indexed when it is opened.
- 8 mutants: 7 killed by named tests, one after the English test got a longer form than its text holds;
  the ё one is equivalent, as above.
