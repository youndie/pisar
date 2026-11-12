# docs — pisar

pisar (a working name) is a macOS desktop app that records calls from the local machine without
joining them, transcribes and diarizes them locally, and serves the transcripts to agents over MCP.
The documentation is layered; links run top to bottom.

```
[ Research (why the architecture is what it is) ]
                     │
[ Feature (what and why + BDD) ] ──▶ [ Client screen ]
                                        │
                                        ▼
                              [ API (contract, auth tier) ]
                                        │
                                        ▼
                              [ Service (a module: ownership, build) ]
```

| Layer | Directory | Answers | Source of truth |
|---|---|---|---|
| Research | `research/` | *why* it is built this way; what is verified, what is a hypothesis | the artefacts each fact names |
| Feature | `features/` | *what* the app does and *why*; BDD scenarios | this repository |
| Client | `screens/` | what the user sees: states, actions, navigation | this repository, the screen's code and the design |
| API | `api/` | the two contracts: the MCP tools and the companion protocol | the modules on both sides |
| Service | `services/` | the modules of this repository: what each owns, how it is built | this repository |

**`main` describes what exists, and on 2026-11-12 that is research and a backlog.** There is no
code. A feature, screen, contract or module that is not built is `status: draft` in an open pull
request (research D11), so `features/`, `screens/`, `api/` and `services/` are empty here until the
code they describe is.

**Backlog** — [backlog.md](../backlog.md): the index and the decisions; the items themselves are
one file each in [`backlog/`](backlog/), cited as `[B-03](backlog/B-03-rq1-capture.md)`.

## Conventions

- **`id`** in the frontmatter is unique and equals the filename.
- Cross-layer links are ids in the frontmatter and ordinary markdown links in the body.
- One document, one entity. A feature spanning three modules is **one** file with three entries in
  `involved_services`.
- BDD scenarios are written from the code, not from memory. Until the code exists a scenario is
  marked *target*.
- **The primary consumer is a coding agent.** Every document carries code anchors, so that the
  reader reaches the code in one hop. Do not duplicate what lives in code; give the path. Something
  read outside this repository is cited as an address at a version or a commit:
  `owner/repo@<sha>!/path`, `group:artifact:version!/path`.
- Screen and state names are the design's: `<Screen>_<State>_<Theme>` names the artboard, the
  reference PNG and the screenshot fixture alike.
- Language: English, for documents, code, comments and commits.

## Templates

`templates/` holds a copy of the document templates, so the format travels with the repository.
Sections marked `<!-- optional -->` can be deleted.

## Checks

The repository's Makefile runs docs-bootstrap's checks at the version `.github/workflows/check.yaml`
pins, and CI runs the same targets:

```bash
pip install pyyaml
make check      # the gate, then the reports: what CI runs
make fix        # regenerate the backlog index, append missing coverage-map lines
make docs-against BASE=origin/main   # item numbers against the branch this one merges into
```

## Coverage map

The list below is **checked** against the files on disk: a document missing here, or an entry with
no file behind it, fails the check. The grouping and the descriptions are written by a person — the
machine only guards the membership.

### Research (1)

- [x] [research-architecture](research/research-architecture.md) — what was verified and against what (capture, the runtime and models, MCP, the kit and the shell, search), decisions D1–D12, eight risks, the fate of the brief's twelve leads

### Services (2/5)

- [x] [companion-macos](services/companion-macos.md) — the Swift capture process: its end of the companion protocol; capture is B-13
- [x] [app](services/app.md) — the Compose Desktop app: the window, the app's end of the companion protocol

### API (1)

- [x] [endpoint-companion-protocol](api/endpoint-companion-protocol.md) — stdin/stdout frames between the app and the companion, every message, the recorded fixtures
