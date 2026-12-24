---
title: "Haft and Helm Data Files: Parts, Tools, Mends & Causes"
summary: "The JSON files that name the parts of a tool or garment, their states and symptoms, what mends and what wears them; with the mod's rule types."
kind: reference
status: active
updated: 2026-12-24
covers:
  - suite/haftandhelm/schemas/**
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/data/**
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/rule/**
depends_on:
  - suite/haftandhelm/docs/item-class.md
---

# Parts, tools, mends and causes

A pack says in four kinds of file which parts its tools and garments have, what wears them and what mends them, in its own namespace (`mypack` below). Two more, for tools put together from pieces, are in [Putting tools together](making.md), and one for what is on such a piece in [Traits](traits.md). Where these pages say tool, a [garment](armour.md) is meant too, unless they say otherwise. All are read at every data load, `/reload` included, in this order: parts, tools, pieces, traits, builds, mends, causes.

A file that cannot be used is refused whole, with one line in the log that names it and says why; the rest load. A refused part takes with it the tool and piece files that name it. A cause that lists several tools, or a mend that lists several parts, goes on for those that were read, with a warning; it is refused only if none was. A key no such file has is refused, so a typo is caught at once. What only looks wrong (a cause about a part no tool has) is warned of and kept. `/haftandhelm list` shows what was read and what was refused.

Every file carries `"format": 1`. Names a player reads are translation keys, or the words themselves where no translation has them. Schemas for editors: `suite/haftandhelm/schemas/`.

## A part: `data/<namespace>/haftandhelm/part/<path>.json`

<!-- schema: haft_part -->
```json
{
  "format": 1,
  "name": "Edge",
  "states": [
    { "id": "keen", "name": "keen", "from": 0 },
    { "id": "worn", "name": "worn", "from": 60 },
    { "id": "dull", "name": "dull", "from": 160, "fault": true, "symptoms": { "mining_speed": 0.6, "damage": 0.75 } }
  ],
  "most": 240,
  "can_lose": 0.3
}
```

| Key | What |
|---|---|
| `name` | The part's name |
| `states` | In order. The first begins `from` 0, each later one at a higher wear. `id` is what other files call it (1 to 32 of `a-z`, `0-9`, `_`). A state that is a `fault` is one a player should want mended: the tooltip colours it, and a line above the hotbar says so as it begins. `symptoms`: below |
| `most` | Where wear stops. At least where the last state begins |
| `can_lose` | The largest share of its metal that mending may grind away, 0 to 0.9; left out, 0.5. A part that has lost a tenth is in each later state a tenth sooner, and stops a tenth sooner |

### Symptoms

What a part does to its tool while it is in a state. A state without them does nothing. A head that works loose and then flies off:

<!-- schema: haft_part -->
```json
{
  "format": 1,
  "name": "Head",
  "states": [
    { "id": "tight", "name": "tight", "from": 0 },
    { "id": "loose", "name": "loose", "from": 90, "fault": true,
      "symptoms": { "rattle": "minecraft:block.chain.step", "slips": { "chance": 0.02, "to": "off" } } },
    { "id": "off", "name": "off", "from": 150, "fault": true,
      "symptoms": { "works": false, "flies": { "shows": "mypack:pick_head", "back_to": "loose" } } }
  ],
  "most": 150
}
```

| Key | What |
|---|---|
| `mining_speed`, `damage` | How fast it mines and how hard it hits, against a sound tool's 1. The numbers of all its parts multiply. Speed counts for the whole dig, enchantments and all, and is never less than an empty hand's |
| `protection` | How well a garment protects, against a sound one's 1, 0 to 10. The numbers of all its parts multiply ([What happens to a blow](armour.md#what-happens-to-a-blow)) |
| `gap` | The `chance` (0 to 1) that a blow finds a way past the garment, and a `sound` as one does |
| `attributes` | What it adds to the attributes of whoever holds the tool or wears the garment, by the attribute's ID. Added to the item's own number where it has one |
| `works` | `false`: it digs and hits as an empty hand (its swing keeps its own speed, and a hit what enchantments add), has no abilities, and nothing wears it until it is mended. A garment gives no armour, and what it is made of stops nothing ([What happens to a blow](armour.md#what-happens-to-a-blow)) |
| `rattle` | A sound at each block, hit and use, and at each blow on a garment |
| `slips` | At each of the same, the `chance` (0 to 1) that it goes at once `to` a later state |
| `flies` | As the state begins, the item it `shows` is seen to fly off, or of a tool put together from pieces the one at the place that `piece` names. The part goes `back_to` an earlier state when its owner walks into it. The tool stays in the hand, and what flies holds nothing, so nothing is lost with it. It lies for a minute |
| `sound` | A sound as the state begins |

Damage that a machine or a mod takes (`"on": "damage"`), and time (`"on": "worn"`), neither rattle a part nor make it slip.

## A tool: `data/<namespace>/haftandhelm/tool/<path>.json`

<!-- schema: haft_tool -->
```json
{
  "format": 1,
  "items": ["mypack:axe"],
  "parts": { "edge": "mypack:edge", "haft": "mypack:haft" },
  "abilities": ["axe_dig", "axe_strip", "axe_scrape", "axe_wax_off"]
}
```

| Key | What |
|---|---|
| `items` | One item ID or a list. An item belongs to one tool file: a second file that names it is refused. An item of neither of the mod's classes ([tools](item-class.md), [garments](armour.md)) never wears, and is warned of |
| `parts` | Each part's place on the tool, 1 to 16 of them, and the part file it is of. The tooltip lists them in this order. The [pieces](making.md) of a made tool may bring others |
| `abilities` | NeoForge's item abilities it has, by name. `axe_strip`, `axe_scrape` and `axe_wax_off` work on a click as an axe's do. `sword_sweep` sweeps. A shovel's and a hoe's uses on a block are not built |

## A mend: `data/<namespace>/haftandhelm/mend/<path>.json`

One way to mend a part. How each is done, and which is chosen when several fit: [Mending](mending.md).

<!-- schema: haft_mend -->
```json
{
  "format": 1,
  "name": "Regrinding",
  "where": "bench",
  "parts": "mypack:edge",
  "with": "mypack:grindstone_wheel",
  "to": "keen",
  "takes": 6,
  "grinds": 0.04,
  "mark": { "id": "ground", "name": "ground down" },
  "sound": "minecraft:block.grindstone.use"
}
```

| Key | What |
|---|---|
| `name` | What a player reads at each stroke |
| `where` | `hand`: use held, the tool or garment in the main hand. `bench`: on a mending bench, stroke by stroke |
| `parts` | The part files it mends, one ID or a list. Each has the states `to` and `at_least` |
| `with` | What it is done with: an item, a `#tag` or a list. Left out, only in the hand: nothing at all |
| `to` | The state it brings the part back to the beginning of |
| `at_least` | The part must be in this state or past it. Left out: anything worse than the beginning of `to` |
| `takes` | In the hand, ticks (20 a second). At a bench, strokes. 1 to 1200 |
| `uses`, `dulls` | How many of `with` it uses up, and how much durability it takes from it, once it is done. Left out: none |
| `grinds` | The share of the part's metal it costs for good, up to the part's `can_lose`. Left out: none |
| `mark` | What stays to be seen of it: its `id` for models, and its `name` in the tooltip. Mends may share one |
| `sound` | A sound at each stroke |

## A cause: `data/<namespace>/haftandhelm/cause/<path>.json`

Every cause that fits an event counts, and their wear adds up.

<!-- schema: haft_cause -->
```json
{
  "format": 1,
  "on": "break_block",
  "tools": "mypack:axe",
  "when": { "type": "haftandhelm:part_state", "part": "edge", "at_least": "dull" },
  "wear": { "haft": 0.5 }
}
```

| Key | What |
|---|---|
| `on` | `break_block`: it broke a block, but not one that breaks at a touch. `hit`: it hit a living thing. `use_on_block`: it changed a block it was used on. `damage`: anything else took durability, and the wear is for each point taken. For a garment: `struck`, a blow, for each point of it before armour, and `worn`, a second on a player's body ([What wears it](armour.md#what-wears-it)) |
| `tools` | The tool files it is about, one ID or a list. Left out: every tool. A cause that can never happen to a tool it names is warned of |
| `by` | Only with `struck`: the kinds of damage it is about, a damage type's ID, a `#tag` or a list. Left out: every blow |
| `when` | A Heddle condition. Left out: always |
| `wear` | How much each place wears: a number or a Heddle quantity. Below 0 mends. A place the tool lacks is passed over |

A rule in `when` or `wear` is asked about the tool as it was before the event:

| It reads | `break_block`, `use_on_block` | `hit` | `damage`, `struck`, `worn` |
|---|---|---|---|
| Item | the tool | the tool | the tool or garment |
| Block and position | the block as it was | where the target stands, no block | where the holder or wearer stands, no block |
| Entity | the holder | the target, even when it died of the hit | the holder or wearer |
| Actor | the holder, if a player | the same | the same |

Under a name, with Heddle's `"subject"`, it reads more:

- **Each piece of a tool that was put together,** by its place: `{ "type": "item_is", "item": "#minecraft:wool", "subject": "lining" }`. Without a piece there a condition says no.
- **Who struck,** in a `struck` rule: `attacking_entity`, and `direct_attacking_entity` for the arrow or whatever else touched the wearer, as the game's own predicates call them. They are missing where nobody did.

A machine or a mod may take durability and name nobody. A `damage` rule then has the overworld, the tool and its pieces, and nothing else.

## Rule types

They work in any rule Heddle reads, not only in a cause. Each answers on a client too.

| Type | Kind | Settings | Answers |
|---|---|---|---|
| `haftandhelm:block_is` | condition | `block`: an ID or a `#tag` | whether the block is that one |
| `haftandhelm:right_tool` | condition | none | whether the item is the right tool for the block, by its `minecraft:tool` component |
| `haftandhelm:part_state` | condition | `part`: a place on the tool; `at_least`: a state's `id` | whether that part is in that state or past it. This is how one fault leads to another |
| `haftandhelm:wet` | condition | none | whether whoever the rule is about is wet, as the game has it: in water, or where rain falls on them. Under a roof, in a desert and in snow it is dry in any weather |
| `haftandhelm:hardness` | quantity | none | how hard the block is: stone 1.5, obsidian 50; 0 for one that nothing breaks |

## On a client

The server sends the parts, tools, pieces, traits and mends it accepted through Heddle's sync when a player joins and after `/reload`. Builds and causes stay on the server. After a `/reload` everybody's attributes are counted anew by the changed files, for what they hold and wear at the time.
