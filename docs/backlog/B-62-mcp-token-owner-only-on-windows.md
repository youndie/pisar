---
id: B-62
title: "The MCP token is its owner's alone on Windows too"
status: done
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

## Done, 2026-12-01

- **The fix.** `ownerOnly(directory)` in `McpAccess.kt` gives `rw-------` where the file system offers the
  `posix` view. Otherwise it gives an `acl:acl` attribute of one `ALLOW` entry: the user the app runs as
  (`user.name` through the file system's principal lookup), with read, write, delete and the ACL's own
  read and write, and no execute. The token's temporary file is created with it and then moved over
  `mcp-token`, so the token is never in a file anyone else can read.
- **Read on Windows 11 first.** An ACL given at creation replaces what the directory passes down:
  `icacls` shows `youndie:(R,W,D,WDAC)` and no `(I)` entry.
- **The test.** `McpAccessTest.the token and being on outlive the app, and the token is the owner's alone
  to read` checks `rw-------` on POSIX. On Windows it checks that the ACL is exactly one allow entry, the
  test's user; `getAcl` lists inherited entries too. `McpAccessTest` (6) and `SettingsScreenTest` (3) are
  green on Windows. `ktlintCheck` is green.
- **Mutation.** With the file created without the attribute, the token inherits five entries from the
  temp directory (SYSTEM, Administrators, ALL APPLICATION PACKAGES, a capability SID, the user), and
  the test fails on them.
- **On macOS** the attribute is the same `rw-------` as before. CI's `build` job runs `McpAccessTest`
  there.
- **Not checked:** turning MCP on in the running app on Windows by hand. `SettingsScreenTest` walks
  McpOff → McpOn → McpOff through the same `McpAccess`.
