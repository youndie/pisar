---
id: B-62
title: "The MCP token is its owner's alone on Windows too"
status: open
priority: P1
size: S
stage: stage-7-windows
epic: feature-mcp-access
---

# B-62 — The MCP token is its owner's alone on Windows too

Found on 2026-12-01: on Windows, turning MCP on throws `UnsupportedOperationException:
'posix:permissions' not supported as initial attribute`. `McpAccess.write` creates the token's
temporary file with `PosixFilePermissions.asFileAttribute(rw-------)` (`McpAccess.kt`), and NTFS has no
POSIX view. Six `app` tests fail on it: five in `McpAccessTest`, and `SettingsScreenTest`'s McpOff →
McpOn walk. In the app, the Settings switch for MCP cannot be turned on.

- **The decision and its reason.** The token file stays its owner's alone on both systems, through
  the view each file system has: POSIX `rw-------` where `posix` is a supported attribute view, and
  on Windows an ACL with one entry, the current user's, with nothing inherited, set before the token
  is written into the file. The point of the restriction is that another account on the machine
  cannot read the bearer token, and on Windows only an ACL says that.
  - **Rejected:** dropping the attribute on Windows. The file would inherit the profile directory's
    ACL, which is the owner's on a default install, but nothing would check it.
- Not covered: the data directory's location on Windows ([B-67](B-67-pipeline-on-windows.md)).

- AC: `McpAccessTest` and `SettingsScreenTest` are green on Windows and on macOS.
- AC: "the token is the owner's alone to read" checks the ACL on Windows: one allow entry, the
  current user's, and no inherited ones.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/mcp/McpAccess.kt`,
  `app/src/test/kotlin/io/github/youndie/pisar/app/mcp/McpAccessTest.kt`.
