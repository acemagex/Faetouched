---
title: "Lessons: Installs, Mods Folders & Server Copies"
summary: "Path-scoped traps with installing our jars from a worktree, rehearsing that, copied mods folders and servers made from a player's files."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/*/testing/**
  - suite/*/src/test/**
  - suite/*/src/main/java/**/test/**
  - tools/*-mutants.js
  - prototypes/performance/**
  - tools/suite.js
  - tools/fixes.js
  - tools/headless-test.js
relates_to:
  - knowledge/lessons/index.md
---

# Lessons: Installs, Mods Folders & Server Copies

Loaded automatically when working on a suite mod's tests, a timed run or the installers. Builds and their stamps are in [Suite Builds](suite-and-testing.md).

- **Never install jars while headless slots are active or waiting:** a run lists the jars once it has its slot and then copies them, so a jar replaced in between fails it with `ENOENT`. Copies of the tool from before 2026-12-23 list them before they wait, so there a jar changed while the run is queued fails it too. Check `node tools/headless-test.js slots` (and running start times) before installing. (2026-12-12, 2026-12-13, 2026-12-23)
- A folder of jars made for `headless-test.js run --mods <folder>` needs a copy of `minecraft/mods/.index` in it: the tool reads there which mods are client only. Without it 20 more jars went to the server, which died while loading (`McQoy`), with the unchanged jars just the same. Running the unchanged set too showed at once that no new jar was at fault. (2026-12-25)
- A rehearsal of an install needs the author's own switches: with `minecraft/local/heddle-test.json` missing from the server, Cotter 0.2.0 passed, while in the author's game its test engine would have pushed the gas engine out. Lay that file over the run, and read which engines answer and which are refused. (2026-12-25)
- `--drop-mod` hides names the runner does not know: it files every ID of that mod as not checked. Ten names of Cantrip and Stint passed for days and failed in the first run with the jars in the `--mods` folder. Before an install, run once with all jars there and no `--drop-mod`. (2026-12-25)
- **An install from a worktree has an order:** `node tools/fixes.js install` in the main folder first, then restore the lists it rewrote there (`git restore reference/modlist.csv reference/mod-meta.json`), since `suite.js install` wants them clean, then the worktree's `tools/suite.js install`. That one writes the new lists into the worktree itself: copying the main folder's over them put the old ones back. Where a pack file needs the new jar, put the jar in before pulling `main`: the install refuses beside any client, a hidden one too (`java.exe`, seen in `headless-test.js slots`), and the game would stand there with a file its old jar refuses. (2026-12-25, -28)
- The installer refuses a jar whose source stamp differs, and a commit of documents alone changes the stamp: build the jars after the last commit, and compare them with the rehearsed ones entry by entry (only the manifest may differ). (2026-12-25)
- A copied `mods` folder for `headless-test.js --mods` needs `minecraft/mods/.index` beside the jars: without it the tool can't tell which mods are for the client alone, and the server stops on one of them (`mcqoy`). (2026-12-25)
- A test launcher reads NeoForge's version from the checkout or the instance, never from a line of its own: after the pack update two of them started 21.1.265 under jars made for 21.1.268, and Create Deco refused (24 minutes of the whole computer lost). `headless-test.js` takes it from the checkout given with `--pack`, not from `--mods`. (2026-12-26)
- **A trial with a client and a server takes both from one copy of the pack:** the door's trial copied the pack for its game at 21:42 and gave its server the main folder at 21:52, and `main` had been pulled in between. The server had 10 names more, and lacked 15 that never were in it: `headless-test.js` leaves out machines behind a gate (`mbd2/machines/*.json` with `gate`), which a client's copy of `ldlib2` holds. It refused to stand, and the scene waited 400 s for it. Point `--pack` at the copy (without `mbd2/machines` nothing is left out), and stop the scene when its server ends. (2026-12-30)
- `headless-test.js run` takes the pack's files as committed: a test file changed only on disk is left out, with one line in the log ("pinned to HEAD"). Pass `--use-working <file>` for it. (2026-12-26)
- Start a run that holds new mods with that branch's own `tools/headless-test.js`: the main folder's older copy did not know 23 names of theirs and called a healthy start failed. (2026-12-25)
- **Starting a server from a player's files:** Mixin takes its side from the launch target's name, which must hold "server" or "client" (`MixinPlatformAgentMinecraftForge.getSideName`). Wicket's `wicketcastle` held neither, so every mixin for one side was skipped, with only a warning ("unable to detect the current side"), and the castle ended much later at Lode's tin veins, since Connector's registries were never finished. Search the log for that warning first. (2026-12-30)
- **Connector asks a server for Minecraft's classes under the server's name** (`server-<version>-srg.jar`), which a player's game has only as the client's: link the client's file under that name in a library folder of the server's own. (2026-12-30)
