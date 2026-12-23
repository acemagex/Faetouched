---
title: "Haft and Helm Data Files: Parts, Tools & Causes"
summary: "The JSON files that name a tool's parts, the states each passes through as it wears, and what wears it; with the mod's rule types."
kind: reference
status: active
updated: 2026-12-23
covers:
  - suite/haftandhelm/schemas/**
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/data/**
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/rule/**
depends_on:
  - suite/haftandhelm/docs/item-class.md
---

# Parts, tools and causes

A pack says in three kinds of file what its tools are made of and what wears them, in its own namespace (`mypack` below). They are read at every data load, `/reload` included, in this order: parts, tools, causes.

A file that cannot be used is refused whole, with one line in the log that names it and says why; the rest load. A refused part takes with it the tool files that name it. A cause that lists several tools goes on for those that were read, with a warning; it is refused only if none was. A key no such file has is refused, so a typo is caught at once. What only looks wrong (a cause about a part no tool has) is warned of and kept. `/haftandhelm list` shows what was read and what was refused.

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
    { "id": "dull", "name": "dull", "from": 160, "fault": true }
  ],
  "most": 240
}
```

| Key | What |
|---|---|
| `name` | The part's name |
| `states` | In order. The first begins `from` 0, each later one at a higher wear. `id` is what other files call it (1 to 32 of `a-z`, `0-9`, `_`). A state that is a `fault` is one a player should want mended: the tooltip colours it |
| `most` | Where wear stops. At least where the last state begins |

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
| `items` | One item ID or a list. An item belongs to one tool file: a second file that names it is refused. An item that is not of the mod's class ([The item class](item-class.md)) never wears, and is warned of |
| `parts` | Each part's place on the tool, 1 to 16 of them, and the part file it is of. The tooltip lists them in this order |
| `abilities` | NeoForge's item abilities it has, by name. `axe_strip`, `axe_scrape` and `axe_wax_off` work on a click as an axe's do. `sword_sweep` sweeps. A shovel's and a hoe's uses on a block are not built |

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
| `on` | `break_block`: it broke a block, but not one that breaks at a touch. `hit`: it hit a living thing. `use_on_block`: it changed a block it was used on. `damage`: anything else took durability, and the wear is for each point taken |
| `tools` | The tool files it is about, one ID or a list. Left out: every tool |
| `when` | A Heddle condition. Left out: always |
| `wear` | How much each place wears: a number or a Heddle quantity. Below 0 mends. A place the tool lacks is passed over |

A rule in `when` or `wear` is asked about the tool as it was before the event:

| It reads | `break_block`, `use_on_block` | `hit` | `damage` |
|---|---|---|---|
| Item | the tool | the tool | the tool |
| Block and position | the block as it was | where the target stands, no block | where the holder stands, no block |
| Entity | the holder | the target, even when it died of the hit | the holder |
| Actor | the holder, if a player | the same | the same |

A machine or a mod may take durability and name nobody. A `damage` rule then has the overworld and the tool, and nothing else.

## Rule types

They work in any rule Heddle reads, not only in a cause. Each answers on a client too.

| Type | Kind | Settings | Answers |
|---|---|---|---|
| `haftandhelm:block_is` | condition | `block`: an ID or a `#tag` | whether the block is that one |
| `haftandhelm:right_tool` | condition | none | whether the item is the right tool for the block, by its `minecraft:tool` component |
| `haftandhelm:part_state` | condition | `part`: a place on the tool; `at_least`: a state's `id` | whether that part is in that state or past it. This is how one fault leads to another |
| `haftandhelm:hardness` | quantity | none | how hard the block is: stone 1.5, obsidian 50; 0 for one that nothing breaks |

## On a client

The server sends the parts and tools it accepted through Heddle's sync when a player joins and after `/reload`. Causes stay on the server.
