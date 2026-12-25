---
title: "Haft and Helm: Putting Tools Together & Taking Them Apart"
summary: "Piece and build files, how a mending bench puts a tool together and knocks it apart, what stays with each piece, how a made tool looks, and what others can ask."
kind: reference
status: active
updated: 2026-12-24
covers:
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/make/**
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/client/PiecesItem.java
  - suite/haftandhelm/schemas/piece.schema.json
  - suite/haftandhelm/schemas/build.schema.json
depends_on:
  - suite/haftandhelm/docs/data-files.md
  - suite/haftandhelm/docs/mending.md
  - suite/haftandhelm/docs/traits.md
---

# Putting tools together

A tool, or a [garment](armour.md), may be put together from pieces: any items, each a real stack that stays in the tool and comes out of it again. Two kinds of file say what fits. They are read with the others ([Parts, tools, mends and causes](data-files.md)), after the tools, and refused by the same rules. `make/Making.java` holds what becomes of the stacks. It knows no block, player or click.

## A piece: `data/<namespace>/haftandhelm/piece/<path>.json`

What an item is to a tool. Any item will do, the game's own included.

<!-- schema: haft_piece -->
```json
{
  "format": 1,
  "items": "mypack:bronze_pick_head",
  "place": "head",
  "shape": "pick",
  "parts": { "edge": "mypack:bronze_edge" },
  "mining_speed": 1.2,
  "too_hard": "#minecraft:needs_diamond_tool",
  "attributes": { "minecraft:generic.attack_damage": 1 },
  "sound": "minecraft:block.anvil.hit"
}
```

| Key | What |
|---|---|
| `items` | An item, a `#tag` or a list. Two files may not name the same item: the second is refused. An ID counts before a tag |
| `place` | Where in a tool it goes. A tool has one piece at each place |
| `shape` | What build files ask for at that place |
| `parts` | The parts it brings, by their place on the tool, and the part file of each. They stand in the stead of the tool file's own. Of two pieces that bring the same one, the first in the build counts |
| `mining_speed` | How fast the tool digs with it, against its item's own speed; those of all its pieces multiply. Left out, 1 |
| `too_hard` | A `#tag` of blocks that give nothing to a tool with this piece |
| `attributes` | What it adds to the attributes of whoever holds the tool or wears the garment. Added to the item's own number where it has one, so the tooltip shows one |
| `against` | For a garment: the share (0 to 1) of a kind of damage it takes off after armour, by the damage type's ID or a `#tag`: `{ "minecraft:fall": 0.15 }` ([What happens to a blow](armour.md#what-happens-to-a-blow)) |
| `pricks` | For a garment: the damage it does to whoever strikes its wearer from close by, times the garment's `protection`. Those of several pieces and garments add up ([what happens to a blow](armour.md#what-happens-to-a-blow)) |
| `out_with` | What knocks it out: an item, a `#tag` or a list. Left out, nothing does, as with glue |
| `sound` | A sound as it goes in or comes out. Left out, a knock on wood |

What a piece gives by what is on its stack (a dye, how fine a cloth is) is in [trait files](traits.md).

A piece whose item is worn, named or enchanted keeps all that. One with a joint that brings a part can work loose: the joint's part file has the symptoms, and in its `flies`, `"piece": "head"` shows this tool's own head as it goes ([Symptoms](data-files.md#symptoms)).

## A build: `data/<namespace>/haftandhelm/build/<path>.json`

Which pieces together are which tool.

<!-- schema: haft_build -->
```json
{
  "format": 1,
  "of": { "head": "pick", "haft": ["short", "long"], "joint": ["wedge", "glue"] },
  "may_have": { "wrap": "cloth" },
  "makes": "mypack:pickaxe",
  "components": { "minecraft:rarity": "uncommon" }
}
```

| Key | What |
|---|---|
| `of` | The places it needs a piece at, and the shape or shapes that fit there. The piece at the first keeps the tool's name (below) |
| `may_have` | The same for places it can do without |
| `makes` | The item it is then: of the mod's class for tools or for [garments](armour.md), and named by a [tool file](data-files.md). The item decides its look, its abilities and what it may be enchanted with, so a pack that wants a long axe to be another weapon gives it another item and another build |
| `components` | Components the made tool has, another mod's too. They go when it is taken apart. Give none that a player can turn into something else: a fresh first piece brings them anew, so an enchantment given here is experience from a grindstone for each such piece |

Two builds that one set of pieces could both be are refused, the later by its ID, and so is one that makes an item a piece file names: a tool that was put together is no piece of another. A shape that no piece file has is warned of. Builds stay on the server.

## At the bench

The [mending bench](mending.md#at-a-mending-bench) does both, with no screen. Any order will do.

| Use it with | What happens |
|---|---|
| A piece, on a bare bench | It lies there. A line says what it can become |
| A piece that fits with what lies there | It goes in. As soon as the pieces are all a build needs, they are that tool. A piece from `may_have` goes on a finished tool the same way. A line says which tool it is, or which places still lack a piece and what fits there |
| What knocks a piece of the tool out | Every such piece goes to its owner's pack. What is left is still a tool, if that is a build, or loose pieces. Without room in the pack for all of them nothing happens |
| An empty hand | The tool, or the loose piece laid last |

Where a click could do several of these, the first in this order is done: the held piece goes in, it knocks a piece out, it is a stroke of a [mend](mending.md). Only the player whose pieces lie there adds to them, knocks them apart or takes them. Loose pieces are not mended. They are as safe on the bench as a tool is ([A tool is never lost](mending.md#a-tool-is-never-lost)).

The names of places in those lines are the words of the files (`joint`), or the translations `haftandhelm.place.<place>` where a pack has them. The items beside them come from the piece files that fit the build: `joint (Slimeball or Wedge)`. Of more than two it names the first.

## What stays with a piece

- **Wear, lost metal and marks** go with the piece that brings the part, into the tool and out of it. So a head keeps its dull edge on a new haft, and a new wedge is a tight one.
- **A part that the tool has too:** a wrap with a `finish` of its own covers the tool's. The tool's keeps its wear meanwhile, and has it again once the wrap is off.
- **All else** (the tool's name, its enchantments, the wear of parts that no piece brings) stays with the piece at the first place of `of`, and is the next tool's that this piece is in, at whatever place. Of two pieces that both bring such a rest, the one first in the build gives its own, and the other keeps its own for later. Its tooltip says so. The component is `haftandhelm:bore`.
- **A build's `components`** go as the tool comes apart, but one that was changed since (an enchantment added to the build's own, another name) is the player's: it stays as the rest does, whole. One that was taken off (in a grindstone, say) stays off, on every next tool of that piece too (`haftandhelm:off`). A tool keeps what its build gave it in `haftandhelm:given`, so a build file that says otherwise since holds from the next assembly on.
- **The stack itself:** a piece with a name of its own has it still when it comes out.

A made tool has the component `haftandhelm:made_of`, a list of `{"place": "head", "item": {"id": ..., "count": 1}}`, and a loot table or a command may give one: that is all it takes to make a tool that can be taken apart. It may give the build's `components` too. Any that it lacks come with its next assembly. A tool without it is whole, and nothing comes out of it. What the pieces do is read from their files each time, so a changed file changes the tools that are there already.

**A piece that the game cannot read** (its mod was taken out) stays in the tool as it was written. The tool works on without what that piece did, and is not taken apart until the piece can be read again. So does one written with a place that is no name (1 to 32 of `a-z`, `0-9` and `_`). A piece that no file names any more does nothing. It comes out when another is knocked out, as an item without wear, and the wear of the parts it brought stays with the rest of the tool.

## How a made tool looks

The tool's item model names the loader `haftandhelm:pieces`, and the places whose pieces are drawn, from the back to the front:

<!-- schema: none: an item model, the game's own format -->
```json
{
  "parent": "minecraft:item/handheld",
  "loader": { "id": "haftandhelm:pieces", "optional": true },
  "draws": ["haft", "wrap", "head", "joint"],
  "textures": { "layer0": "mypack:item/whole_pickaxe" }
}
```

Each piece has a look: a flat item model with the name of its piece file. The look of `data/mypack/haftandhelm/piece/bronze_head.json` is `assets/mypack/models/haftandhelm/piece/bronze_head.json`. Its picture is as large as the whole tool, clear all round, and shows the piece where it sits. So a new head needs one picture, whatever it is later put on.

- **Wear shows on the piece that bears it.** The game's own `overrides` in a look pick another model by `haftandhelm:state/<place>` and `haftandhelm:mark/<id>` ([marks](mending.md#what-stays)), here of that piece alone. That model may lay a mark over the piece with `haftandhelm:layers`.
- **A piece that has flown off** (a state whose `flies` names it) is not drawn until it is back.
- **All pieces are drawn as one flat item,** each pixel from the frontmost piece that is solid there, so none flickers through another.
- **The model's own `textures` and `overrides`** are for a tool that was never put together, one with a piece that has no look (the game's log names it once) or cannot be read, and a game without the mod.

A look is asked for once for each state of a tool, so an override by anything but wear and marks (a use, a time of day) stays as it was then. A piece looks the same on every tool. A place that `draws` leaves out is not drawn.

## For other mods

[Heddle](../../heddle/docs/stack-parts.md) answers what a tool is made of: `HeddleApi.parts().of(stack)` gives each piece by its place, as worn as it is. The stacks are copies. `/haftandhelm list` shows the piece and build files, and `/haftandhelm held` what the held tool is made of.
