---
title: "Lessons: Worldgen & Biomes"
summary: "Path-scoped TerraBlender, Lithostitched injector priority, C2ME density function, weirdness slicing, and /locate traps."
kind: reference
status: active
updated: 2026-12-30
covers:
  - "minecraft/kubejs/data/faetouched/lithostitched/**"
  - "minecraft/kubejs/data/faetouched/neoforge/biome_modifier/**"
  - "minecraft/kubejs/data/faetouched/worldgen/**"
  - "minecraft/config/biomeswevegone/**"
  - "minecraft/config/biomesoplenty/**"
  - "minecraft/config/betternether/**"
  - "minecraft/config/betterend/**"
  - "minecraft/config/regions_unexplored/**"
  - "minecraft/config/lithostitched.json"
  - "minecraft/config/terrablender.toml"
  - "minecraft/config/terralith.json"
  - "visualizer/biome-picks.json"
  - "tools/apply-biome-picks.js"
  - "tools/biome-replacements.json"
  - "knowledge/world/worldgen/**"
  - "knowledge/decisions/0012-disabling-biomes.md"
relates_to:
  - knowledge/lessons/index.md
---

# Lessons: Worldgen & Biomes

Loaded on demand when working on matching paths (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). Remove a lesson only with the author's approval.

- Judge a biome's look from saved chunks as well as shots: every desert was mostly grass on top, and it passed as a poor biome through a whole review. Reading region files with Node gives each biome's top blocks in seconds. (2026-11-05)
- Before claiming what a mod biome's toggle falls back to, read every table it sits in, beaches and rivers too: BOP's wastelands fill land, river and beach slots, and the beach fallback is `minecraft:desert`, so the toggle would have fed `joshua_desert`; a note said "ordinary beaches" until a reviewer read `pickBeachBiomeBOP` (2026-11-18). (2026-11-18)
- Claims about how the client draws sky, fog or colours need a check of Sodium's mixins as well as vanilla: Sodium 0.8.13 redirects `CubicSampler` in `getSkyColor` and the fog colour to its own sampler (same result, found by a reviewer, 2026-11-18). `tools/jar.js class` can't open a class in a nested jar like Sodium's. (2026-11-18)
- Write density functions (router wraps, noise settings) in vanilla types only: C2ME's density function compiler (`c2me_opts_dfc`) compiles vanilla types and made invalid bytecode for a `lithostitched:mix` inside a `mul`, crashing world creation (ArrayIndexOutOfBounds in ASM `Frame.merge`). `mix(t, a, b)` is `add(a, mul(add(b, mul(a, -1)), t))`, t clamped. (2026-11-20)
- Weirdness in this pack is close to normal, sd 0.36, not uniform on [-1, 1]: equal-width `replace_partially` slices left the outer ones nearly empty (B-031 step 3's first confirming run fell about ten biomes short of its forecast). Cut slices at equal mass, and expect some slots off-centre (`old_growth_spruce_taiga` 81% below 0). (2026-11-20)
- Partial injector rules on a vanilla slot pre-empt Regions Unexplored's own placement there: RU's `clover_plains` (over `minecraft:plains`, temperature -0.1..0.2 in its `common.json`) vanished once plains was split. Before splitting a slot, list the RU biomes whose `can_replace` names it and give them a slice. (2026-11-20)
- Count land biomes by tag (`is_ocean`, `is_beach`, `is_stony_shores` but RU's `chalk_cliffs`, `is_river`, `is_cave`, `is_underground`; Alex's Caves by namespace), not name: a name filter took `lush_stacks`, `basalt_barrera`, `hyacinth_deeps`, `rocky_reef` and BOP's caves as land: B-031 step 3 said 77 of 111, not 75 of 109. (2026-11-20)
- A `replace_partially` slice moves its neighbours too (Lithostitched picks the nearest climate point, so new points shift nearby borders): in B-031 step 4 `fungal_jungle` fell from 0.52 to 0.14 untouched and `shrubland` swung 1.19 to 2.01 as `prairie`'s cut changed. Forecast, then confirm with a run; expect two or three rounds. (2026-11-20)
- A partial rule targeting a biome Regions Unexplored places itself (`joshua_desert`, by its `can_replace`) had no effect in B-031 step 4: carve such a biome through the vanilla slot RU replaces, or another donor. (2026-11-20)
- Lithostitched breaks injector priority ties (default 1000) by a HashMap's order, so where our partial rules and RU's own placements match one spot the winner flipped when 104 files were added (~1,200 samples outside any pool). Test new injectors against a run with the same priorities; the pack's value is the author's call (B-031 Step 5). (2026-11-20)
- In an injector, read climate values through the climate keys (`depth`), never a named density function like `minecraft:overworld/depth`: in this pack that reruns Terralith's whole terrain-offset spline on every biome lookup, and 26 cave injectors made chunk generation 10x slower (1,033 s against 109 s for 288 chunks). (2026-11-21)
- `tools/apply-biome-picks.js` refuses to write since the 2026-11-20 retarget: a run would have rewritten the 56 replacement injectors without `priority: 900`, brought back the 13 originals the retarget recycled and listed the balancer's `balance_*`, `retarget_*` and `rare_borealis_*` files as stale, while decision 0012 still called it "the way to change this" (the B-063 audit). Edit the injector folder by hand; `--check` only validates the picks. (2026-11-25)
- The router's `depth` is read only by the biome lookup and the aquifers' deep-dark rule, and it is negative above the terrain (water over ocean floors): a wrap that negates it must clamp first (`-max(depth, 0)`), or the cave windows match the ocean surface (7.25 points of surface share moved, caves run zones2). (2026-11-21)
- `/locate biome` searches a fixed range of about 6,400 blocks and it cannot be widened (vanilla `LocateCommand` calls `findClosestBiome3d` with radius 6400, read in the client srg jar): for a rare biome, teleport elsewhere (say 10,000 blocks away) and search again; write test steps that way. (2026-11-25, B-063 audit)
- Two launches with the same seed gave the same biomes and heights but different ores and blobs below Y 64 (cause unknown; not looked at again since). Before blaming a change for different land, compare two runs without it. (2026-12-03)
- Before removing biomes, check what reaches them through tags, not only names (`faetouched:ore_cinnabar` sits on `#c:is_badlands`, and a scan for biome IDs missed it), and search for tags by bare name: Longwings writes `#is_overworld` with no namespace, and a scan for `minecraft:is_overworld` missed it. (2026-11-04, 2026-11-05)
- **A feature places its blocks as the game does, so their `onPlace` runs:** a sponge that stood in for a clam in a test drank 65 blocks of the made sea, and the row counted them as part of the hollow (34 of gas, 99 of "air"). In a feature and its test use blocks that do nothing when they are placed. (2027-01-01)
