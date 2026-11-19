---
id: B-59
title: "A saved meeting can be renamed"
status: wip
priority: P2
size: S
stage: stage-5-ui
---

# B-59 — A saved meeting can be renamed

A tester asked for this on 2026-11-19. The recording sheet starts on a default title, and it is often
started in a hurry. Its title can be changed only while recording (`RecordingScreen`'s title field).
Once the meeting is in the library, nothing changes it: the store has no operation for it, and the
meeting view draws the title as plain text.

- **The decision and its reason.** The title in the meeting's header becomes editable: a click on it or
  on its pencil, then Enter or a click away keeps the new title, and Escape leaves the old one. The
  header is one click from the list, which already selects the meeting.
  - **Rejected:** a menu on the list's row. It is the place the tester named, but the kit's sidebar
    (`ToonSidebar`, toon-core 0.1.0.41) gives a row no menu and no secondary click. That is the kit's to
    add (research D14), so it is not drawn here.
  - The design draws no rename of a saved meeting, so the header follows the recording panel's
    title-and-pencil form.
- **The store** gains `retitle`. A blank title is refused. `meta.json` keeps the title the recording
  started with: nothing in the app imports a meeting again, so the store's title is the one that stands
  (`import(replace = true)` has no caller).
- Not covered: a recording still being processed. It has no meeting yet, and its title is
  `meta.json`'s.

- AC: the owner clicks a meeting's title, types a new one and presses Enter. The header and the list
  show it, and so do the search and the MCP tools, which read the store.
- AC: Escape leaves the old title, and a blank title is not kept.
- Anchors: `store/src/main/kotlin/io/github/youndie/pisar/store/MeetingStore.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/ui/MeetingView.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt`,
  `store/src/test/kotlin/io/github/youndie/pisar/store/EditTest.kt`,
  `app/src/test/kotlin/io/github/youndie/pisar/app/ui/MeetingViewTest.kt`.
