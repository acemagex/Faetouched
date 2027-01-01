---
title: "Stint's Golems and Their Switch"
summary: "A part of Stint that ships switched off: the charm, recordings, the hearth, what a golem does each second, where every item is, and the files to replace."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/stint/src/main/java/dev/acemagex/stint/golem/**
  - suite/stint/src/main/java/dev/acemagex/stint/client/golem/**
  - suite/stint/testing/golems.json
depends_on:
  - suite/stint/docs/acts-and-replay.md
relates_to:
  - knowledge/gameplay/professions/golems.md
---

# Stint's Golems and Their Switch

A player finishes a piece while wearing a charm, and a golem makes that piece again at the same station ([the design](../../../knowledge/gameplay/professions/golems.md)). It stands on Stint's own `api` alone and needs no other mod; with Curios the charm can be worn.

## The Switch

`golems.enabled` in `config/stint-server.toml`, **off as shipped**. `/stint golem on` and `off` set it in a running world. The server decides and tells each client as it joins.

| Switched off | What happens |
|---|---|
| In play | The things are in no creative tab, and Stint ships no recipe for them. The charm remembers nothing, a blank stays blank, a body can't be woken, a hearth takes no fuel |
| What a world already holds | Stands still as in land that is not loaded: a hearth doesn't burn down, a golem lets go of its piece and keeps what it holds. Items stay as they are. Switched on again, all goes on |
| Cost | Nothing listens to a stint, and nothing ticks but golems and lit hearths that a world already holds, which ask for the switch and stop |
| Always there | The registered names (block, items, creature, two data components). Server and client must know the same ones, and a world would lose its things without them |

Who is in the world while it is switched on finds the things in the creative menu after joining again.

## Remembering a Piece

| Item | What it does |
|---|---|
| `stint:golem_charm` | Worn or held in the other hand, it remembers the last ten pieces its wearer finished alone. The newest is chosen; used in the hand it turns to the next, sneaking to the one before. Its tooltip lists them |
| `stint:blank_recording` | Used by who wears the charm, it becomes a recording of the chosen piece, which the charm keeps. Used beside a recording in the other hand, it becomes a copy of that |
| `stint:recording` | Names the piece, who made it, what it takes and how well it was made. Copies are free, like a book's |

**The acts are a file of the server,** `<world>/data/stint/recordings/<id>.dat`; items and golems carry its ID and the few lines a tooltip shows. Files are written and read on a thread of their own. A piece that falls out of the ten takes its file with it, unless a recording was made of it. The file of a recording that is lost stays.

No packet carries a recording: what a client sends is the use of an item, like any other.

## The Hearth

`stint:golem_hearth` takes what burns in a furnace: used with fuel it keeps a stack, and the first piece lights it. An empty hand puts it out or lights it again. **It burns as long as it is lit,** whether a golem works or not, and only where its land is loaded and ticks.

## The Golem

`stint:golem_body`, set on a floor within 4 blocks of a burning hearth, wakes and looks where the player looked. It never walks. Its station is the block before its feet, or the one above that; its chest is behind it, else at its right, else at its left (anything with an item handler).

| Used with | What happens |
|---|---|
| A recording | It learns that piece, in place of the one it knew. The recording stays in the hand |
| An empty hand | It tries again after failures |
| An empty hand, sneaking | It forgets its work; a piece half done stays at the station |

It nods when it has understood, and says nothing.

**Each second while it is idle** it goes down this list and stops at the first thing in the way: its hearth burns; what it still holds goes into the chest; it knows a piece, whose file can be read; the chest holds all of it; no unfinished piece lies at the station. Then it takes exactly what the recording used and begins.

**While it works** it plays the recorded acts [at the pace of their kind of work](acts-and-replay.md#its-pace-0320), not at its teacher's, and swings its arm at each. Where time decides it waits for [the right moment](acts-and-replay.md#the-right-moment-0320), and stops when that has passed. When the hearth goes out it lets go of the piece, and goes on at the next act once the hearth burns. After three pieces in a row went wrong it waits for somebody.

## How It Stands

**A golem has no words: its body shows what is in the way** (the author, 2026-12-30). There is one stance for each thing that somebody can do about it (`golem/Fares`), set by code in `GolemModel` until it has clips of its own.

| Stance | It means | So |
|---|---|---|
| At its station, the arm moving at each act | It works | |
| Bent over, arms hanging, eyes dark | No fire, or golems are switched off | Light the hearth |
| Turned to whoever is near, one hand held out | It knows no piece, or its recording can't be read | Show it a recording |
| Bent over the chest, looking in; the missing thing hangs faintly above it, turned to whoever looks | Something is missing from the chest | Put it in |
| Before the chest, what it made on both hands | No room in the chest | Make room |
| Arms spread, looking about | No chest behind or beside it | Set one there |
| Arms crossed before its station | Somebody's unfinished piece lies there | Finish it |
| A hand at its head | Nothing to work at, or the work goes wrong | Look at the station, then use an empty hand on it |

A client is sent the stance, the item shown and the chest's side. **The words never leave the server** but by `/stint golem look`, so Jade and its like have none to show; they give its name, as of any creature.

**A station says no words for a golem's taps,** only for a player's ([how it knows](acts-and-replay.md#what-others-are-told)). Its sounds are heard for both.

## Where Every Item Is

The golem's stand-in draws from and is paid into its own inventory, which is the golem's hands and is saved with it. A step takes its parts as it begins, so parts for later steps are in the hands until then.

- **Out of the chest** in the same tick as the piece begins. If the station refuses, all goes back in that tick.
- **Done:** the piece goes from the hands into the chest; with no room it stays in the hands, and nothing new is begun.
- **Killed:** body and hands drop. The piece lies at the station for anyone.
- **Unloaded or stopped:** the hands, the station and what it learnt are saved with the golem, the stint and how far it is played with Stint.
- **Somebody else goes on with the piece:** it is theirs, and what the golem still held goes back into the chest.

## Limits

- One station, which must stand there by itself: a carving begins with a workpiece laid down, which a golem does not do.
- A craft that needs a tool in the hand is refused by its step: the golem stands with a hand at its head.
- Parts are taken by their item alone. Two of the same item that differ in what they carry count as the same.
- A server that crashes may have saved the golem and the stint at different moments. A stop saves both.

## Commands and Tests

For operators: `/stint golem on|off`, `/stint golem setup` (a place to try it) and `/stint golem look` (in words why the nearest golem stands still or waits, what it holds and how far it has played). `/stint golem test row <name>` exists only with the test switch.

`testing/golems.json` holds ten rows on a bare server, at a table of two traced lines whose second line needs a part of its own, so that something is still in the golem's hands half-way: `charm`, `works`, `full`, `cold`, `taken-over`, `goes-on`, `killed`, `stale` (a changed craft or a lost file), `off` and `moment` (work with a pace of its own and a teacher who dawdled; then work that is not ready, and work that is past it). In most of them the parts and pieces in chest, stint, hands and on the ground are counted at the end of every tick. Faults are planted where items or files could be lost or doubled, fuel not paid, the switch passed over, the teacher's times read, the moment not asked for, or the body show nothing. The rows run with Heddle's test switch, under which any stand-in counts as a player, so they don't show that a machine is refused: Heddle's own rows do.

In a client, `node prototypes/truly-tiny/run.js --golem` makes a sheaf at Nock's fletching table tap by tap, wakes a golem, brings it into every stance and takes pictures ([how to start it](../../../prototypes/truly-tiny/README.md)).

## Files to Replace

All looks and sounds are placeholders. The golem's texture is made by a script; the others are the game's own.

| What | File, under `suite/stint/src/main/resources/assets/stint/` |
|---|---|
| Golem | `textures/entity/golem.png` and `golem_cold.png`, the same with dark eyes (64 x 64, a player's layout), and a model of its own in place of `GolemModel` |
| Hearth | `models/block/golem_hearth.json`, `models/block/golem_hearth_lit.json` (mud bricks, coal block, magma) |
| Items | `models/item/golem_charm.json` (echo shard), `blank_recording.json` (paper), `recording.json` (map), `golem_body.json` (armour stand) |
| Sounds | None of its own: setting the body down plays packed mud |
| Movement | The arm's vanilla swing at each act, and the eight stances above, set by code; no clips |
