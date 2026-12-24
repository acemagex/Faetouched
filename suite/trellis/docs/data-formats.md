---
title: "Trellis Data Formats"
summary: "Schema-validated JSON formats for Trellis species, crossbreed pairs, pests, weeds, 11 tiers, and garden settings."
kind: reference
status: active
updated: 2026-12-23
covers:
  - suite/trellis/schemas/**
depends_on:
  - suite/trellis/docs/architecture.md
---
# Trellis's data files (0.5.2)

Six kinds, each under `data/<namespace>/trellis/<kind>/<path>.json`, each with a JSON Schema in `../schemas/` (also in the jar at `META-INF/trellis/schemas/`). Every file says `"format": 1`; unknown keys are refused. `defense_multiplier` is read as `defence_multiplier` (since 0.2.1); a tier that gives both is refused. A file's ID is `<namespace>:<path>`. Times are **seconds of the simulation's time** (it runs only while a holder is present and the plot is loaded), except a tier's `timer`, on the world's clock; the shortest is one tick, 0.05 (`water_boost` may be 0 for none, and is rounded to whole ticks). No number is above 1,000,000. See [gameplay.md](gameplay.md) and [tiers-and-balance.md](tiers-and-balance.md) for the rules and tier baselines. The contract's starting data, with the author's third round of answers worked in, ships in the jar as `data/trellis_test/trellis/` (`src/main/resources`): the plain tests read it, and the game reads it only with `-Dtrellis.test=true`, for the test host; beside it `data/trellis_test_quick/trellis/`, five species that grow in a second, for the server rows.

The plot itself is two of Stint's files in the jar: the target `data/trellis/stint/target/plot.json` (a staked zone at most 26 x 3 x 26 on the block tag `#trellis:plot_ground`: dirt, and the soil an old garden left) and the sequence `data/trellis/stint/sequence/garden.json` (one live session of `trellis:garden`). A pack that replaces the sequence keeps the step's ID `session` and its mechanic; its `length` is only a cap, which the tier's `timer` replaces as a garden begins.

## A species: `trellis/species/<path>.json`

<!-- schema: trellis_species -->
```json
{
  "format": 1,
  "tier": 1,
  "difficulty": 1,
  "plot": 4,
  "water": 50,
  "growth": 20,
  "hardiness": 2,
  "fertility": 40,
  "mana": 2,
  "wilt": 45,
  "model": "dewcap",
  "produce": "mypack:dewcap_cap"
}
```

No species says whether it is magical: a session marks each plant it bred, from a seed its own pollination gave, and watering never speeds a marked plant; the same species brought to a later plot, or summoned, grows as a standard one (the author, 2026-12-12: "Can we not just have the stint itself apply a "doesn't respond to water acceleration" tag to each crossbreed plant's tile in the game?"). A `magical` key is refused as unknown. A setting for a species that is magical everywhere, his earlier "unless specified", waits until he asks for a case; it would be a key of this file ("magical" plants are any crossbreeds within a session, the author's answer to G21).

`produce` (optional) is the ID of the item a fully grown plant drops beside its seeds when it is harvested by hand after the garden, one a plant. An ID with no namespace refuses the file; one the game has no item for is a load warning, and the plants then leave seeds alone. A species' name is a language line, `trellis.species.<namespace>.<path>`; without one it is called by its path (`mypack:dew_cap`: Dew Cap).

## The pair table: `trellis/pairs/<path>.json`

<!-- schema: trellis_pairs -->
```json
{
  "format": 1,
  "pairs": [
    { "parents": ["mypack:dewcap", "mypack:glimmerbean"], "child": "mypack:moonbell" },
    { "parents": ["mypack:thimbleroot", "mypack:hushmoss"], "child": "mypack:fernwhistle" }
  ]
}
```

All files merge into one table. Refused at load (logged, the pair dropped): a parent or child that is no species, a pair listed twice in either order, two parents the same. Warned: a child whose tier is below its higher parent's.

## A pest type: `trellis/pest/<path>.json`

<!-- schema: trellis_pest -->
```json
{
  "format": 1,
  "grade": "medium",
  "movement": "flying",
  "speed": 3,
  "health": 1,
  "strength": 1,
  "pattern": "flee",
  "model": "mothling"
}
```

## A weed type: `trellis/weed/<path>.json`

<!-- schema: trellis_weed -->
```json
{
  "format": 1,
  "grade": "easy",
  "fertility": 60,
  "health": 1,
  "damage": 1,
  "model": "creepvine"
}
```

`model` (optional, in every kind that has it) names what it is drawn with: [art-and-sound.md](art-and-sound.md).

## A tier: `trellis/tier/<path>.json`

<!-- schema: trellis_tier -->
```json
{
  "format": 1,
  "tier": 7,
  "introduces": [],
  "timer": 780,
  "rounds": 1,
  "weeds": { "mypack:creepvine": 1 },
  "weed_interval": 40,
  "pests": { "mypack:nibbler": 2, "mypack:mothling": 1, "mypack:swarmlet": 1 },
  "pest_interval": 30,
  "pest_cap": 8,
  "defence_multiplier": 3
}
```

`introduces` lists what this tier adds: `obstacles`, `small_rocks`, `rings`, `medium_rocks`, `short_grass`, `trowel`, `spares`, `tall_grass`, `large_rocks`. A tier keeps every mechanic of the tiers below it. Pests and weeds are not mechanics: a tier has them when its mixes are not empty, each type with its weight, a whole number from 1 to 1,000,000. `defence_multiplier` is 1 to 100. `weed_interval`, `pest_interval` and `pest_cap` may be left out where their mix is empty; written, they are checked all the same. Warned at load: a tier missing below the highest, and a tier whose round no four species of its tier or lower can reach through the pair table.

## The settings: `trellis/settings/<path>.json`

<!-- schema: trellis_settings -->
```json
{
  "format": 1,
  "start_mana": 10,
  "start_seeds": 2,
  "party": 4,
  "charges": { "mattock": { "cap": 3 }, "watering_can": { "cap": 4 }, "scythe": { "cap": 3 } },
  "refill": 15,
  "max_cap": 8,
  "water_boost": 5,
  "prices": { "summon": 8, "raise": 10, "spare": 4, "trowel": 12, "trowel_uses": 3, "brush_per_difficulty": 6 },
  "harvest": { "step": 0.25, "max": 3 },
  "eat_seconds": 8,
  "weed_tiles_cap": 196,
  "board": { "small_rocks": 0.08, "medium_rocks": 0.04, "large_rocks": 0.02, "grass": 0.2, "tall_grass_part": 0.333, "obstacles": 0.04, "rings_per": 50, "weeds_per_100": 2, "weeds_max": 4, "tilled": 0.1 }
}
```

Every key but `format` is optional, with the value shown. With several settings files the last loaded wins, and the load says so. A tier's own `board` overrides these shares key by key.
