---
title: "Anneal: Patterns"
summary: "Several things from one blank: a pattern at the anvil's foot, laid by hand or picked on a board, says which; the pattern key and its rules, art and sound files."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/anneal/src/main/java/dev/acemagex/anneal/station/AnvilEntity.java
  - suite/anneal/src/main/java/dev/acemagex/anneal/station/SmithsAnvilBlock.java
  - suite/anneal/src/main/java/dev/acemagex/anneal/client/Pale.java
  - suite/anneal/src/main/java/dev/acemagex/anneal/test/PatternRows.java
depends_on:
  - suite/heddle/docs/patterns.md
---

# Patterns

Several works may start from one blank. Then a **pattern** says which: an item that stands on the ground at the smith's anvil, leaning against it, for everyone to see. Any item can be one; a work names its own with the key [`pattern`](#the-pattern-key). A pattern is never used up.

**What stands at the anvil's foot is what counts, and only one can stand there.** Where a blank has one work, nobody is asked for a pattern.

## At the Anvil

| The smith | Then |
|---|---|
| Uses the anvil with a pattern in the main hand | It stands at the foot, on the side they stand on, and its name is said. One that stood there comes back to the hand or the pack; with no room, nothing changes and they are told |
| Sneaks and uses it with an empty main hand | They lift the piece. With no piece there, the pattern |
| Strikes with no pattern there, or one of another metal | Nothing: no blow, no crack, no visit. A line says to lay one |
| Strikes with the right one there | The blow lands. Each good one says what the piece becomes and how far it is |
| Breaks the anvil | The pattern falls, as the piece does |

- **A lump that is hammered clean first** asks for the pattern before its very first blow, since its smith is to go on while it is hot. Its own blows are the same under any.
- **The first good blow decides.** Until then another pattern can be laid, also between the lump's last blow and the next one. From then on the piece is what it is, on any anvil, in a chest and after a restart, and takes its own work's look and name. Before it, it has its blank's.
- **While one smith strikes,** the [visit](architecture.md#a-visit-to-the-anvil) keeps everyone else from swapping the pattern or taking it. Before the first blow, whoever laid the last one has it.
- A machine that clicks as a player does lays none and takes none.

## Picked on a Board (since 0.4.0)

A board within 3 blocks can hold the patterns instead ([Heddle's rules for it](../../heddle/docs/patterns.md); Hand and Hearth has one). A click on a pattern there picks it for the anvil, and a pale, see-through copy of it leans at the anvil's foot, on the side of whoever picked it.

- **The last act counts.** A pattern laid by hand before comes back to the hand or the pack as one is picked; with no room nothing changes and the player is told. One laid by hand ends the pick.
- **The copy is never an item.** Lifted, swapped or broken with the anvil it is just gone, and the pattern still hangs on its board.
- **It counts only while that pattern hangs there.** The anvil asks the board before a blow, before anything else at its foot, and as it loads. Taken down, or the board broken, the anvil has no pattern. A piece already begun goes on.
- **While one smith strikes** nobody else picks for this anvil, takes its pattern off the board or picks that one for another anvil.
- **An anvil set down elsewhere has forgotten it,** and so has one whose board was moved. Carried off and back to the same places, both go on as before.

The anvil saves the board's place and peg, and its own place, beside the copy. The copy is drawn without an enchantment's shine. An item that draws itself by code of its own, as a shield does, gets a wrong picture there: give a pattern a flat picture or a block's model.

**How a pattern is kept:** the anvil saves the item and its side (`AnvilEntity`, `pattern`). The piece saves nothing new. While it has no good blow and its blank has several works, it is open (`Definitions.open`), and the work it names, the first of them by ID, only stands in. The anvil writes the chosen one with the blow (`AnvilEntity.decide`). That is why works of one blank must be alike in all that can happen to an open piece.

## The `pattern` Key

<!-- schema: none: only the keys that differ, not a whole file -->
```json
{ "blank": "mypack:bar", "pattern": "mypack:knife_pattern", "look": "mypack:knife_blade", "result": { "item": "mypack:knife_blade" } }
```

These are the keys that differ from work to work; the rest are those of [every work](data-formats.md#a-work). Works that share a `blank`:

- each name a `pattern`, and no two the same one;
- have the same `metal`, and the same `limit` and `warn` in `burn` and in `crack`;
- have no [`plate`](plates.md).

A file that breaks one of these is refused, and the log says which. `blows`, `chill`, `forging`, `quench`, `finish` and what is left of a lost piece may differ. A `pattern` on the only work of its blank does nothing until a second work comes.

The shipped blade's is `anneal:blade_pattern`. Its blank, `anneal:blade_blank`, is called "Iron Blank", because a pack adds more works to it.

## Art and Sound Files

Under `suite/anneal/src/main/resources/assets/anneal/`.

| File | Stands in now |
|---|---|
| `models/item/blade_pattern.json` | The wooden sword's picture. At the anvil the same model is drawn, a little over half a block high; its outline has to be told from others three blocks away |
| `sounds/pattern.ogg` | The game's `minecraft:block.wood.place`: heard as one is laid or taken. Name the file in `sounds.json` in its place |
