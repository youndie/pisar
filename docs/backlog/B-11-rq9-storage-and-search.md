---
id: B-11
title: "RQ9: SQLite FTS5 from the JVM finds inflected Russian"
status: question
priority: P1
size: M
stage: stage-0-risks
blocked_by: [B-01, B-05]
---

# B-11 — RQ9: SQLite FTS5 from the JVM finds inflected Russian

Nothing built into FTS5 stems Russian (research §1.5), and the product's first acceptance scenario is
a search for "перенос релиза" that has to find "переносим релиз на пятницу".

- **Method.** The owner writes 20 queries with inflected Russian words against stored transcripts,
  with the segment each should find. The transcripts are RQ3's references. Each tokenizer setup is
  scored on the same 20.
- **Green.** The right segment is in the top five for at least 18 of 20.
- **Red.** 12 of 20 or fewer with every tokenizer tried.
- **Setups, cheapest first.** `unicode61` with prefix queries built from a stemmed query; `trigram`;
  a second indexed column of text stemmed in Kotlin at write time. A custom tokenizer is tried only
  if the three fail: it is native code inside the database driver.
- Also settled here, because nothing read settles it: which JDBC driver, and that its SQLite is
  built with FTS5.
- Rejected: an embedded search library beside SQLite. One file that holds meetings, segments and
  the index is what makes retention and deletion one transaction.
- Not covered: the schema (B-20); ranking beyond "in the top five".

- AC: `docs/research/rq9/` holds the queries, the expected segments, the scoring and the result per
  setup.
- AC: research §1.5 is amended with the driver, the setup that won and its score, or the refutation.
- Anchors: `store/`, `docs/research/rq9/`.

## Answer, 2026-11-12

**Build to the end (research D17):** B-20 and B-21 are built now with the cheapest setup this item
lists that handles Russian inflection, a stemmed column beside the raw text; the owner's twenty
queries measure it in use. Until then this item is `question`.
