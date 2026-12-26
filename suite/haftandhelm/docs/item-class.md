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

`dev.acemagex.haftandhelm.api.item.WearingItem` is a tool whose parts wear and which nothing uses up. For what is worn on a body there is `WearingArmor`: [Armour](armour.md). The mod registers no item of its own. A pack registers each one, under its own ID, and names it in a [tool file](data-files.md):

```js
event.createCustom('mypack:axe', function () {
  return new WearingItem(new Properties().component(DataComponents.TOOL, tool).attributes(attributes))
})
```

How fast a sound one mines and how hard it hits come from the game's own `minecraft:tool` and `minecraft:attribute_modifiers` components, as for any item. [Symptoms](data-files.md) change that: speed as the last word on the whole dig, so what an enchantment adds is slowed with it, and damage as a modifier `haftandhelm:wear` of the game's own, so a tooltip and other mods see it too. A second argument says how good the enchantments a table offers are (`new WearingItem(properties, 10)`: wood 15, iron 14, diamond 10, gold 22; 0 for none); left out, it is iron's 14. What it may be enchanted with is up to the game's item tags.

## Nothing uses it up

The game deletes a tool in `ItemStack.hurtAndBreak`, which first asks the item how much durability to take. `WearingItem` wears the parts and answers 0. The game only asks an item that has durability, so it carries 1000 points of it that nothing ever spends and no bar shows.

- Its damage always reads 0, whatever the stack's `minecraft:damage` says.
- A mod that sets the damage itself, past `hurtAndBreak`, wears the parts by that many points instead (`"on": "damage"`).
- Two of them do not combine in a grid or a grindstone, and no material mends it on an anvil. An anvil still passes the enchantments of a second one on, and uses that one up, as the game does with two unworn tools; the first keeps its own wear.
- In creative, or with `minecraft:unbreakable`, nothing wears.
- Unbreaking does nothing, because the game counts it only after the item has answered. A pack that does not want it offered leaves the items out of `#minecraft:enchantable/durability`. Mending finds nothing to mend.
- A loot table's `set_damage`, and gear a mob drops, set a share of the 1000 points: hundreds of `damage` points at once. With a `damage` cause such a tool comes nearly or wholly worn.
- A tool that digs as an axe (`axe_dig` in its tool file) puts a shield down as an axe does. A mod that asks whether the item is of the game's own axe class gets no.

## Where wear is kept

In the stack's component `haftandhelm:wear`, by the part's place: `{"edge": {"wear": 12.5, "lost": 0.04, "marks": {"ground": 1}}}`: its wear, the share of its metal ground away, and the marks of its [mends](mending.md). A new tool has none, and what cannot be read counts as new, so odd data never costs the tool. A stack keeps at most 64 places. It is saved and sent with the stack. A place the tool file no longer has is kept, so a file put back finds its wear again. Wear alone neither dips the hand nor starts the block being mined over.

## Commands

| Command | Level | Returns | What |
|---|---|---|---|
| `/haftandhelm list` | 0 | tool files | The parts, tools, pieces, builds, mends and causes loaded, and each refused file with its reason |
| `/haftandhelm held` | 0 | parts | Each part of the held tool or garment, its state, its wear, the metal it has lost and its marks, and the pieces it is made of |
| `/haftandhelm wear <part> <amount>` | 2 | 1 if it has that part | Wears that part of the held tool or garment; below 0 mends it |

## What other mods make of it

Read from their code on 2026-12-23. Of these only Create's Deployer has been run ([Testing](testing.md)).

| Mod | What it does with the item |
|---|---|
| Create, Deployer | Breaks and hits with it as a player would: no test of the tool's class, and each block or hit wears it |
| Create, item applied by hand or by a Deployer on a belt | Takes durability where an item has some, and one of the item where it has none. The hidden durability is what stops it being used up |
| Create, Schematicannon | Never takes one: it spends the durability only of what an entity in a schematic asks for, which in Create is super glue |
| Create, filters for "damaged" items | Never match |
| EMI | Lists repair recipes for every item with durability, which are false here. A pack hides them |
| Multiblocked2 and KubeJS recipes that take durability | `damage` wear, and the item stays |
| Knack | Its costs never find the tool too worn, and wear it |
| Harvest With Ease, Dynamic Trees | Call `hurtAndBreak`: `damage` wear |
| Inventory Essentials | Never swaps in a fresh one, because this one never runs out |
