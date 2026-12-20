# Biome size field: can the overworld noise router be wrapped? (2026-11-19)

Scope: Faetouched, Minecraft 1.21.1, NeoForge 21.1.265. Jars are in `minecraft/mods/`. Vanilla data read from `C:\Users\Ace\AppData\Roaming\PrismLauncher\libraries\com\mojang\minecraft\1.21.1\minecraft-1.21.1-client.jar` ("client jar"). Scratch: `C:\Users\Ace\AppData\Local\Temp\claude\7f23f85d820ce32e\56a75e07-8059-4483-a959-460f955a1851\scratchpad\research-sizefield\`.
Marks: [C] confirmed from a file, [U] unconfirmed or inferred.

## Short answers

1. **Noise settings in effect [C].** Terralith 2.6.2 replaces `minecraft:overworld` noise settings AND the `minecraft:overworld` dimension. Each router field is a plain reference to a density function `minecraft:overworld/noise_router/<field>`, which is `add(0, X)` of: `temperature` -> `overworld/temperature`, `vegetation` -> `overworld/vegetation` (both `flat_cache(shifted_noise)`, noises `minecraft:temperature` / `minecraft:vegetation`, `xz_scale 0.25`), `continents` -> `overworld/effective_continentalness` (a spline of `overworld/continents`), `erosion` -> `overworld/erosion` (range_choice over `base_erosion`), `ridges` -> `overworld/ridges`, `depth` -> `overworld/depth`. The `noise_router/*` functions are referenced only by the noise settings. The terrain reads the REGISTERED functions (`overworld/continents`, `erosion`, `ridges`, `offset`, `factor`, `jaggedness`, `depth`, and for Terralith's special terrain `overworld/temperature`, `overworld/vegetation`), never the router fields. So wrapping the router field changes only what the biome source (and the other router users, see Q5) sees. Only Underground Rivers wraps router fields; nothing else does. Terrain is unchanged by a wrap of temperature, vegetation, erosion, ridges, continents.
2. **Lithostitched `wrap_noise_router` [C].** JSON: `type`, `dimension`, `target`, `wrapper_function`, optional `priority`, optional load predicate. The wrapper embeds `{"type":"lithostitched:wrapped_marker"}` where the original field value goes. Targets: barrier, fluid_level_floodedness, fluid_level_spread, lava, temperature, vegetation, continents, erosion, depth, ridges, initial_density_without_jaggedness, final_density, vein_toggle, vein_ridged, vein_gap. Lithostitched registers `lithostitched:mix` (`input`, `argument1`, `argument2`; input clamped to 0..1, result `a1*(1-t)+a2*t`), so `mix(a, b, t)` needs no vanilla add/mul/clamp. Also `select`, `shift`, `cellular`, `fast_noise`, `axis`, `floor`, `ceil`, `sin`, `cos`, `sqrt`.
3. **TerraBlender [C for mechanism, U for exact size].** The region is chosen from TerraBlender's OWN layered zoom grid (seeded `Area`, looked up at the quart x, z), not from any router field. Router climate fields are only used afterwards, to search the chosen region's parameter tree. So wrapping temperature/vegetation does NOT move TerraBlender region boundaries; it changes biome boundaries inside regions. Regions Unexplored uses Lithostitched regions (`AddRegionsEvent`), which use a Lithostitched cellular noise (`frequency 0.002`), also independent of the router.
4. **What drives patch size.** All six climate axes come from the router (depth too). In Terralith's list of 1,713 entries (107 surface land biomes), every land biome is constrained on temperature, continentalness and erosion, 100 on humidity, 99 on weirdness. A crude boundary-flux estimate gives temperature+humidity about 45% of boundary crossings, continentalness+erosion+weirdness about 55% (method and caveats below). So scaling only temperature and vegetation leaves roughly half the borders at the old size; scale erosion, ridges and continents too, they are safe (Q1). Depth is not safe (terrain offset).
5. **Pitfalls.** Lithostitched 1.8.1 applies the wrap per ServerLevel dimension (the earlier "applies to all dimensions" bug is fixed in the installed code). `flat_cache` does not make the climate read cheap: the biome source computes the function per quart sample (U, see Q5). Wrapping happens at RandomState creation, so a wrap needs a new world or at least a reload; existing chunks keep old borders.

## Q1 details

Quotes (all `[C]`, inside `Terralith_1.21.1_v2.6.2_Neoforge.jar`):

`data/minecraft/worldgen/noise_settings/overworld.json` (513 KB) noise_router:
```
"temperature": "minecraft:overworld/noise_router/temperature",
"vegetation": "minecraft:overworld/noise_router/vegetation",
"continents": "minecraft:overworld/noise_router/continents",
"erosion": "minecraft:overworld/noise_router/erosion",
"ridges": "minecraft:overworld/noise_router/ridges",
"depth": "minecraft:overworld/noise_router/depth",
"final_density": "minecraft:overworld/noise_router/final_density",
"initial_density_without_jaggedness": ".../noise_router/initial_density_without_jaggedness", ...
```
`data/minecraft/worldgen/density_function/overworld/noise_router/temperature.json`: `{"type":"minecraft:add","argument1":0,"argument2":"minecraft:overworld/temperature"}`. Same shape for vegetation, erosion (`overworld/erosion`), ridges (`overworld/ridges`), depth (`overworld/depth`), continents (`overworld/effective_continentalness`).

`.../overworld/temperature.json`:
```
flat_cache -> shifted_noise { noise: minecraft:temperature, shift_x: minecraft:shift_x, shift_y: 0, shift_z: minecraft:shift_z, xz_scale: 0.25, y_scale: 0 }
```
`.../overworld/vegetation.json`: same with `minecraft:vegetation`. `.../overworld/erosion.json`: `flat_cache(range_choice(input overworld/continents < -0.8, ...base_erosion remap...))`; `base_erosion.json` = `flat_cache(shifted_noise minecraft:erosion, xz_scale 0.25)`. `.../effective_continentalness.json`: `flat_cache(spline on overworld/continents, points (-0.91 -> -1.05), (-0.8 -> -0.8), derivative 1)`.

Vanilla (client jar, `data/minecraft/worldgen/density_function/overworld/`): `continents.json` = `flat_cache(shifted_noise minecraft:continentalness, xz_scale 0.25)`, `ridges.json` = same with `minecraft:ridge`, `depth.json` = `y_clamped_gradient(1.5 at -64 to -1.5 at 320) + overworld/offset`. Terralith does not ship `continents.json`, `ridges.json` or `depth.json`, so the vanilla ones apply.

Noise parameters (firstOctave, amplitudes): Terralith `temperature` -10 [1.3,0,1,0,1,1], `vegetation` -9 [0.909,1,0,1,0,1], `erosion` -10 [1,1,0,1,1] (Terralith jar `data/minecraft/worldgen/noise/`). Vanilla: temperature -10, vegetation -8, continentalness -9, ridge -7 (client jar). So Terralith retunes the climate noises.

Who reads which (grep of the Terralith jar):
- Terrain: `offset.json`, `factor.json`, `jaggedness.json` splines use coordinates `overworld/continents`, `overworld/erosion`, `overworld/ridges` (registry IDs, not router fields). `sloped_cheese` and `initial_density_without_jaggedness` use `overworld/depth`, `overworld/factor`, `jaggedness`. `final_density` reads none of the six router fields.
- Terralith extra terrain (`terralith:overworld/arch*`, `dune*`, `spike`, `skylands`, `special/caldera*`, `crater*`) reads `minecraft:overworld/temperature`, `overworld/vegetation`, `overworld/continents`, `overworld/ridges` by registry ID. Wrapping the router fields leaves those untouched.
- `effective_continentalness` is referenced only by `noise_router/continents.json`: a wrap of router `continents` cannot touch terrain.
- Other mods: grep of every jar in `minecraft/mods/` for `wrap_noise_router`, `wrap_density_function`, `noise_settings/overworld` found only Underground Rivers (below); nothing in `minecraft/kubejs/data`, `minecraft/datapacks`, `minecraft/config` wraps or overrides them. [C] (the grep tool could not open one `.kra` file in Effortless Building, irrelevant).
- Terralith's `data/minecraft/dimension/overworld.json` (1.38 MB) is a `minecraft:multi_noise` source with an explicit list of 1,713 `{parameters, biome}` entries (148 biomes), settings `minecraft:overworld`.

Underground Rivers 1.0.3, `data/underground_rivers/lithostitched/worldgen_modifier/wrap_temperature.json` (despite the name it targets vegetation), the only real example found [C]:
```json
{
  "type": "lithostitched:wrap_noise_router",
  "priority": 2000,
  "dimension": "minecraft:overworld",
  "target": "vegetation",
  "wrapper_function": {
    "type": "minecraft:range_choice",
    "input": "underground_rivers:parameters",
    "min_inclusive": 0.9, "max_exclusive": 1.1,
    "when_in_range": {
      "type": "minecraft:range_choice",
      "input": "minecraft:overworld/depth",
      "min_inclusive": 0.1, "max_exclusive": 64,
      "when_in_range": { "type": "minecraft:add", "argument1": 0.25, "argument2": { "type": "lithostitched:wrapped_marker" } },
      "when_out_of_range": { "type": "lithostitched:wrapped_marker" }
    },
    "when_out_of_range": { "type": "lithostitched:wrapped_marker" }
  }
}
```
It adds +0.25 to vegetation only below the surface (depth 0.1..64) inside river zones. Its siblings wrap `barrier`, `final_density` (`add(wrapped_marker, min(0.0002, underground_rivers:total))`) and the aquifer floodedness. The size-field wrapper must stay compatible with this: ours applies to the same `vegetation` target; order is by priority (below).

## Q2 details

Class `dev/worldgen/lithostitched/worldgen/modifier/WrapNoiseRouterModifier` (`lithostitched-1.8.1-neoforge-21.1.jar`), record codec read from bytecode [C]: `LoadPredicate.FIELD_CODEC` (optional load condition), `priority` (`PRIORITY_DEFAULT_CODEC`, default value not read [U]), `dimension` (resource key), `target` (`NoiseRouterTarget` serialized names listed in Q2 short answer), `wrapper_function` (`DF_REFERENCE`: an inline density function or a reference ID). There is NO `target_function` field in this codec; the jar's debug test file `overlay.debug_suite/data/test/lithostitched/worldgen_modifier/wrap_noise_router.json` still has one beside `target: final_density` (probably stale; whether unknown keys are ignored: [U]). `wrap_density_function` has `target_function` + `wrapper_function` (strings found in `WrapDensityFunctionModifier`); that one wraps a registered density function, which WOULD change terrain: do not use it on `overworld/temperature` etc.

How it applies [C]: `mixin/common/ChunkMapMixin.wrapNoiseRouter` wraps `RandomState.create(settings, noises, seed)` in the ChunkMap. It gets all `WrapNoiseRouterModifier`s, keeps those whose `dimension` equals `ServerLevel.dimension()`, and for each of the 15 router fields calls `WrapNoiseRouterModifier.modifyDensityFunction(target, original, list)`, then builds a new `NoiseRouter` and sets it into the settings. `modifyDensityFunction` filters by target, sorts ASCENDING by priority (`Comparator.comparingInt`), and folds: `DensityFunctionInjectorHelper.wrap(current, wrapper)`. `wrap` replaces every `wrapped_marker` in the wrapper with `current` (via `mapAll`), and merges via `MergedDensityFunction` when `current` is already merged. So lower priority = inner, higher = outer. Underground Rivers is at 2000: pick a priority below 2000 (and not equal) for the size field so UR's +0.25 acts on the blended value; whether that matters is the author's call. `original_marker` is the same trick for `wrap_density_function` targets (marker classes `WrappedMarkerDensityFunction`, `OriginalMarkerDensityFunction`).

The new router field is a separate function object. The registered `minecraft:overworld/temperature` (which terrain reads) is not changed. [C by structure: the wrapper embeds a HolderHolder of the original and only the router record is replaced]

Registered density function types (`LithostitchedBuiltInRegistries` strings and `LithostitchedDensityFunctions` factories) [C]: `mix(input, a, b)`, `select`, `shift`, `fast_noise`, `cellular`, `axis`, `ceil`, `floor`, `sin`, `cos`, `sqrt`, `wrapped_marker`, `original_marker`. Namespace is `lithostitched:` (confirmed for `wrapped_marker` by the UR file; the others follow the same registry [U for the exact prefix, very likely]).

`MixDensityFunction.compute` bytecode: `t = input.compute(ctx); if t <= 0 return a1; if t >= 1 return a2; return a1*(1-t) + a2*t`. So `lithostitched:mix` with `input` = a 0..1 size weight is exactly `a + (b-a)*clamp(t)`. Vanilla alternative: `add(a, mul(add(b, mul(-1, a)), clamp(t, 0, 1)))`: works but computes `a` twice.

Sketch of one wrapper (untested, [U]): `size01 = clamp(add(0.5, mul(K, noise faetouched:size_field xz_scale S)), 0, 1)`; fine = shifted_noise of minecraft:temperature with `xz_scale` 2x or more of 0.25 (higher scale value = smaller patches), normal = `wrapped_marker`, broad = `xz_scale` 0.25/4. For three scales, nest two `mix` calls (small<->normal by one half of the size field, normal<->broad by the other). The new noise needs a `data/<ns>/worldgen/noise/size_field.json` (firstOctave about -12 or lower), standard datapack noise: [U] not checked against vanilla source here. Wrap the result in `flat_cache` yourself: the cheap-read claim is not automatic (Q5).

Caveat on the blend [U, maths]: crossfading two noise values of different scale gives smaller variance than either (the average of two independent unit-variance values has variance 0.5 at t = 0.5). Climate values then bunch toward 0 in the transition zones, which favours the middle-climate biomes there. Using the same noise at different `xz_scale` (not different noises) reduces this near the origin but not far from it; a variance-restoring factor (about 1/sqrt(t^2+(1-t)^2) when independent) would be needed to avoid it.

## Q3 details

TerraBlender 4.1.0.8 [C unless marked]:
- `mixin/MixinMultiNoiseBiomeSource` wraps `getNoiseBiome(x, y, z, sampler)`: calls `sampler.sample(x,y,z)` (the router-based `Climate.Sampler`) and then `IExtendedParameterList.findValuePositional(targetPoint, x, y, z)`.
- `mixin/MixinParameterList.findValuePositional`: `uniqueness = getUniqueness(x, y, z)`, which is `uniqueness.get(x, z)` on a `terrablender.worldgen.noise.Area` (layered zoom of a seeded `InitialLayer` that picks a region by weight); then `getTree(uniqueness).search(targetPoint)`. The region lookup does not call the Sampler.
- `LayeredNoiseUtil.createZoomedArea`: FUZZY zoom x1, NORMAL zoom x3, NORMAL zoom x `overworldRegionSize` (loop = one doubling per count). Here `overworld_region_size = 4` (`minecraft/config/terrablender.toml`), so 1+3+4 = 8 doublings: one initial cell becomes about 256 quart cells, about 1,000 blocks, with jittered edges [U on the exact initial cell size and quart-vs-block units; the doubling count is [C]].
- Regions registered in this pack (`minecraft/logs/latest.log`, 2026-11-19 14:19): `minecraft:overworld` (index 0, vanilla weight `vanilla_overworld_region_weight = 6`, here wrapping Terralith's list), `biomesoplenty:overworld_primary/secondary/rare`, `biomeswevegone:region_0/1/2`, `yungscavebiomes:overworld`. 
- So: wrapping temperature/vegetation changes the target point that is searched inside each region (patch borders inside a region scale), while the region boundaries (about 1,000-block cells) stay. Biome diversity per cell is therefore not changed by the wrap, only the patch size inside the cell. With patch sizes up to 4x of 369 blocks (about 1,500) the broad patches are larger than a TerraBlender cell, so a broad patch inside a region will be cut at the region border: the "massive" tail would be capped by the TerraBlender region size for BOP/BWG biomes ([U inference; the author could raise `overworld_region_size` to compensate, which enlarges every region]).
- Regions Unexplored 0.6.3 registers through Lithostitched `AddRegionsEvent` (`net/regions_unexplored/lithostitched/RULithostitched.class`, `registry/data/RURegions.class`), not TerraBlender (no `terrablender` string in the jar). Lithostitched's region config `data/lithostitched/lithostitched/fast_noise_config/region/overworld.json`: `cellular, frequency 0.002, salt 304658814, euclidean, cell_value, jitter 1`: its own FastNoise, independent of the router. Cell size at 0.002 is about 500 units if the coordinates are blocks [U].
- Lithostitched's `InjectorBiomeSource.getNoiseBiome` (injectors, RU regions) also calls the same `Climate.Sampler.sample`, so injected biomes also use the wrapped climate.

## Q4 details

Method [C for data, U for weighting]: `scratchpad\research-sizefield\stats.js` and `flux.js` on a copy of Terralith's dimension file (`terralith-overworld-dim.json`). Surface entries = depth range containing 0 (1,699 entries, 134 biomes); surface land = continentalness lower bound >= -0.19 (1,265 entries, 107 biomes). Constraint counts are useless as a discriminator: every land entry is narrower than the full axis on temperature, continentalness and erosion; 98% on humidity, 97% on weirdness. Mean entry width as a share of the axis: temperature 0.19, humidity 0.24, continentalness 0.22, erosion 0.24, weirdness 0.23.

Boundary-flux estimate: 6,000 random land points (temperature, humidity, erosion, weirdness as sum of two uniforms in -1..1; continentalness uniform from -0.19 to 1), nearest entry by squared distance to the parameter intervals (the RTree metric, without the depth term), then +0.04 on one axis and count biome changes: temperature 26%, humidity 19%, continentalness 13%, erosion 25%, weirdness 18% (of all changes). Temperature + humidity = 45%; the other three = 55%. Caveats [U]: equal step on each axis ignores that the axes' noises change at very different speeds per block (ridge firstOctave -7 has the shortest wavelength, so weirdness borders are probably even more frequent per block than shown), the sampling distribution is a guess, and Lithostitched/TerraBlender injectors add narrow entries. Conclusion: scaling only temperature and vegetation will visibly resize at most about half the borders; wrap erosion, ridges, and continents as well (all three are biome-only in this pack, Q1) to get the full effect. The biome-distribution proposal itself notes weirdness-sliced Twilight biomes are 73% thin: those only respond to a `ridges` wrap.

`depth` router (y gradient + `overworld/offset`, terrain-derived) should be left alone; its biome effect is underground/surface layering, not patch size.

## Q5 details

- Dimension scoping [C]: the ChunkMapMixin filters `modifier.dimension() == serverLevel.dimension()`. A web changelog says an earlier release fixed "wrap_noise_router applying to all dimensions" (search result, Modrinth Lithostitched version page; not opened, [U]).
- Other consumers of the router fields [U, vanilla knowledge, no vanilla source on disk to check]: the climate sampler for biomes, `RandomState` surface-system noise via `depth`, and `NoiseBasedChunkGenerator` structure/placement checks. Temperature/vegetation/continents/erosion/ridges are used by vanilla only for the `Climate.Sampler`, plus the biome-compat conditions such as `minecraft:noise_threshold`/`vertical_gradient` which use noises not the router. Biome Replacer, Better Caves, Yung's Cave Biomes read biome results, not router fields (not checked).
- Caching [U]: `flat_cache` is a `Marker`; inside a `NoiseChunk` it becomes a 4x4 cell cache, but the biome source calls the router through `Climate.Sampler.sample` with a single-point context, where a Marker just computes its argument. I could not confirm this against vanilla bytecode: the client jar here has obfuscated class names (`RandomState`, `DensityFunctions$Marker` not found by name). Expect the cost of the wrapped climate to be the cost of the full composite per quart-sample (3 climate reads + noise); a 3-scale blend is about 4x the noise reads of today's temperature/vegetation. Biome sampling is per 4x4x4 cell but the climate fields are `y_scale 0`, so cost is dominated by horizontal sampling. Measure in game.
- Terralith and the wrap: terralith's flat_cache(shifted_noise) shares the registered functions with its terrain features; our wrap must NOT touch them (use `wrap_noise_router`, never `wrap_density_function` on `overworld/temperature`).
- Web search (2026-11-19) found no Lithostitched issue about wrap_noise_router with TerraBlender/Terralith. Minecraft Wiki "Noise router" (via mirror) states temperature/vegetation do not shape terrain (consistent with Q1). A Tectonic issue (tectonic/issues/222) reports edits to copied noise router files having no effect (a pack override precedence problem, not a wrap issue). Lithostitched 1.8.0 changelog: fixed a surface-rule corruption with RU 0.6 + TerraBlender (the Rereference modifier in the jar patches this; irrelevant to wraps).

## Unconfirmed list

1. Default `priority` of `wrap_noise_router` (the `PRIORITY_DEFAULT_CODEC` value was not read).
2. Whether `target_function` (present in the debug test JSON) is ignored by the 1.8.1 codec.
3. Exact `lithostitched:` prefix for `mix`/`select` (strings confirmed, only `wrapped_marker` seen in use with the prefix).
4. Vanilla behaviour of `RandomState`/`Marker`/`flat_cache` for biome queries (client jar names are obfuscated; no decompiled vanilla source in `reference/`).
5. TerraBlender region cell size in blocks and Lithostitched region cell units (quart vs block); the 8 doublings are confirmed.
6. Whether datapack-defined noises (`worldgen/noise/size_field.json`) are instantiated by `RandomState`: standard vanilla behaviour but not checked here; also whether `faetouched` data can live in `minecraft/kubejs/data` or a datapack for this (the pack's `Lithostitched` modifiers load from `data/<ns>/lithostitched/worldgen_modifier/`, per the UR path).
7. The size of the blend variance effect and the real per-block boundary weighting of the axes (the flux numbers are a rough estimate; a real measure needs the patch survey tool run with and without the wrap).
8. Performance of a multi-scale climate read.
9. Mod interactions not read: BWG/BOP biome parameter lists (BOP/BWG data is injected through TerraBlender regions and their own parameter points, not counted in Q4 which uses Terralith's list only).