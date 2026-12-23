# Instinct

How a creature behaves, written as a file of states: what it knows, what it does, and when it changes its mind, with a reason in words for every change. The design is [the pack's state tree](../../knowledge/archive/proposals/state-tree.md).

**In the game** a creature whose type has a file in a data pack is driven by it: it senses, walks, faces, keeps a pace, is saved and loaded, and says why it did what it did ([docs/in-the-game.md](docs/in-the-game.md)). It strolls and hunts only in its area, runs in straight lines and shows clips and boxes. It leaps where a pack or another mod says how. Blows are not done there yet: a file that asks for one is refused.

**The mind itself** names no game class, and runs on the command line and in tests:

- **the engine** (`core.Mind`): states and nesting, conditions, tasks, moves that commit, `otherwise`, choice by score and by odds, seeded chance, limits in ticks; one change a tick, and a reason for each;
- **the checker** (`core.Checker`): refuses a wrong file before anything runs, each fault with its place and its cure: unknown names, types, units, states never reached or never left, moves with no way out, what way-finding needs answered;
- **the command line** (`node tools/instinct.js`): check, picture, play a story, play every story, random fights, replay a log, ask a log why, the shelf;
- **the log**: why each change happened and what was refused, in sentences, enough to play the run again;
- **stories**: tests of a creature in text. Two whole creatures, a hunter and a wisp, are its test creatures (`src/test/resources/creatures/`).

It agrees with the trial it replaces (`prototypes/state-tree/`): every story's log is the trial's line for line, and the random run finds what the trial's found, draw for draw (`AgreementTest`; `node tools/instinct-compare.js` keeps the trial's in the test resources).

## Pages

| Page | For |
|---|---|
| [docs/writing-a-creature.md](docs/writing-a-creature.md) | **the guide**: everything an agent needs to write a creature, with a whole one |
| [docs/data-formats.md](docs/data-formats.md) | the body, declarations, stories and the log |
| [docs/in-the-game.md](docs/in-the-game.md) | where files go in a data pack, what is done in the game so far, the commands, the cost |
| [docs/engine.md](docs/engine.md) | how the mind runs: the tick's order, saving and reloading, its seams to a host, what each package may name |
| [schemas/](schemas/) | the JSON Schemas of the four kinds of file (in the jar too, under `META-INF/instinct/schemas/`) |

## The command line

    node tools/instinct.js check <tree> [--declares <file>]...   everything wrong, each with its place and its cure
    node tools/instinct.js picture <tree>                        the tree in plain words
    node tools/instinct.js play <story> [--log <file>]           a story, with what is expected when
    node tools/instinct.js stories <folder>                      every story in a folder
    node tools/instinct.js wild <tree> [runs] [ticks]            facts at random: what is never reached, going to and fro, trouble
    node tools/instinct.js replay <log>                          a log's facts again: does the same come out?
    node tools/instinct.js ask <log> <state> <tick>              why it did or did not go to that state at that tick
    node tools/instinct.js shelf                                 every kind of fact, task and aspect

It runs the built jar (`node tools/suite.js build` first), with Heddle's beside it for the names of Heddle's rules, and warns when the source is newer than the jar. A `*.declares.json` beside a tree is read with it. Exit 0 good, 1 refused or wrong, 2 used wrongly.

## Packages

| Package | What | Names |
|---|---|---|
| `dev.acemagex.instinct` | the mod's entry | NeoForge |
| `dev.acemagex.instinct.world` | the mind's host in the game: files, facts, tasks, aspects, saving, commands, the test rows | the game, NeoForge, Heddle's `api` |
| `dev.acemagex.instinct.api` | what a script or another mod may ask and tell | the game |
| `dev.acemagex.instinct.way` | a straight way walked in thought | the JDK alone |
| `dev.acemagex.instinct.core` | the language (`Expr`), the vocabulary (`Vocabulary`, the jar's `shelf.json`), the checker (`Checker`, `Interval`), the tree as checked (`Tree`), the engine (`Mind`) | the JDK alone |
| `dev.acemagex.instinct.core.json` | a JSON reader of its own: key order, keys written twice with their place, line and column | the JDK alone |
| `dev.acemagex.instinct.tool` | the command line, stories and their logs, the random run, the picture | `core`, the JDK |

`ArchitectureTest` holds `core` and `tool` to the JDK (so the command line runs on the bare jar) and every class to no other suite mod, but for Heddle's `api` in `world`.

## Tests and mutants

Plain JUnit, run by every build: `AgreementTest` (the trial's logs and random runs), `CheckerTest` (every fault of the trial's tests with its words, and 0.1.0's own), `MindTest` (the engine's rules, the dice, reload, death), `SourceTest` (facts read as they are asked for, ticks left out, a log begun in mid-life), `StoriesTest` (every story, replayed from its log, with controls), `WildTest` (random fights on both creatures: nothing stuck), `ExprTest`, `DocsTest` (the examples in `docs/`), `ArchitectureTest`.

    node tools/instinct-mutants.js --clean                  the plain tests alone, in seconds, without Gradle
    node tools/instinct-mutants.js [--only <name prefix>]   each mutant one planted fault that a named test class must catch
