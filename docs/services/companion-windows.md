---
id: companion-windows
title: companion-windows
type: service
module: companion-windows
tech_stack: [C++20, WASAPI, CMake, MSVC]
owner: unassigned
depends_on: []
publishes: []
---

# companion-windows

## 1. Responsibility

A C++ process the app starts on Windows to capture the call's audio and the microphone and stream both
to the app, with events. It speaks the same companion protocol as [companion-macos](companion-macos.md),
frame for frame, because research D7 put capture behind that protocol so that another OS is another
companion ([B-66](../backlog/B-66-companion-windows.md)).

It deliberately does **not**: store anything; transcribe; decide when to record; talk to anything but
the app that started it; touch the network.

**What exists:** the protocol, the session, the sources and inputs, capture through WASAPI, and the
executable, tested against `protocol/fixtures/` and over real pipes. A live capture on Windows 11 is
recorded in B-66: the system's sound and one application's sound, the microphone, and the isolation of
an application source. The app builds, bundles and launches it ([B-68](../backlog/B-68-the-app-records-through-companion-windows.md)):
a recording through the app's `Recorder` became a meeting with its transcript.

## 2. API contracts

* **Contract:** [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) — stdin and stdout
  of this process, length-prefixed frames.
* **Auth tiers:** none; it is a child process of the app.

## 2a. Code anchors

| File | What is there |
|---|---|
| `companion-windows/CMakeLists.txt` | the library `companion`, the executable `pisar-companion`, the tests `companion-tests` |
| `companion-windows/src/protocol/Json.cpp` | the JSON of a control frame: keys sorted, text escaped as Swift's JSONEncoder does it |
| `companion-windows/src/protocol/Protocol.cpp` | frames, control messages, audio frames, the incremental reader |
| `companion-windows/src/session/Session.cpp` | answers each message, forwards audio, turns flat levels into `silent` and `sound`; one capture at a time |
| `companion-windows/src/session/Session.h` | the permissions it reports (0.4: loopback `granted`, the microphone `undetermined`), the source a `start` names, `LevelMeter`, `SilenceWatcher`, the capture interface |
| `companion-windows/src/capture/Sources.cpp` | processes grouped into sources by executable; which process an `app:` source captures |
| `companion-windows/src/capture/Wasapi.cpp` | the inputs, the playing processes, process loopback, the microphone, `deviceChanged` |
| `companion-windows/src/main.cpp` | the process: stdin in, a writer thread out, exit when stdin closes |
| `companion-windows/tests/Tests.cpp` | the fixtures, the session case for case with companion-macos', the meters, the sources, the binary, a live capture on request |

## 3. How it is built

```powershell
cmake -S companion-windows -B <build> -G "Visual Studio 18 2026" -A x64
cmake --build <build> --config Release
<build>\Release\companion-tests.exe
```

MSVC and the Windows SDK, nothing else; the runtime is linked in (`/MT`), so `pisar-companion.exe` runs
with no redistributable. The build directory has to sit on a short path (below, Quirks).

**The call: process loopback.** `ActivateAudioInterfaceAsync` on
`VIRTUAL_AUDIO_DEVICE_PROCESS_LOOPBACK` (Windows 10 build 20348, Windows 11). `app:<exe>` includes that
executable's process tree; `system` excludes the tree of the companion's parent, the app, so pisar's own
playback is never recorded, as the macOS capture leaves out the app's and its own processes. Both are
asked for 32-bit float, 48 kHz, two channels, and the engine converts.

**The microphone** is shared-mode capture on the default capture endpoint or the one `microphone`
names (an endpoint id, which `listInputs` gives), at 48 kHz in its own channel count.

**Time.** Every frame carries the engine's QPC position of its first sample as `hostTimeNanos`, one
clock for both channels. The sample index is the channel's own counter; a packet that starts more
than 2 ms after the last one ended moves the counter by the time lost, so a drop is a gap the app
records.

**Writing.** Frames go to stdout from a thread of their own, in the order emitted: a capture thread
never waits on the pipe. Audio frames wait until `started` is out, so the app reads `started` first.

## 4. Dependencies

| Kind | Name | What for |
|---|---|---|
| System | WASAPI, process loopback: Windows 10 build 20348 or Windows 11 | the call |
| System | `mmdevapi`, `avrt`, `version` | activation, the audio thread's priority, an executable's display name |
| Permission | microphone (Windows Settings › Privacy › Microphone) | the second channel; loopback asks for nothing |

## 5. Infrastructure and deploy

On Windows the app's Gradle build makes it ([B-68](../backlog/B-68-the-app-records-through-companion-windows.md)).
`:app:configureCompanionWindows` and `:app:buildCompanionWindows` run CMake into
`<Gradle home>/caches/pisar/companion-windows`, a short path, and build from clean.
`:app:companionWindowsResources` puts `pisar-companion.exe` in `bundle-resources/windows-x64`, which
`prepareAppResources` takes on Windows. `:app:testCompanionWindows` runs `companion-tests.exe` and is part
of `check`. `:app:test` builds the companion first and names it to `RealCompanionTest` in `pisar.companion`.

## 8. Quirks

* **An application is its executable.** `app:chrome.exe` is what `app:com.google.Chrome` is on macOS;
  `bundleId` carries the executable's name. A process that plays counts as its topmost ancestor with
  the same executable (a browser's audio service counts as the browser), and that ancestor's tree is
  captured. Of two instances (two PowerShell windows), the one playing is taken: the lowest pid
  captured silence when the playing one was the second (B-66).
* **A refused microphone is known.** Unlike macOS, Windows answers `E_ACCESSDENIED`; the session sends
  `capture_failed` and then `permissionDenied` with `Microphone`.
* **Process loopback drops packets now and then without a discontinuity flag**: one gap of 7–16 ms
  in two of five 10-second captures on the owner's machine (B-66). The counter moves past them by the host time,
  so the app sees a gap; nothing is closed up.
* **The build directory needs a short path.** MSBuild's FileTracker fails on paths near 260 characters:
  the compiler check fails outright (`FTK1011`), and an incremental build may skip a file whose header
  changed, leaving an object with an older class layout. Build into a short directory, and build again
  from clean (`--clean-first`) when in doubt.
