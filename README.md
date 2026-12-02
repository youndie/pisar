# pisar

**Your calls, written down, on your own computer.** pisar records Zoom and Google Meet calls without
joining them. It turns each call into a transcript that says who spoke, and lets your AI agent read the
transcripts. No bot appears in the call, and nothing goes to a cloud. You need no account.

![A meeting in pisar: the transcript with each speaker named](app/src/test/snapshots/Meeting_Content_InkGouacheLight.png)

**[Download for macOS or Windows →](https://github.com/youndie/pisar/releases/latest)**

The interface is in Russian. Transcription works for Russian and English.

## How it works

1. **Press «Записать»** when the call starts. pisar records the other people and your microphone
   separately. If it hears nothing, it says so.
2. **Stop**, and pisar transcribes the call on your computer. On an Apple Silicon Mac, an hour of call
   takes about eight minutes.
3. **Name the voices once.** pisar recognises them in later calls.
4. **Search** every call by a word, in any of its forms, or **ask your agent**: "what did we decide
   about the release yesterday, and who said it?"

| | |
|---|---|
| ![Recording a call: both sides' levels and the people expected](app/src/test/snapshots/Recording_Recording_InkGouacheLight.png) | ![Search across calls, with the word found in each](app/src/test/snapshots/Library_SearchResults_InkGouacheLight.png) |
| Recording: your side and the call's side, each with its own level | Search: every call that has the word, and where in the call it is |
| ![Naming a voice: pisar plays a fragment and suggests who it is](app/src/test/snapshots/Speakers_Naming_BrightCel.png) | ![Settings: the MCP server on, with the command for Claude Code](app/src/test/snapshots/Settings_McpOn_InkGouacheLight.png) |
| Who is this? Play a fragment, pick a name, and pisar remembers the voice | Turn on MCP, copy one command, and your agent can read your calls |

The app comes in three looks: Ink & Gouache, Night and Bright Cel. The screenshots are drawn by the
app's screenshot tests, with made-up meetings.

## Install

| System | File | Needs |
|---|---|---|
| macOS | `pisar-<version>-macos-arm64.dmg` | Apple Silicon (M1 or later), macOS 26 or later |
| Windows | `pisar-<version>-windows-x64.msi` | Windows 11, or Windows 10 build 20348 or later, x64 |

On the first call it processes, pisar asks to download its speech models, about 535 MB, once.

**macOS.** Drag pisar into Applications. Apple has not notarized the app, so run this once before the
first launch:

```bash
xattr -dr com.apple.quarantine /Applications/pisar.app
```

On the first recording, allow the microphone and the recording of other apps' audio. Both are needed.
To update, quit pisar, replace the app with the new one, and run the command again. The disk image has
these steps in Russian, in «Как установить.txt».

**Windows.** Run the MSI. It installs for you alone, with no administrator. SmartScreen warns once:
click More info, then Run anyway. To update, run the newer MSI.

Updating keeps your calls, voices and settings.

## Private by design

- Audio, transcripts and voices stay on your computer. On a Mac they live in
  `~/Library/Application Support/pisar`, on Windows in `%LOCALAPPDATA%\pisar-data`.
- The only download is the speech models, and pisar asks before it starts.
- The agent connection listens on this computer only, and needs a token.
- You choose how long audio is kept, and can delete it for any call.

Record people only with their consent: it is their voice.

## Connect your agent

In Settings, turn on the MCP server and copy the command it shows. For Claude Code it is one line:

```bash
claude mcp add --transport http pisar http://127.0.0.1:<port>/mcp --header "Authorization: Bearer <token>"
```

Settings also gives the same as JSON, for other clients. The agent can then list your meetings, read
transcripts, search them and see who spoke. It can only read: it cannot change or delete anything.

## Status

pisar works end to end, and testers use it on real calls. The Mac version is the one used every day. The
Windows version is newer: each part has been checked on Windows 11, but a whole call has not yet been
recorded through the installed app. Problems and ideas go to
[Issues](https://github.com/youndie/pisar/issues).

## For developers

Building, releasing and how the code is put together are in [docs/README.md](docs/README.md). pisar is
MIT-licensed ([LICENSE](LICENSE)). The vendored code keeps its own licences, which are
[listed in the docs](docs/README.md#licences).
