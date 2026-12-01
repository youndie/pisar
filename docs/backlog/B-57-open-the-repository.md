---
id: B-57
title: "The repository can be made public: what stands in the way, audited"
status: done
priority: P3
size: S
stage: stage-6-ship
---

# B-57 — The repository can be made public: what stands in the way, audited

The owner asked on 2026-11-15 whether the repository could be opened. It stays private until the testers'
trial is over, which is the owner's decision. This item holds the audit, so the day it opens starts from a
list instead of a search.

## The audit, 2026-11-15

Read: the working tree, the four local branches, the 85 commits (`git log --all -p`) and every blob in
history. Only one path was ever deleted, `FadingEdges.kt`, so history holds nothing the tree does not.

**Fine, nothing to do:**

- **Secrets.** Nothing token-shaped anywhere in history. No key, certificate, `.env` or `mcp-token` file
  was ever committed. Notarization reads `PISAR_NOTARY_*` from the environment.
- **Other people's speech.** No audio file was ever committed. The B-06 runs hold voice ids and times,
  with no text.
- **Third-party content and its licence.**
  - The FLEURS references in `docs/research/rq3/pre-run/*.jsonl` are CC-BY-4.0, attributed with a
    revision in that directory's README.
  - Podlodka: counts and a few short phrases only.
  - Concentus: a BSD-3 header in every file, and the LICENSE ships in the jar.
  - The fonts in `reference/design/fonts/`: each has its OFL text beside it.
  - React: MIT headers.
- **CI.** Hosted runners only (`macos-26`, `ubuntu-latest`), with no secrets.
- **Git metadata.** One author, Conventional Commits, no tool signatures. The pack is 67 MiB, mostly
  PNGs.

**Has to be done before it opens:**

1. **A LICENSE**, compatible with the vendored BSD-3 code and the OFL fonts. Research §3 holds the
   decision: "the licence is chosen when stage 0 closes".
2. **A licence for `reference/design/vendor/unpkg.com/@babel/standalone@7.29.0/babel.min.js`.** It is
   3.1 MB, the largest blob, and carries no header. Babel's MIT text goes beside it.
3. **A licence for the toon-ui assets copied into `reference/design/project/`** (textures,
   `toon-engine.js`, `toon-kit.js`, the `Toon*.dc.html` files). They are the owner's kit, and nothing
   travels with them.

**The owner's call:**

- **The Maven repository at `reposilite.kotlin.website`.** It is readable without credentials, but it is
  the only place sborka 0.5.0.135, appframe 0.3.1.x and toon-core 0.1.0.x builds exist, so an outsider's
  build depends on that host. Keep it, documented in the README as it is now, or move to Central
  releases first.
- **References to review.**
  - The Claude Design project id (in `CLAUDE.md` and eight more files).
  - The owner's design briefs under `reference/design/project/uploads/`.
  - A claude.ai artifact link in `reference/brief/docs-bootstrap-brief.md`.
  - The home directory's path in about 45 committed logs under `docs/research/rq3`, `rq4/pre-run` and
    `rq8/runs`.

  The other repositories named are the owner's own libraries, toon-ui, viddik, appframe, kore, sborka and
  docs-bootstrap, plus pyatiletka. Removing the paths would mean `git filter-repo --replace-text`, which
  rewrites history.
- **Text that only makes sense privately.** The "private while stage 0 runs" lines in `gradle.properties`
  and research §3 are updated the day the repository opens.

Done already on 2026-11-15: the README describes the current state, and a committed `.pyc` was dropped,
with `__pycache__/` and `.kotlin/` added to `.gitignore`.

## The re-audit, 2026-12-01

The testers' trial is over, and the owner asked again whether the repository can be opened.

- **Since the first audit:** 5 commits (B-58, B-59 and the testers' update note), 105 files, most of them
  goldens. No secret, no audio, no path or address in what they add.
- **Across all 94 commits:**
  - None of the owner's private repositories is named. The list was taken from GitHub, plus those
    kept elsewhere.
  - No IP address in the local network.
  - The only e-mail is the commit author's, the same as in the open toon-ui.
- **The home paths in the logs** are not a reason to rewrite history. The owner does not count details
  of the machine as a leak in his open repositories (decided 2026-10-02).
- **`reposilite.kotlin.website`** stays as the README describes it, on the same ground.
- **Still to do before it opens:** the three items above, unchanged.
  - toon-ui is open under MIT (`youndie/toon-ui`, `LICENSE`), so its assets need only that licence
    and a line saying where they come from.
  - Babel's MIT text is still missing beside `babel.min.js`.
  - There is still no `LICENSE`.

  MIT, which the owner's other open libraries use, is compatible with BSD-3 Concentus, the OFL fonts,
  MIT Babel and the MIT kit.
- **The text that only made sense privately:**
  - `gradle.properties` line 1;
  - research §3, the licence row;
  - the README's «Licence»;
  - this item's status.
- **The local branch `docs/feature-capture-call`** is a superseded draft. Only `main` is pushed.

## Prepared, 2026-12-01

The owner chose MIT.

- `LICENSE`: MIT, as in his other open libraries.
- `reference/design/vendor/unpkg.com/@babel/standalone@7.29.0/LICENSE`: Babel's text, from unpkg at
  that version.
- `reference/design/LICENSE-toon-ui`: the kit's MIT licence, named in `reference/design/README.md`
  for the files it covers.
- The README's «Licence» and «Status», `gradle.properties` and research §3 no longer say private.

What is left is the opening itself: a public repository on GitHub, with `main` pushed. The owner says
when.

## Opened, 2026-12-01

`youndie/pisar` on GitHub, public, with `main` alone pushed (`e549ca9`). GitHub reads the licence as
MIT. The first `check` run is green.

## The question

When is it opened, under which licence, and do the Maven repository and the references above stay as
they are? The owner decides, after the testers' trial.
