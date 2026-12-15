---
id: B-75
title: "A recording renamed while it is processed keeps the new title"
status: done
priority: P2
size: S
stage: stage-5-ui
---

# B-75 — A recording renamed while it is processed keeps the new title

The owner found this on 2026-12-15. Between the end of a recording and its import, the recording stands
in the meeting's place (`Meeting_Processing`, `Meeting_Failed`). Its header has the same rename as a saved
meeting's ([B-59](B-59-rename-a-meeting.md)): a click, a new title, Enter. The new title shows, and then it
is lost. When processing ends, the meeting comes in under the title the recording started with.

- **Why.** B-59 left this case out on purpose. A recording that is being processed has no meeting yet, and
  its title is in `meta.json`. But the header was editable all the same:
  - `Main.kt` drew the processing view with `MeetingView` and no `edit`, so `onRetitle` was the default
    no-op;
  - `MeetingTitle` shows the typed title at once, so nothing looked wrong;
  - `MeetingStore.import` takes `meta.json`'s title, and nothing rewrites `meta.json` once the recording has
    ended (`Recorder.describe` returns once it is done).
- **The decision and its reason.** The rename writes the title into `meta.json` first, then into the store.
  - `meta.json` is where a recording's title lives until the import, so the meeting is imported under the
    new title, and so is a failed recording that is processed again.
  - The store's rename covers the race with the import. If the import read the file before the edit, the
    meeting already exists, and `retitle` renames it. If not, `retitle` finds no row and changes nothing,
    and the import reads the new title. Both are `@Synchronized` on the store.
  - **Rejected:** a header that cannot be edited while processing. The tester's case for B-59 was a title
    left on its default in a hurry, and that title can be fixed while the call is still being processed.
- **`meta.json` is rewritten whole or not at all.** The recorder's atomic write moves to `replaceMeta`, and
  the rename uses it too. Every other field of the file is kept.

- AC: the owner renames a recording while it is processed. The header and the pending row show the new
  title, and the meeting is imported under it.
- AC: a rename that lands just after the import renames the meeting.
- AC: a blank title leaves `meta.json` and the meeting as they were.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/recording/MetaFile.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/processing/RecordingTitle.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt`,
  `app/src/test/kotlin/io/github/youndie/pisar/app/processing/RecordingTitleTest.kt`.

## Done, 2026-12-15

- **The rename.** `retitleRecording` rewrites `meta.json`'s title, trimmed, and refuses a blank title or a
  directory with no `meta.json`. `retitleProcessing` calls it, then `MeetingStore.retitle`.
- **The window.** The processing view gets a `MeetingEdit` whose `onRetitle` calls `retitleProcessing`. It
  then reads the recording's page and the pending rows from `meta.json` again, and the list from the store.
- **The tests.** `RecordingTitleTest`:
  - renamed before the import, the meeting has the new title, and `meta.json`'s other fields are kept;
  - renamed after the import, the meeting has the new title;
  - a blank title changes nothing.
- **Mutation.**
  - Without the store's rename, the meeting keeps its old title after a rename that lands just after the
    import (red).
  - Without the write to `meta.json`, the import takes the old title (red).
- **Not checked:** the wiring in `Main.kt` has no test, as with B-59. The rename has not been tried live in
  the app on a real recording.
