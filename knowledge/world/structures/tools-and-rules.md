---
title: Structure Tools, Trees & Pack Rules
summary: Jigsaw knobs across YUNG's API, Lithostitched, Better Nether Fortresses pillar processor, Structurify, Dynamic Trees avoidance, and the 10 pack structure rules.
kind: reference
status: active
updated: 2026-12-30
covers:
  - minecraft/config/structurify.json
  - minecraft/kubejs/data/minecraft/worldgen/structure_set/strongholds.json
  - minecraft/kubejs/data/faetouched/neoforge/biome_modifier/remove_structure_features_*.json
depends_on:
  - knowledge/world/structures/placement-and-terrain.md
relates_to:
  - knowledge/guides/structure-dev/index.md
  - knowledge/technical/mods/worldgen/structurify.md
---

# Structure Tools, Trees & Pack Rules

## Invariants

- **Use YUNG's API (`yungsapi:yung_jigsaw`) for per-piece terrain adaptation:** Lithostitched's per-piece `override_terrain_adaptation` has open bugs (#102, #138).
- **Structurify for coarse pack-wide gates; Lithostitched for exact per-structure gates:** Note that any exception inside a Structurify check counts as a **pass**.
- **Lithostitched always hooks vanilla `minecraft:jigsaw`:** `JigsawStructureMixin` reroutes vanilla worldgen jigsaws through Lithostitched with no config switch, bypassing vanilla jigsaw optimisers such as Structure Layout Optimizer.
- **Follow the 10 Pack Structure Rules below** on every custom structure before shipping.

## Engine & Processor Knobs

### YUNG's API 5.1.9 (`yungsapi:yung_jigsaw`)
- Depth `0–128`; `enhanced_terrain_adaptation` replaces vanilla `terrain_adaptation` (never set both on the structure; keep `reach + kernel_size/2 <= 128`) and works **per piece**:
  - `yungsapi:none` (no shaping — ideal for stilted or buried pieces)
  - `yungsapi:carved_top_no_beard_small` (kernel 12, distance 6 — carve only)
  - `yungsapi:carved_top_no_beard_large` (kernel 24, distance 16 — softer carve)
  - `yungsapi:custom` (`kernel_size`, `kernel_distance`, `top`/`bottom` ∈ `carve|bury|none`, optional `bottom_offset`, `padding`, `aquifer_override: solidify|replace`)
- Also provides piece conditions (`altitude`, `biome`, `depth`, `rotation`, `random_chance`, `piece_in_range`, `piece_in_horizontal_direction`, `mod_loaded`), actions (`transform`, `delay_generation`), `max_count`, `is_priority`, `ignore_bounds`, `deadend_pool`, `yungsapi:enhanced_random_spread` exclusion zones, and four feature-removal tags (`remove_vines|magma|basalt_columns|delta_feature_in` — none for trees). Registers **no** processors.

### Lithostitched 1.8.1
- **`lithostitched:jigsaw`:** Depth `0–128`, `start_projection` (`floor`/`ceiling` for caves), separate horizontal/vertical reach, `fixed_rotation`, pool aliases, `dimension_padding`, `liquid_settings`.
- **Spawn conditions (`lithostitched:delegating` / `set_structure_spawn_condition`):** Exact grid checks (`grid` — e.g., no `#minecraft:is_river` within 80 blocks at step 16), `height_filter`, `in_biome`, `sample_density`, `sample_noise_router`.
- **Processors & modifiers:** `condition`, `set_block`, `discard_input`, `apply_random`, `block_swap`, `reference`, `schedule_tick`; structure-set and template-pool modifiers patch third-party structures without copying files.
- **Block predicate `lithostitched:in_structure`:** Tests `search_range` (`horizontal` 0–32, optional `vertical`) against structure piece boxes via `STRUCTURE_REFERENCES` (reads up to 16 chunks at horizontal ≤ 24, 25 at 32).

### What a Jigsaw Can't Do

- **No loops:** each piece hangs off one parent, so a maze or a ring of corridors has to be one piece.
- **An exact number of a piece** (one portal room, say) is only in Lithostitched's jigsaw, `forced_count`; YUNG's has `max_count`.
- **One engine per structure:** a structure uses YUNG's jigsaw or Lithostitched's, never both.
- **KubeJS 7 has no structure events.**

### Foundation Legs (`betterfortresses:pillar_processor`)
- Installed via YUNG's Better Nether Fortresses 3.1.5: replaces `target_block` with `target_block_output` and extends `pillar_states` downward through air and fluids to the first solid block within the current chunk (does not read `direction`/`pillar_length` and has no depth cap — watch over caves). Adds Better Nether Fortresses as a dependency of any structure using it.

### Looking In The Game

- **`/wits`** names every structure you stand in, other mods' too.
- **World Preview** has a tab on the Create World screen: a seed's biomes and heights before the world is made, and its structures once they are switched on in the tab's settings. That it is the land the world gets is the work of [Faetouched Fixes](../../../fixes/docs/world-preview.md).

## Placement Checks (Structurify 2.0.43)

Hooks `Structure.generate` across vanilla, YUNG's, and Lithostitched structures in order: **overlap → biome → flatness**. Samples 5 points (4 corners + centre) per piece wider than 2 blocks (not a grid — narrow rivers can slip between samples), reads biomes at structure-centre Y, and measures distance from `(0, 0)`, not world spawn. Debug with `/structurify debug enable` (`flatness | biome | overlap`).

- `enable_flatness_check` (`auto` limit = `clamp(round(sqrt(area) * 0.35), 3, 32)`, or manual `flatness_check_max_height_difference` on `OCEAN_FLOOR_WG`).
- `flatness_check_allow_non_solid_blocks: false` fails on water columns.
- `enable_biome_check` (`strict` vs `blacklist` of rivers/oceans) and `prevent_structure_overlap` (`overlap_padding` in 16-block sections).
- Structure sets support `spacing`, `separation`, `salt`, `frequency`, and `placement_attempts` (1–9).

## Dynamic Trees Around Structures

- **Why trees slice or invade structures:** Neighbouring chunks decorate in arbitrary order (especially under C2ME). `dynamictrees:dynamic_tree` (1.7.2) runs per chunk corner at world bottom with radius 2–8; its branches overwrite `#minecraft:logs`, fluids, and leaves, and DT leaves overwrite `#minecraft:leaves` (`JoCode.isFreeToSetBlock`) with no built-in structure check (DT #493).
- **Pack settings:** `cancelVanillaVillageTrees = true` in `dynamictrees-common.toml`; `dynamictrees:tree_pool_element` places intentional DT saplings inside jigsaws.
- **Data-only avoidance (untested):** Override `minecraft/kubejs/data/dynamictrees/worldgen/placed_feature/dynamic_tree.json` with a negated `lithostitched:in_structure` predicate (`horizontal: 24, vertical: 384`, no `heightmap` modifier; profile with spark under C2ME first — each check reads up to 16 chunks). Pair with `structure_void` outside rooms and `#yungsapi:remove_vines_feature_in`.

- **Its limits:** it covers `dynamic_tree`, not `dynamictrees:cave_rooted_tree`. Moving a structure to the step `top_layer_modification` instead slices trees at its edges, and a biome modifier takes a feature from a whole biome, never from around a structure.

## The 10 Pack Structure Rules

1. Gate footprints before placing: Structurify for coarse pack checks, Lithostitched conditions for exact checks.
2. Keep individual piece footprints small on uneven terrain.
3. Build ground integration into the NBT: drawn foundations, below-floor aprons, roots, or buried anchors.
4. Grow legs with `betterfortresses:pillar_processor` where needed (current chunk only; guard over caves).
5. Pick adaptation per piece: `yungsapi:none` for stilted/buried pieces, small carve/kernel for ground pieces, never big beards on elevated pieces.
6. Put rigid buildings on terrain-matching paths with small fallback pieces when footprints collide.
7. Handle water crossings via processor (planks/bridge over water) and set `liquid_settings: ignore_waterlogging`.
8. Suppress intrusive features via tags, `structure_void`, and `lithostitched:in_structure` filters.
9. Separate sets cleanly: unique salt per structure set, minimum distance from `(0, 0)`, overlap padding.
10. Keep pools disciplined: size 6–8 and reach ~80 for villages, clean parent/child bounds, every dead end ending in `minecraft:empty`.

## Open Questions (Untested in Game)

- Whether KubeJS data cleanly overrides `dynamictrees:worldgen/placed_feature/dynamic_tree.json` and its spark cost under C2ME.
- Whether `betterfortresses:pillar_processor` respects `direction`/`pillar_length` at runtime, and how Structurify handles `/place` on KubeJS-registered YUNG structures.

## Sources

- Archived v1 snapshot: [structure-placement.md](../../archive/pilot-v1-world/structure-placement.md).
- Full bytecode report: `reference/research/2026-11-24-structure-generation.md`.
