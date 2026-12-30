---
title: "Rote: Charm, Hearth and Golem"
summary: "How a piece is remembered and kept, what the hearth burns, what a golem does each second, where every item is at any moment, and the files to replace."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/rote/src/main/java/dev/acemagex/rote/golem/**
  - suite/rote/src/main/java/dev/acemagex/rote/hearth/**
  - suite/rote/src/main/java/dev/acemagex/rote/recording/**
  - suite/rote/src/main/java/dev/acemagex/rote/rules/**
  - suite/rote/src/main/java/dev/acemagex/rote/command/**
  - suite/rote/src/main/resources/**
depends_on:
  - suite/stint/docs/acts-and-replay.md
relates_to:
  - knowledge/gameplay/professions/golems.md
---

# Charm, Hearth and Golem

## Remembering a Piece

| Item | What it does |
|---|---|
| `rote:charm` | Worn (with Curios) or held in the other hand, it remembers the last piece its wearer finished alone. The next one takes its place |
| `rote:blank_recording` | Used by who wears the charm, it becomes the recording. The charm then forgets the piece, so one piece gives one recording |
| `rote:recording` | Names the piece, who made it, what it takes, how long and how well. It can be given away and not copied |

**The acts are a file of the server,** `<world>/data/rote/recordings/<id>.dat`; the items carry its ID and the few lines a tooltip shows (`rote:craft`). Files are written and read on a thread of their own. A piece the charm forgets takes its file with it. The file of a recording that is lost stays.

No packet carries a recording: what a client sends is the use of an item, like any other.

## The Hearth

`rote:hearth` takes what burns in a furnace: used with fuel it keeps a stack, and the first piece lights it. An empty hand puts it out or lights it again. It burns down only as golems draw on it, 20 ticks at a time, so an idle golem costs nothing.

## The Golem

`rote:golem_body`, set on a floor within 4 blocks of a burning hearth, wakes and looks where the player looked. It never walks. Its station is the block before its feet, or the one above that; its chest is behind it, else at its right, else at its left (anything with an item handler).

| Used with | What happens |
|---|---|
| A recording | It takes it, if it has none |
| An empty hand | It says how it fares, and tries again after failures |
| An empty hand, sneaking | It gives the recording back; a piece half done stays at the station |

**Each second while it is idle** it goes down this list and stops, saying so, at the first thing in the way: what it still holds goes into the chest; it has a recording, whose file can be read; the chest holds all of it; no unfinished piece lies at the station; its hearth burns. Then it takes exactly what the recording used and begins.

**While it works** it plays the recorded acts at their own ticks and swings its arm at each. When the hearth goes out it lets go of the piece and goes on at the next act once there is fuel. After three pieces in a row went wrong it waits for somebody.

## Where Every Item Is

The golem's stand-in draws from and is paid into its own inventory, which is the golem's hands and is saved with it. A step takes its parts as it begins, so parts for later steps are in the hands until then.

- **Out of the chest** in the same tick as the piece begins. If the station refuses, all goes back in that tick.
- **Done:** the piece goes from the hands into the chest; with no room it stays in the hands, and nothing new is begun.
- **Killed:** body, recording and hands drop. The piece lies at the station for anyone.
- **Unloaded or stopped:** the hands, the station and the recording are saved with the golem, the stint and how far it is played with Stint.
- **Somebody else goes on with the piece:** it is theirs, and what the golem still held goes back into the chest.

## Limits

- One station, which must stand there by itself: a carving begins with a workpiece laid down, which a golem does not do.
- A craft that needs a tool in the hand is refused by its step, and the golem says so.
- Parts are taken by their item alone. Two of the same item that differ in what they carry count as the same.
- A server that crashes may have saved the golem and the stint at different moments. A stop saves both.

## Commands

For operators: `/rote setup` (a place to try it) and `/rote look` (what the nearest golem says, holds and has played). `/rote test row <name>` exists only with the test switch.

## Files to Replace

All looks and sounds are placeholders. The golem's texture is made by a script; the others are the game's own.

| What | File, under `suite/rote/src/main/resources/assets/rote/` |
|---|---|
| Golem | `textures/entity/golem.png` (64 x 64, a player's layout), and a model of its own in place of `GolemRenderer` |
| Hearth | `models/block/hearth.json`, `models/block/hearth_lit.json` (mud bricks, coal block, magma) |
| Items | `models/item/charm.json` (echo shard), `blank_recording.json` (paper), `recording.json` (map), `golem_body.json` (armour stand) |
| Sounds | None of its own: setting the body down plays packed mud |
| Movement | The arm's vanilla swing at each act; no clips |
