---
title: The Whole Computer & Places
summary: "Taking every slot in one turn with headless-test.js whole, for timed runs and scripted clients, and keeping one slot for another program with place."
kind: guide
status: active
updated: 2026-12-30
covers:
  - tools/headless-test.js
  - tools/headless-slots.js
  - tools/whole-run.js
relates_to:
  - knowledge/guides/testing/headless-server.md
  - knowledge/guides/testing/waiting-in-line.md
---

# The Whole Computer & Places

Two commands of `tools/headless-test.js` that start no server themselves: one takes every slot, one keeps a single slot for a program that isn't ours. How slots and memory are shared out: [Headless Server & Slots](headless-server.md).
## The Whole Computer (`headless-test.js whole`)

Work that must run with nothing beside it (a timed run, a scripted client, a quiet gap) takes every slot in one turn:

`node tools/headless-test.js whole --what "<why>" --minutes <n> [--wait <min>|--no-wait] [-- <command>]`

- **Order:** one taker collects at a time, oldest first. Runs and builds that queued before it, or were waiting when the last whole turn ended, go first, so two turns never pass the same waiting run. The exceptions are a waiting series, and a run that has lacked memory for 3 minutes even counting all that servers and builds hold. Running ones finish; later ones wait.
- **Output:** one line, `WHOLE COMPUTER HELD since ...`, once it holds everything, and one, `WHOLE COMPUTER LET GO ...`, at the end.
- **`--first`, only at the author's word** that this turn goes next: it stands before everyone who waits. What runs ends normally; `slots` shows it.
- **It ends** with its command, after `--minutes` (at most 120), on Ctrl+C, or when the file `<scratch>/slots/whole-<pid>.stop` appears. All but the first also end the command and what it started, except a program cut loose with `start`. If the holder is killed, its slots are free at once, but its command may run on. Everything else waits meanwhile, so keep turns short.
- **From a script:** `tools/whole-run.js` starts a script again inside a turn and tells "nothing ran" (exit 3) and "no verdict" (exit 4) from a result. The gas control uses it for more than 40 mutants. Heavy runs need no approval (the author, 2026-12-23). Tests: `node tools/test-whole-run.js`.
- **Inside the turn,** the command's own `headless-test.js run`, `--bare` runs and builds work in the turn's slots, and keep them if they outlive it. A copy of the tool from before 2026-12-23 can't: its runs would wait for the very turn they are in, so merge `main` into that branch first.
- **A `hold`:** it waits while one is up, and holds nothing and nobody up meanwhile. A `gradlew` started by hand is not seen, nor a build by a copy of the tool from before 2026-12-22 (it takes no slot).
- **A hidden client plays no sound:** set `soundCategory_master:0.0` in the copy's `options.txt`, never in the author's own (on 2026-12-23 they heard a client whose settings were copied from theirs). `whole` can't check this, since it doesn't see what its command starts: the script that starts the client refuses a copy that isn't muted, unless the run says why it needs sound.
- **Scripts:** start the script after `--`. Taking slots one by one jams, so a process that holds a slot can't wait for another. `acquireAll` in the module works only inside `headless-test.js`, because older copies of the tool remove the locks of any other program.

## A Place for Another Program (`headless-test.js place`)

`node tools/headless-test.js place --what "<why>" --minutes <n> --memory <GB> [--wait <min>|--no-wait]` keeps one pack slot for a program that isn't ours, and starts nothing.

- It queues like a run. Builds and servers go on in the other slots as memory allows; a `whole` turn, and so a scripted client, waits for it to end. It never begins while a Minecraft client runs, the author's included.
- It prints `PLACE HELD since ...` and `PLACE LET GO ...`, and ends after `--minutes` (at most 120), on Ctrl+C or at `<scratch>/slots/place-<pid>.stop`. It does not end the other program.
- `--memory` is all that program may use. It counts in full throughout, so what the program already uses counts twice: give no more than it needs, and take the place before starting it.
