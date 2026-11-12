---
id: B-01
title: "The owner confirms the thresholds of RQ1–RQ9 and the open defaults"
status: done
priority: P0
size: XS
stage: stage-0-risks
---

# B-01 — The owner confirms the thresholds of RQ1–RQ9 and the open defaults

The brief declares a green and a red outcome for each of the nine research questions and calls them
proposals: "the owner confirms or changes them before the first run; after that they do not move".
Nothing has been measured, so they can still be changed for free. After the first number they cannot
be changed without the result looking chosen.

- **The decision and its reason.** One sitting with the owner, one commit: the thresholds in the
  brief and the table of open questions in
  [research §3](../research/research-architecture.md#3-risks-and-open-questions) are each confirmed
  or changed, and the research document records the date. Decision D12 depends on it.
- Two questions the brief does not have are added to the same sitting: the licence and whether the
  repository is public, and what the app says about consent to being recorded.
- Rejected: confirming each threshold inside its own research item. Nine separate moments is nine
  chances to set a threshold after seeing a first number.
- Not covered: the answers themselves. A changed default (live transcript, no raw audio) changes the
  list of screen states, and that is a new item when it happens.

- AC: research §3 says, with a date, that the thresholds are frozen; every row of the table of open
  questions has an answer or an explicit "default kept".
- AC: the stand for RQ3 (which Mac) is named.
- Anchors: `docs/research/research-architecture.md`, `reference/brief/docs-bootstrap-brief.md`.

## Answers, 2026-11-12

Asked interactively; every answer is in
[research §3](../research/research-architecture.md#3-risks-and-open-questions).

- **Thresholds:** as proposed, frozen from today. One addition: RQ1 is also run with a Bluetooth
  headset ([B-03](B-03-rq1-capture.md)).
- **Kept defaults:** Apple Silicon only; Russian and English; keep raw audio, deletable per meeting;
  no live transcript; a bearer token for MCP; manual start only.
- **Changed:** the macOS floor is 26.0, not 14.4 (research D13). The name `pisar` is final.
- **New:** the repository stays private while stage 0 runs; the app says nothing about consent
  (research D15); the stand for RQ3 and RQ8 is this MacBook Air M1, 16 GB, macOS 27.0.1.
