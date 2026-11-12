---
id: B-29
title: "Decide where the nine desktop components and the hover rule are built"
status: done
priority: P2
size: XS
stage: stage-5-ui
---

# B-29 — Decide where the nine desktop components and the hover rule are built

The design adds nine components named `Toon*` — title bar, sidebar, split handle, scrollbar,
transcript turn, speaker sticker, level meter, record button, search field — and a hover and focus
rule for the whole kit. None is in toon-ui (research §1.4).

- **The question.** In toon-ui, as kit components any desktop app can use; or in this repository,
  as parts of one app.
- For the kit: they are designed by the kit's recipe and extend its engine; hover is a rule about
  every existing component, which only the kit can apply. Against: the kit is mobile-first, has no
  release, and its own rule is that code leads the design.
- A split is possible: the generic five and the hover rule in the kit; transcript turn, speaker
  sticker, level meter and record button here.
- The answer creates the items: one per component, in whichever backlog owns it.

- AC: research D6 records the answer and its reason.
- Anchors: `docs/research/research-architecture.md`.

## Answer, 2026-11-12

**All nine, and the hover rule, in toon-ui** (research D14). The split was offered and not taken.
The work is tracked here as [B-33](B-33-toon-ui-desktop-components.md); its items live in toon-ui's
own backlog.
