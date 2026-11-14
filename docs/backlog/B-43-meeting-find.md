---
id: B-43
title: "Meeting_Find: find in a meeting, the matches marked"
status: done
priority: P2
size: S
stage: stage-5-ui
blocked_by: [B-40]
---

# B-43 — Meeting_Find: find in a meeting, the matches marked

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

⌘F in the meeting: a field, the matches marked in an accent and the current one in `primary` with an ink outline (the kit's `mark` and `currentMark`), next and previous, the turn holding the current one on its plate.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Meeting_Find` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `docs/screens/screen-meeting.md`.
- Anchors: `app/`.

## Done, 2026-11-14

- **⌘F** (Ctrl+F too) opens the find in the open meeting with the field focused; a search in the sidebar
  opens the meeting with its words already found. **Enter** and **Shift+Enter** step through the matches
  in order — «2 из 25» — the current one in `primary` with its turn on its plate, brought into view by a
  step; **Escape** empties the field and closes the find.
- **Not exercised:** ⌘F and Escape go through the window's key handler and the kit's field, and no test
  presses them; the app was not launched with this build. The counting and the stepping are tested.
- The matches are counted as `PisarMeetingView` counts them: every occurrence of the text in any case
  (`MeetingFindTest`). Unlike the library's search it does not stem; written into the screen's quirks.

**Parity, `Meeting_Find`**, light / night / Bright Cel: 6.88 / 6.12 / 8.14 at 1280 × 800, 7.37 / 6.78 /
8.20 at 960 × 600. Not within tolerance, for B-41's reasons: the find field's focus ring is not drawn in
the fixtures, the header's people drift and «+» is 48 dp, the «Голоса» row is missing, Bright Cel's
text. Scrolling the first match into view on opening moved `Library_SearchResults` at 960 × 600 from
7.8 % to 19.6 % and made it vary by run; opening now leaves the list where it stands, as the design does.
