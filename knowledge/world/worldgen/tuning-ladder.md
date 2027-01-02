---
title: Worldgen Tuning Ladder
summary: 10-level control ladder from world shape to single features, Terralith 2.6.2 ownership, existing-world safety, performance costs, and zone noise.
kind: reference
status: active
updated: 2026-12-30
covers:
  - minecraft/kubejs/data/faetouched/neoforge/biome_modifier/**
  - minecraft/kubejs/data/faetouched/worldgen/**
relates_to:
  - knowledge/world/worldgen/biomes-and-injectors.md
  - knowledge/world/structures/tools-and-rules.md
---

# Worldgen Tuning Ladder

## Invariants

- **Work top-down:** Every lower level (biome shares, ores, structure fit) must be measured *after* the terrain owner above it settles.
- **Installed tools cover nearly everything:** Lithostitched 1.8.1 exposes 21 modifier types and 5 injector types in data files; plain datapack JSON loads directly from `minecraft/kubejs/data/`. KubeJS 2101.7 itself has no worldgen events.
- **Terrain noise cannot read biomes:** Land shape and noise caves vary by position/density functions, not biome ID. To tie a custom biome to custom terrain, both must read one shared density function.
- **Terralith 2.6.2 owns Overworld terrain** (with Underground Rivers layered via `wrap_noise_router`, and Terralith: No Structures suppressing its 173 structures). **Tectonic was rejected (2026-11-19).** The caves are mostly YUNG's Better Caves ([Caves](caves.md)).
- **Terrain changes wait** until biome generation is solved (the author, 2026-11-19).
- **Settings reach every world of this copy of the game.** Injectors, configs and Structurify's rules are shared by all saves, so a change also reaches new land in a world that is being played. Settle worldgen before the first real world.
- **Keep Feature Recycler 2.0.0 installed:** Guards against feature-order cycles across multi-mod biome stacks (Lithostitched #152).

## The 10-Level Control Ladder

| Level | Controls | Installed Data / Config Route |
|---|---|---|
| 1. World frame | World height, sea level | Override `noise_settings` + dimension type (collides with terrain mods; avoid on live worlds) |
| 2. World shape | Continents, oceans, mountain height, flatness | `lithostitched:wrap_density_function` & `wrap_noise_router` (Underground Rivers hooks here) |
| 3. Biome placement | Biome zones, patch size, distribution | Lithostitched injectors (climate, density function, region); TerraBlender region weights; router `xz_scale` on `temperature`/`vegetation` |
| 4. Biome contents | Features, trees, flowers, ores, carvers | `neoforge:add_features`, `remove_features`, carvers; Lithostitched feature-based biome targets |
| 5. Climate & look | Temp, rain/snow, sky, fog, water/foliage tints, ambient sound | `lithostitched:replace_climate`, `replace_effects` (NeoForge has no built-in modifier for these) |
| 6. Mob spawns | Spawn tables, costs, live spawn filtering | NeoForge/Lithostitched spawn modifiers; In Control runtime rules |
| 7. Surface | Ground blocks by biome, slope, height, noise | `lithostitched:add_surface_rule` (`biome`, `slope`, `sample_density`, `bandlands`) |
| 8. Caves | Carved caves per biome; global noise caves | Better Caves carver JSON; wrap `overworld/caves/*` density functions (note: deep iron/copper veins are noise, not features) |
| 9. Structures | Whitelist, spacing, pools, palettes | Structurify (coarse pack-wide); Lithostitched structure set, pool & processor modifiers |
| 10. Single features | Density, Y-band, placement rules, tree decorators | `placed_feature` JSON + Lithostitched placement conditions (`sample_density`, `in_biome`, `ore`, `stack_feature`) |

**Level 3, patch size is already in use:** five `size_*.json` wraps stretch the climate noise in some zones ([What the layout aims at](biomes-and-injectors.md#what-the-layout-aims-at)).

**Level 8, the caves are larger on purpose:** the files and their traps are in [Caves](caves.md).

**WorldWeaver's two "force" settings** (`client.json` and `main.json` in `minecraft/config/wover/`) change no world that exists. `force_betterx_world_type` only preselects BetterX on the Create World screen, and Default gives the same Nether and End (read in the saves of 21.0.32). `force_default_world_preset` works on a server alone: it replaces the world type that `server.properties` names ([headless runs](../../lessons/headless-runs.md)).

*Note:* BCLib and WorldWeaver only govern the Nether and End (`wover:betterx`); the Overworld stays plain `minecraft:noise` under Lithostitched. TerraBlender 4.1.0.8 regions are Java/config only.

## Terralith 2.6.2 Footprint

- **Shape & caves:** Overwrites Overworld `noise_settings`, router functions, and cave entrances/pillars.
- **Placement:** Injects a 1,713-point parameter list into TerraBlender's vanilla region (region 0, weight 6) and BWG fall-through (not BOP regions).
- **Surface & structures:** Ships internal surface rules; structures are disabled via Terralith: No Structures.
- **Permanent on saves:** Terralith cannot be removed from an existing world once chunks generate.

## Shared-Noise Oversized Zones Pattern (Not Built)

A way to rare oversized biomes with a flatness or relief of their own, which the author asked about on 2026-11-05. Nothing of it is built or tried, and terrain work waits. Massive biomes without a change of terrain come from the size field instead.

1. **Zone field:** Define a Lithostitched cellular noise density function (`fast_noise` / `cellular`) with per-cell value picking rare cells and radial falloff at edges.
2. **Terrain blend:** Use `wrap_density_function` on `minecraft:overworld/offset`, `factor`, and `jaggedness` (or `final_density` at higher 3D cost). Write the blend with vanilla's `add` and `mul`: `lithostitched:mix` crashed C2ME's compiler ([lessons](../../lessons/worldgen.md)).
3. **Biome placement:** Match the same zone function inside a `force_placement` injector with a land check (`continentalness >= 0.03`), targeting an existing kept biome so features, tags, and Dynamic Trees carry over automatically.

## Existing-World Safety & Performance

| Applies immediately on restart | New chunks only (creates seams) | Never change on a live world |
|---|---|---|
| `replace_effects` (colours, fog, sounds) | Terrain shape & noise caves | World height |
| `replace_climate` (rain/snow, tint) | Biome placement & injectors | Adding or removing Terralith |
| Spawn tables & In Control rules | Surface rules, carvers, features, ores, structures | — |

**Generation cost order (chunk-gen time only; pregeneration via Chunky removes play-time cost):**
1. **Highest:** 3D `final_density` edits.
2. **Moderate:** Long surface-rule lists and dense per-biome feature counts.
3. **Low:** Biome injectors (per biome sample).
4. **Zero post-gen:** Climate, visual effects, spawn tables, ore counts.

**Compounding risks to watch:**
- **Multiple river systems:** Vanilla, Climate Rivers, RU rivers, Streams Reflowing, and Underground Rivers are all active — trim before adding terrain changes.
- **Missing biome tags:** Many modded biomes lack `#c:is_*` climate tags; target explicit biome lists or `biome/climate` predicates rather than broad tags.
- **A changed terrain can lose biomes:** those placed on a narrow range of climate vanish when the terrain moves that range. After any change of shape, check that every active biome still appears.
- **A new region takes land from Regions Unexplored:** its biomes are placed through regions about 500 blocks wide, so a region of our own over the same hosts pushes them out (read in the jar).
- **Dynamic Trees override:** Dynamic Trees replaces vanilla tree placement features, so level-10 vanilla tree edits may not appear.

## Open Questions

- Whether Terralith remains the permanent Overworld terrain owner when later terrain tuning begins.
- Land macro-shape preference (continent vs. islands/coasts), whether Seelie/Unseelie macro-zones or spawn rings are wanted, and whether to trim active river schemes to one or two.
- Whether `zfastnoise` (Fast Noise) causes any WorldWeaver crashes (none observed in logs so far).

## Sources

- Archived v1 snapshots: [worldgen-tuning.md](../../archive/pilot-v1-world/worldgen-tuning.md), [worldgen.md](../../archive/pilot-v1-world/worldgen.md).
- Jar inspection notes: `reference/research/2026-11-04-worldgen-tuning.md`.
