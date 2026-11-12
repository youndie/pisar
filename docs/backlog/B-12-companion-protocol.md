---
id: B-12
title: "The companion protocol: audio framing, control messages, events, a version handshake"
status: done
priority: P1
size: M
stage: stage-1-capture
epic: feature-capture-call
---

# B-12 — The companion protocol: audio framing, control messages, events, a version handshake

The app and the companion are two processes (D2) and nothing yet says how they talk. The protocol
is the capture interface of D7: another OS is another companion speaking it.

- **The decision and its reason.** Write the contract first, as the endpoint document
  `endpoint-companion-protocol`, and implement both ends against it. Its content is fixed by what
  RQ1 found: what a source is, what a frame carries, how silence and a lost device are reported.
- Every audio frame carries a sample counter and a host timestamp per channel, so the app records a
  gap as a gap (research risk 5).
- Control: start, stop, list sources. Events: `silent`, `deviceChanged`, `permissionDenied`. A
  version handshake first, and a refusal on mismatch that the app can show.
- Rejected: the companion writing files that the app picks up. The companion stores nothing; a
  second owner of files is a second place for a recording of other people to be left behind.
- Not covered: the transport's choice (pipe, socket) beyond what RQ1 measured.

- AC: the endpoint document lists every message with its direction, and a test on each side reads
  the other side's recorded frames.
- Anchors: `companion-macos/`, `app/`, `docs/api/endpoint-companion-protocol.md`.

Unblocked from its research item on 2026-11-12 by research D17: it is built now on the evidence of research §1, and the measurement overturns it later if it must.

## Result, 2026-11-13

- The contract is [endpoint-companion-protocol](../api/endpoint-companion-protocol.md), active on
  `main`: stdin and stdout of the child process, length-prefixed frames, JSON control messages and
  binary audio frames carrying a sample index and host time per channel.
- Both ends exist and are tested against each other's recorded frames in `protocol/fixtures/`: 9 Swift
  tests, 8 Kotlin tests. Four mutants die, two of them across the boundary — a side that changes its
  bytes and rewrites its own fixture fails the other side's test.
- Taken without RQ1 (research D17): the transport and the message list. What RQ1 can still change is
  the shape of a source (`app:<bundle id>` assumes the bundle-id tap of D13) and whether
  `permissionDenied` ever fires for capture.
