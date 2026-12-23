---
title: "Lessons: Node Tools & Scripts"
summary: "Path-scoped Node.js vm context, manifest locking, process guards, TZ env, and schema/typings script traps."
kind: reference
status: active
updated: 2026-12-22
covers:
  - "tools/**/*.js"
  - "tools/**/*.mjs"
  - "prototypes/**/*.js"
relates_to:
  - knowledge/lessons/index.md
---

# Lessons: Node Tools & Scripts

Loaded on demand when working on matching paths (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). Remove a lesson only with the author's approval.

- Node: values from code run with `vm.runInNewContext` belong to another context, so `assert.deepStrictEqual` fails on arrays that print the same (`['up']` is not `['up']`). To load a shared script into a tool or test, use `vm.compileFunction` and pass it what it needs. (2026-11-13; moved here from `lessons.md` 2026-11-19, B-038)
- A prototype test that reads `reference/dumps/` reads the live tree, which other sessions refresh: B-034's stub test required Chipped IDs and failed once a refresh ran with Chipped off, then expected every stained glass ID in block.txt and broke on Born in Chaos's untagged ones. Require only vanilla IDs or what the data under test reaches. (2026-11-20)
- Before believing the recipe graph that an item "needs a machine", ask what a player does by hand that no recipe records: concrete (powder in water) and stripped logs (an axe) showed as machine-only, 623 false failures of 820 in the pillar check. Such gaps go in `worldRules` in `tools/recipe-graph.js`. Drops a mod adds with a loot modifier (`data/*/loot_modifiers/` in its jar) are not in the export either: straw from grass cut with a knife was missing, 34 false failures (2026-12-23). (2026-11-13; moved here from `lessons.md` 2026-11-19, B-038)
- A graph check that can reach almost nothing also fails almost nothing: on the export of 2026-12-22 no source gave a crafting table, so `tools/recipe-graph.js` could run 276 of 16,663 recipes (crafting needs a table, the table needs crafting), and `pillar-check.js` still said "0 fail". The table is a seed in `tools/recipe-graph-sources.json` now (99% can run, and the check shows 149 fails it had hidden). The check gives no verdict (exit 2) under 90% now. (2026-12-23)
- The game can lose an item at launch and go on, and an export made then is wrong with nothing to show for it: on 2026-12-22 `create:mechanical_mixer` was not registered (log: "Unknown registry key ... create:mechanical_mixer"), so its recipe was gone, brass passed for a raw source, and 20 brass blocks passed as hand-made. `recipe-graph.js` warns when a recipe type's machine is not registered, and `pillar-check.js` then gives no verdict. Export again from a sound launch. (2026-12-23)
- A tool that writes into a folder others also write to keeps a list of what it wrote (a lock file, manifest or marker, as `tools/placeholder-art.lock.json` and `tools/headless-test.js`'s marker do) and refuses to overwrite or delete anything else there; a tool that reads a generated folder reads the producer's own list (`tools/export-files.js`), never a directory listing. Why: `apply-biome-picks.js` would have overwritten 56 hand-retargeted injectors, and the export readers counted 14,355 phantom recipes from removed mods (both B-063). Writers still without a list, and the smallest guard for each: `reference/research/2026-11-30-generated-writers.md` (R-037). (2026-11-25, B-068)
- A test that runs a hook or tool which can start detached processes sets its "don't start anything" and state-folder variables on `process.env` at the top, so every child inherits them, never per call: one hook run in `test-mods-guard.js` lacked them and started a real spare watcher from the worktree, which held the folder and failed `task.js merge`'s cleanup ("Permission denied"). (2026-11-27, B-075)
- A tool that must not act while the game runs checks for the game's Java process (`listJavaProcesses` and `findClientProcesses` in `tools/headless-test.js`), never `latest.log`'s age, and refuses when it can't tell: the spike tool's `remove` (retired by B-201; the check lives on in `tools/game-guard.js`) read an idle game (log quiet for over an hour) as closed and recycled a mod jar under it (B-092). `tools/fixes.js install` has no such check at all. (2026-12-01)
- In Git Bash, `TZ=<zone> node ...` doesn't reach Node (`process.env.TZ` came through undefined, cause unknown, probably MSYS handling TZ itself), so a zone test silently ran in the local zone and passed. Set it inside Node (`process.env.TZ = '<zone>'` before any date use) and print a local hour to confirm it took; a test that depends on local days pins its zone the same way (`tools/test-histogram.js`). (2026-12-01, B-085 review)
- Add entries to a hand-formatted JSON file (`tools/suite-schema-fixtures/manifest.json`, one object a line) as text, never by `JSON.parse` and `JSON.stringify`: re-serialising it rewrote all 468 lines of the manifest (B-142, put back from git before any commit). Parse the result afterwards to check it. (2026-12-11)
- `tools/suite-typings.js`'s Java reader stops on a method named `record` (a contextual keyword: "expected type name after record") and reads only `get...` methods as bean properties (an `isX()` getter gives no `x`): name script-facing methods otherwise (Stint's `byKey`) and declare `isX()` as a method (B-142). (2026-12-11)
- To test a tool that calls `gh` (or another program) with `spawnSync`, load a stand-in with `node --require` before the tool, as `tools/test-task-fake-gh.js` does: on Windows a fake `gh.cmd` on PATH is never found without `shell: true` (ENOENT). Don't pipe a test into `node -` to try a variant: `__dirname` becomes `.`, and every test failed for that reason, which looked like the failure being sought. (2026-12-22)
- A tool that fetches while other sessions work uses `git fetch --refmap= --no-write-fetch-head` and goes by commit IDs from `git ls-remote`: a plain fetch moves `origin/*`, which all worktrees share, and two at once fail with `cannot lock ref` (75 of 100 in a reviewer's trial with four at a time). (2026-12-22)
