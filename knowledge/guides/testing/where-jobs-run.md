---
title: Where Jobs Run
summary: This PC's result decides; GitHub runs the same job for the same commit beside it, and tools/github-twin.js compares the two by name.
kind: guide
status: active
updated: 2026-12-24
covers:
  - tools/github-twin.js
  - .github/workflows/twin.yml
relates_to:
  - knowledge/guides/testing/headless-server.md
---

# Where Jobs Run

On this PC every build and server takes its turn in the line ([Headless Server & Slots](headless-server.md)).

## GitHub's Side of a Run (`tools/github-twin.js`)

The same job for the same commit runs here and on GitHub, and the tool compares the two by name. This PC's result alone decides; nothing here is left out for it, and no pull request needs it.

1. `node tools/github-twin.js start anneal-mutants` starts GitHub's side: a clean checkout, its commit pushed.
2. `node tools/github-twin.js local anneal-mutants` runs this PC's side and logs it.
3. `node tools/github-twin.js compare anneal-mutants` names every verdict that differs (exit 0: none, 1: some, 3: a side isn't done). `pairs` counts the comparisons per job.

- **Limits:** at most 8 of these runs at once over all sessions, one per commit and job, none while a pull request's checks wait for a runner, 60 minutes each. A new start on the same branch cancels the older one. No schedule.
- **Never there:** the full pack, clients, timings, secrets, and Minecraft's own files in a log, an artifact or the cache.
- **A new job** needs a line in `JOBS` and one in `.github/workflows/twin.yml` (the test compares them): `node tools/test-github-twin.js`.
