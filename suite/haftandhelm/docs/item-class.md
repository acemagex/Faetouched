---
title: "Haft and Helm Item Class: Wear Without Durability"
summary: "WearingItem: how a pack registers it, why nothing uses it up, where its wear is kept, and what other mods make of it."
kind: reference
status: active
updated: 2026-12-23
covers:
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/api/**
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/wear/**
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/command/**
---

# The item class

`dev.acemagex.haftandhelm.api.item.WearingItem` is a tool whose parts wear and which nothing uses up. The mod registers no item of its own. A pack registers each one, under its own ID, and names it in a [tool file](data-files.md):

```js
event.createCustom('mypack:axe', function () {
  return new WearingItem(new Properties().component(DataComponents.TOOL, tool).attributes(attributes))
})
```

How fast it mines and how hard it hits come from the game's own `minecraft:tool` and `minecraft:attribute_modifiers` components, as for any item.

## Nothing uses it up

The game deletes a tool in `ItemStack.hurtAndBreak`, which first asks the item how much durability to take. `WearingItem` wears the parts and answers 0. The game only asks an item that has durability, so it carries 1000 points of it that nothing ever spends and no bar shows.

- Its damage always reads 0, whatever the stack's `minecraft:damage` says.
- A mod that sets the damage itself, past `hurtAndBreak`, wears the parts by that many points instead (`"on": "damage"`).
- Two of them do not combine in a grid or a grindstone, and no material mends it on an anvil. Enchanting is as for any tool.
- In creative, or with `minecraft:unbreakable`, nothing wears.
- Unbreaking does nothing, because the game counts it only after the item has answered. A pack that does not want it offered leaves the items out of `#minecraft:enchantable/durability`. Mending finds nothing to mend.

## Where wear is kept

In the stack's component `haftandhelm:wear`, by the part's place: `{"edge": {"wear": 12.5}}`. A new tool has none. It is saved and sent with the stack. A place the tool file no longer has is kept, so a file put back finds its wear again. Wear alone neither dips the hand nor starts the block being mined over.

## Commands

| Command | Level | Returns | What |
|---|---|---|---|
| `/haftandhelm list` | 0 | tool files | The parts, tools and causes loaded, and each refused file with its reason |
| `/haftandhelm held` | 0 | parts | Each part of the held tool, its state and its wear |
| `/haftandhelm wear <part> <amount>` | 2 | 1 if it has that part | Wears that part of the held tool; below 0 mends it |

## What other mods make of it

Read from their code on 2026-12-23. Of these only Create's Deployer has been run ([Testing](testing.md)).

| Mod | What it does with the item |
|---|---|
| Create, Deployer | Breaks and hits with it as a player would: no test of the tool's class, and each block or hit wears it |
| Create, item applied by hand or by a Deployer on a belt | Takes durability where an item has some, and one of the item where it has none. The hidden durability is what stops it being used up |
| Create, Schematicannon | Takes 1 point for a block it breaks: `damage` wear |
| Create, filters for "damaged" items | Never match |
| EMI | Lists repair recipes for every item with durability, which are false here. A pack hides them |
| Multiblocked2 and KubeJS recipes that take durability | `damage` wear, and the item stays |
| Knack | Its costs never find the tool too worn, and wear it |
| Harvest With Ease, Dynamic Trees | Call `hurtAndBreak`: `damage` wear |
| Inventory Essentials | Never swaps in a fresh one, because this one never runs out |
