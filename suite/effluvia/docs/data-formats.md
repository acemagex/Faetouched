---
title: "Effluvia Data Formats"
summary: "Effluvia's eight kinds of data file (gas, reaction, intake, sensor, mask, detector, bleach, emission) and what makes a file bad."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/data/**
  - suite/effluvia/schemas/**
relates_to:
  - suite/effluvia/docs/engine.md
  - suite/effluvia/docs/gear.md
  - suite/effluvia/docs/land.md
---

# Effluvia Data Formats

Files lie in `data/<namespace>/effluvia/<kind>/<path>.json` and are read on every data load, `/reload` included. The schemas in `suite/effluvia/schemas/` describe every key with its range and default; this page says what they cannot.

The [engine](engine.md) carries out gases, reactions and bleaching. What intakes, sensors, masks and detectors do is in [Gear](gear.md), and what an emission does in [Gas in the Land](land.md).

## When a File Is Bad

- It is left out whole, and the log lists all its faults, each with its place in the file. `/effluvia data` (operators) shows the same list and what was loaded.
- A key the format does not have is a fault. So is a block, fluid, item, mob effect, damage type, particle or game event the game does not have. Tags are not checked: they load beside these files, and one with nothing in it simply never matches.
- A block state is checked where the file names the block by id, not where it names a tag.
- A key written twice in one object is not noticed: the last one counts.
- A file that names a gas whose own file was left out is left out too, and says so.

## Gas

<!-- schema: effluvia_gas -->
```json
{
  "format": 1,
  "cloud": "example:marsh_gas_cloud",
  "fluid": "example:marsh_gas",
  "density": -1400,
  "interval": 2,
  "ceiling": "top",
  "ceilings": { "minecraft:the_nether": 120 },
  "effects": [{ "effect": "minecraft:nausea", "seconds": 6 }]
}
```

- The file's id is the gas's name in every other file. `density` must agree with the way the cloud block hangs.
- Colour, light and name are not here. They belong to the cloud block and the fluid, which exist before any data is read.
- A cloud block that `EffluviaApi.cloud` did not make is accepted with a warning. The gas and every reaction that names it are then left alone, for another mod or script to run.
- **Effects** act on every living thing whose body touches the cloud. A mob effect is given again when 40 ticks or less are left, so make it last more than 2 seconds: a shorter poison never comes to its damage. Damage of one type comes at most once in `every` ticks for one entity, however many cells it stands in, and the game's own pause between blows still applies.

## Tags

| Block tag | Holds |
|---|---|
| `effluvia:permeable` | Blocks gas passes through: leaves, fences, chains, glass panes, iron bars and scaffolding |
| `effluvia:sky_shade` | Blocks that let light through and still shade the condition `sky`: vanilla's stained glass and panes. A pack adds those of its mods |

## Reaction

<!-- schema: effluvia_reaction -->
```json
{
  "format": 1,
  "order": 320,
  "gas": "example:frost",
  "with": [{ "fluid": "#minecraft:water", "source": true }],
  "when": ["sky"],
  "chance": 0.25,
  "consume": 2,
  "result": { "block": "minecraft:ice", "at": "partner" }
}
```

- `with` asks for one neighbour out of a list; `when` asks for all its conditions, at the reacting cell. A rule needs at least one of the two.
- **`order` matters.** A cell tries its reactions from the lowest up, and the first that fires ends its update. Two rules with the same order are tried by name, with a warning. A gas's first rule with an explosion is also the one a blast sets off.
- `result` has five forms: `gas`, `block`, `fluid`, `state` (change the partner's properties) and `tick` (random ticks for the partner).
- `rig` tells only the [test rig](testing.md#the-test-rig) how to show the rule: a gas, block or fluid to stand as the partner where `with` names a tag, what lies under it, and the line on its sign. The engine never reads it.
- A block or fluid put at `self` needs a rule that uses up the whole cell (`consume` 8 or `"all"`). A result that changes the partner needs partners that are all blocks or fluids. Gas placed at the `partner` needs partners that are all gases.

| Condition | Holds when |
|---|---|
| `always` | Always: `chance` is then a decay timer |
| `ultrawarm` | The dimension is ultrawarm, as the Nether is |
| `day` | Vanilla says it is day; a thunderstorm ends it |
| `storm` | It thunders and rain falls on the cell |
| `warm` | The biome's base temperature is 1.0 or more |
| `snowy` | Snow would fall here, for the biome and the height |
| `sky` | Open sky, with no stained glass above |

## Intake, Sensor, Mask, Detector, Bleach

A collector touching the block draws the gas:

<!-- schema: effluvia_intake -->
```json
{ "format": 1, "gas": "example:frost", "block": "minecraft:blue_ice", "every": 200, "when": ["snowy"] }
```

A block reads the gas against its faces:

<!-- schema: effluvia_sensor -->
```json
{ "format": 1, "block": "example:cold_bed", "gases": ["example:frost"], "faces": ["down"], "min_layers": 4, "spend": 1, "property": "lit" }
```

A worn item keeps gases out, and a held one gives a signal near them:

<!-- schema: effluvia_mask -->
```json
{ "format": 1, "item": "example:hood", "gases": ["example:marsh_gas"] }
```

<!-- schema: effluvia_detector -->
```json
{ "format": 1, "item": "example:lamp", "signals": { "example:marsh_gas": "blue" } }
```

A reaction with `bleach_radius` turns these blocks plain:

<!-- schema: effluvia_bleach -->
```json
{ "format": 1, "order": 10, "from": "#minecraft:wool", "to": "minecraft:white_wool" }
```

## Emission

A block that gives off gas by itself:

<!-- schema: effluvia_emission -->
```json
{ "format": 1, "block": "example:rotting_log", "gas": "example:marsh_gas", "chance": 0.5, "turns_into": "example:rotten_log", "turn_chance": 0.02 }
```

The block must be one that `EffluviaApi.giving` made; any other is a fault, since it would give nothing. Only one file may name a block.

## The Pack's Files

`minecraft/kubejs/data/<pack>/effluvia/` holds the pack's own, and is their one source. The tests don't read it: they read the copy that lies beside the recorded runs, `prototypes/gases/traces/data/pack/`, which stays as it was when those were recorded.
