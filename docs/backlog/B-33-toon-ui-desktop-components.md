---
id: B-33
title: "toon-ui ships the nine desktop components and the hover rule"
status: done
priority: P2
size: XL
stage: stage-5-ui
---

# B-33 — toon-ui ships the nine desktop components and the hover rule

The owner decided that the nine desktop components the design adds, and its hover and focus rule,
are built in toon-ui, not here (research D14). The screens of stage 5 are assembled from them, so the
window shell ([B-26](B-26-window-shell.md)) waits on this item.

- **The decision and its reason.** One item per component in toon-ui's own backlog, built by the
  kit's recipe and held to its parity, plus one item for the hover rule across the existing
  components. This item tracks them from pisar's side and closes when a published `toon-core` build
  carries all of them.
- The design lives in pisar's Claude Design project (`fc2c88bc-3b5a-4dc2-a976-c589ef695d0b`), not in
  the kit's: its `Toon*.dc.html` files for the nine and `pisar-engine.js` are what the kit imports.
  The designer marked the components' state sheets as not done; the kit's items say so.
- The transcript turn and the speaker sticker are the least general of the nine. Their props are
  pisar's vocabulary (a voice, a participant, "me"), and the kit's items name them in the kit's terms.
- Not covered: the screens; the design references ([B-28](B-28-freeze-design-and-references.md)).

- AC: toon-ui's backlog has an item per component and one for the hover rule, each citing the
  design file it is built from.
- AC: a published `toon-core` build contains all nine and the hover rule; this item names the build.
- Anchors: `youndie/toon-ui@dc18955!/toon-core/src/commonMain/`, `docs/research/research-architecture.md`.

## The question, 2026-11-12

The item's work is in `youndie/toon-ui`: a branch there, ten backlog items, a pull request into a
public repository whose own loop merges what it is given. The go-ahead to merge on its own that this
loop has covers pisar's backlog; it does not cover pushing to another public repository, so the loop
stops here instead of guessing.

What the owner decides:

1. **The loop files the items in toon-ui** — a branch and a pull request in `youndie/toon-ui` with one
   item per component and one for the hover rule, each citing its file in the pisar design project;
   toon-ui's own loop then takes them. Recommended: it is the work D14 asked for.
2. **The owner files them, or tells toon-ui's own loop to** — this item then only waits for a
   published `toon-core` build carrying them.

## Answer and progress, 2026-11-12

The owner: file them. Filed as stage 5 of toon-ui's backlog in
[youndie/toon-ui#38](https://github.com/youndie/toon-ui/pull/38): B-68 vendors the design, B-69 is the
pointer rule, B-70–B-78 are the nine components, each naming its design file, renderer, props and
blockers. Written without this project's name, because toon-ui is public and pisar is not.

- **toon-ui's B-68 is a question for the owner**: the design files carry the working name `pisar` in
  `pisar-engine.js`, in the `PISAR` token object and in the pointer page's title, and vendored byte for
  byte they put it into the public repository. Rename on the way in, or keep the names.
- The first acceptance criterion holds once #38 merges. The second — a published `toon-core` build
  carrying all ten — is toon-ui's work; this item stays `wip` until then.

## Progress, 2026-11-13

- **The first acceptance criterion holds**: #38 merged on 2026-11-12 as `youndie/toon-ui@fe69d34`, with
  B-68–B-78 open in toon-ui's backlog, and B-68's question answered there — the working name is
  replaced by `desktop` on the way in.
- **The second does not yet**: no component is built. toon-ui's B-68 vendors the design project's
  files, which reached this Mac on 2026-11-13 for [B-28](B-28-freeze-design-and-references.md); every
  later item there waits on it. The item stays `wip`.

## Done, 2026-11-13

**The second acceptance criterion holds: `io.github.youndie:toon-core:0.1.0.37`** — publish run 37 of
`youndie/toon-ui@dc18955`, the head of its `main` and the newest build in reposilite `/snapshots` on
2026-11-13. Every stage-5 item of toon-ui's backlog is `done` there, each in its own file under
`toon-core/src/commonMain/kotlin/io/github/youndie/toon/`:

| toon-ui item | What | File |
|---|---|---|
| B-69, B-79 | the pointer and keyboard rule, then on the components the design does not draw | `interaction/ToonHover.kt`, `interaction/ToonPress.kt` |
| B-70 | speaker sticker | `component/ToonSpeakerSticker.kt` |
| B-71 | search field | `component/ToonSearchField.kt` |
| B-72 | scrollbar | `component/ToonScrollbar.kt` |
| B-73 | split handle | `component/ToonSplitHandle.kt` |
| B-74 | level meter | `component/ToonLevelMeter.kt` |
| B-75 | record button | `component/ToonRecordButton.kt` |
| B-76 | title bar | `component/ToonTitleBar.kt` |
| B-77 | sidebar | `component/ToonSidebar.kt` |
| B-78 | transcript turn | `component/ToonTranscriptTurn.kt` |
| B-80 | the twelve desktop icons B-74 needed, found on the way | `icon/ToonIcons.kt` |

**pisar is on it.** `:app` moves from `0.1.0.13` to `0.1.0.37`. It compiles unchanged — the kit's one
breaking change on the way, a content slot on its dialog and sheet, touches nothing pisar uses — and
`:app:test` (93) and `viddikVerify` (the nine designed states) pass on it without a golden re-recorded.
The app was not launched on it here. The RQ8 spike stays on `0.1.0.13`, the build its numbers were taken
on; its re-run on the kit's own transcript turn is [B-38](B-38-rq8-on-the-kits-transcript-turn.md).
