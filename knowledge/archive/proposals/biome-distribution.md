---
type: Proposal
title: Biome distribution
description: Adopted. How to give every land biome about an equal share of the overworld, with patches from small (at least 50 blocks to the thinnest edge, 1 in 10) to massive (about 3x today's typical width, about 1,100 blocks, about a quarter of the land: 1 in 18 to 28 patches; the permanent PC reaches about 2.15x), then smaller pools of a random biome (splotches, stripes, rounds) inside larger patches. No Tectonic, terrain later. A size field blending the climate noise at several scales, region weights, a generated balancer of climate slices and generated pools, each measured in test worlds. Steps 1 to 5 are built and applied (2026-11-19 to 22).
tags: [worldgen, biomes]
status: draft
verdict: adopted
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:09Z }
files: [../../../minecraft/kubejs/server_scripts/zz_biome_patches.js, ../../../tools/biome-patches.js, ../../../prototypes/biome-size/build.js, ../../../minecraft/kubejs/data/faetouched/worldgen/noise/size_field.json, ../../../minecraft/config/terrablender.toml, ../../../minecraft/kubejs/data/faetouched/lithostitched/biome_injector/pool/pool_000.json, ../../../minecraft/kubejs/data/faetouched/worldgen/density_function/pool/cell.json, ../../../minecraft/kubejs/data/faetouched/worldgen/noise/pool_edge.json, ../../../prototypes/biome-pools/build.js]
mods: { lithostitched: "1.8.1", terrablender: "4.1.0.8", terralith: "2.6.2", biomesoplenty: "21.1.0.14", biomeswevegone: "2.6.4", regions_unexplored: "0.6.3", kubejs: "2101.7.2-build.381" }
sources:
  - id: share
    resource: ../../../minecraft/local/visualizer/biome-share.json
    title: The /biomeshare sample from the slice-2 world, 2026-11-18 (611,524 points, radius 50,000, 10x10 tiles; replaced by each run)
  - id: tuning
    resource: /proposals/worldgen-tuning.md
    title: How far worldgen can be tuned (the ladder, the zone mechanism, Lithostitched's types read from the jar)
  - id: litho
    resource: ../../../minecraft/mods/lithostitched-1.8.1-neoforge-21.1.jar
    title: Lithostitched 1.8.1, its injector, density function and modifier types (read with javap for the tuning proposal, 2026-11-04)
  - id: tbconfig
    resource: ../../../minecraft/config/terrablender.toml
    title: TerraBlender config (region size 6 since 2026-11-20, 4 before; vanilla overworld region weight 6)
  - id: bopconfig
    resource: ../../../minecraft/config/biomesoplenty/generation.toml
    title: BOP region weights (primary 10, secondary 8, rare 2)
  - id: bwgconfig
    resource: ../../../minecraft/config/biomeswevegone/world_generation.json
    title: BWG region weights (three regions of 8)
  - id: ruconfig
    resource: ../../../minecraft/config/regions_unexplored/common.json
    title: Regions Unexplored biome groups and placements, each with a weight over the vanilla slots it can replace
  - id: d0012
    resource: /decisions/0012-disabling-biomes.md
    title: Decision 0012, the disabled biomes and the injector folder
  - id: twilight
    resource: /proposals/twilight-biomes-overworld.md
    title: Twilight biomes in the overworld, placed by replace_partially slices of weirdness
  - id: vision
    resource: /design/vision.md
    title: Faetouched vision (the pillars)
---

# The question

The author's goal (2026-11-19), for B-031 and the iterative redo of the distribution that [0012](/decisions/0012-disabling-biomes.md) left open:

- **Even:** approximately equal shares for every land biome, for now. Rarity can be tuned later.
- **High variance, large scale:** big biomes, so a journey crosses distinct country rather than a patchwork, and one area can look very different from the next.
- **Sizes on a bell curve:** a biome's patches range from small to massive, medium the most common, the extremes rare. The tuning proposal's "rare oversized biomes" become the massive tail.
- **Pools, a second step:** smaller areas of a biome inside a larger patch, always smaller than their host, in any shape: a splotch, a stripe, a round.

This proposal builds nothing. Mechanisms marked "confirmed" were read in the jars for [How far worldgen can be tuned](/proposals/worldgen-tuning.md); when it was written (2026-11-19) nothing here had been tried in game.[^tuning] The steps built since were measured in test worlds and on the headless server: see each step.

# Verdict (2026-11-19)

**Adopted** by the author, with the answers below; it is B-031's work. Step 1, the patch survey, starts at once.

# The author's answers (2026-11-19)

| Question | Answer |
|---|---|
| Tectonic first? | **No Tectonic**: the author looked at it and doesn't think it's worth adding. **Terrain adjustments come separately, later**, once biome generation is solved; the massive tail gets no terrain of its own for now |
| Smallest patch | **At least 50 blocks from the middle to the thinnest edge** of the shape (about 100 blocks across at its narrowest); **1 patch in 10** is small |
| Largest patch | **About four times larger than an average biome today; 1 patch in 50**; after step 2's spec check, **about three times the width** (the author, 2026-11-19), the most the terrain-safe route gives. Massive stays rarer than small, as its scale requires. **Four times the width** (about sixteen times the area), the author confirmed |
| Pools | **A completely random biome** for each pool, not chosen pairs; Claude drafts the shapes; **the 50-block floor holds for pools too** (waived for the blob shape, the author's choice, 2026-11-21: 70 of 82 pools fall under it; see Step 5) |
| The share band | Claude's choice: see step 3 |

# Where it stands

From the last `/biomeshare` (611,524 samples within 50,000 blocks, oceans included, in 10x10 tiles of 10,000 blocks):[^share]

| | Share of land |
|---|---|
| Land biomes | 117; an equal share is about **0.85%** each |
| Largest | `regions_unexplored:grassland` 5.96%, `biomeswevegone:skyris_vale` 5.33%, `biomeswevegone:allium_shrubland` 3.89%: about seven times an equal share |
| Median | 0.37% |
| Smallest tenth | under 0.04%: most of Terralith's kept biomes, about a fiftieth of an equal share |
| Patchy | 18 biomes appear in fewer than half of the 100 tiles |
| By mod | BWG 33%, RU 28%, BOP 20%, Twilight 11%, Terralith 4.6%, vanilla 2.5% |

Largest to median is 16 to 1. The shares are the sum of three layers, so each needs its own lever. **Patch sizes aren't measured yet:** `/biomeshare` counts samples, not connected patches, and its 128-block step can't see a patch 100 blocks wide. "Today's average biome" needs measuring first (step 1).

# What decides a biome's share

1. **Regions.** TerraBlender splits the overworld into large regions, each one mod's complete climate table, picked by weight: the vanilla region, which Terralith fills here, has weight 6; BOP has 10, 8 and a rare 2; BWG three regions of 8.[^tbconfig][^bopconfig][^bwgconfig] Regions Unexplored places its biomes through its own config instead, as groups with weights over the vanilla slots each can replace.[^ruconfig] This layer sets each mod's total: Terralith's 4.6% across about 46 kept biomes comes from one region of weight 6 against 40 of other weights.
2. **Climate boxes.** Inside a region, each biome owns a box in the six climate dimensions (temperature, humidity, continentalness, erosion, weirdness, depth). Its area is how much of the world's noise lands in that box. The noise isn't uniform, so a box in the middle of a range takes far more ground than one at an edge; that's why peaks, canyons and oases are near zero.
3. **Injectors.** Lithostitched's `replace_partially` (confirmed, in use for the [Twilight biomes](/proposals/twilight-biomes-overworld.md)) hands a slice of one biome's box to another, by any climate range; `replace_fully` is 0012's disabling.[^litho][^twilight]

# The plan

Worked from the top down, as the tuning proposal's ladder says: each step is measured on the one above it. The terrain stays as it is (vanilla's shape under Terralith's settings) throughout.

| Step | Lever | What it does | Confirmed? |
|---|---|---|---|
| 1. Measure patches | A patch survey: `/biomeshare` with a fine step over a smaller area, grouping samples into connected patches | Today's average patch size, the size curve, slivers; the yardstick for "four times" and for each later round | To build; the sampling already works |
| 2. Size range | `wrap_noise_router` on `temperature` and `vegetation`: the climate noise at several scales, blended by a slow size field | Patches from small to massive on the author's curve, without moving land | Types confirmed; the blend untried |
| 3. Mod totals | Region weights in the four configs | Each mod's land roughly proportional to its kept biomes | Config keys confirmed |
| 4. Biome shares | Generated `replace_partially` slices | Moves area from over-share biomes to under-share ones with a similar climate | Mechanism confirmed and in use |
| 5. Pools | Generated injectors with a shape noise as parameter | Smaller areas of a random biome inside larger patches: splotches, stripes, rounds | Types confirmed; the combination untried |
| 6. Iterate | A new world, `/biomeshare` and the survey each round | Two or three rounds to within the band | In use |

**Why size comes before shares:** changing the climate noise's scale should mostly change how many separate patches a biome forms, more than its total area; that's expected from how the noise works, not measured. Either way, shares are measured at the final sizes.

## Step 1: measuring patches

A patch is a connected run of one biome. A survey samples a square of, say, 8,000 blocks at a 16-block step (250,000 points), joins neighbouring samples of the same biome into patches, and reports each patch's area and its narrowest width (twice the largest circle that fits, found by eroding the patch). From that:

- **Today's average patch**, by width and by area: the yardstick for "four times larger".
- **The size curve:** how many patches fall in each width band, so each round can be compared with the target below.
- **Slivers:** patches thinner than 100 blocks. Multi-noise placement makes some at three-way borders whatever the scale, so the survey counts them, and a later cleanup can absorb the worst into a neighbour.

**Built (2026-11-19), run 2026-11-19 (first run and baseline below):** `/biomepatches [half] [step]` (`minecraft/kubejs/server_scripts/zz_biome_patches.js`, op only) samples a square around the caller with the same calls as `/biomeshare` (defaults: 8,000 blocks every 16, 251,001 samples, about 7 s at `/biomeshare`'s rate of 611,524 in 16.4 s) and writes `minecraft/local/visualizer/biome-patches.json`. `node tools/biome-patches.js` joins the samples into patches (water, rivers, beaches and caves only bound them), measures each patch's equal-area width, inscribed radius and the share thinner than twice the floor (an opening by the floor), leaves out patches cut by the square's edge, and writes `reference/research/biome-patches.{md,json}`; `--baseline <report>` compares a later round with this first one. Tested on a synthetic grid of known shapes (a disc 800 wide measured 800 with a 392-block inscribed radius, a 48-block stripe came out a sliver, a dumbbell's 16-block neck its thin part); its control caught a half-step slip that made a smaller floor mark more as thin, now fixed.

**The first run (2026-11-19, at Y 64), not a baseline:** 251,001 samples around spawn in 5.5 s, 132 biomes; 4,748 land patches with a median width of 31 blocks and a mean of 60, while a random point of land sat in a patch 295 blocks wide; 93% of patches were slivers and 60% of land lay in parts thinner than 100 blocks. Two things skewed it: **6.2% of samples were cave biomes** (Terralith's, dripstone, RU's redstone caves), because Y 64 is underground beneath high ground, and they cut surface patches apart; and **borders are ragged**: the largest biomes had the most crumbs (`twilightforest:firefly_forest` 422 patches under 100 blocks, `biomeswevegone:skyris_vale` 247), 1,753 of them a single sample. So the survey now samples each column at its surface (the generator's `getBaseHeight`), and joins patches 8-connected by default (a crumb touching its body at a corner belongs to it: 3,090 patches instead of 4,748 on the same grid; `--connect 4` for the old count). Counting patches by number will still be dominated by crumbs, so the size classes should be read from the share of land in each width band, or from patches above the floor; the rerun decides. `/biomeshare` samples at Y 64 too, so its shares include about 6% of cave biomes; it should move to the surface before step 4's rounds.

**The baseline (2026-11-19, at the surface):** [biome-patches.md](../../../reference/research/biome-patches.md), kept as `reference/research/biome-patches-baseline-2026-11-19.json` for `--baseline`. 251,001 samples around spawn, 129 biomes, cave samples down to 0.05%; it took **237 s** (about 0.94 ms per sample, so the game paused for four minutes; the cap is now 400,000 samples).

| Measure | Today |
|---|---|
| Land patches inside the square | 2,649 (8-connected) |
| Width of the patch a random point of land is in | **369 blocks**: today's typical biome |
| Patch widths | median 51, mean 86, 90% under 195, largest 984 |
| Slivers | 88% of patches, though only 9% of land is in patches under 100 blocks wide |
| Land in parts thinner than 100 blocks | **54%** |
| Land by width band | under 100: 9%; 100-200: 21%; 200-400: 35%; 400-800: 26%; 800-1,600: 9% |

What it means for the plan:

- **"Today's average biome" is the area-weighted width, 369 blocks;** the plain mean (86) is pulled down by border crumbs. So **massive is about 1,500 blocks across** (four times the width), and small patches are those near the floor. (After step 2's spec check the target became about 3x, around 1,100 blocks: see Still open.)
- **Size targets read by share of land**, not by patch count: crumbs are three-quarters of all patches but under a tenth of the land. The author's "1 in 10 small, 1 in 50 massive" becomes a target per width band, checked against this table each round.
- **The floor is far from met today:** over half the land lies in parts thinner than 100 blocks. Borders are ragged at this scale, and the worst are the Twilight biomes placed by narrow **weirdness** slices (73% thin; `twilightforest:firefly_forest` 98%, 171 of its 172 patches slivers), against 52% for the rest. Weirdness is the fastest-changing climate noise, so a thin slice of it draws winding bands. Step 2's larger scales should widen all of this (crumbs grow with the noise), and each round's survey says by how much.
- **The balancer slices by slow noises:** temperature and humidity, not weirdness, so its moves come out as broad areas. The Twilight biomes' weirdness slices are to be redone the same way in step 4.

## Step 2: sizes on the author's curve

A patch's size comes from how fast the climate noise changes underfoot: the same noise read at half the frequency gives patches about twice as wide. So:

- **A size field:** a very slow noise across the world. Its values cluster around the middle, as noise values do, which gives the bell curve: most of the world reads "medium", less reads "small" and least reads "massive".
- **The climate read at several scales:** the wrapped `temperature` and `vegetation` blend a fine, a normal and a broad version of the same noise, weighted by the size field.
- **The target, in patches** (by count, not area):

| Class | Share of patches | Size |
|---|---|---|
| Small | 1 in 10 | At least 50 blocks from the middle to the thinnest edge |
| Medium | about 88 in 100 | Between, centred on today's average or a little above it ("large scale") |
| Massive | 1 in 50 at first; 1 in 18 to 28, about a quarter of the land (the author, 2026-11-19) | About four times today's average width at first; about 3x the typical width, around 1,100 blocks (the author, 2026-11-19, after step 2's spec check; the permanent PC reaches about 2.15x) |

- **The thresholds are tuned, not computed:** where the size field crosses into "small" and "massive" sets those shares of patches, and each test world's survey says how far off they are. A massive patch covers so much ground that, at 1 in 50 by count, it can still hold around a quarter of the land (with four times the width, each covers about sixteen average patches); the survey reports area by class too.
- **Smooth in between:** the blend changes gradually, so massive country shades into ordinary country rather than ending at a line.
- **Every biome can take any size:** the field doesn't know biomes. Per-biome leanings are a later touch if wanted.

**Untried, and the main risk of the whole plan:** blending noise at different scales can stretch or pinch biomes where the field changes fast, and how Lithostitched's wrap behaves beside TerraBlender's regions is undocumented.[^tuning] A prototype in `prototypes/` with one test world per setting comes first; the author judges the look from shots before anything is balanced on top.

## Step 3: mod totals and the retarget (2026-11-20)

Measured on the headless server with `/biomeshare` at the surface (611,524 samples over 100,000 blocks, seed 7637826658531608882, the permanent PC in; scripts in `prototypes/biome-size/step3/`, runs in `minecraft/local/size-tests/share-*`, git-ignored). Counts are over the **109 kept surface land biomes**: land by the biomes' tags (`is_ocean`, `is_beach`, `is_stony_shores` but for RU's cliff biome `chalk_cliffs`, `is_river`, `is_cave`, `is_underground` out, and Alex's Caves' biomes, which carry no cave tag, so `minecraft:stony_shore`, BWG's `lush_stacks` and `basalt_barrera`, RU's `hyacinth_deeps` and `rocky_reef`, BOP's `glowing_grotto` and `spider_nest` don't count), Terralith's `warped_mesa` and `mirage_isles` included though their shares round to 0%.

- **Before:** 38 of 109 within 0.5-2x of an equal share, 53 under, 18 over. By mod (a name-based count): BWG 1.63x its fair share of land, RU 1.49x, BOP 1.07x, Twilight 1.13x, Terralith 0.24x, vanilla 0.53x.
- **Region weights are a weak lever.** Four probes (vanilla region x4, BOP x2, BWG x0.5, base) fitted how much of each region's area each mod gets: inside the vanilla region, which Terralith fills, BWG (20%) and RU (18%) hold more land than Terralith (11.5%), because 0012's replacements hand 56 of its 83 targets to RU (20), BWG (21) and BOP (15). The best weights found lift Terralith only to about 0.6x. YUNG's Cave Biomes adds a fixed TerraBlender region (weight 3, vanilla surface biomes). Weights unchanged.
- **The retarget (the author chose it, 2026-11-20; the goal is an even share per biome, not per mod):** a run with every 0012 replacement switched off measured each slot's natural area, and a hand-picked table moved 23 slots to under-share biomes of a similar look, the big ones split by weirdness into slices with `replace_partially` (plains into eight; 11 targets in 33 slices). A first confirming run fell about ten biomes short of its forecast (equal-width slices, below); the second, with slices of equal measured mass, matched its forecast within one biome: **75 of 109 within 0.5-2x**, 26 under, 8 over; no disabled biome shows. Applied 2026-11-20 (`retarget_*.json` in the injector folder; six originals keep their unchanged targets, thirteen were recycled).
- **One replacement is also a target, on purpose:** `minecraft:dark_forest` fills a slice of `minecraft:forest` and is itself the target of Twilight's partial rules. Lithostitched 1.8.1 tries partial rules once (first match wins) and runs full rules on the result, so those forest patches stay vanilla dark forest, as the run measured; it doesn't chain into Twilight's biomes.
- **Learned:** weirdness is close to normal with sd 0.36, so equal-width slices leave the outer ones nearly empty; some slots sit off-centre (`old_growth_spruce_taiga` 81% below zero). RU's `clover_plains`, which RU places over `minecraft:plains`, vanished once partial rules took plains, so it is one of plains' slices now.
- **Left for step 4:** the eight still over 2x are `firefly_forest` 3.7x, `allium_shrubland` 3.1x, `shrubland`, Twilight's `forest`, `rainforest`, `weeping_witch_forest`, `prairie` and `silver_birch_forest`. Some can be trimmed by slots: `silver_birch_forest` gets most of its area from the `minecraft:birch_forest` and `terralith:birch_taiga` replacements, and Twilight's `forest` and `firefly_forest` from Twilight's partial rules on `minecraft:forest`; the others are placed directly and need partial replacements of their own boxes. Most of the 26 under are rare by design (Terralith's skylands, `amethyst_canyon`). Plains' eight narrow bands may draw stripes or patches under the 50-block floor: a patch survey checks it.

## Step 4: a generated balancer

**Applied 2026-11-20 (the author's calls: the floating-island skylands, `mirage_isles` and `mushroom_fields` stay rare; `warped_mesa` is treated like any other; trim everything over 1.5x this round):** 20 donor biomes give weirdness slices to 33 recipients of a similar look, measured on the headless server over the same 109 surface land biomes: **102 within 0.5-2x** (was 75), 7 under (the five kept rare, Twilight's `fire_swamp` 0.04 and RU's `fungal_fen` 0.36), none over 2x, five at 1.5-1.7x (`shrubland`, `sunflower_plains`, `highland_fields`, `flower_fields`, `joshua_desert`); no disabled biome shows. Each donor is carved where its ground comes from: a 0012 slot rule (a new partial rule on that target), a Twilight partial rule (its range narrowed: `firefly_forest`, `forest` and `spooky_forest` of [Twilight biomes](/proposals/twilight-biomes-overworld.md)), or, for a biome its mod places directly, a partial rule on its own climate box. Rules: 43 `balance_*.json` and eight rewritten files in the injector folder; scripts in `prototypes/biome-size/step4/`. **Learned:** slicing one biome moves its neighbours (Lithostitched picks the nearest climate point, so new partial rules shift nearby borders): `fungal_jungle` fell from 0.52 to 0.14 untouched and `shrubland` swung from 1.19 to 2.01 as `prairie`'s cut changed, so it took three confirming runs; and a partial rule on a biome Regions Unexplored places itself (`joshua_desert`) had no effect. The plan as first written follows.

Like `tools/apply-tree-hosts.js` and `tools/apply-biome-picks.js`, a tool that reads data, writes files and refuses what doesn't fit:

- **In:** the latest `/biomeshare`, each biome's climate (the export), and a table of targets (equal shares now, the author's rarity overrides later).
- **Out:** `replace_partially` injectors in their own folder: for each over-share biome, slices of its box given to under-share biomes whose temperature and humidity are close, so a desert never sprouts in snow.
- **Refuses:** a move between biomes too far apart in climate, a slice that would leave a donor under its own target, and any biome that isn't live.
- **Better with climate data:** if `/biomeshare` can also record each sample's climate values, the tool can size each slice from data, not by trial and error. Whether a KubeJS script can reach Minecraft's climate sampler isn't confirmed; a probe command would answer it in one launch.

**The band (Claude's choice, as the author left it):** first within **0.5 to 2 times an equal share** (about 0.43% to 1.7% of land each), then tightened to **0.67 to 1.5 times** once two rounds land inside the first. Wider would let today's sevenfold giants stay; tighter than 0.67 to 1.5 is finer than the measurement: the smallest biomes' figures rest on a hundred points or fewer, and neighbouring samples often share a biome. A biome whose climate can't be lifted into the band is named in the report instead of being forced.

**Eroded borealis made rare (2026-11-22, the author: about a tenth of its occurrence, no confirming run by the author's call):** its replacement rule (`biomesoplenty:cold_desert`, `terralith:wintry_lowlands`) now goes to `terralith:snowy_badlands`, the low-weirdness half of `cold_desert` to `terralith:glacial_chasm`, and half of BWG's own `eroded_borealis` box to `snowy_badlands` (`rare_borealis_*.json`). Forecast from the step 4 measures: eroded borealis about 1.29x to 0.13x, snowy badlands about 1.5x, glacial chasm about 1.3x; not measured.

## Step 5: pools

**Applied 2026-11-21 (the author: "Yes, both"):** the main and `twilight/` injectors (143 then, 145 in the folders on 2026-11-25) carry `priority: 900`; the 104 pool files added in the same step carry none (the default 1000), and the 25 `cave_zone/` files added since carry 900 (the abyssal chasm 890). So our rules win ties against Regions Unexplored's own placements in a fixed order, and the tested pool set is pack content: `minecraft/kubejs/data/faetouched/worldgen/density_function/pool/` (`cell`, `pick`, `dist`) and 104 `force_placement` files in `minecraft/kubejs/data/faetouched/lithostitched/biome_injector/pool/` (grid 480, radius 100, share 0.5, jitter 0.5, no valley check). Confirmed on the headless server with the pack itself (`minecraft/local/size-tests/pack-s5`): **102 of 109 within 0.5-2x, none over 2x, 3 at 1.5-2x**, no disabled biome showing, pools present (45 pool biomes gain 0.01-0.03% of samples, 40 move less than 0.01 and 19 lose up to 0.03; river biomes together -0.31%). New injectors added later should carry an explicit priority too. **Pool shape changed to blobs (2026-11-21, the author: "I definitely like the strong blobs"):** round pools didn't look organic, so a smooth noise (`faetouched:pool_edge`) now pushes each pool's edge up to about 85 blocks in or out (cells 720, jitter 0.4, radius 85, share 1: every cell has a pool, against half before). Measured headless (`minecraft/local/size-tests/blob-blob2` against `blob-none`, test square): 3.1% of the land, median width 147, 51 biomes in 82 pools; organic edges cost the floor: 70 of 82 pools have an inscribed radius under 50 blocks (the author chose the look over the floor). A softer variant (octave -7, push 55, radius 100: 4.1%, 34 of 75 under the floor) was the alternative.

**Prototype tested on the headless server (2026-11-20/21; `prototypes/biome-pools/`, runs in `minecraft/local/size-tests/pools-*` and `prio*`), not in the pack.** Lithostitched 1.8.1 lets an injector use a density function as a parameter key, evaluated outside C2ME's compiler, so a pool needs no router wrap: a `lithostitched:cellular` function gives each 480-block cell one value (which picks the pool's biome and whether the cell has a pool) and the distance to the cell's point (`<= 100` is a round pool), and one `force_placement` per biome (104: the 109 surface land biomes less the five kept rare) places it, inland (`continentalness >= 0.03`) and at the surface (`depth <= 0.15`). With jitter 0.5 and no valley check, in the 8,000-block test square: pools about 200 blocks across (median inscribed radius 56; 30 of 75 under the 50-block floor, cause not measured, the continentalness 0.03 line a candidate; the square-grid measure reads a whole radius-100 disc as 56-72, so the count leans pessimistic), 4.3% of the land, 49 different biomes in 75 pools, and nothing outside the pools changed; across the 100,000-block survey 49 pool biomes gain 0.01-0.03% of samples, 37 move less than the report's 0.01 and 18 lose a little (`clover_plains` -0.05), and the bands don't move (101 within 0.5-2x either way). Rivers lose 0.31% of samples (4.4% of them): pools rename every river stretch they cover; a valley check (`|weirdness| >= 0.06`) keeps rivers but cuts pools into strips along every weirdness zero line, so it is off. A ridges-wrap variant (pools marked by out-of-range weirdness, climate keys only) leaked disabled biomes where no pool rule fired and is dropped.

**Found on the way: injector tie order.** Lithostitched sorts injectors by `priority` (default 1000) and breaks ties by a HashMap's order. Every pack injector sits at 1000, so where our slices and Regions Unexplored's own placements (`joshua_desert` over `minecraft:desert`, `willow_forest` over `minecraft:forest`, `clover_plains` over `minecraft:plains`) match one spot, the winner is an accident of hash order, and adding the 104 pool files flipped about 1,200 samples outside any pool. Measured with explicit priorities on all our injectors: **900 (ours win ties): 102 of 109 within 0.5-2x, none over 2x, 4 at 1.5-2x** (today's pack: 102, none, 5; `joshua_desert` 1.53x to 1.10x, the desert slices fill in); **1100 (RU's win): clover_plains 3.2x**, willow_forest 1.9x (RU's own placement on top of the slices given to them). With explicit priorities, pools change only the pools.

**For the author (answered 2026-11-21, "Yes, both"; see Applied above):** priority 900 on our injectors and the pools as pack content are done, and the under-floor pools are accepted with the blob shape. Still open: the river renaming (pools rename the river stretches they cover). The plan as first written follows.

A second step, after sizes and shares settle. Pools sit only where the size field says medium or massive, so a pool is always smaller than the patch around it.

**A random biome per pool** (the author's call): the pool's shape noise comes with a per-pool random value (Lithostitched's cellular noise gives each cell its own), split into one range per land biome, so each pool draws any biome with equal odds, climate ignored. One injector per biome, written by the tool, so the list follows the live biomes; a pool that draws its own host leaves the host as it is.

Shapes, a draft (any pool takes one, also by its random value):

| Shape | How | Size, a starting point | Looks like |
|---|---|---|---|
| Splotch | A `fast_noise` above a threshold, inside one cell | 100 to 300 blocks across | An irregular blob, like spilled ink |
| Stripe | A `fast_noise` near zero: a narrow band around one value | 100 to 160 blocks wide, up to about 800 long | A winding band, like a river of one biome through another |
| Round | Distance from the cell's centre | 100 to 250 blocks across | A rounded glade |

- **Rarity:** about one pool per medium patch, a few in a massive one: set by how many cells are picked, tuned by survey.
- **Stripes and their biome:** a stripe takes its biome from the cell it lies in, so a long stripe that crosses a cell border changes biome there. Cells longer than the stripes, or one biome per stripe from its own noise, would avoid it; the prototype shows which looks better.
- **The floor holds for pools too** (waived for the blob shape by the author's choice, 2026-11-21; see the Step 5 result above) (the author, 2026-11-19): every pool is at least 50 blocks from its middle to its thinnest edge, as the sizes above allow. So pools need hosts of at least medium size, which is where they go anyway, and the survey checks pools against the floor like any patch.
- **They count toward shares:** with 117 biomes drawn at random, each gains about the same pool area, so pools barely move the balance; the balancer still reads them.
- **Untried:** that a density function parameter works in an injector beside TerraBlender, how a pool's edge looks, which settings give a good stripe, and the cost. A prototype of a few files in `prototypes/` answers them before pools are generated.

# Trade-offs

- **Large patches lower local evenness, by design.** With 117 biomes at an equal share and many large patches, a given area of 10,000 blocks will miss more biomes than today. "Even" then holds at the scale of the whole sample (radius 50,000), not tile by tile. The tile figures will show it.
- **Equal shares fight climate logic at the edges.** Terralith's peaks and canyons need rare terrain; forcing them to 0.85% would put mountain biomes on flat land. The balancer can only give them what their climate allows, and the report will name any it can't lift into the band. With no terrain work for now, these stay rare.
- **Random pools ignore climate,** on purpose: a snowy pool in a jungle is part of the realm's strangeness. It may also surprise: a pool of a peak or canyon biome on flat land will look odd, since the ground under it doesn't change; the draw can leave out a short list if the shots show it.
- **Every change needs a new world,** as 0012 found, and settings are global, so it all lands before the first real world.
- **Tree hosts follow the shares:** [B-029's host table](/proposals/tree-hosts.md) used shares as a floor (0.2%); a big redistribution can disqualify or add hosts, and its tools rerun.

# Rough cost

| Step | Cost |
|---|---|
| 1 | One session: the survey command and its report |
| 2 | A prototype session for the size field, then a session of tuning by survey and shots: the riskiest step |
| 3 | One session: a few config values, one world and `/biomeshare` |
| 4 | The balancer: one or two sessions, an analyst's spec check first (the routing policy's rule for compounding numbers), then two or three rounds |
| 5 | A prototype session, then the generated pool files |

# How it serves the pillars

- **Two tracks (1):** large, distinct country gives the builder views and room; pools give the explorer something to find.
- **Factorio scale (2):** large biomes give factories wide, consistent ground.
- **The story:** a realm of large, strange regions with stray glades of elsewhere reads as Faerie more than a patchwork does.

# Still open

**Step 2's spec check (2026-11-19) found a limit:** with the terrain untouched and continentalness unwrapped (wrapping it breaks coasts), the size field widens typical patches about 1.7-2.1x at the planned scale, about 3x at a broader one, and at most about 3.2x, and TerraBlender's 1,024-block regions cut that further unless enlarged. The details, the corrected thresholds and the test-world order are in [the prototype's README](../../../prototypes/biome-size/README.md). So, for the author:

- **Answered (2026-11-19): "massive" is about 3x the typical width**, around 1,100 blocks, by the terrain-safe route with enlarged regions; no continentalness wrap.

- **Answered (2026-11-19): massive covers about a quarter of the land**, so massive patches come about 1 in 18 to 1 in 28; the size field's threshold is `S_big` 0.155 with a blend width of 0.1 (the analyst's measured spread).

Nothing else is open. **Step 2 is built (2026-11-19), run 2026-11-19 and -20; PC kept as permanent (Test worlds so far, below):** `prototypes/biome-size/build.js` generates and installs the test variants (W0 control, W1 enlarged regions, A, PB = protected B at `xz_scale` 0.03125, `S_big` 0.155), touching only `size_test` files and TerraBlender's region-size line, with checks and an uninstall; `/biomesize` samples the size field alone over 64,000 blocks and suggests survey centres; `/biomepatches` records the field and `tools/biome-patches.js` reports by zone. The test steps are in [the prototype's README](../../../prototypes/biome-size/README.md), section "Build".

**Test worlds so far** (seed 7637826658531608882; reports in `minecraft/local/size-tests/`, git-ignored):

| World | What it adds | Medium square (-13008, -28000) | Massive square (8000, 12000) |
|---|---|---|---|
| W0 (2026-11-19) | the size-field noise only | typical width 359, thin land 52.5% | lost (overwritten; runs now save per centre) |
| W1 (2026-11-20) | enlarged regions (TerraBlender size 6, Lithostitched region noise at 0.0005) | **440 (+23%)**, thin 49.3%, 11.5% of land in patches 800-1,600 wide | 517 (massive zone 551), thin 47.4%, 25.5% of land in patches 800-1,600 wide |
| PB (2026-11-20) | W1 plus the size field's wraps (protected B, broad `xz_scale` 0.03125, `S_big` 0.155); the blend in vanilla nodes after a C2ME compiler crash | **440**, identical to W1: no leak outside the zones | 648 (massive zone **737**, x1.34 against W1's zone), thin 44.7% in the zone, largest patch 1,877, 11.8% of land in patches 1,600-3,200 wide |
| PB-r25 (2026-11-20, the first headless run) | PB with Lithostitched's region noise at 0.00025 | 440, as before | 650 (massive zone 738), as before |
| PB-r02 (2026-11-20, headless, a diagnostic) | PB with Lithostitched's region noise at 0.02 (cells about 50 blocks) | 433; 96.0% of samples as in PB-r25, of Regions Unexplored's 79.5% | 637 (massive zone 726); 97.0% as in PB-r25, of RU's 81.6% |
| PB-s016 (2026-11-20, headless) | PB with the broad reads at `xz_scale` 0.015625 | 440 | 412 (massive zone **468**, worse than PB), thin 55.6%, largest 1,104 |
| PC (2026-11-20, headless) | PB plus a protected continentalness wrap (originals below 0.03: ocean, coast, near-inland) | 440 | 694 (massive zone **792**, x1.44 against W1, x2.15 against the baseline), thin 45.3%, largest 1,977, 12.9% of land in patches 1,600-3,200 wide |
| T (2026-11-20, headless) | the size field in the terrain too: `lithostitched:wrap_density_function` on the registered `overworld/temperature`, `vegetation`, `continents`, `base_erosion` and `ridges`, no router wraps, no protection | 440 | 813 (massive zone **940**, x1.71 against W1, x2.55 against the baseline), thin **35.1%** (29% in the zone), largest 1,935, 42% of land in patches 800+ wide; the square's land share rose from 61% to 76% (bigger landmasses in the zone) |
| T-s016 (2026-11-20, headless) | T with the broad reads at `xz_scale` 0.015625 | 440 | 649 (massive zone 971, x2.63 the baseline), but thin 48.1%, only 11 patches clearing the floor, one 1,618-block patch holding 23% of the land: one giant patch and crumbs |

The regions alone gave +23% on the same square, close to the analyst's simulated +25%. W1 wraps no climate, so the gap between its two squares (440 against 517) is chance between 8,000-block squares, about +-10%. W1 is the control for PB. **PB fell short of 3x:** its massive zone is about 2x the baseline's typical width (737 against 369) but only x1.34 against W1's zone. The "about 3x" came from the analyst's simulation without region borders; its realistic case, with region cells, gave overall width +16-32%, which is what PB measured (Claude passed on the optimistic figure as the expectation). Region cells still cap it: TerraBlender's are at the config's maximum (about 4,096 blocks), Lithostitched's (which Regions Unexplored places every biome by) about 2,000 at frequency 0.0005. The author chose the region noise at 0.00025; **PB-r25 came out the same as PB**, its biome grids 96-98% identical sample for sample (the rest likely the headless server's slightly different jar set). So the `kubejs/data` override of Lithostitched's region noise (`data/lithostitched/lithostitched/fast_noise_config/region/overworld.json`) has no visible effect, here or in W1 and PB, and W1's +23% came from TerraBlender's region size alone. A diagnostic at 0.02 (PB-r02) showed **the override does load** (about a fifth of Regions Unexplored's samples moved, and patches grew 15% more numerous), but it barely matters: Lithostitched's region noise only places RU's biomes (one region per RU biome group, picked among the regions that can replace the vanilla biome at that spot; read in the jars by a researcher), most slots have one or two competitors, and RU biomes are about 12% of these squares. So **Lithostitched's region size is not a lever here**; the analyst's model of 500-block cells cutting every patch was wrong for this pack. W1's +23% was TerraBlender's region size, now at its config maximum. What PB adds over W1 (x1.34, the massive zone about 2x the old typical width, patches up to about 1,900 blocks) is what the size field gives with continentalness unwrapped and TerraBlender's cells at about 4,096 blocks. The author then asked for the full 3x. Two headless runs mapped the ceiling of the terrain-safe route: stretching the broad reads further (PB-s016) made patches smaller and thinner (best explanation, unconfirmed: the near-constant broad climate piles values against the protection limits, which draw seams); a protected continentalness wrap (variant PC, `prototypes/biome-size/build.js`) added 7%, to x1.44 against W1 and about 2.15x the old typical width. **3x isn't reachable by reshaping biomes alone**: the protection that keeps river valleys and low-erosion ground on the original climate (so biomes match the terrain), plus TerraBlender's region cells, chops the big patches. The clean route to 3x scales the terrain's own noise with the climate, so mountains, valleys and biomes grow together: the terrain work the author set aside for later. The author chose the terrain-scaling route: **variant T** (`prototypes/biome-size/build.js`) wraps the five registered climate functions that terrain and router both read, so biomes and terrain stretch together without protection. Its first run beat every biome-only variant (massive zone 940, x2.55 the old typical width, thin land down to 29% in the zone) and changed the terrain as intended (more land in the massive square). **Against the agreed target** (about 3x today's typical width, around 1,100 blocks; Claude briefly measured against W1's zone and quoted 1,650, which was wrong) T is about 85% there. Broader reads (T-s016) raised the zone width a little but fragmented the land around one giant patch, so **T at 0.03125 is the best shape so far**: big, clean patches on stretched terrain. The rest of the gap is likely the region mosaics (TerraBlender at its maximum, each mod's tables), which a datapack can't enlarge. **The author's verdict after looking in game (2026-11-20): the stretching broke the terrain, so the terrain route is dropped** and the size field stays biome-only, settling on the result from before it; the author did like the height variation T's terrain showed, kept as a seed for the terrain work later (`knowledge/ideas.md`). **The author tried PC in game and keeps it (2026-11-20): PC is step 2's result.** **PC is permanent pack content (2026-11-20):** `node prototypes/biome-size/build.js PC --permanent` wrote it as `faetouched:size_field` and `faetouched:size/*` with five router wraps (`minecraft/kubejs/data/faetouched/worldgen/noise/size_field.json`, `.../density_function/size/`, `.../lithostitched/worldgen_modifier/size_*.json`), and `minecraft/config/terrablender.toml` holds `overworld_region_size = 6`, both committed. It leaves out the Lithostitched region override (Claude's call, from the headless diagnostics: it only reshuffled Regions Unexplored's biomes slightly, grids 96-98% the same), so Lithostitched's region noise stays at its own 0.002. Minecraft seeds each noise from its ID, so on the same seed the permanent noise puts the massive zones elsewhere than the test install the author tried; the zones' sizes are the same, and surveys of the permanent copy need new centres from `/biomesize`. Test variants with climate wraps now refuse to install or run while the permanent copy is in (two wraps of one target). Steps 3 to 5 followed: see Step 3, Step 4 and Step 5 above. A `/biomeshare` with PC (2026-11-20, on the test install with the region override, still at Y 64, 6.5% cave samples) found 36 of 117 land biomes within 0.5-2x of an equal share, 61 under and 20 over; Terralith's 33 biomes get 0.14% each, a sixth of an equal share, as one TerraBlender region of weight 6.

[^share]: `minecraft/local/visualizer/biome-share.json`, the slice-2 world's run of 2026-11-18; land means not ocean, river, beach, shore or cave.
[^tuning]: [How far worldgen can be tuned](/proposals/worldgen-tuning.md), "The ladder" and "Rare oversized biomes with their own terrain", from the Lithostitched 1.8.1 jar read with javap.
[^litho]: The Lithostitched 1.8.1 jar's injector types, as recorded in the tuning proposal; `replace_partially` and `replace_fully` are in use in `minecraft/kubejs/data/faetouched/lithostitched/biome_injector/`.
[^twilight]: [Twilight biomes in the overworld](/proposals/twilight-biomes-overworld.md), placed by `replace_partially` slices of weirdness.
[^tbconfig]: `minecraft/config/terrablender.toml`: `overworld_region_size = 6` (4 until 2026-11-20, when the size field made it 6), `vanilla_overworld_region_weight = 6`.
[^bopconfig]: `minecraft/config/biomesoplenty/generation.toml`: `bop_primary_overworld_region_weight = 10`, `bop_secondary_overworld_region_weight = 8`, `bop_overworld_rare_region_weight = 2`.
[^bwgconfig]: `minecraft/config/biomeswevegone/world_generation.json`: `region_1_weight` to `region_3_weight`, 8 each.
[^ruconfig]: `minecraft/config/regions_unexplored/common.json`: `biome_groups` with `can_replace` lists and weights (75, 50, 100 and others), and `biome_placements`.
