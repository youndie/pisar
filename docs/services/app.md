---
id: app
title: app
type: service
module: app
tech_stack: [Kotlin/JVM, Compose Desktop, toon-ui, appframe]
owner: unassigned
depends_on:
  - companion-macos
publishes: []
---

# app

## 1. Responsibility

The Compose Desktop application: the window, the menu bar item, settings and the lifecycle. For
capture it launches the companion, speaks the protocol, writes the recording and drives the
`Recording` screen.

It deliberately does **not**: capture audio itself (two capture clocks is research risk 5); hold a
recording only in memory until stop.

**What exists:** an AppFrame window on toon-ui's stage with the title bar research D6 settled
([B-02](../backlog/B-02-repository-skeleton.md)), and the app's end of the companion protocol
([B-12](../backlog/B-12-companion-protocol.md)). **What is target:** launching the companion and
recording ([B-14](../backlog/B-14-app-records-a-call-to-a-file.md)), and every screen.

## 2. API contracts

* **Contract it speaks:** [endpoint-companion-protocol](../api/endpoint-companion-protocol.md).

## 2a. Code anchors

| File | What is there |
|---|---|
| `app/build.gradle.kts` | the module: Compose Desktop, toon-ui, appframe, kotlinx.serialization |
| `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt` | the window, and the toon-ui → MaterialTheme bridge appframe's title bar needs |
| `app/src/main/kotlin/io/github/youndie/pisar/app/companion/` | the companion protocol: frames, messages, audio frames, the reader |
| `app/src/test/kotlin/io/github/youndie/pisar/app/companion/WireProtocolTest.kt` | writes `protocol/fixtures/app-to-companion.bin`, reads the companion's |

## 3. How it is built

`./gradlew :app:run` opens the window; `make build` builds and tests every module and the companion.
The module runs on JVM 25: toon-core is published for it (research §1.4).

## 4. Dependencies

| Kind | Name | What for |
|---|---|---|
| Module | companion-macos | capture, over the companion protocol |
| Library | `io.github.youndie:toon-core-desktop:0.1.0.13` | the UI kit (no release yet) |
| Library | `io.github.youndie:appframe-desktop:0.3.0` | the window shell (D6) |

## 8. Quirks

* **appframe's title bar takes its colours from `MaterialTheme` only.** The app builds one from
  toon-ui's tokens and sets the bar to 52 dp; without that the bar is Material-coloured and clips the
  kit's 48 dp buttons (research §1.4, consequence 6).
* **Content keeps 8 dp from the window's edges**, where appframe's resize strip lies.
