---
title: "Anneal Data Formats: Metals, Fires & Works"
summary: "The JSON files that say how a metal cools and glows, how hot a hearth burns, and what a piece needs, can bear and becomes; how to add one of each."
kind: reference
status: active
updated: 2026-12-22
covers:
  - suite/anneal/schemas/**
  - suite/anneal/src/main/java/dev/acemagex/anneal/data/**
  - suite/anneal/src/main/resources/data/anneal/anneal/**
---

# Anneal's Data Files

| Kind | Path | Says |
|---|---|---|
| Metal | `data/<namespace>/anneal/metal/<path>.json` | How a metal cools, and its colours |
| Fire | `data/<namespace>/anneal/fire/<path>.json` | How hot one hearth burns, and its bellows |
| Work | `data/<namespace>/anneal/work/<path>.json` | One thing to forge |

They load with the server's data packs and again at `/reload`, and Heddle sends them to every client. The log then says how many loaded and how many were refused. A file that is wrong is left out alone, with one line that names it and why, for example `Anneal: work file mypack:knife refused: metal: no metal file mypack:tin has loaded`. A key that is not in these tables is refused. Write IDs with their namespace.

Degrees are the mod's own scale. Times are in ticks, 20 a second. The schemas are in `schemas/`.

**Conditions.** Any file, and a work's `finish` by itself, may carry NeoForge's `neoforge:conditions`. When one does not hold, that file or that `finish` is passed over in silence.

## A Metal

<!-- schema: anneal_metal -->
```json
{
  "format": 1,
  "air": { "degrees": 20, "slow": 600 },
  "blend": 20,
  "bands": [
    { "name": "black", "from": 0, "colour": "#8A8A8A" },
    { "name": "dark_red", "from": 600, "colour": "#8E2A1E", "glow": 0.35 },
    { "name": "yellow", "from": 1000, "colour": "#FFD84A", "glow": 0.95, "works": true },
    { "name": "white", "from": 1150, "colour": "#FFFFF0", "glow": 1, "works": true, "burns": true }
  ]
}
```

| Key | Meaning | Allowed |
|---|---|---|
| `air.degrees` | What it cools to | Default 20 |
| `air.slow` | The ticks in which it loses about two thirds of its heat above the air | 1 to 72000; required |
| `blend` | Degrees on each side of an edge over which one colour turns into the next, for the drawing only | 0 to 500; default 20; must fit inside every band |
| `bands` | The colours, coldest first | 2 to 16; required |
| `name` | Its text is the translation key `anneal.band.<name>`, or the name itself | Small letters, digits, `_` |
| `from` | The degrees it starts at. The first band also holds everything below it | Rising from band to band |
| `colour` or `color` | What the piece is tinted with | `#RRGGBB`; one of the two |
| `glow` | How much light of its own it is drawn with | 0 to 1; default 0 |
| `works` | A blow here shapes the metal; elsewhere it leaves a crack, colder or hotter | Default false |
| `burns` | The metal burns here. Every band above must burn too | Default false |

At least one band works, and the band of the air's own temperature neither works nor burns.

**To add one:** write the file, name it in a work's `metal`, and give each new band name a line in a resource pack's language file.

## A Fire

<!-- schema: anneal_fire -->
```json
{ "format": 1, "steady": 980, "soak": 100, "pull": 60, "most": 300, "fade": 120, "stroke": 12 }
```

| Key | Meaning | Allowed |
|---|---|---|
| `steady` | The degrees the fire stands at by itself. It never heats a metal to burning by itself, whatever this says | 0 to 10000; required |
| `soak` | The ticks in which a piece closes about two thirds of the gap to the fire | 1 to 72000; required |
| `pull` | The degrees one pull of the bellows adds | 0 to 5000; required |
| `most` | The most the pulls can add together | 0 to 5000; required |
| `fade` | The ticks in which about two thirds of what the pulls added is gone | 1 to 72000; required |
| `stroke` | The ticks one pull takes; another before that does nothing | 0 to 1200; default 12 |

The file's ID is the hearth block's ID, so the shipped hearth reads `anneal:forge_hearth`. **To change it,** put a file at `data/anneal/anneal/fire/forge_hearth.json` in a pack loaded after the mod. A second fire needs a second hearth block, which is code.

## A Work

<!-- schema: anneal_work -->
```json
{
  "format": 1,
  "metal": "anneal:iron",
  "blank": "mypack:knife_blank",
  "look": "mypack:knife_blank",
  "result": { "item": "mypack:knife_blade" },
  "blows": 12,
  "chill": 20,
  "burn": { "limit": 100, "warn": 40, "leaves": [ { "item": "minecraft:iron_nugget", "count": 3 } ] },
  "crack": { "limit": 4, "warn": 3, "leaves": [ { "item": "minecraft:iron_nugget", "count": 9 } ] },
  "forging": { "heats": 2, "per_heat": 0.1, "per_crack": 0.15, "burnt": 0.4 },
  "finish": {
    "neoforge:conditions": [ { "type": "neoforge:mod_loaded", "modid": "qualia" } ],
    "type": "qualia:set_quale_from_score",
    "quale": "anneal:forging",
    "carrier": "item"
  }
}
```

| Key | Meaning | Allowed |
|---|---|---|
| `metal` | The metal file it is made of | Must have loaded; required |
| `blank` | The item that becomes the piece on a station | One work for each blank; required |
| `look` | The item whose model and name the piece takes | Required |
| `result` | What the last blow leaves: `item`, and `count` (default 1; no more than the item stacks to) | Not air; required |
| `blows` | The good blows that finish it | 1 to 1000; required |
| `chill` | The degrees a blow takes | 0 to 2000; required |
| `burn` | `limit`: the ticks it can burn for. `warn`: from here the player is told; from the first word in a burning there are always the ticks between the two. `leaves`: what is left when it is lost | `limit` from 2, `warn` below it; `leaves` up to 9, default nothing; required |
| `crack` | The same for cracks: the crack numbered `limit` breaks it | As above; required |
| `forging` | What faults take from a score of 1: `per_heat` for each heat past `heats`, `per_crack`, and `burnt` for burning right up to the limit | 0 to 1 each, `heats` 1 to 64; required |
| `finish` | One Heddle outcome run on the result, with the score in its context | Optional |

**To add one:** make the blank and the result items (in KubeJS or a mod), write the file, `/reload`, and try it with `/anneal piece mypack:knife 1080`.

`anneal:forging` is a quale the mod ships (`data/anneal/qualia/quale/forging.json`, a percentage on items). A work may set another one, or run any other outcome.
