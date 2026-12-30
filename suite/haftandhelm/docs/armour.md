---
title: "Haft and Helm Armour: Garments Whose Parts Wear & Protect"
summary: "WearingArmor: registering a garment, what happens to a blow step by step, what wears a garment, putting it on and mending it, and what is left out."
kind: reference
status: active
updated: 2026-12-24
covers:
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/api/item/WearingArmor.java
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/wear/Garments.java
depends_on:
  - suite/haftandhelm/docs/item-class.md
  - suite/haftandhelm/docs/data-files.md
relates_to:
  - suite/haftandhelm/docs/traits.md
---

# Armour

`dev.acemagex.haftandhelm.api.item.WearingArmor` is a garment whose parts wear and which nothing uses up. It has the same files as a tool ([Parts, tools, mends and causes](data-files.md)), is put together from [pieces](making.md) the same way, and is worn as the game's own armour is:

```js
event.createCustom('mypack:doublet', function () {
  return new WearingArmor(ArmorMaterials.LEATHER, ArmorType.CHESTPLATE, new Properties())
})
```

Its armour material gives how it looks on a body, how much armour and toughness a sound one has, the sound of putting it on and how good the enchantments a table offers are. Properties with `minecraft:attribute_modifiers` of their own replace the material's numbers. What it may be enchanted with is up to the game's item tags. [Nothing uses it up](item-class.md#nothing-uses-it-up), as with a tool.

## What happens to a blow

In this order, for a blow that got past a shield:

| Step | What |
|---|---|
| 1. Armour | The game's own sum, over the wearer's whole armour. Each garment's share of armour and toughness is its own number, with what its pieces and its parts' states add to those two as `attributes`, all times the `protection` of its parts: a plate over a packed lining protects less too. A tooltip and other mods see it so. What `attributes` add to anything else is not weakened |
| 2. A gap | Each part in a state with a `gap` draws its `chance`. If one does, the blow goes past this garment: its share of what armour took off is not taken off. The wearer's other garments still do their part |
| 3. What it is made of | Each piece's `against`, and that of its [traits](traits.md), takes its share off what is left, times the garment's `protection`. Several pieces, and several garments, each take their share of what the others leave. It holds for damage that goes past armour as well (a fall, frost), but never for what nothing stops (the void, `/kill`) |
| 4. The rest | The game's own effects and enchantments, on what is left |
| 5. Wear | Every garment of the class on the body wears by its `struck` causes, for each point the blow had before armour, whichever step stopped it. A part with a `rattle` is heard, and one that `slips` may. Damage that goes past armour wears none |
| 6. Pricks | Whoever struck from close by takes the `pricks` of all the garments' pieces and their traits, times each garment's `protection`, as thorns do. Close by is within six blocks, body to body. One who shot takes nothing, wherever they stand, and neither does one whose blow a shield stopped altogether. The rest is the rule of a guardian's spines: a prick, a potion and an explosion are answered by none |

A garment with a part that does not work (`"works": false`) stops nothing in steps 1 to 3 and pricks nobody, and nothing wears it until it is mended. Its Protection enchantments still count in step 4, and a helmet still takes its share of a falling anvil, which the game gives to whatever is on the head.

A blow a garment stops altogether still wears it. A creature that wears one is treated as a player is, except in creative or with `minecraft:unbreakable`, where nothing wears.

## A part of a garment

<!-- schema: haft_part -->
```json
{
  "format": 1,
  "name": "Mail",
  "states": [
    { "id": "whole", "name": "whole", "from": 0 },
    { "id": "torn", "name": "torn open", "from": 120, "fault": true,
      "symptoms": {
        "protection": 0.8,
        "gap": { "chance": 0.35, "sound": "minecraft:block.chain.break" },
        "attributes": { "minecraft:generic.movement_speed": -0.005 }
      } }
  ],
  "most": 150
}
```

## What wears it

| `on` | When |
|---|---|
| `struck` | Its wearer took a blow that armour has a say in. The wear is for each point of the blow. `by` narrows it to some kinds of damage |
| `worn` | A player wore it for a second. A creature's garments do not age. With this a garment gets damp in the rain and dries again, by a cause whose `wear` is below 0 |
| `damage` | A mod or a machine took durability from it. The durability the game itself takes from armour at a blow is not counted: `struck` stands for it |

<!-- schema: haft_cause -->
```json
{
  "format": 1,
  "on": "struck",
  "by": "#minecraft:is_projectile",
  "tools": "mypack:doublet",
  "when": { "type": "haftandhelm:part_state", "part": "lining", "at_least": "packed" },
  "wear": { "mail": 0.5 }
}
```

A rule there reads the garment, its wearer, and who struck ([what a rule reads](data-files.md#a-cause-datanamespacehaftandhelmcausepathjson)). So one part's wear can be another's trouble: here the mail tears sooner over a lining that has gone flat.

A line above the hotbar names the garment and the part as a fault begins, since a body has four: `Doublet, Mail: torn open`. Whatever begins in the same tick is in one line, up to four parts: `Doublet, Cloth: torn, Lining: packed; Cap, Lining: packed`.

## Putting it on and mending it

A right click does the first of these that fits:

1. **It mends,** where something in it wants mending by hand and the other hand holds what does ([In the field](mending.md#in-the-field)). A mend that needs nothing (a cord tied again) comes before putting it on, too. With too few of what mends it, a line says so and it is not put on.
2. **It is put on,** or changes places with what is worn there.

A machine that clicks as a player does puts nothing on. A garment on the body is mended by taking it off first. At a [bench](mending.md#at-a-mending-bench) it is laid down, worked at, put together and knocked apart as a tool is.

## What it does not do

- **Its wear does not show on the body.** The material's own look is all that is drawn there. In the hand, in a slot and on a bench it is drawn from its [pieces](making.md#how-a-made-tool-looks), marks and all.
- **A blow does not land on one garment.** Each one worn takes it in full, as in the game.
- **The tooltip does not list what `against` stops or what `pricks` does.** A trait's `name` can say it.
- **A mod that changes the durability armour loses at a blow** (NeoForge's `ArmorHurtEvent`) changes nothing here.
- **Horse and wolf armour, and an elytra,** are other classes in the game, and not built.
