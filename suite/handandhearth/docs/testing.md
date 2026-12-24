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

- `node tools/suite.js server --bare` runs the bare server.
- `node tools/headless-test.js run --bare` with the Heddle and Hand and Hearth jars, `--jvm-prop heddle.test=true` and `--commands suite/handandhearth/testing/world.json` runs every row.
- `node tools/suite.js world-faults --mod handandhearth` plants each fault in `testing/world-faults.json` and fails unless its row notices.

## Not Covered by a Server

A real chunk unload, a restart and a kill of the server in the middle of work: no block holds a station yet. They come with the first host. Nor does any row have a real client: what arrives there is Heddle's to send.
