---
id: B-10
title: "RQ8: toon-ui and appframe on the desktop — no Material look, and 1,500 turns that scroll"
status: done
priority: P1
size: M
stage: stage-0-risks
blocked_by: [B-01]
---

# B-10 — RQ8: toon-ui and appframe on the desktop — no Material look, and 1,500 turns that scroll

appframe exposes Material 3 as an API dependency and defaults its title bar to Material colours;
toon-ui has no Material dependency (research §1.4). And a transcript is a long lazy list of drawn
shapes in a kit made for short mobile lists.

- **Method, first half.** An `AppFrame` window with no `MaterialTheme` in the tree, the title bar's
  colours passed explicitly and the design's title bar content in the `actions` slot.
- **Method, second half.** A lazy list of 1,500 turns drawn with the kit's ink and stickers, scrolled
  by a script on the Mac named in B-01; frame times recorded.
- **Green.** The title bar carries toon-ui drawing with no Material look, or is replaced cheaply;
  the 95th-percentile frame is at or under 16.7 ms.
- **Red.** The 95th-percentile frame is above 33 ms with no fix short of dropping toon shapes from
  the reading area.
- The two halves are reported separately: the second does not depend on appframe at all.
- Rejected: judging the scroll by eye. The design's claim that 1,500 turns "do not slow down" is
  about an HTML page that mounts turns near the viewport, not about Compose.
- Not covered: building the nine desktop components (B-29); screens.

- AC: `docs/research/rq8/` holds both harnesses, the frame-time logs and a screenshot of the title
  bar in each of the three themes.
- AC: research §1.4 is amended; D6's "candidate" for appframe becomes a decision either way.
- Anchors: `app/`, `docs/research/rq8/`.

## Result, 2026-11-12: green on both halves

Method, numbers and their reading are in [docs/research/rq8/README.md](../research/rq8/README.md);
the facts went into research §1.4 and D6.

- **The title bar** carries toon-ui with no Material look in all three themes: a `MaterialTheme` built
  from toon-ui's tokens, and the design's 52 dp height instead of macOS's 28 dp, which clipped the kit's
  icon buttons. Images in `runs/2026-11-12/`.
- **1,500 turns** scroll at 60 FPS with an ink sticker per turn in every theme: frame work p95 at most
  1.2 ms, 1.9 ms with a full list row per turn. The 25 ms control read 25.6 ms and 38 FPS, first and
  last. The threshold is read on the frame's work, because the interval's p95 is 18.7 ms even on plain
  text at a steady 60 FPS — the frame clock's jitter.
- **Found on the way:** toon-core is published for JVM 25, so the app runs on 25 (consequence 7 of
  §1.4 carries it to RQ2).
- **Not covered:** the design's own transcript turn, which did not exist yet (B-33) — re-run by [B-38](B-38-rq8-on-the-kits-transcript-turn.md) on 2026-11-14, green at 3.3 ms; a
  120 Hz display; fling speeds.
