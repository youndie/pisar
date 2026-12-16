---
id: screen-settings
title: Settings
type: client_screen
platform: [desktop]
status: active
entry:
  desktop: "«Настройки» in the title bar"
parent_feature: feature-mcp-access
calls_api:
  - endpoint-mcp-tools
source: app/src/main/kotlin/io/github/youndie/pisar/app/ui/SettingsScreen.kt
design:
  canvas: "Claude Design project fc2c88bc-3b5a-4dc2-a976-c589ef695d0b, frozen in reference/design/project/ on 2026-11-13"
  references: reference/design/references
  states:
    Default: Settings_Default_InkGouacheLight
    ModelDownloading: Settings_ModelDownloading_InkGouacheLight
    McpOff: Settings_McpOff_InkGouacheLight
    McpOn: Settings_McpOn_InkGouacheLight
    PermissionMissing: Settings_PermissionMissing_InkGouacheLight
---

# Screen: Settings

The design's `Settings` holds sound, models, storage, MCP, the look and permissions in five states.
**What exists** ([B-48](../backlog/B-48-settings-drawn.md), on B-22's keeping of audio and B-24's MCP):
`Settings` drawn as the design draws it — two columns of the kit's list items: the sound, the models and
whether they are here (one coming down while it downloads), the data folder and what it takes, how long
audio is kept; MCP off, or on with its address, token, snippet and last request; the look — the kit's
three themes and less motion, kept in the data directory; and the permissions, as the companion reports
them, with `PermissionMissing`'s banner when the system's audio is refused
([B-84](../backlog/B-84-settings-permissions.md)). The drawing comes from
the design, frozen in `reference/design/project/` with one reference PNG per artboard
([B-28](../backlog/B-28-freeze-design-and-references.md)).

## 0a. Code anchors

| What | File |
|---|---|
| The screen's MCP part | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/SettingsScreen.kt` |
| What it shows and does: on, off, the token | `app/src/main/kotlin/io/github/youndie/pisar/app/mcp/McpAccess.kt` |
| The entry in the title bar | `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt` |
| Off to on and back by clicks, the copies; the permissions and the banner | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/SettingsScreenTest.kt` |
| What the system allows, read when Settings opens | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/SystemAccess.kt` |

## 0. Entry point and visibility

- **Entry point:** «Настройки» in the title bar; «Назад» returns to the recording screen.
- **Shown when:** always; a recording keeps running behind it.

## 1. Screen states

- [x] **Default:** every section that exists, MCP off
- [x] **ModelDownloading:** the model not yet here marked «загружается», and «210 из 480 МБ · запись работает и без неё» under it; the processing panel still asks for the download (B-36)
- [x] **McpOff:** MCP is off and nothing listens; its switch turns it on; if it could not be turned on, the reason in one line
- [x] **McpOn:** the address and the token, each with a copy icon; the command for Claude Code with its copy icon; when a tool was last called; «Копировать JSON», «Новый токен»; the switch turns it off
- [x] **PermissionMissing:** the system's audio refused: a banner over both columns says what is lost and where to switch it on, with «Открыть настройки»; its row reads «Нет доступа» with a chevron to the same pane. In every state the permissions' section lists the microphone and the system's audio, ticked when granted

## 2. API integration

| Call | Contract | Endpoint document |
| :--- | :--- | :--- |
| the server started and stopped in the app's process | the MCP tools | [endpoint-mcp-tools](../api/endpoint-mcp-tools.md) |

## 3. Initialisation

**Input parameters:** none. At launch the app turns MCP on again if the owner left it on.

## 4. UI elements, top to bottom

### 4.1. McpOff

- A line: off, no client sees the meetings.
- When turning it on failed — the port is another program's — a line with the reason.
- «Включить»: starts the server; **McpOn**.

### 4.2. McpOn

- **Address:** `http://127.0.0.1:54329/mcp`.
- **Token**, and a line saying it goes in `Authorization: Bearer`, and that a client offering OAuth has
  the token wrong (research §1.3).
- **Copy** the address, the token, the command `claude mcp add --transport http pisar <address> --header
  "Authorization: Bearer <token>"`, the JSON `{"mcpServers":{"pisar":{"type":"http",…}}}`.
- **Last request:** the time a tool was last called, in the owner's time zone, or that none was since it
  was turned on.
- «Новый токен»: a fresh token; the old one is refused from then on.
- «Выключить»: stops the server; **McpOff**; it stays off at the next launch.

## 5. Navigation (summary)

- «Назад» ──▶ the recording screen

## 6. Quirks

- **The permissions are read each time Settings opens**, from a companion of its own (protocol 0.4). The
  owner may have changed them in the system's settings meanwhile; nothing re-reads them while Settings
  stays open.
- **Three words, not two.** The design has «Разрешено» and «Нет доступа». A permission not asked yet
  reads «Ещё не спрашивали». It leads to the pane but raises no banner: a recording asks for it.
- **Each row opens its own pane**: the microphone's, or screen and system audio recording.
- **Windows has no section.** Loopback asks for nothing, and the microphone's switch is not read.

- **One column below 380 dp a column, two above.** The design draws two columns at every size; in the
  window's default 1100 × 720 they left the MCP buttons outside the panel, and nothing scrolls sideways
  (live test, 2026-11-14). One column is no wider than 560 dp. At 1280 × 800 it is still two.
- **The list fades where it scrolls past an edge** — under the divider and at the foot — instead of being
  cut, and keeps 32 dp under its last row. The fade is the kit's `toonFadingEdges` (toon-core 0.1.0.40,
  where this screen's own copy moved), with 12 dp of slack at each side for the switches' and buttons'
  shadows. It grows over the first 24 dp of scroll instead of appearing whole.

- **The token is on the screen in full**, as the design has it: the owner copies it into a client. It is
  kept in `mcp-token`, readable by the owner alone.
