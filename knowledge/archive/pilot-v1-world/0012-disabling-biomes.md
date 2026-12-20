---
type: Decision
title: 0012 Disabling biomes
description: Approved by the author and applied: 165 biomes off, 82 by each mod's own toggle and 83 by Lithostitched injectors that choose what fills each slot (replace_fully, and since the 2026-11-20 retarget replace_partially slices on 11 of them). Both rounds were checked in test worlds (107 on 2026-11-04; Terralith and the wastelands on 2026-11-18). No new mod.
tags: [worldgen, biomes]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:04Z }
mods: { biomesoplenty: "21.1.0.14", biomeswevegone: "2.6.4", regions_unexplored: "0.6.3", lithostitched: "1.8.1", terrablender: "4.1.0.8", wover: "21.0.37", yungscavebiomes: "1.21.1-NeoForge-3.1.1", terralith: "2.6.2" }
sources:
  - id: notes
    resource: ../../reference/research/2026-11-04-biome-disable.md
    title: Evidence and per-biome tables, read from the installed jars with javap and from upstream source
  - id: picks
    resource: ../../visualizer/biome-picks.json
    title: The author's picks from the B-024 review page (107 disable, 2026-11-04; 165 after the Terralith and surface reviews and the BOP wastelands, 2026-11-18)
  - id: export
    resource: ../../visualizer/public/data/biomes.json
    title: The visualizer's biome export (dims, tags, climate, spawns, materials per biome), 2026-11-04; rebuilt from the export of 2026-11-18T16:26Z for the Round 2 results
  - id: wover7
    resource: https://github.com/Reijin2312/WorldWeaver-New-Dawn/issues/7
    title: WorldWeaver New Dawn issue 7, custom config biome_toggles does not work for BOP (filed against MC 1.21.11)
  - id: bop2449
    resource: https://github.com/Glitchfiend/BiomesOPlenty/issues/2449
    title: Biomes O' Plenty issue 2449, biome_toggles does not work (Nether and End, 1.21.11, with WorldWeaver)
  - id: replacer
    resource: https://github.com/WerDei/Biome-Replacer
    title: Biome Replacer source and Modrinth listing (3.1-hippo-neo for NeoForge 1.21.1)
---

# Context

In B-024 the author reviewed every biome and marked 103 for disable, then added the four biomes the review never reached, making 107: 26 `biomesoplenty`, 27 `biomeswevegone`, 26 `minecraft`, 28 `regions_unexplored`.[^picks] All 107 generate only in the overworld.[^export] [Worldgen](/systems/worldgen.md) left open what fills a slot once its biome is off, and how to remove vanilla biomes at all, since the orphan Biome Replacer config does nothing.

Read from the installed jars and nothing tested in game,[^notes] the pipeline that picks a biome runs in this order:

1. **TerraBlender** picks a region: vanilla (weight 6), YUNG's Cave Biomes (3, the vanilla table at the surface), BOP (10, 8, 2) or BWG (8, 8, 8), and looks up the climate in that region's table.
2. **BOP and BWG** have already swapped disabled entries out of those tables (see below).
3. **Lithostitched `replace_partially`** injectors run: this is how RU places its biomes, apart from a few special ones. A placement replaces a share of a vanilla biome.
4. **Lithostitched `replace_fully`** injectors run last, on whatever came out of the steps above. It is one pass: the first match by priority wins and the result is not looked at again.

The main finding: every mod's off switch falls through to vanilla, and the author also disabled the vanilla biomes it falls to. By a table-level simulation, the mod toggles alone would leave **about 44% of inland slots on a biome the author disabled**.[^notes] So the toggles can't work alone, and vanilla is the part that decides the plan.

# Decision

Approved by the author (2026-11-04) and applied; see "What was applied".

Use each mod's own toggle for 77 biomes, and `lithostitched:replace_fully` injectors for 30: the 26 vanilla biomes, and four cold mod biomes that would otherwise pile onto `snowy_plains`. Those four keep their toggle on, because a biome toggled off falls through to vanilla before the injector could catch it. Lithostitched is installed already (RU requires it), so **no mod is added**.

This section and "Replacements" describe the first round as applied on 2026-11-04. Round 2 (2026-11-18, below) brings it to 165 biomes, 82 by toggle and 83 by injector in 56 files, and re-points four of the replacement rows (`old_growth_spruce_taiga`, `ice_spikes`, `jagged_peaks`, `savanna`); `tools/biome-replacements.json` is the current table.

## Per namespace

| Namespace | Biomes | What really stops it | File | Change | What fills the slot |
|---|---|---|---|---|---|
| `biomesoplenty` | 24 by toggle | `BiomeUtil.biomeOrFallback` skips a disabled entry | `minecraft/config/biomesoplenty/biome_toggles.json` | `"<path>_enabled": false` for each | The next BOP table entry, else BOP's copy of the vanilla table |
| `biomeswevegone` | 25 by toggle | The region writes `Region.DEFERRED_PLACEHOLDER` at that climate point | `minecraft/config/biomeswevegone/world_generation.json` | `"biomeswevegone:<path>": false` under `biomes` | TerraBlender searches the vanilla tree at that climate: always vanilla |
| `regions_unexplored` | 28 by toggle | No injector is created | `minecraft/config/regions_unexplored/common.json` | `"enabled": false` in each entry under `biome_placements.placements` | The vanilla target shows through: `addRegion` ignores `enabled`, so the region's share stays |
| `minecraft`, and 2 BOP and 2 BWG | 30 by injector | `replace_fully` rewrites the biome after every other step, and takes it out of `possibleBiomes` | New: `minecraft/kubejs/data/faetouched/lithostitched/biome_injector/<replacement>.json`, 27 files, one per replacement | See below | The replacement named in the table below |

Each injector looks like this (type name, keys and default priority 1000 read from the 1.8.1 jar):

```json
{
  "type": "lithostitched:replace_fully",
  "dimension": "minecraft:overworld",
  "targets": ["minecraft:birch_forest", "minecraft:old_growth_birch_forest"],
  "replacement": "regions_unexplored:silver_birch_forest"
}
```

`minecraft/kubejs/data/faetouched/` already loads worldgen data (`worldgen/placed_feature`, `neoforge/biome_modifier`), and this registry is a datapack registry too. No pack in the instance ships a `biome_injector` file, so the first world load is the first proof of the format.

## Why injectors, for vanilla

| Route | Stops vanilla? | Verdict |
|---|---|---|
| Lithostitched `replace_fully` | Yes, whatever placed the biome, and it names the replacement | **Chosen.** Already installed; runs after RU; data files only |
| Biome Replacer (not installed) | Yes, but upstream of the injectors: it rewrites the parameter lists, so RU's targets are gone before RU looks for them[^replacer] | **Rejected.** See below. Also a new mod |
| Datapack world preset with a trimmed biome list | Only tree 0: TerraBlender uses the datapack's list for the vanilla region alone. BOP's tables still emit vanilla biomes | Rejected: partial, thousands of points, same RU problem |
| TerraBlender `vanilla_overworld_region_weight = 0` | No: removes the vanilla region's area only. Placeholders and BOP fallbacks still resolve to vanilla | Rejected |
| Overriding the vanilla biome's JSON | No: the biome still generates under its own name | Rejected |
| RU's `common.json`: delete a placement's `weight`, so it replaces its whole target | Partly. Of the 14 vanilla biomes whose replacement is an RU biome, deleting `weight` covers 6; the rest are grouped, use parameters, or don't list that target. Read from `RULithostitched`, not tested. The other 20 would still need injectors or a worse-fitting biome, and it could squeeze out RU biomes sharing a target | Rejected, the author's call (2026-11-04): one method for every vanilla biome, even at more new files |

The reason that decides it: **16 kept RU biomes depend on replacing a disabled vanilla biome, and 15 of them have no other target** (`willow_forest`, `wisteria_grove`, `bayou`, `fungal_fen`, `clover_plains`, `grassland`, `highland_fields`, `joshua_desert`, `redwoods`, `sparse_redwoods`, `silver_birch_forest`, `frozen_pine_taiga`, `eucalyptus_forest`, `bamboo_forest`, `towering_cliffs`; `baobab_savanna` keeps `savanna_plateau`). A route that changes the vanilla biome before step 3 takes those placements away. Biome Replacer could still name 12 of the 15, and `baobab_savanna`, as replacements, as the table below does, but `clover_plains`, `highland_fields` and `fungal_fen` would be lost unless RU's `can_replace` lists were edited too (not checked), and RU's climate-shaped placements would become whole-biome swaps. `replace_fully` runs after step 3, so all 16 keep their share with no new mod and no extra config.

## Replacements

**Retargeted (2026-11-20, B-031 step 3):** 23 of these slots now go to other biomes, the big ones split by weirdness, to even out the share per biome; the table below is the original pick. The current set is the `minecraft/kubejs/data/faetouched/lithostitched/biome_injector/` folder (`retarget_*.json`), and [Biome distribution](/archive/proposals/biome-distribution.md) "Step 3" has the method and results.

Every replacement was a kept biome and none was also a target of these rules (since the 2026-11-20 retarget, `minecraft:dark_forest` fills a slice of `minecraft:forest` while Twilight's partial rules target it; partial rules apply once, so it stays dark forest) (Round 2 re-pointed the four whose replacements it disabled), because the single pass would not resolve a chain; a script checked this against the picks. Where RU already places a biome on that target, it is the first choice, so the edges match.

| Disabled | Replacement | Why |
|---|---|---|
| `plains` | `regions_unexplored:grassland` | Open land, already on this target |
| `forest` | `regions_unexplored:willow_forest` | On this target; fae pool |
| `birch_forest`, `old_growth_birch_forest` | `regions_unexplored:silver_birch_forest` | Nearest birch |
| `taiga` | `biomeswevegone:skyris_vale` | Cold conifer; tagged magical |
| `old_growth_spruce_taiga` | `regions_unexplored:redwoods` | On this target |
| `old_growth_pine_taiga` | `regions_unexplored:sparse_redwoods` | On this target |
| `snowy_taiga` | `regions_unexplored:frozen_pine_taiga` | On this target |
| `ice_spikes` | `minecraft:snowy_plains` | Same band |
| `grove` | `minecraft:snowy_slopes` | Same slope slot |
| `jagged_peaks` | `minecraft:frozen_peaks` | Same peak slot |
| `stony_peaks` | `biomesoplenty:crag` | Bare rock for the warm peaks |
| `meadow` | `regions_unexplored:wisteria_grove` | On this target; fae pool |
| `windswept_forest`, `windswept_gravelly_hills` | `minecraft:windswept_hills` | Same hills |
| `windswept_savanna` | `regions_unexplored:towering_cliffs` | On this target |
| `savanna` | `regions_unexplored:baobab_savanna` | On this target |
| `desert` | `regions_unexplored:joshua_desert` | On this target |
| `badlands` | `biomesoplenty:lush_savanna` | The golden summer band idea in [worldgen](/systems/worldgen.md) |
| `eroded_badlands` | `biomeswevegone:atacama_outback` | Dry and bare |
| `wooded_badlands` | `regions_unexplored:eucalyptus_forest` | On this target |
| `jungle`, `sparse_jungle` | `biomeswevegone:jacaranda_jungle` | Kept jungle |
| `bamboo_jungle` | `regions_unexplored:bamboo_forest` | On this target |
| `swamp` | `regions_unexplored:bayou` | On this target |
| `mangrove_swamp` | `biomeswevegone:white_mangrove_marshes` | BWG already swaps this slot to it in one region |
| `biomeswevegone:shattered_glacier` | `biomeswevegone:frosted_taiga` | Spreads the snow |
| `biomesoplenty:cold_desert` | `biomeswevegone:eroded_borealis` | Spreads the snow |
| `biomesoplenty:tundra` | `biomesoplenty:snowblossom_grove` | Spreads the snow; tagged magical |
| `biomeswevegone:frosted_coniferous_forest` | `biomesoplenty:snowy_maple_woods` | Spreads the snow |

Every disabled biome's end result is listed in the research notes.[^notes]

# Consequences

**Balance of what's left.** 221 overworld biomes become 114. Grouped by the visualizer's conditions (land climate leaves out oceans, rivers, shores and caves):

| Landform | Before | After | | Land climate | Before | After |
|---|---|---|---|---|---|---|
| Ocean | 13 | 13 | | Freezing | 23 | 9 |
| Deep ocean | 5 | 5 | | Cold | 30 | 7 |
| River | 8 | 8 | | Temperate | 67 | 27 |
| Shore | 11 | 10 | | Hot | 57 | 28 |
| Cave | 12 | 12 | | Dry | 34 | 14 |
| Mountain | 21 | 11 | | Moderate | 62 | 21 |
| Plateau | 8 | 4 | | Wet | 81 | 36 |
| Hill | 5 | 2 | | | | |
| Swamp | 16 | 5 | | | | |
| Plains | 27 | 12 | | | | |

- **Emptied:** two climate cells, each a single biome: cold and dry (`biomesoplenty:cold_desert`), freezing and dry (`regions_unexplored:tundra`). No landform empties. Oceans, deep oceans, rivers and caves are untouched, and coasts lose only RU's gravel beach (BOP's stays). The tag `c:is_badlands` empties, with its eight biomes.
- **Thin:** cold and moderate land falls from 13 to 2. Cold is the most cut band, and `taiga` has no natural heir.
- **Shares, by the simulation:** `willow_forest` about 8% of inland slots, `joshua_desert` 7%, `grassland` 5%, `snowy_plains` 5% (about 11% before the four cold biomes were mapped directly). RU rises from about 17% to about 45%, and BOP and BWG fall from about 66% to about 44%, because they alone fall through to vanilla while RU sits on top of it.

**Structures and tags.** These stop appearing, which the author accepts; structures get remapped later ([B-025](/backlog.md)): BWG's `aspen_manor`, `rugged_fossil`, `village_pumpkin_patch`, `village_red_rock`, `village_swamp`; Waystones' `sandy_waystone`; vanilla's `mineshaft_mesa`. No crash is expected from an unused structure, but this wasn't run. Thin but alive: `village_desert` 4 to 1, `desert_pyramid` 6 to 1, `village_savanna` 6 to 2, `village_taiga` 17 to 3, `swamp_hut` 10 to 3, `trail_ruins` 13 to 4, Waystones' `mossy_waystone` 6 to 1.

**Cinnabar generates only in five Terralith biomes.** `faetouched:ore_cinnabar` is placed on `#c:is_badlands` only (`minecraft/kubejs/data/faetouched/neoforge/biome_modifier/add_ore_cinnabar.json`). This round left the tag no biome; since Terralith joined (round 2), five of its kept biomes carry it: `white_mesa`, `snowy_badlands`, `savanna_badlands`, `red_oasis` and `painted_mountains`, the only ones with overworld `dims` and the cinnabar feature in the 2026-11-23 export, about 2.75% of surface samples together (`/biomeshare` 2026-11-20). The author accepts this: ore generation is being readjusted later regardless ([B-026](/backlog.md)). No recipe needs cinnabar yet beyond the quicksilver fluid test, so nothing blocks progression today.

**Mobs and resources.** No natural spawn is lost that matters: the badlands creeper and enderman, the Ice Spikes enderman, and ravagers' single natural spawn in `rugged_badlands`. Down to one or two biomes: the mummy, swampy, bogged, the desert creeper and enderman. In biome definitions, cactus falls from 9 biomes to 2, sweet berries 23 to 5, melons 12 to 5, and `ore_gold_extra` from 4 to none.[^notes] With no badlands biome left, terracotta and red sand may have no natural source; this needs checking in game. Vanilla wood types can't be judged from feature names, because mod biomes use their own: check jungle, mangrove and birch in the test world.

**The Adventuring Time advancement can't be completed**: it asks for vanilla biomes this removes.

**Pack files.** No KubeJS script names a disabled biome; dependencies through a tag, like cinnabar's, are the risk. Of the pack's other ores, bog iron (swamps, 16 to 5) and nickel (mountains, 21 to 11) thin, and the rest follow every overworld biome. The hits in `minecraft/config` are examples and backups, plus Nature's Compass and entity culling lists, none of which depend on the biome generating.

**Risks.**

- **WorldWeaver issue 7 doesn't reach this list.** It and the BOP report behind it describe BOP's **Nether and End** toggles on 1.21.11 and WorldWeaver 21.11.2;[^wover7][^bop2449] all 107 biomes are overworld and the pack runs 21.0.30. In this pack all 11 BOP biomes already off show empty `dims`, as do BWG's 2. The issue may still apply to B-013's Nether and End trims, where `replace_fully` with `"dimension": "minecraft:the_nether"` is a way around it.
- **New world.** Needed for a clean result, not for safety. No biome leaves the registry, so old chunks still load; a world that already exists keeps its generated chunks, and new ones meet them at a seam. The saves in the instance look like test worlds.
- **Global, and a bad file is loud.** All three mod configs and the injector folder apply to every world in the instance. A malformed injector file should stop worlds loading rather than log an error (not traced or tested), so test the first load before relying on it.
- **Cost.** `replace_fully` adds a list lookup per biome sample; the injector path is already active for RU, so this should be small, but it's unmeasured.
- **Revert.** Flip the toggles back and delete the injector folder; it needs a new world to take effect, like the change itself.

# What was applied

**Since the 2026-11-20 retarget, `tools/apply-biome-picks.js` only checks** (`--check`); a write is refused, because it would rewrite the 56 replacement injectors without their `priority: 900`, bring back the 13 originals the retarget recycled and list the balancer's files as stale (found by the B-063 audit, 2026-11-25). Change the injector folder by hand, as [Biome distribution](/archive/proposals/biome-distribution.md) describes. It wrote both rounds: it reads `visualizer/biome-picks.json` and `tools/biome-replacements.json`, refuses a vanilla biome with no replacement, a replacement that's disabled or is also a target, or an edit that doesn't hit exactly one place, and writes nothing unless everything passes. Add `--check` for a dry run. After any change, restart the game and make a new world.

Applied 2026-11-04: the three config files, 27 injector files, the IDs in `reference/dumps/extra-ids.txt`, and `minecraft/config/biome_replacer.properties` removed to the Recycle Bin. For the test only: `log_debug_messages` is on in `minecraft/config/lithostitched.json`, and `minecraft/kubejs/server_scripts/zz_biome_share.js` adds `/biomeshare`. Turn off and remove both after verification, then update [worldgen](/systems/worldgen.md)'s remaining sections, the mods' concepts and this decision's status.

# Verification

Restart the game first, then make a new test world (`log_debug_messages` is on for this):

1. **The log:** Lithostitched reports "Applying N biome injections for dimension minecraft:overworld", with N at 59 (60 before: 56 overworld placements and 4 special ones; less 28, plus 27 new files), and no codec or registry errors.
2. **The export:** rebuild the visualizer's data. All 107 biomes show `dims: []`. `dims` comes from `possibleBiomes()`, from which `replace_fully` removes its targets. Every replacement and all 16 kept RU biomes above still show `minecraft:overworld`.
3. **`/locate biome`:** a sample from each namespace finds nothing (`minecraft:plains`, `biomesoplenty:orchard`, `biomeswevegone:mojave_desert`, `regions_unexplored:marsh`). `regions_unexplored:willow_forest`, `wisteria_grove` and `joshua_desert` are found.
4. **Real shares:** `/biomeshare` samples the biome source on a grid without generating chunks and writes each biome's share to `minecraft/local/visualizer/biome-share.json`. This replaces the simulation's numbers, and it's what the map is tuned against.
5. **A walk:** the seams at mountain tops and the hot band, terracotta, and vanilla woods.

If a biome takes too much, the lever was direct: add a mod biome to `tools/biome-replacements.json`, so it goes straight to a chosen biome instead of through vanilla. Since the 2026-11-20 retarget the table is no longer applied by the tool (above): edit the injector files themselves, keeping `priority: 900`.

## Results (2026-11-04)

From `New World (7)`, a BetterX world, on one seed:

- **The log:** "Applying 59 biome injections for dimension minecraft:overworld", as predicted, with no registry errors, so the injector format loads through `kubejs/data`. The other errors in the log were there before (Every Compat tags, Dynamic Trees' `dtru` bioshroom sound types).
- **The export:** all 107 show empty `dims`, 114 overworld biomes remain, and every replacement and all 16 kept RU biomes still show `minecraft:overworld`.
- **`/biomeshare`:** none of the 107 in 63,001 samples across 16,000 blocks around spawn; all 16 kept RU biomes present. `/locate biome` wasn't run: the sample stands in for it.

Real land shares (56% of the sample; oceans, rivers, shores and caves left out) differ a lot from the simulation, which treated every climate cell as equal:

| Biome | Simulated | Real |
|---|---|---|
| `willow_forest` | 7.5% | 16.8% |
| `grassland` | 5.3% | 12.5% |
| `silver_birch_forest` | 2.4% | 6.1% |
| `skyris_vale` | 4.4% | 5.0% |
| `baobab_savanna` | 3.2% | 4.0% |
| `snowy_plains` | 4.9% | 3.0% |
| `joshua_desert` | 7.1% | 2.6% |
| `lush_savanna` | 4.1% | 0.8% |
| `wisteria_grove` | 4.4% | 0.6% |

By mod, of land: RU 53.5%, BWG 23.6%, BOP 14.9%, vanilla 8.0%. By the biomes' own temperature: temperate 54.8%, hot 26.0%, cold 9.6%, freezing 9.6%. These replace the simulated shares under Consequences. Snow is no longer a concern; `willow_forest` is the biggest biome, at about one sixth of the land. Still open: the walk (seams, terracotta, vanilla woods).

## Surfaces (2026-11-05)

Read from saved chunks in `New World (6)` and `(7)`, by the block on top of each column: every desert and badlands biome is mostly grass. `minecraft:desert` is 73% `grass_block` and 4% sand, `joshua_desert` 55 to 64% grass, `saguaro_desert` 61% grass and 1% sand, `minecraft:badlands` 73% grass; `minecraft:beach` is 25 to 56% grass across worlds. `saguaro_desert` was 84% sand in `Survival - The Testening` (last played 2026-01-13). BOP's surfaces work: `wasteland` is 75% dried salt. So this predates the decision, the B-024 shots show these biomes with the wrong ground, and the author's verdict on the deserts may be a verdict on this bug.

Cause, confirmed in `New World (10)` on 2026-11-05: TerraBlenderFix 0.0.1, now disabled, with Climate Rivers' unguarded grass rule ([TerraBlenderFix](/archive/mods-legacy/terrablenderfix.md)). What was read first: TerraBlender's `getNamespacedRules` builds a map from namespace to rules, so a biome gets its own mod's rules; the mixin replaces it with one `SurfaceRules.sequence` of every mod's rules and then the default, so a generic grass rule can run before the sand rule. Both read with `javap`; the log shows the mixin running ("Changed SurfaceRuleManager map type"). Why vanilla desert was already grass in the January world (96 samples only) isn't known.

## Draft rows, superseded

For spreading `willow_forest` and `grassland`. Superseded by B-031 (done 2026-11-21): the retarget (2026-11-20) and the balancer split and evened `willow_forest`'s and `grassland`'s slots. The rows stay as the record.

| Target | Replacement |
|---|---|
| `biomesoplenty:woodland` | `biomeswevegone:enchanted_tangle` |
| `biomeswevegone:redwood_thicket` | `biomeswevegone:ebony_woods` |
| `biomesoplenty:redwood_forest` | `biomeswevegone:forgotten_forest` |
| `biomesoplenty:old_growth_woodland` | `biomesoplenty:mystic_grove` |
| `biomeswevegone:maple_taiga` | `biomeswevegone:sakura_grove` |
| `biomeswevegone:coconino_meadow` | `biomeswevegone:amaranth_grassland` |
| `biomesoplenty:prairie` | `biomeswevegone:rose_fields` |
| `biomesoplenty:seasonal_forest` | `regions_unexplored:flower_fields` |
| `biomeswevegone:pumpkin_valley` | `regions_unexplored:poppy_fields` |

Rerunning the simulation with these rows halves both (`willow_forest` 7.5 to 3.9, `grassland` 5.3 to 2.7). Scaled to the real shares, that's roughly 9% and 6% of land, with `amaranth_grassland` near 7%. RU biomes on the vanilla slots these rows bypass lose a quarter to a third (`wisteria_grove`, `clover_plains`, `highland_fields`, `magnolia_woodland`), as does `cherry_grove`.

The BOP wastelands fill the hot row of BOP's secondary region, and its river, beach and shore slots there. Toggling them off sends the land slots to vanilla, which adds about a fifth to `joshua_desert` in the simulation; a direct row avoids that, but keeps the replacement in those river and beach slots.

# Round 2: Terralith and the surface re-review (2026-11-18), applied

The author finished the Terralith review and re-reviewed the surface shots (B-028). `visualizer/biome-picks.json` (committed in `2533dbf`) now marks **163** biomes for disable, 56 more than were applied, and re-enables none:

- **Terralith, 49** of its 95. It has no per-biome toggle, so each needs a `replace_fully` row.
- **Vanilla, 4 more:** `cherry_grove`, `frozen_peaks`, `savanna_plateau`, `snowy_plains`. Two of them were replacements: `frozen_peaks` for `jagged_peaks`, `snowy_plains` for `ice_spikes`.
- **Regions Unexplored, 3 by toggle:** `grassy_beach`, `redwoods` and `baobab_savanna`. The last two were replacements, for `old_growth_spruce_taiga` and `savanna`.

Before the rows below were added, `tools/apply-biome-picks.js --check` refused the picks with 57 problems (53 biomes with no replacement, 49 Terralith and 4 vanilla, and 4 rows pointing at newly disabled biomes), so all 56 still generated. The biomes tab showed them dashed in its Disabled zone until a new export.

**The BOP wastelands, added later the same day (the author's call):** `biomesoplenty:wasteland` and `wasteland_steppe` are now "disable" too, making **165**. "All wasteland biomes" means these two: the author chose them over also taking BetterEnd's `dust_wastelands` or every biome tagged `c:is_wasteland`. **They go off by toggle** (the author's call, 2026-11-18: distribution will likely be redone as a whole by iteration, so the cost below is accepted for now). Each way had a cost. Read in the BOP 21.1.0.14 jar: in BOP's secondary region the hot row is `wasteland` for land, rivers and beaches alike.

- **By toggle:** each slot falls back to BOP's copy of the vanilla tables. Rivers become `minecraft:river`, stony shores `minecraft:stony_shore`, but hot land and **hot beaches** become `minecraft:desert` (`pickBeachBiomeBOP` falls back to `BEACH_BIOMES`, whose hot row is desert, and `BiomeUtil.biomeOrFallback` takes the first enabled or `minecraft:` key), which the existing row turns into `regions_unexplored:joshua_desert`. `wasteland` also fills the two driest cells of the hot swamp row, which fall back to `minecraft:mangrove_swamp` and so to `biomeswevegone:white_mangrove_marshes`; `wasteland_steppe` fills the hot plateau row, which falls back to `minecraft:badlands`, `wooded_badlands` or (where weirdness is 0 or above) `eroded_badlands`, and so to `biomesoplenty:lush_savanna`, `regions_unexplored:eucalyptus_forest` or `biomeswevegone:atacama_outback`. On the 2026-11-05 `/biomeshare` sample (the two at 0.63%, `joshua_desert` at 1.42%), that could add up to about 0.6 points to `joshua_desert`, roughly two fifths. B-031 asks for less of it.
- **By a direct row** to one chosen biome: no growth for `joshua_desert`, but that biome also fills those river and beach slots.
- **Split by climate:** with the toggle left on, `replace_partially` injectors, whose climate `parameters` (continentalness, erosion and the rest) pick out part of a slot, could send the beach and river ranges to `minecraft:beach` and `minecraft:river`, and a `replace_fully` row the rest to a chosen biome; partial runs first. It's more files, the ranges need working out, and no pack file uses `parameters` yet.

With the Round 2 rows merged and the toggle route, `--check` passes (2 BOP toggle changes added).

**Draft rows** for the 57 targets that need one: 53 new, and 4 existing targets pointed somewhere else. They were picked from the kept overworld biomes by landform tags and climate, preferring a kept Terralith biome where one fits, then checked by hand. On a scratch copy, with these rows merged into `tools/biome-replacements.json`, `--check` passes: 163 disabled, 83 targets in 56 injector files, 3 RU toggle changes and 43 injector files written. The four stale injector files (`baobab_savanna`, `frozen_peaks`, `redwoods`, `snowy_plains`) would go through `tools\recycle.ps1`.

**Applied 2026-11-18** (the author's go-ahead): the 57 rows merged into `tools/biome-replacements.json` (83 targets), then `node tools/apply-biome-picks.js`: 165 disabled (BOP 28, BWG 27, vanilla 30, RU 31, Terralith 49), 56 injector files (33 new, 10 changed), 2 BOP and 3 RU toggles off, and the four stale files to the Recycle Bin; a second `--check` reports nothing left to change. The tool's summary now counts every namespace it disables. The rows use 100 distinct biome IDs; the 84 not already listed are now in `reference/dumps/extra-ids.txt`, confirmed from the export. With `log_debug_messages` still on, Lithostitched was expected to report about 85 overworld injections (60 RU placements less the 31 off, plus 56 files).

The rows as applied:

| Target | Replacement |
|---|---|
| `minecraft:cherry_grove` | `terralith:blooming_plateau` |
| `minecraft:frozen_peaks` | `biomeswevegone:howling_peaks` |
| `minecraft:jagged_peaks` (was `frozen_peaks`) | `biomeswevegone:howling_peaks` |
| `minecraft:ice_spikes` (was `snowy_plains`) | `terralith:glacial_chasm` |
| `minecraft:snowy_plains` | `biomesoplenty:snowblossom_grove` |
| `minecraft:old_growth_spruce_taiga` (was `redwoods`) | `regions_unexplored:sparse_redwoods` |
| `minecraft:savanna` (was `baobab_savanna`) | `biomeswevegone:araucaria_savanna` |
| `minecraft:savanna_plateau` | `terralith:savanna_slopes` |
| `terralith:alpha_islands` | `biomesoplenty:mystic_grove` |
| `terralith:alpha_islands_winter` | `terralith:snowy_cherry_grove` |
| `terralith:alpine_grove`, `emerald_peaks` | `terralith:scarlet_mountains` |
| `terralith:alpine_highlands`, `shield_clearing` | `regions_unexplored:highland_fields` |
| `terralith:ancient_sands` | `terralith:desert_spires` |
| `terralith:arid_highlands` | `biomeswevegone:ironwood_gour` |
| `terralith:ashen_savanna` | `terralith:savanna_badlands` |
| `terralith:basalt_cliffs` | `biomesoplenty:volcanic_plains` |
| `terralith:birch_taiga` | `regions_unexplored:silver_birch_forest` |
| `terralith:brushland` | `regions_unexplored:clover_plains` |
| `terralith:bryce_canyon` | `terralith:white_mesa` |
| `terralith:cloud_forest` | `terralith:moonlight_grove` |
| `terralith:cold_shrubland`, `wintry_lowlands` | `biomeswevegone:eroded_borealis` |
| `terralith:desert_canyon` | `terralith:lush_desert` |
| `terralith:forested_highlands`, `shield` | `biomeswevegone:skyris_vale` |
| `terralith:fractured_savanna` | `terralith:savanna_slopes` |
| `terralith:frozen_cliffs` | `terralith:glacial_chasm` |
| `terralith:granite_cliffs`, `stony_spires` | `terralith:haze_mountain` |
| `terralith:gravel_beach` | `biomesoplenty:gravel_beach` |
| `terralith:gravel_desert` | `terralith:snowy_badlands` |
| `terralith:highlands` | `biomeswevegone:allium_shrubland` |
| `terralith:hot_shrubland` | `biomesoplenty:lush_savanna` |
| `terralith:ice_marsh` | `biomeswevegone:pale_bog` |
| `terralith:jungle_mountains` | `terralith:amethyst_rainforest` |
| `terralith:lush_valley` | `terralith:blooming_valley` |
| `terralith:rocky_jungle` | `terralith:tropical_jungle` |
| `terralith:rocky_mountains` | `biomeswevegone:howling_peaks` |
| `terralith:rocky_shrubland`, `windswept_spires` | `minecraft:windswept_hills` |
| `terralith:shrubland` | `biomesoplenty:shrubland` |
| `terralith:siberian_grove`, `siberian_taiga` | `biomeswevegone:frosted_taiga` |
| `terralith:skylands_autumn` | `terralith:skylands_summer` |
| `terralith:snowy_maple_forest` | `biomesoplenty:snowy_maple_woods` |
| `terralith:snowy_shield`, `wintry_forest` | `regions_unexplored:frozen_pine_taiga` |
| `terralith:steppe` | `biomeswevegone:prairie` |
| `terralith:temperate_highlands` | `biomesoplenty:mediterranean_forest` |
| `terralith:valley_clearing` | `terralith:lavender_valley` |
| `terralith:volcanic_crater`, `volcanic_peaks` | `biomesoplenty:volcano` |
| `terralith:yellowstone` | `biomesoplenty:hot_springs` |
| `terralith:yosemite_cliffs` | `terralith:white_cliffs` |
| `terralith:yosemite_lowlands` | `regions_unexplored:sparse_redwoods` |

Notes on the rows: eight replacements take three or more targets each, counting the earlier rows (`minecraft:windswept_hills` four; `silver_birch_forest`, `skyris_vale`, `sparse_redwoods`, `frozen_pine_taiga`, `howling_peaks`, `frosted_taiga`, `eroded_borealis` three each). Terralith's table is the vanilla region (see [Terralith](/mods/terralith.md)), so with half its biomes rewritten, region 0 leans on these. The tool names an injector file after the replacement's path alone, so two replacements with the same path can't both be used: `cherry_grove` goes to `terralith:blooming_plateau` rather than `terralith:sakura_grove`, which would clash with the round-1 draft row to `biomeswevegone:sakura_grove`. The draft rows for spreading `willow_forest` and `grassland` (above) are separate and still open; before Round 2 was applied, the two sets merged passed `--check` together, which wasn't re-run after.

## Round 2 results (2026-11-18)

The author restarted, made `New World (12)` and ran `/biomeshare`:

- **The log:** "Applying 85 biome injections for dimension minecraft:overworld", as predicted, with no Lithostitched errors.
- **The export:** all 165 disabled biomes have empty `dims`; 151 kept overworld biomes generate (153 before, less the two wastelands), not counting `terrablender:deferred_placeholder`.
- **`/biomeshare`:** none of the 165 in 63,001 samples (radius 16,000, step 128, Y 64). Five kept biomes weren't sampled: `regions_unexplored:inferno`, `terralith:cave/tuff_caves` (caves, rarely at Y 64), `terralith:mirage_isles`, `painted_mountains` and `warped_mesa`.

Land was 51.0% of the sample this time, leaving out oceans, rivers, beaches, shores and caves by tag. It's compared with the 2026-11-04 results above, which came from another world (whether the seed matched isn't recorded), before Terralith, and with land described as leaving out oceans, rivers, shores and caves; whether beaches were counted the same way can't be checked, as that share file was overwritten:

| Biome | 2026-11-04 | 2026-11-18 |
|---|---|---|
| `willow_forest` | 16.8% | 10.4% |
| `grassland` | 12.5% | 6.3% |
| `skyris_vale` | 5.0% | 5.2% |
| `joshua_desert` | 2.6% | 4.6% |
| `silver_birch_forest` | 6.1% | 2.9% |
| `lush_savanna` | 0.8% | 2.0% |

Next largest: `biomeswevegone:allium_shrubland` 4.6%, `araucaria_savanna` 4.0%, `regions_unexplored:clover_plains` 3.4%, `biomeswevegone:prairie` 3.2%, `biomesoplenty:rainforest` 3.1%. By mod, of land: RU 36.3%, BWG 31.9%, BOP 21.7%, Terralith 5.8%, vanilla 4.3%. By the biomes' own temperature: temperate 56.7%, hot 25.6%, cold 10.1%, freezing 7.6%. The growth of `joshua_desert` is consistent with the wastelands' toggle, though two worlds and other changed rows make it no proof (B-031 still asks for less of it). Terralith's biomes sit in the vanilla region alone, so they hold a small share.

# Open questions

The author's answers (2026-11-04): the replacement table approved, with its four cold biomes; the hot band kept as proposed; the four unreviewed biomes disabled; the lost structures accepted; cinnabar left until ore generation is readjusted; the Biome Replacer config removed.

Not confirmed: what happens when a file is malformed, and whether the Dynamic Trees addons (`dtbop`, `dtbwg`) read these biomes at runtime. Settled since: the injectors load through `kubejs/data` (round 2's log, 2026-11-18, above), and measured shares replaced the simulation's numbers.

[^picks]: `visualizer/biome-picks.json`.
[^export]: The export's `dims` for all 107, and its climate and tags for the counts above.
[^notes]: [Research notes](../../reference/research/2026-11-04-biome-disable.md): the class behind each claim, the simulation's method and the per-biome tables.
[^wover7]: WorldWeaver New Dawn issue 7, open, filed against WorldWeaver 21.11.2 on MC 1.21.11.
[^bop2449]: Biomes O' Plenty issue 2449, open: "setting biomes to false for Nether and End does not work".
[^replacer]: Biome Replacer's `VanillaReplacer` and `TerraBlenderReplacer` rewrite the parameter pairs.
