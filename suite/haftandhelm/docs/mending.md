---
title: "Haft and Helm Mending: Hand, Bench & Marks"
summary: "Mending a part in the field and at a mending bench worked by hand: what is chosen, what it costs, what stays to be seen, and where the tool is kept."
kind: reference
status: active
updated: 2026-12-23
covers:
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/mend/**
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/api/block/**
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/client/**
depends_on:
  - suite/haftandhelm/docs/data-files.md
---

# Mending

A [mend file](data-files.md) says what mends which part, with what, and to which state. `mend/Mending.java` holds the rules: which mend fits a tool as it is, how strokes add up, and what is different afterwards. It knows no block, player or click, so another way to work a bench asks the same questions.

**Which mend, when several fit:** the part nearest its worst wins, then the order of the tool file, then the mend's ID.

## In the field

The tool in the main hand, what mends it in the other (or nothing, where the file names nothing), and use held for `takes` ticks. A garment is mended this way too, before the same click would [put it on](armour.md#putting-it-on-and-mending-it). Letting go early, or changing what mends it on the way, changes and costs nothing. A block that has its own use still gets the click first. A stroke is heard every 8 ticks, which is in the code and not in a file. A mend that needs nothing does not mind what the other hand holds.

## At a mending bench

`dev.acemagex.haftandhelm.api.block.MendingBenchBlock` is the block's class. A pack registers it under its own ID, with its item, model and drops, as it does [the tools](item-class.md):

```js
event.createCustom('mypack:mending_bench', function () {
  return new MendingBenchBlock(BlockProperties.of().strength(2))
})
```

It has no screen:

| Use it with | What happens |
|---|---|
| A tool of parts, on a bare bench | The tool lies on the bench, where it is seen |
| What a bench mend is done with | One stroke. After `takes` strokes the part is mended, and the cost is taken then |
| An empty hand | The tool comes back into that hand, for the player who laid it. Another is told whose it is |
| Anything else | A line that says to take it with an empty hand, or whose it is. The click is used up, so nothing is placed on the bench unless the player sneaks |

The same bench puts tools together from pieces and knocks them apart: [Putting tools together](making.md#at-the-bench).

A stroke for another mend than the one begun starts that one from its first stroke. A stroke that mends nothing on this tool, or with fewer than the mend uses, costs nothing, and says so. Another player may do the strokes while the owner is in the game. Hoppers and pipes do not reach the tool.

**Use held down** goes on with the strokes, and otherwise does one thing: a tool laid down is not taken up again, and a finished mend is not followed by the next, in the hand as at a bench. After a mend in the hand the other hand does nothing either: a block that mends is not placed. The key counts as let go once no use has come for 8 ticks, and as many more as the player's ping lasts.

**Machines** that click as a player does (a Deployer) lay nothing down and mend nothing by hand. A tool they laid would be in nobody's save, and they use an item to its end at once.

## What stays

- **Metal:** a mend that `grinds` takes that share for good. Each later state then begins that much sooner. No more goes than the part's `can_lose`.
- **Marks:** each mend with a `mark` adds one to the part. The tooltip names them: `Edge: keen, 4% ground away, a gold seam (3)`. A part keeps at most 16 kinds of mark, each counted up to 99.

A pack's item model may show both with the game's own `overrides`:

| Property | Value |
|---|---|
| `haftandhelm:state/<place>` | Which state the part there is in, counted from 0; -1 on a tool without that place. A loose [piece](making.md) answers for the parts it brings |
| `haftandhelm:mark/<id>` | How many of that mark the whole tool, or the loose piece, bears |

They exist once the server has sent its files, so a model with them shows its plain form until then.

**A model that lays a mark over the tool** needs the mod's own loader, or the mark flickers wherever it reaches the tool's edge:

<!-- schema: none: an item model, the game's own format -->
```json
{
  "parent": "minecraft:item/handheld",
  "loader": { "id": "haftandhelm:layers", "optional": true },
  "textures": {
    "layer0": "mypack:item/pick",
    "layer1": "mypack:item/pick_seam"
  }
}
```

The game draws each layer whole, so a mark lies in the tool's own plane. On the thin sides, which it cuts for each layer by itself, the two show through each other. With shaders on, a mark can vanish altogether, depending on the angle. The likely cause is in Iris 1.8.14-beta.1: it gives an entity's vertex 54 bytes, the game's sorting of see-through faces counts in fours, and so the layers come in any order. That was read in the code of both, not measured. `client/LayeredItem.java` draws the same flat item with each pixel in one layer only: the last that is solid there, and what is half clear above it. A solid mark then has nothing to share its place with, whatever the order, and an enchantment's glint lies on one face. Three things to keep in mind:

- **Draw marks solid.** A half-clear mark still shares its place with the tool, as in the game's own model.
- **Keep an animated picture's outline the same in every frame.** The thin sides are cut for all frames at once.
- **Use pictures whose sizes divide each other,** such as 16 and 32. With 16 and 24 a few holes show.

The `loader` line must stand in the model's own file: the game does not take it from a parent, and says nothing. `optional` lets the game draw its own flat item where the mod is missing or older than 0.2.1. Without it that model is a purple and black cube.

## A tool is never lost

**The bench only shows the tool.** The tool itself, or each loose piece, is in its owner's own save (the player attachment `haftandhelm:laid_tools`), beside the inventory, from the tick it leaves the hand to the tick it is back. The game saves a changed chunk within seconds and a player only every few minutes, so a tool that moved from the one file to the other could be in both after a crash, or in neither.

| What happens | Where the tool is |
|---|---|
| A crash or a logout, at any moment | Wherever the owner's file has it: in the pack, or lying there. The bench's picture is put right when the bench is used with the owner in the game, and a bench that forgot its tool shows it again by itself |
| The bench is broken or blown up | Back in the owner's pack within half a second, or once they are in the game with that place loaded. Nothing falls to the ground |
| The bench is moved by a machine | The same. The moved bench goes on showing it, until it is used with the owner in the game |
| The bench is gone, with no room in the pack | Still in the save, until there is room. Its owner is told every 5 seconds. Loose pieces come back one by one |
| The owner dies | Still lying there, still theirs. A last click that comes in after their death does nothing, and nothing is brought back until they live again |
| The bench is copied by a command or a schematic | One tool. The copy's picture goes when it is used with the owner in the game; until then nobody can use the copy, but it can be broken |

- **A tool that the game cannot write** (another mod's component gone wrong) is not taken: the bench says that it cannot be left there. Such a tool would be missing from the file.
- **A tool that the game cannot read back** (its mod was updated or taken out) stays in the owner's file as it is, with a line in the log, and lies on its bench again once it can be read. If its bench is gone, it comes back to the pack. Where the game can read the tool without the part that is wrong, it is had without it, as in a pack.
- **A head that flew off** is only something to see. The tool never leaves the hand. Its owner has the head back by walking into it, on the tool it left before another like it, or by a mend that needs no head. One that flew off a machine's tool is nobody's. It lies for at most 1200 ticks, which is in the code and not in a file.
- **A player removed for good** takes the tools with them, as they do their pack.
