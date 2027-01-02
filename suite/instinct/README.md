# Instinct

How a creature behaves, written as a file of states: what it knows, what it does, and when it changes its mind, with a reason in words for every change. The design is [the pack's state tree](../../knowledge/archive/proposals/state-tree.md).

**In the game** a creature whose type has a file in a data pack is driven by it: it senses, walks, faces, keeps a pace, is saved and loaded, and says why it did what it did ([docs/in-the-game.md](docs/in-the-game.md)). It strolls and hunts only in its area, runs in straight lines and shows clips and boxes. It leaps where a pack or another mod says how. It strikes, and it grabs and throws. A file that asks for what is not done there yet is refused ([the list](docs/not-built.md)).

**The mind itself** names no game class, and runs on the command line and in tests:

- **the engine** (`core.Mind`): states and nesting, conditions, tasks, moves that commit, `otherwise`, choice by score and by odds, seeded chance, limits in ticks; one change a tick, and a reason for each;
- **the checker** (`core.Checker`): refuses a wrong file before anything runs, each fault with its place and its cure: unknown names, types, units, states never reached or never left, moves with no way out, what way-finding needs answered;
- **the command line** (`node tools/instinct.js`): check, picture, play a story, play every story, random fights, replay a log, ask a log why, the shelf;
- **the log**: why each change happened and what was refused, in sentences, enough to play the run again;
- **stories**: tests of a creature in text. Two whole creatures, a hunter and a wisp, are its test creatures (`src/test/resources/creatures/`).

**Way-finding** (`way`) finds a way for a body of any size over a map of floors, caves too, and takes the body along it: walking, wading, swimming, dropping, climbing, leaping. In the game a creature goes by it whose body file says so, as two of the pack's do ([docs/way-finding-walk.md](docs/way-finding-walk.md)), or it flies ([docs/way-finding-air.md](docs/way-finding-air.md)).

It agrees with the trial it replaces (`prototypes/state-tree/`): every story's log is the trial's line for line, and the random run finds what the trial's found, draw for draw (`AgreementTest`; `node tools/instinct-compare.js` keeps the trial's in the test resources).

## Pages

| Page | For |
|---|---|
| [docs/writing-a-creature.md](docs/writing-a-creature.md) | **the guide**: everything an agent needs to write a creature, with a whole one |
| [docs/data-formats.md](docs/data-formats.md) | the body, declarations, groups, stories and the log |
| [docs/in-the-game.md](docs/in-the-game.md) | where files go in a data pack, what is done in the game so far, the commands, the cost |
| [docs/debug-view.md](docs/debug-view.md) | seeing in the game what a creature thinks, senses and means to do, now or up to 30 seconds ago (`/instinct show`, F7, F8) |
| [docs/tuning.md](docs/tuning.md) | turning a creature's numbers in the game while it lives, and saving them (F6, F4) |
| [docs/area.md](docs/area.md) | the land a creature guards: its shape and surface, its edge and floor |
| [docs/guardians.md](docs/guardians.md) | the land that nobody may change while its guardian lives (`/instinct guard`) |
| [docs/places.md](docs/places.md) | where a guardian appears by itself, and how the land there is judged |
| [docs/groups.md](docs/groups.md) | creatures that hunt together, and one that calls others in |
| [docs/engine.md](docs/engine.md) | how the mind runs: the tick's order, saving and reloading, its seams to a host, what each package may name |
| [docs/way-finding.md](docs/way-finding.md) | how a body finds and follows a way, what the game must hand over for it, the figures |
| [docs/way-finding-walk.md](docs/way-finding-walk.md) | how a creature goes by it: sets out on the best way so far, puts itself right, and what it can't do yet |
| [docs/way-finding-moves.md](docs/way-finding-moves.md) | how it leaps and climbs on that way, with an example: body file, tree and script |
| [docs/way-finding-water.md](docs/way-finding-water.md) | what it does with deep water: keeps out, goes along the bottom, or swims |
| [docs/way-finding-air.md](docs/way-finding-air.md) | how a creature flies |
| [docs/places-near-by.md](docs/places-near-by.md) | finding a place by a rule, or something the world hid, leading somebody there, and glowing |
| [docs/way-finding-cost.md](docs/way-finding-cost.md) | what it costs on the game's own blocks: a cube, a search, forty at once |
| [docs/not-built.md](docs/not-built.md) | what is planned and not there |
| [schemas/](schemas/) | the JSON Schemas of the five kinds of file (in the jar too, under `META-INF/instinct/schemas/`) |

## The command line

    node tools/instinct.js check <tree> [--declares <file>]...   everything wrong, each with its place and its cure; also of a <name>.group.json
    node tools/instinct.js picture <tree>                        the tree in plain words
    node tools/instinct.js play <story> [--log <file>]           a story, with what is expected when
    node tools/instinct.js stories <folder>                      every story in a folder
    node tools/instinct.js wild <tree> [runs] [ticks]            facts at random: what is never reached, going to and fro, trouble
    node tools/instinct.js replay <log>                          a log's facts again: does the same come out?
    node tools/instinct.js ask <log> <state> <tick>              why it did or did not go to that state at that tick
    node tools/instinct.js shelf                                 every kind of fact, task and aspect
    node tools/instinct.js way [lands] [folder] [--precision <p>]  the long trial of way-finding: figures over made-up lands and the pack's own (a minute)
    node tools/instinct.js chase [lands]                         what it costs to hunt one who runs, one and forty at once (half a minute)

It runs the built jar (`node tools/suite.js build` first), with Heddle's beside it for the names of Heddle's rules, and warns when the source is newer than the jar. A `*.declares.json` beside a tree is read with it. Exit 0 good, 1 refused or wrong, 2 used wrongly.

## Packages

What each package holds and what it may name: [How the mind works](docs/engine.md).

`ArchitectureTest` holds `core`, `tool` and `way` to the JDK (so the command line runs on the bare jar), `way` to itself besides, and every class to no other suite mod, but for Heddle's `api` in `world` and `client`.

## Tests and mutants

Plain JUnit, run by every build: `AgreementTest` (the trial's logs and random runs), `CheckerTest` (every fault of the trial's tests with its words, and 0.1.0's own), `MindTest` (the engine's rules, the dice, reload, death), `SourceTest` (facts read as they are asked for, ticks left out, a log begun in mid-life), `StoriesTest` (every story, replayed from its log, with controls), `WildTest` (random fights on both creatures: nothing stuck), `TroubleTest` (a host that throws or calls the mind from inside its own calls, files that change under a creature), `LineTest` (a straight way walked in thought), `FloorsTest`, `SearchTest` and `FollowerTest` (way-finding: the map, the search, the body on its way), `JourneyTest` (from the first look to the goal, with looks as slow as each test wants), `WayAgreementTest` (its results beside the trial's in JavaScript, and beside a flood over the blocks in caves), `GroupTest` (creatures that hunt together: the file, turns, parts, and 200 whole fights held to the rules), `ExprTest`, `SettingsTest` (the settings file's first start), `DocsTest` (the examples in `docs/`), `ArchitectureTest`.

    node tools/instinct-mutants.js --clean                  the plain tests alone, in seconds, without Gradle
    node tools/instinct-mutants.js [--only <name prefix>]   each mutant one planted fault that a named test class must catch;
                                                             --file Search.java picks those of a file
