# Unium 2.0.1's distant terrain and Dynamic Trees

Written 2026-12-13 by session 030bcab1 from a researcher's reading of the two jars (bytecode only; nothing was run). Asked by the suite's plan session for the author, who flew new land and saw no Dynamic Trees in the distance.

## Short answer

- Real chunks are not the problem. Dynamic Trees 1.7.2 places its trees inside the normal features step, so every real chunk arrives with its trees.
- What lacks trees is Unium's distant preview, the stand-in ground drawn beyond the real chunks. It does sketch tree crowns, but it works out where from each biome's vanilla tree features, and Dynamic Trees removes those and adds one feature of its own that Unium does not recognise.
- Unium then falls back on learning from real chunks it has seen. That can switch crowns on in a Dynamic Trees biome, but only after enough chunks of that biome were seen, and only if leaves top at least 18% of the columns it looked at.
- Even when crowns show, they are one of three stock blobs on a one-block trunk, in the learned leaf block. They never have Dynamic Trees' shapes.
- A small patch may exist (one hook of ours in Faetouched Fixes), but the cause is not proven. One look in game settles it (last section). Previews that look like Dynamic Trees are not a small job.

## How Unium's preview decides (read from `unium-neoforge-1.21.1-2.0.1.jar`)

- Next to C2ME the previews come from `PreviewTerrain`/`SharpTerrain` (heights only); `RawTerrain` is off in companion mode.
- `PreviewTerrain` calls `BiomePreview.paintCanopy`. Crowns go on a hash grid: a 1x1 trunk and a leaf blob in one of three fixed shapes (`CONIFER_CROWN`, `SLENDER_CROWN`, `BROAD_CROWN`).
- The only switch is `Switches.on("previewTrees")`: `-Dunium.previewTrees=false` turns crowns off. No key in `unium-common.toml` touches them, and no tag or data file is read for them.
- Each biome has a `BiomePreview$Profile`: leaf and log block states, a canopy fraction, a crown height.
  - **Seed:** `seedFromBiome` walks the biome's VEGETAL_DECORATION features and keeps only those whose config is a `TreeConfiguration`.
  - **Learning:** `BiomePreview.observe(LevelChunk)`, called from `Previews`, looks at 14x14 columns of every second real chunk sent to a player, reads the WORLD_SURFACE heightmap and counts blocks in `BlockTags.LEAVES` and `BlockTags.LOGS`.
  - **Gate:** `Profile.canopyActive()` needs the switch, a learned leaf block and a canopy fraction of at least 0.18; `publish()` needs at least 8 leaf observations before it sets the leaf block and crown height.
- Unium holds no Dynamic Trees code (0 hits for `dynamictrees` and `dtteam`).

## When Dynamic Trees places trees (read from `dynamictrees-neoforge-1.21.1-1.7.2.jar`)

- Biome modifier `dynamictrees:add_dynamic_trees` adds placed feature `dynamictrees:dynamic_tree` (and `dynamictrees:cave_rooted_tree`) to VEGETAL_DECORATION. `dynamictrees:run_feature_cancellers` strips the vanilla tree features.
- `DynamicTreeFeature` is a `Feature<NoneFeatureConfiguration>`; its `place` takes the chunk's Poisson discs and generates the trees inside the normal FEATURES status. No deferred hook was found.
- So the seed finds nothing in a Dynamic Trees biome: no `TreeConfiguration` is left.
- Learning can still work: Dynamic Trees puts `#dynamictrees:leaves` into `minecraft:leaves` and `#dynamictrees:branches` into `minecraft:logs`.

## Flight and pre-generation

- `flightNoWait` makes the server treat chunks that are not yet full as air for a creative flier. It generates nothing at a lower status.
- Loading ahead of the player is ordinary chunk tickets (`playerTicketSlots`, `chunkyInFlight`, `prefetch`; `prefetch` is false here). Those chunks are real and complete.

## Fix options

| Option | What it takes | Size | Risk |
|---|---|---|---|
| Unium setting or JVM switch | None exists that helps; the one switch turns crowns off | - | - |
| Tag or data file | None is read; learning already uses the leaves and logs tags, which Dynamic Trees fills | - | - |
| Hook in Faetouched Fixes into `space.yuna.boost.BiomePreview$Profile` | Lower the 0.18 gate (`canopyActive`/`publish`), or seed a leaf and log block when the biome carries `dynamictrees:dynamic_tree` (`seedFromBiome`). Applied at runtime, pinned to Unium 2.0.1; Unium's jar is not changed | Small: one mixin, about 30-60 lines | Low to medium: private classes of a closed jar, so it breaks on a Unium update; which leaf block to seed per biome is a guess; worth it only once the cause is confirmed |
| Stand-ins with Dynamic Trees' shapes and species | An imitation of its species choice and branch growth | Not small | High |
| Report to Unium's author | Ask for profiles seeded from `dynamictrees:dynamic_tree`, or a lower gate | None for us | None |

## What the author should check in game

Stand in a Dynamic Trees forest for a minute, then fly out over more of the same biome and look at the far ground.

- Blob crowns appear on it: the preview works and the complaint is that they are not Dynamic Trees' shapes, or that they come late. The hook can make them come sooner; it cannot change their shape.
- No crowns even then: the 0.18 gate (or the learning) is failing for that biome, and the hook is the likely fix.
- Naming the biome, with a screenshot of the far ground, is enough.

## Not confirmed

- Nothing was run. The 0.18 gate against real Dynamic Trees densities is untested.
- How Dynamic Trees' leaf and branch states draw as a stand-in block.
- `paintCanopy`'s skips (steep ground, water) and the other constants were not read.
- Whether Dynamic Trees' canceller catches every vanilla tree variant; whether DT Plus, the Terralith addon or other addons change the feature or the modifiers.
