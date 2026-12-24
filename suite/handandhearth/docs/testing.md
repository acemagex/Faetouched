---
title: "Hand and Hearth Testing & Verification"
summary: "Hand and Hearth's JUnit tests and their mutants, the schema checks, and the server rows with the faults that prove they bite."
kind: guide
status: active
updated: 2026-12-23
covers:
  - suite/handandhearth/src/test/java/**
  - suite/handandhearth/testing/**
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/test/**
  - tools/handandhearth-mutants.js
depends_on:
  - suite/handandhearth/docs/core.md
---

# Hand and Hearth Testing & Verification

## JUnit

They run in every build (`node tools/suite.js check`), with no game. A test that takes over two minutes fails: a fault in the engine can make it step for ever.

| Test | Shows |
|---|---|
| `EngineTest` | Random stations come out as the slow twin has them, turns included, in one run or cut anywhere; what an unattended station does; how few jumps a long time takes |
| `HandsTest` | Laying down, lifting, filling a pool, taking from a dose |
| `LayersTest` | A station that gains and loses slots at the top, and what a stage shows |
| `PressesTest` | What a use key held down goes on with |
| `ClientsTest` | Each client of [the core](core.md) as a small file, with answers worked out by hand |
| `DefinitionsTest` | The shipped files load; each kind of wrong file is refused with a line that names the fault; what a client is sent; conditions |
| `SavedTest` | A station and a half-worked piece survive being saved |
| `PureTest` | No game class is named in `rules` |
| `LangTest` | Every text the code asks for stands in `en_us.json` |

`SlowTwin` is the definition of a tick written out plainly, from the page and not from the code. A change to the order of a tick changes the page first, then the twin, then the engine.

`node tools/handandhearth-mutants.js` breaks the code in one place at a time, in a copy of `suite/`, and fails when no test notices. `node tools/github-twin.js start handandhearth-mutants` runs it on GitHub's machines, in four parts. `--only <word>` runs those whose name starts so, and `--wait <minutes>` waits longer for a place in the queue. It is run by hand after a change to `rules` or `data`; a full run takes many minutes.

## Schemas

`node tools/suite-schemas.js` checks the two schemas against the shipped files, the marked examples in [data-formats.md](data-formats.md), and the wrong files in `tools/suite-schema-fixtures/hearth_*/`.

## Server Rows

Each row in `testing/world.json` runs `/handandhearth test row <name>`, which exists only under Heddle's test switch (`-Dheddle.test=true`). A row ends with one line, `[handandhearth-test] <name> ok` or `FAIL: <why>`.

| Row | Shows |
|---|---|
| `loads` | The files of the jar load as a server starts, with Heddle's rules and the tags in them, and a client that is sent them has the same stations and processes |
| `reloads` | `/reload` reads the files anew, and clients are sent what it read |
| `clocks` | Each station counts by the clock its file names. A slow day is slow and a night asleep whole by the `day` clock, neither by the `game` clock, and a day set back takes nothing; looked at each tick or once, the answer is the same |
| `sees` | A look reads the sky above its own place, and again once that place is walled in; above the top of the world too, and nothing where no chunk is loaded. It knows water by its tag |
| `alone` | What waits with nobody there goes on when it is looked at in time, and stood still when it was left for longer |
| `lays` | Eight things go on by hand, each a real step higher, with an armour stand raised on top; no ninth, and nothing else |
| `lifts` | The top comes off first by how it stands: untouched, half worked, right, cracked, and not at all; what is shown before each |
| `looks` | A rack nobody touches shows what became of its layer at its next look, and as soon as a block beside it changes |
| `heaps` | A heap begins on the ground, comes off by shears alone, is gone when empty, leaves string its own use, and falls without its ground |
| `held` | A key held down lays nothing back |
| `sneaks` | Sneaking with an empty main hand takes a half-worked piece off a heap without its shears, the off hand full; the key held on does not place it; what is finished stays |
| `machines` | Real hoppers above and below a rack; asking alone; what is taken in parts |
| `made` | A finished thing is made once: asked for many times, saved, lifted by hand and fallen; with a listener that fails, and with one that takes the block away |
| `regrows` | A layer that starts over gives all or nothing |
| `piles` | `Stacks.pile`: how much goes, and where none begins |
| `falls` | A rack taken away drops each layer as it stands |
| `shut` | Behind a touch guard no hand and no machine moves anything, no heap begins, and tall grass where one was refused is whole |
| `gone` | Without its files a rack takes nothing more and gives back what lies there with its work on it |
| `unloads` | A rack whose chunk was really unloaded has all of that time behind it, and what waits has the time it was watched, though nothing had marked the chunk |
| `restart-before`, `restart-after` | A rack saved by a stopped server goes on in the next one, the time since its last save included. No planted fault runs these two |

- `node tools/suite.js server --bare` runs the bare server.
- `node tools/headless-test.js run --bare` with the Heddle and Hand and Hearth jars, `--jvm-prop heddle.test=true` and `--commands suite/handandhearth/testing/world.json --then suite/handandhearth/testing/world-again.json` runs every row, the last on the same world started again.
- `node tools/suite.js world-faults --mod handandhearth` plants each fault in `testing/world-faults.json` and fails unless its row notices.

## Not Covered by a Server

A kill of the server in the middle of work: what was not written yet is as old as the last save, for the block and its chunk alike. Nor does any row have a real client: how a stack looks, sounds and swings is for eyes.
