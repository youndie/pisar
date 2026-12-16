---
id: B-31
title: "An update keeps the permissions and the data"
status: done
priority: P2
size: M
stage: stage-6-ship
blocked_by: [B-30]
---

# B-31 — An update keeps the permissions and the data

Seed. RQ2 showed whether a grant survives an update signed with the same identity; this makes
updating something a user can do.

- **The question inside it.** How an update reaches the user is not in the brief and was not
  researched.
- AC: updating from one signed build to the next asks for no permission again and loses no
  meeting.
- Anchors: `app/`.

## Iteration 1, 2026-11-13

**The question inside it, answered by B-30's answer.** The app is not given to anyone; the owner builds it
on this Mac. So an update reaches the owner as a rebuild installed over the old app — `make install`. An
update mechanism (a feed, a download, Sparkle) is a new item the day the app goes to someone else.

**Built.** `make install` runs `make app` and then `app/macos/install.sh`, which:

- refuses while `pisar` runs, so no jar is replaced under a running JVM;
- refuses a build that does not satisfy the installed app's designated requirement — the requirement
  the grants are kept against — unless `PISAR_INSTALL_ANYWAY=1`;
- copies the new bundle next to the old one and swaps them with two renames, so a failed copy leaves the
  installed app as it was and nothing of the old bundle stays in the new one;
- never touches the data directory.

**The meetings.** The data directory is outside the bundle, so an update can only lose a meeting through
the store's migration on first open. `store/src/test/kotlin/io/github/youndie/pisar/store/UpdateTest.kt`
writes a meeting with the first schema — the owner, a named voice, its profile, two segments, an audio
file — and opens it with the current store: everything comes back equal, and both segments are found by
search. It always starts from schema 1, so a later migration is held to it too. Mutants: a migrated
profile that counts no voice, and a migrated store not indexed on open; each fails the test.

**Verified with scratch directories** (`PISAR_INSTALL_DIR`, `PISAR_DATA`): a first install; the app
started from it, an install refused while it ran (exit 1); a second install with a file planted in the old
bundle — gone after, the designated requirement the same, the data directory byte for byte the same, no
leftovers beside the app; an ad-hoc build refused over the signed one (exit 1), installed with
`PISAR_INSTALL_ANYWAY=1`, and the signed build then refused over it — an ad-hoc app's grants would not
carry over either way.

## The question, 2026-11-13

What is left is the acceptance criterion itself — *asks for no permission again* — and only the system's
grant store answers it, after the owner has granted something. It is the second half of RQ2's run
([B-04](B-04-rq2-packaging-and-permissions.md)): install with `make install`, grant both, change
something, `make install` again, record — no prompt, the meetings there. This item closes with that run.

## The run, 2026-12-16

The owner ran it with the agent, on macOS 27 with the `Apple Development` identity.

1. **Build 1** (`make install` from main `049aa32`; app CDHash `11b833e…`, companion `dd0359e…`). The owner
   opened "pisar" and LaunchServices started a stale build from an old checkout's `app/build/` (B-76's,
   same bundle id, same designated requirement). The system asked for screen and system audio recording;
   the recording was stored.
2. Build 1 opened by path from `/Applications`: **asked again** for screen and system audio recording,
   although the designated requirement was the same. The recording was stored with the call's sound.
3. **Build 2**, a one-line change in the companion, `make install` over it (app CDHash `e07ebf9…`,
   companion `7e5025e…`, the change seen in the companion's log): **no prompt**. The call was captured
   (peak 0.6), and all six meetings were in the store.

- AC *asks for no permission again*: **met for an update in place.**
- AC *loses no meeting*: **met.**
- Found: the grant follows the installed copy, not the designated requirement alone (research risk 3,
  amended). A build left in a checkout's `app/build/` can be launched instead of the installed app and
  asks again; it is a developer's trap, not a user's.
- Still open: how an update reaches a user. Nobody else gets the app (B-30), so `make install` is the
  update.
