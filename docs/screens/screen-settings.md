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
**What exists** ([B-24](../backlog/B-24-mcp-auth-and-client-setup.md)): the MCP part, `Settings_McpOff`
and `Settings_McpOn`, with plain toon-ui controls. **What is target:** `Settings_Default`,
`Settings_ModelDownloading` (B-36), `Settings_PermissionMissing`, and the drawing (stage 5), held to the
references the `design:` block names ([B-28](../backlog/B-28-freeze-design-and-references.md)).

## 0a. Code anchors

| What | File |
|---|---|
| The screen's MCP part | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/SettingsScreen.kt` |
| What it shows and does: on, off, the token | `app/src/main/kotlin/io/github/youndie/pisar/app/mcp/McpAccess.kt` |
| The entry in the title bar | `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt` |
| Off to on and back by clicks, the copies | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/SettingsScreenTest.kt` |

## 0. Entry point and visibility

- **Entry point:** «Настройки» in the title bar; «Назад» returns to the recording screen.
- **Shown when:** always; a recording keeps running behind it.

## 1. Screen states

- [ ] **Default:** target, but for its storage section's keeping of audio — «Хранить всегда», 30, 90, 365 days — which exists (B-22)
- [ ] **ModelDownloading:** the download's progress is shown by the processing panel above whatever screen is open, under this tag (B-36); its place inside `Settings` is stage 5's
- [x] **McpOff:** MCP is off and nothing listens; «Включить»; if it could not be turned on, the reason in one line
- [x] **McpOn:** the address and the token, each with a copy button; the command for Claude Code and the JSON for other clients, each with a copy button; when a tool was last called; «Новый токен», «Выключить»
- [ ] **PermissionMissing:** target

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

- **The token is on the screen in full**, as the design has it: the owner copies it into a client. It is
  kept in `mcp-token`, readable by the owner alone.
