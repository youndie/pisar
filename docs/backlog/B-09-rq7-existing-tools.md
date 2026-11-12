---
id: B-09
title: "RQ7: what to take from existing tools, and whether one already does all of it"
status: open
priority: P0
size: M
stage: stage-0-risks
---

# B-09 — RQ7: what to take from existing tools, and whether one already does all of it

Seven tools are named in the brief: akou, Daisy, Transcripted, Mnemos, Meetily, Anarlog, AudioCap.
What the preliminary chat said about them came from directory listings, not from the repositories
(lead L8). Only AudioCap has an address in the brief.

- **Method.** Each repository read at a commit: licence, capture code, MCP tool list, speaker
  handling.
- **Outcome.** A table of part, donor, licence and verdict (take, reference, skip). A part is taken
  only under a permissive licence and when it separates cleanly.
- **Flag.** A tool that meets every must-have is reported before any code is written. The must-haves
  are: no bot; local transcription and diarization including Russian; names across meetings; MCP
  over HTTP. The consequence is a pause: the owner decides between adopting and building.
- This item needs no stand and no threshold, so it is not blocked by B-01, and it is the cheapest
  result that can stop the project. It runs first.
- Rejected: reading the READMEs. A README says what a tool means to do; the capture code says what
  it does about the browser helper and about silence, which are research risks 1 and 2.
- Not covered: running any of them.

- AC: research gains §1.7 with the table, every row citing `owner/repo` at the commit that was read.
- AC: D8 stands, or is reopened with the tool that reopened it named.
- Anchors: `docs/research/research-architecture.md`.
