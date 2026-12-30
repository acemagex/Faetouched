---
title: World Domain
summary: Everything about the physical realm of Faerie — terrain, biomes, dimensions, structures, creatures, boss guardians, and folklore.
kind: router
status: active
updated: 2026-12-23
relates_to:
  - knowledge/vision/pack-vision.md
  - suite/tendon/docs/index.md
---

# World Domain

Faetouched is set entirely inside Faerie: the Overworld is the realm itself, and the Twilight Forest dimension is closed (12 of its biomes rebuilt in the Overworld and select mobs repurposed). The Nether as the lands of the hostile Unseelie comes from the author's notes; the End as the Veil's edge is a proposal ([Dimensions](worldgen/dimensions.md)).

## Domain Invariants

- **Data-driven first:** Biome edits, injectors, structure suppressions, and spawn modifiers live in `minecraft/kubejs/data/` and mod configs — no extra worldgen mods unless an ADR settles it.
- **No Tectonic:** Terralith 2.6.2 owns the Overworld's terrain; Tectonic was explicitly rejected (2026-11-19). The caves are mostly YUNG's Better Caves ([Caves](worldgen/caves.md)).
- **Curated structures only:** Only the 40-structure keep list generates; Strongholds, End portals, End cities, and wild Waystones are disabled ([ADR 0016](../decisions/0016-structure-keep-list.md)).
- **Engaging creatures & recognizable names:** Custom mobs must be mechanically engaging, never a new model on zombie behaviour; they keep recognizable folklore names, and may draw from any global folklore tradition ([ADR 0011](../decisions/0011-fae-and-fantasy-mobs.md)).
- **Engine vs. pack boundary:** Generic Java engine capabilities (e.g., inverse kinematics in [Tendon](../../suite/tendon/docs/index.md)) stay pack-agnostic under `suite/`; Faetouched-specific mobs, lore, and IDs stay here.

## Sub-Topics

| Topic | Read when you need... | Status |
|---|---|---|
| [Worldgen](worldgen/index.md) | Overworld biome pipeline, 274 Lithostitched injectors, 10-level tuning ladder, Nether/End/Twilight dimensions, and Fae Glades RFC | active |
| [Structures](structures/index.md) | Keep-list rules, jigsaw/Beardifier terrain physics, YUNG's/Lithostitched/Structurify/Dynamic Trees knobs, and custom structure candidates | active |
| [Creatures](creatures/index.md) | 272-mob pack roster, territorial boss Guardians, EntityJS mob engineering, The Leshy spec & IK rig, and creature candidates | active |
| [Folklore](folklore/index.md) | The 13 Rules of Faerie plus the complete 298-creature and 220-place folklore reference lexicons | active |

## Key Decisions

- [0011 Fae and fantasy mobs](../decisions/0011-fae-and-fantasy-mobs.md)
- [0012 Disabling biomes](../decisions/0012-disabling-biomes.md)
- [0016 Structure keep list](../decisions/0016-structure-keep-list.md)
