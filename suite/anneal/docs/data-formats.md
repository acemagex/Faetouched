---
title: "Anneal Data Formats: Metals, Fires, Baths, Works & Ores"
summary: "The JSON files that say how a metal cools and hardens, how a hearth, a bloomery and a fuel burn, what quenches, what an ore gives and what a piece becomes."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/anneal/schemas/**
  - suite/anneal/src/main/java/dev/acemagex/anneal/data/**
  - suite/anneal/src/main/resources/data/anneal/anneal/**
---

# Anneal's Data Files

| Kind | Path | Says |
|---|---|---|
| Metal | `data/<namespace>/anneal/metal/<path>.json` | How a metal cools and hardens, and its colours |
| Fire | `data/<namespace>/anneal/fire/<path>.json` | How hot one hearth burns, its bellows and its fuel |
| Bath | `data/<namespace>/anneal/bath/<path>.json` | A fluid to quench in |
| Work | `data/<namespace>/anneal/work/<path>.json` | One thing to forge |
| Bloomery | `data/<namespace>/anneal/bloomery/<path>.json` | How one bloomery burns, and its bellows |
| Charge | `data/<namespace>/anneal/charge/<path>.json` | One ore to smelt, and what comes of it |
| Fuel | `data/<namespace>/anneal/fuel/<path>.json` | How steady the bloomery's flame burns on one fuel |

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
  "best": { "poor": 0.6, "pure": 0.85 },
  "bands": [
    { "name": "black", "from": 0, "colour": "#8A8A8A" },
    { "name": "cherry", "from": 780, "colour": "#E03A24", "glow": 0.6, "hardens": true },
    { "name": "yellow", "from": 1000, "colour": "#FFD84A", "glow": 0.95, "works": true },
    { "name": "white", "from": 1150, "colour": "#FFFFF0", "glow": 1, "works": true, "burns": true }
  ],
  "temper": {
    "colours": [ { "name": "straw", "from": 200, "colour": "#E8C860" }, { "name": "blue", "from": 290, "colour": "#4A6FC8" } ],
    "gone": 320
  }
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
| `hardens` | A quench from here hardens it; from a duller band it stays soft, from a brighter one it hardens and cracks | Default false; such bands lie side by side and do not burn |
| `temper.colours` (`colors`) | The colours a hard piece runs through beside the fire, palest first: `name` (its text is `anneal.temper.<name>`), `from` (the heat of its edge) and `colour` | 1 to 16; needed when a band hardens, and only then |
| `temper.gone` | The heat of the edge at which the hardness is gone | Above the last colour, and no hotter than where the first `hardens` band starts |
| `best.poor`, `best.pure` | The best Forging a piece of it can reach: with no Purity, and with a Purity of 100. Between them it rises evenly. What the smith's faults left is multiplied by it. Metal that no bloomery made has no Purity | 0 to 1 each, `poor` no higher than `pure`; without `best` the metal holds no smith back |

At least one band works, and the band of the air's own temperature neither works nor burns.

**To add one:** write the file, name it in a work's `metal`, and give each new band name a line in a resource pack's language file.

## A Fire

<!-- schema: anneal_fire -->
```json
{ "format": 1, "steady": 980, "soak": 100, "pull": 60, "most": 300, "fade": 120, "stroke": 12, "fuel": 0.3333,
  "beside": { "steady": 900, "soak": 850 } }
```

| Key | Meaning | Allowed |
|---|---|---|
| `steady` | The degrees the fire stands at by itself. It never heats a metal to burning by itself, whatever this says | 0 to 10000; required |
| `soak` | The ticks in which a piece closes about two thirds of the gap to the fire | 1 to 72000; required |
| `pull` | The degrees one pull of the bellows adds | 0 to 5000; required |
| `most` | The most the pulls can add together | 0 to 5000; required |
| `fade` | The ticks in which about two thirds of what the pulls added is gone | 1 to 72000; required |
| `stroke` | The ticks one pull takes; another before that does nothing | 0 to 1200; default 12 |
| `beside` | Where a hard piece lies to be tempered: `steady`, the degrees its edge would come to in the end, and `soak`, the ticks in which it closes about two thirds of the gap. The bellows do not reach it, and it never comes to burning | Default as above |
| `fuel` | How long a fuel burns here for each tick it burns in the game's furnace | 0.001 to 100; default 1 |

The file's ID is the hearth block's ID, so the shipped hearth reads `anneal:forge_hearth`. **To change it,** put a file at `data/anneal/anneal/fire/forge_hearth.json` in a pack loaded after the mod. A second fire needs a second hearth block, which is code.

## A Bath

<!-- schema: anneal_bath -->
```json
{ "format": 1, "fluid": "#anneal:quenching_oil", "sound": "anneal:quench_oil", "hardness": 0.85, "forgives": 60, "to": 60 }
```

| Key | Meaning | Allowed |
|---|---|---|
| `fluid` | The fluid, or with a `#` a tag of fluids. The trough takes no fluid that no bath names | One bath for each; required |
| `sound` | The sound of a plunge: the ID of one that a mod or a resource pack has. With none by that ID the plunge is silent, and the client's log says so | Required |
| `hardness` | How hard it makes a piece of the right colour | 0.01 to 1; required |
| `forgives` | The degrees by which a piece may be too dull or too bright and still count as right | 0 to 1000; default 0 |
| `to` | The degrees a piece comes out at. Keep it under the first temper colour of every metal quenched in it: from there on the piece comes out tempered already, and from the metal's `gone` on already soft | -300 to 2000; default 60 |

A bath that names the fluid itself counts before one that names a tag. The shipped two are water (`#minecraft:water`) and oil (`#anneal:quenching_oil`, which holds Create Diesel Generators' plant oil when that mod is there). **To add an oil,** add its fluid to that tag. **To add another bath,** write a file. A plunge uses none of the fluid up.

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
  "quench": { "soft": 0.3, "warp": 0.3 },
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
| `blank` | The item that becomes the piece on a station | One work for each, or several [told apart by their patterns](patterns.md#the-pattern-key); required |
| `pattern` | The item that picks this work at the anvil where several share the blank | Optional |
| `look` | The item whose model and name the piece takes | Required |
| `result` | What it becomes, at the last blow or as it is lifted from tempering: `item`, and `count` (default 1; no more than the item stacks to). Where the last blow makes the blank of another work, the hot piece goes on as that work's | Not air; required. Such a blank: one of it, of the same metal, and no work may lead back to itself |
| `blows` | The good blows that finish it | 1 to 1000; required |
| `chill` | The degrees a blow takes | 0 to 2000; required |
| `burn` | `limit`: the ticks it can burn for. `warn`: from here the player is told. They are told again at the limit, and from then have as many ticks as lie between the two before a pull or a blow takes the piece. `leaves`: what is left when it is lost | `limit` from 2, `warn` below it; `leaves` up to 9, default nothing; required |
| `crack` | The same for cracks: the crack numbered `limit` breaks it | As above; required |
| `forging` | What faults take from a score of 1, which is then multiplied by the metal's `best`: `per_heat` for each heat past `heats`, `per_crack`, and `burnt` for burning right up to the limit | 0 to 1 each, `heats` 1 to 64; required |
| `quench` | With it the last blow does not finish the piece: it is quenched, then tempered. What a poor quench takes from the score: `soft` for no hardness at all, `warp` for the worst warp, less for less | 0 to 1 each; optional; the metal must have a band that `hardens` |
| `plate` | With it the piece is a sheet, struck mark by mark: [Plates](plates.md#the-plate-key) | Optional; not with a `quench` |
| `finish` | One Heddle outcome run on the result, with the piece as its item and the score in its context | Optional |

**To add one:** make the blank and the result items (in KubeJS or a mod), write the file, `/reload`, and try it with `/anneal piece mypack:knife 1080`.

`anneal:forging` is a quale the mod ships (`data/anneal/qualia/quale/forging.json`, a percentage on items). A work may set another one, or run any other outcome.

A hard piece's temper colour is the Heddle quantity `{ "type": "anneal:temper" }`: 1 for the first colour in the metal's list, 2 for the next, 0 for none. The shipped blade hands it, plus one, to `qualia:set_quale_from_number`, which sets the quale `anneal:temper` (untempered, straw, bronze, purple or blue). The one added skips "untempered": Qualia neither stores nor shows a quale's lowest step, so with straw as the lowest a blade tempered to straw would not say so.

The Purity a piece brought from the bloomery is the quantity `{ "type": "anneal:purity" }`, 0 to 100, and 0 for metal that no bloomery made. The shipped blade hands it to the quale `anneal:purity`.

## A Bloomery

<!-- schema: anneal_bloomery -->
```json
{ "format": 1, "steady": 880, "wander": 80, "drift": 60, "pull": 100, "most": 400, "fade": 300, "stroke": 12,
  "sink": 150, "layers": 4, "rest": 100, "fuel": 0.3333 }
```

| Key | Meaning | Allowed |
|---|---|---|
| `steady` | The degrees the fire stands at by itself. It never forms metal by itself, whatever this says | 0 to 10000; required |
| `wander` | How far each layer of a charge draws above or below that, at most | 0 to 5000; default 0 |
| `drift` | How far the flame drifts up and down, at most, on a fuel that no [fuel file](#a-fuel) names | 0 to 5000; default 0 |
| `pull` | The degrees one pull of the bellows adds | 0 to 5000; required |
| `most` | The most the pulls can add together. | 0 to 5000; required |
| `fade` | The ticks in which about two thirds of what the pulls added is gone | 1 to 72000; required |
| `stroke` | The ticks one pull takes; another before that does nothing | 0 to 1200; default 12 |
| `sink` | The degrees the flame loses as a layer sinks or burns away | 0 to 5000; default 0 |
| `layers` | How many layers of ore it holds | 1 to 16; required |
| `rest` | The ticks too dull after which a charge nobody works at rests | 0 to 72000; required |
| `fuel` | How long a fuel burns here for each tick it burns in the game's furnace | 0.001 to 100; default 1 |

**The bellows must be able to burn the metal.** A furnace takes an ore only if a key held down at it burns every layer away and forms none, also in the layer that draws worst (`Bloomery.suits`). In any other, nobody would have to watch the flame. So `pull`, `most`, `fade` and `stroke` together must carry the flame from `steady` less `wander` to where the metal burns, and hold it there, in less than the charge's `forms`. The fuel does not count in this: on none does the flame drift lower than that needs. Otherwise the ore stays in the hand, with the line "This furnace cannot smelt it".

The file's ID is the block's ID, as with a fire: `data/anneal/anneal/bloomery/bloomery.json` is the shipped one's.

## A Charge

<!-- schema: anneal_charge -->
```json
{
  "format": 1,
  "ore": "#c:raw_materials/iron",
  "count": 2,
  "metal": "anneal:iron",
  "forms": 400,
  "burn": { "limit": 60, "warn": 20, "leaves": [ { "item": "minecraft:iron_nugget", "count": 3 } ] },
  "result": { "item": "anneal:raw_lump" }
}
```

| Key | Meaning | Allowed |
|---|---|---|
| `ore` | The item a layer is laid of, or with a `#` a tag of items. A file that names the item counts before one that names a tag | One charge for each; not air; required |
| `count` | How many of them make a layer | 1 to 64, and no more than the item stacks to (not checked for a tag, whose items are known only later); default 1 |
| `metal` | The metal file whose colours the flame shows. Metal forms in its last colour before one that `burns` | Must have loaded, and have such a colour above its coldest; required |
| `forms` | The ticks in that colour a layer needs | 1 to 72000; required |
| `burn` | As in a work: `limit`, `warn` and `leaves`. It recovers as fast as it burns | As in a work; required |
| `result` | What a layer gives: `item` and `count`. The blank of a work comes out as that many hot pieces, each as hot as the flame was, so name a work of the same metal. Anything else comes out as itself, no more to a stack than the item allows | Not air; required |

**To add an ore,** write the file and `/reload`.

## A Fuel

<!-- schema: anneal_fuel -->
```json
{ "format": 1, "fuel": "minecraft:charcoal", "drift": 10 }
```

| Key | Meaning | Allowed |
|---|---|---|
| `fuel` | The item, or with a `#` a tag of items. A file that names the item counts before one that names a tag | One file for each; not air; required |
| `drift` | How far the bloomery's flame drifts up and down on it, at most, in degrees: the less, the easier it is to hold. Downwards the [furnace](#a-bloomery) may allow less | 0 to 5000; required |

A fuel needs no file: whatever burns in the game's furnace burns, and the flame drifts on it as the furnace's own `drift` says. The hearth asks no fuel file. How long a fuel burns is the game's own figure, times the `fuel` of the fire it lies in.
