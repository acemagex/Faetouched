---
title: "Effluvia Testing"
summary: "Effluvia's plain tests, its server rows under -Deffluvia.test=true and what each proves, the pack's test E1, and what only a person can judge."
kind: guide
status: active
updated: 2026-12-25
covers:
  - suite/effluvia/src/test/java/**
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/test/**
  - suite/effluvia/testing/**
  - tools/suite-rows.js
depends_on:
  - suite/effluvia/docs/architecture.md
  - suite/effluvia/docs/engine.md
---

# Effluvia Testing

## Plain Tests

`:effluvia:test` covers cell codes, the queue by chunk against a plain list in random order, which cloud faces are hidden (against the layer boxes themselves), the gas table's saved form, and the [engine](engine.md) against every recorded trace. The [data files](data-formats.md) have two tests: the pack's own files against the tables the traces were recorded with, and every fault a file can have. `GearTest` covers the collector's turn, a sensor's reading and what a look meets. `GradeTest` lets two gases pass and mix in a room with walls and holds amount times value to what it was at the start; `GradeTableTest` covers the saved form. `PagesTest` sends the pack's files the way a client gets them and makes every [EMI page](viewers.md) of them. The rig's test runs each of its chambers for the pack's gases with the real engine, shut and then opened: the rule on the sign fires, and of two gases the denser gets under the other. Two that react, settle or change by themselves need only not end upside down. `node tools/effluvia-mutants.js` breaks the code one line at a time and expects these tests to notice.

## Server Rows

`-Deffluvia.test=true` registers three test clouds, a collector with its filters, a block that throws, and `/effluvia test <row>`, and adds the test gases in the jar's folder `effluvia_test/`, some files of which are wrong on purpose. One command runs each part, on bare servers, and builds what it needs first:

| Command | Runs |
|---|---|
| `node tools/suite-rows.js effluvia` | Every row below (`testing/world.json`), then `reload` after a restart (`testing/world-again.json`) |
| the same `--with qualia` | The rows with Qualia in its stand-in's place (`values`, `save`) |
| the same `--with c2me` | The rows with C2ME beside them, which saves chunks on its own threads |
| the same `--list times.json` | `tablecost`, `ticktime` and `cost`: times for a person to read. Tell whoever plans the computer's runs first, since nothing else may run beside them |
| `node tools/suite.js world-faults --mod effluvia` | Every planted fault, one server each, and expects its own row to fail; `--only <name prefix>` runs some |
| `node tools/jobs.js github effluvia` | The rows and then the planted faults of a pushed branch, on GitHub's machines alone; no restart |
| `node tools/jobs.js run faults-effluvia` | The same here and, for the comparison, on GitHub's machines ([Where Jobs Run](../../../knowledge/guides/testing/where-jobs-run.md)) |

| Row | Shows |
|---|---|
| `cloud` | A cloud's answers: replaceable, no shape, light, pistons |
| `wakes` | What wakes the engine, and that its own writes do not |
| `liquid` | Water flows past a cloud, not into it |
| `blast` | An explosion clears a cloud |
| `cells` | Every cell code reads back as written, and leaves let gas through by the tag |
| `runs` | Gas placed by `/setblock` rises whole, comes to rest, and rises on whole when `/setblock` opens the roof |
| `hands` | A block placed or broken by a player wakes gas that it does not touch |
| `inside` | A pig in a cloud is poisoned, and hurt no more often than the gas says |
| `collector` | A layer a turn from a cloud and one from ice, which sides reach the tank and the filter, and both saved |
| `filter` | A blank filter takes on the gas in sight; a collector with it leaves another gas alone, draws its own, and drops it when broken |
| `mask` | A pig in the cloud of `inside` is not touched with the mask on, and is with it off |
| `lamp` | A lantern turns blue for a gas at the edge of what it sees, and back when the gas is a block farther |
| `sensor` | A furnace is lit while its gas is against it, and keeps the reading |
| `chain` | A blast clears a cloud and spares three that explode, and each goes off by itself |
| `keep` | A data load gives the level new rules and keeps the cell that waits |
| `medium` | Another mod hands gas in and reads it back through Heddle: whole layers only, and asking changes nothing |
| `values` | Gas put in through Heddle brings its [value](values.md), mixes, and takes it into a tank, which mixes and is saved to the fraction |
| `api` | A script's way in: gas goes in, is read and is taken by its id, and an unknown id is refused |
| `fan` | What another mod's fan calls: air, glass, leaves and a chunk that is not loaded are told apart; gas is moved into one cell alone, stays while it is held, and rises on when the hold runs out or is ended; gas with a value goes into a collector by its filter |
| `rig` | A chamber of the test rig keeps its gas asleep, reacts once opened, and is cleared; the next build takes it away; a rig that is gone is left alone |
| `throwing` | Gas is written beside a block that throws, also where some of it is taken first, and a listener throws at a vibration |
| `between` | A cell woken between two ticks is saved before the next, and looking at resting gas saves nothing |
| `blocks` | Reactions change real blocks: water to ice, a campfire goes out and keeps its facing, a cell becomes water or snow; the freezing is heard once |
| `ticks` | Wheat grows by a reaction; full-grown wheat and lava are left alone |
| `bleach` | Wool in the sphere turns white and wakes no cloud; an exception and a chest stay |
| `bursts` | One explosion breaks glass, the other does not |
| `conditions` | Sky, stained glass and the Nether are told apart, and water dries up there |
| `making` | A chunk still being made is blocked, and so is one beside it, and nothing waits for them |
| `data` | A reload reads the test files again, and each wrong one is left out for the right reasons; read as a client reads them, they say the same, and a gas with another mod's cloud is not shown |
| `cost <block>`, `tablecost` | Times only; they judge nothing |
| `ticktime <ticks> <command>` | Time only: all listeners of a server tick together, KubeJS's included, without gas and with what the command puts at 36 spots of a glass box. Compare the means: a gas rests every other tick, so the middle tick can be a quiet one. The quarters show how fast a cloud comes to rest. On the pack's server `testing/pack-times.json` times the live script's steam and a test gas in turn, three times each: `node tools/headless-test.js run --mods <the pack's mods folder> --extra-mod <effluvia jar> --jvm-prop effluvia.test=true --commands suite/effluvia/testing/pack-times.json` (`--mods` in a worktree, which has none). The two gases differ in pace and rules, so it compares sizes, not percent |
| `save`, `reload` | A queue changed after the last save comes back from an unloaded chunk, whose cloud, due meanwhile, moves at once; and through a restart. Both clouds keep their value |

A run with C2ME always fails two of the server's own checks: its client mixins ask for client classes on a server, and it lists its nested mods. `suite-rows.js` says so and judges the run by its rows.

`save` does not write a table while C2ME's worker is saving that chunk, so it is no proof of thread safety. The rules in [Architecture](architecture.md) are what keeps that safe.

**No row or trace shows** a crop in light under 9, a real thunderstorm, the cold and warm biomes. Nor does one show a player's client (the collector's screen, clicks as a client sends them, the line above the hotbar), a mask in a Curios slot, Jade's lines and EMI's pages on screen, or gas in the pack.

## The Test Rig

`/effluvia rig <section>` builds sealed glass chambers three blocks east of the caller, on whatever stands there. Each shows one thing and has a sign above it that says what to expect. **Its gas sleeps until its red block is broken** through the gap in the front, or until a random tick finds it.

| Section | Chambers |
|---|---|
| `solo` | Each gas alone: it rises or sinks, and may settle |
| `density` | Every two gases, the lighter below |
| `side` | Gases next to each other in density, side by side; two that go the same way lie on different levels, since gases pass each other only up and down |
| `permeable` | A rising and a sinking gas through leaves, fences, bars, chains and panes |
| `reactions` | Each reaction that does not explode |
| `blasts` | Those that do, far enough apart that none reaches the next |

- `rig gas <gas>` and `rig rule <reaction>` build only the chambers with that gas or of that reaction.
- A gas that the open sky changes has a stained glass roof, except where that change is what the chamber shows.
- One build fills at most 65,536 cells, all of them loaded; a bigger one is refused, with its size.
- A dimension holds one rig, and the next build takes the last away. One whose first corner is broken is left as it is, and the answer says where.
- A reaction whose partner is a tag needs a `rig` in [its file](data-formats.md#reaction). One that needs an ultrawarm dimension has no chamber. The answer names each that is left out.
- Only gases Effluvia runs are shown, so beside a script that runs its own clouds the rig is empty. The commands are `/effluvia`'s for the same reason: `/gas` belongs to that script.

## In the Pack

A cloud saved from the live KubeJS block loads unchanged when `EffluviaApi.cloud` registers the same id, so one startup flag can choose who registers the clouds.

`E1` compares two placeholder clouds, registered by `minecraft/kubejs/startup_scripts/faetouched_effluvia.js`, with the live steam and bog miasma clouds. It needs the jar and the gate file `minecraft/local/effluvia.json`, and says "skipped" without them. The folder `testing/gate/` puts that file on a test server alone, so nothing is left behind in the pack: `node tools/headless-test.js run --test-world E1 --overlay suite/effluvia/testing/gate --extra-mod <effluvia jar>`. A worktree has no jars of its own, so there add `--mods <the pack's mods folder>`.

**With the gate open Effluvia answers for Heddle's medium**, since a cloud block of its own exists. It runs no gas yet, so it refuses every emission, and the live script's engine is not asked: `H2` fails, and a machine that emits keeps its gas. Take a gate file placed in the pack away afterwards.

## Only a Person Can Judge

How clouds look, with and without shaders. With the jar and the gate file in place, put `/setblock ~ ~ ~ <cloud>[layers=3]` beside the same live cloud. The Java cloud draws no face between two equal cells, so a large cloud should look clearer inside than a live one.
