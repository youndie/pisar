---
id: B-36
title: "The app transcribes what it records, and installs the model it needs"
status: done
priority: P1
size: M
stage: stage-2-pipeline
epic: feature-transcribe
blocked_by: [B-17]
---

# B-36 — The app transcribes what it records, and installs the model it needs

B-17 built the pipeline as a module and a command: `TranscriptionPipeline` turns a recording directory
into `transcript.json`, and `ModelStore` installs Parakeet from the manifest. Nothing in the app calls
either. A stored recording ends on the `RecordingEnded` panel and stays audio.

- **The decision and its reason.** When a recording ends stored, the app runs the pipeline on it in the
  background, one recording at a time, and the panel that stands in for `Meeting_Processing` shows the
  stage and its progress from `Progress`. If the model is not installed, the panel says so, with its
  size, and a button installs it with the bytes shown; nothing is downloaded unasked (D5). Plain controls,
  as B-16's; the drawing is stage 5's.
- Rejected: downloading the model at first launch without asking — it is 487 MB, and `Onboarding_ModelDownload`
  is where the design asks.
- Not covered: the onboarding screens; transcribing recordings stored before this item, which a later
  pass over the data directory can do; speakers (B-18).

- When the transcript is written, the app imports the recording into the store (`MeetingStore.import`,
  B-20), whose file is `pisar.db` under the data directory.
- AC: a recording stopped in the app becomes `transcript.json` and a meeting in the store without
  another action, the panel shows the progress reach the end, and with no model installed the panel
  offers to install it and does.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/`, `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/`, `store/`.

## Done, 2026-11-13

- **The AC, by tests:** a stopped, stored recording reaches `Processor` through the controller's new
  `onEnded`; it is transcribed, diarized and imported, and the panel shows each stage to the end
  (`ProcessorTest`, `RealEnginesTest` on the real models). With a model missing, the panel names the
  missing models and their megabytes and downloads them only on «Скачать», showing the bytes.
- **One at a time, on a thread of its own**, in the order recordings were stored; the models are loaded
  for each recording and let go after it, so 1.9 GB is not held between calls.
- **The panel** stands above whichever screen is open, with plain controls: `ModelsNeeded`,
  `Settings_ModelDownloading`, `Meeting_Processing` with the design's three stages — the third, voice
  matching, says it comes with profiles (B-19) — then done or failed with «Ещё раз».
- **`PISAR_MODELS`** points the app at a directory that already holds the models, such as the research
  cache; by default they go under the data directory.
- 5 mutants, each killed by a named test.
- **Not here,** as the item said: the onboarding screens, and recordings stored before this item — they
  stay audio until a later pass. **Not observed:** a real call recorded and processed in the app (B-03).
