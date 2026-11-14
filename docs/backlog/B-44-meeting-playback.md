---
id: B-44
title: "Meeting: Playing and AudioDeleted"
status: done
priority: P2
size: M
stage: stage-5-ui
blocked_by: [B-40]
---

# B-44 — Meeting: Playing and AudioDeleted

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

The player: play from a turn, the turn being played marked with its wave, the bar's time; and a meeting whose audio has gone by retention or by hand (`AudioDeleted`), which keeps its transcript and cannot play. The delete buttons the retention feature names as target are here too.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Meeting_Playing`, `Meeting_AudioDeleted` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `docs/features/feature-retention.md`; the store's `audio`.
- Anchors: `app/`.

## Done, 2026-11-14

- **The player** (`app/.../playback/MeetingPlayer.kt`): the meeting's recordings — the call and the
  microphone, each its own 16-bit WAV — summed into one `SourceDataLine` from any second, a mono
  recording heard in both channels of a stereo one, a sum held at 16 bits; recordings at another rate are
  left out rather than summed wrong. One thread plays; the bar's button plays and pauses, its slider moves
  the place, a turn's play action plays from the turn, and the turn heard is marked (`Meeting_Playing`).
- **The audio gone** (`Meeting_AudioDeleted`): a store migration (4) keeps `audio_deletions` — when, and
  whether the owner or the retention days took it — written by `deleteAudio` and `expireAudio`; the bar
  gives way to «Аудио удалено 20 ноября по сроку хранения. Текст и имена остаются.», and no turn plays.
  A meeting with no audio and no record of its deletion says «Аудио этого созвона нет».
- Tests: `MeetingPlayerTest` (mixing, a shorter recording, skipping to a second, another rate, seeking;
  removing the skip fails three of them), `RetentionTest` (the deletion and its reason), `MeetingViewTest`
  (the turn heard, the line).
- **Not covered:** the meeting screen's delete buttons, which the design's states do not draw; the
  retention feature keeps them as target. **Not heard:** no test plays through a real output, and the
  app was not launched with this build.

**Parity**, light / night / Bright Cel:

| | 1280 × 800 | 960 × 600 |
|---|---|---|
| Playing | 5.26 / 4.62 `MATCH` / 6.79 | 5.80 / 5.04 / 6.93 |
| AudioDeleted | 4.99 `MATCH` / 4.59 `MATCH` / 6.38 | 5.52 / 4.97 `MATCH` / 6.65 |

The rest is `Meeting_Content`'s residual (B-40, B-41): the «Голоса» row, the people's drift and «+», Bright
Cel's text.
