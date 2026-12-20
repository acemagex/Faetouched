---
type: Proposal
title: How far worldgen can be tuned
description: A ladder of worldgen control from world shape to one feature in one biome: what the installed mods reach, what is plain datapack, and what needs a new mod. Lithostitched already does nearly all of it. Recommends settling one terrain owner first, Tectonic alone, then tuning downward with data files.
tags: [worldgen, biomes, structures, ores, performance]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:10Z }
mods: { lithostitched: "1.8.1", terrablender: "4.1.0.8", structurify: "2.0.43", wover: "21.0.37", bclib: "21.0.35", kubejs: "2101.7.2-build.381", underground_rivers: "1.0.3", bettercaves: "1.21.1-NeoForge-3.1.7", incontrol: "1.21-10.4.0", featurerecycler: "2.0.0" }
sources:
  - id: notes
    resource: ../../reference/research/2026-11-04-worldgen-tuning.md
    title: Full notes: jars read directly, then the terrain survey and the content tools survey, each claim marked confirmed or unconfirmed
  - id: litho
    resource: ../../minecraft/mods/lithostitched-1.8.1-neoforge-21.1.jar
    title: Lithostitched 1.8.1 jar, type names and fields read with javap, 2026-11-04
  - id: world
    resource: ../../minecraft/saves/New World (7)/level.dat
    title: The test world's generator settings, read 2026-11-04
  - id: lith152
    resource: https://github.com/Apollounknowndev/lithostitched/issues/152
    title: Lithostitched issue 152, world generation fails with Terralith 2.6.2 and BWG 2.6.3 (closed 2026-11-04)
  - id: tec516
    resource: https://github.com/Apollounknowndev/tectonic/issues/516
    title: Tectonic issue 516, extremely small biomes with Terralith on 1.21.1 (open)
  - id: tec415
    resource: https://github.com/Apollounknowndev/tectonic/issues/415
    title: Tectonic issue 415, biomes needing a set continentalness stop generating (open)
  - id: tec540
    resource: https://github.com/Apollounknowndev/tectonic/issues/540
    title: Tectonic issue 540, changing the config affects existing worlds (open)
  - id: tecwiki
    resource: https://github.com/Apollounknowndev/tectonic/wiki/Config
    title: Tectonic config wiki
  - id: nfdocs
    resource: https://docs.neoforged.net/docs/1.21.1/worldgen/biomemodifier
    title: NeoForge 1.21.1 biome modifier docs
  - id: d0012
    resource: /decisions/0012-disabling-biomes.md
    title: Decision 0012, with its measured biome shares and the desert surface finding
  - id: vision
    resource: /design/vision.md
    title: Faetouched vision and pillars
---

# The question

The author asked what else about worldgen can be changed, how finely, and which mods are built for it. This proposal builds nothing and adds no mod. Nothing below was tested in game; "confirmed" means read in a jar, a save file or a primary source.[^notes]

# The short answer

**Almost everything can be changed, and almost none of it needs a new mod.** Lithostitched, already installed for Regions Unexplored, is a full worldgen toolkit: 21 public modifier types and 5 biome injector types, read from the jar.[^litho] It reaches the noise router, climate, colours, surface rules, structure sets and pools. The pack's own files have used only one of these so far (`replace_fully`, in [0012](/decisions/0012-disabling-biomes.md)).

**The finest level** is one feature, in one biome, in one height band. **The limit** is that terrain noise doesn't know about biomes: land shape and noise caves can vary by position, not by biome. A biome's look and contents can be changed per biome; the ground under it can't.

**The one choice that matters** is who owns the terrain, because every number below that level (biome shares, ore spread, structure fit) has to be measured after it. Terralith 2.6.2 ships the overworld's noise settings, so it already owns the land's shape and its cheese caves, with Underground Rivers on top (corrected 2026-11-21: this said no installed mod had changed them; see [Caves](/archive/proposals/caves.md)).[^notes]

# The ladder

Broad at the top. Each level is measured on the level above, so work from the top down.

| Level | What it can change | Installed, no new mod | New mod would add |
|---|---|---|---|
| 1. World frame | World height, sea level | Only by overriding `noise_settings` and the dimension type: plain datapack, and it collides with any terrain mod | Tectonic: height as a setting |
| 2. World shape | Continents, ocean share, mountain height and width, river spacing, flatness | `wrap_density_function` and `wrap_noise_router`; written by hand as maths on noise. Underground Rivers uses `wrap_noise_router` here, and the log shows it applied | Tectonic: the same things as named settings with an in-game screen |
| 3. Biome placement | Which biome goes where, biome size, zones | Injectors by climate range, any density function or Lithostitched region; TerraBlender config for region size and vanilla weight; `wrap_noise_router` on `temperature` and `vegetation` for biome size | Nothing needed. Biome Replacer can't see Lithostitched until its PR 89 lands |
| 4. Biome contents | Features, trees, flowers, ores, carvers | `neoforge:add_features`, `remove_features` and carvers (plain data); Lithostitched adds targets such as "every biome with this feature" | Featurify: the same with a screen, early development |
| 5. Climate and look | Temperature, rain or snow, sky, fog, water and foliage colour, particles, ambient sound | `replace_climate`, `replace_effects`. NeoForge has no built-in type for these:[^nfdocs] Lithostitched is the only data route | Polytone: client-side, adds fog distance per biome |
| 6. Mob spawns | Spawn tables and costs per biome; live rules | NeoForge or Lithostitched modifiers change tables; In Control filters each spawn at runtime | Nothing |
| 7. Surface | Ground blocks by biome, slope, height or noise; terracotta bands | `add_surface_rule` with Lithostitched's `biome`, `slope`, `sample_density` conditions and `bandlands` rule | Nothing |
| 8. Caves | Carved caves per biome; noise caves worldwide | Better Caves' carver JSON has layers, Y ranges and thresholds; add and remove carvers per biome; noise caves by wrapping `overworld/caves/*` | Tectonic: noise cave toggles and depth cutoffs |
| 9. Structures | Which exist, which biomes, spacing, weights, pool contents, palettes | Structurify (screen, one JSON file); Lithostitched structure set, pool and processor modifiers | Nothing. Sparse Structures overlaps it |
| 10. Single features | How dense, what height, near what, what it's made of | Edit or copy a `placed_feature`; Lithostitched placement conditions (`sample_density`, `sample_noise_router`, `in_biome`), `ore`, `select` and `weighted_selector` features, `stack_feature`, `set_tree_decorators` | Nothing |

Four notes on the table:

- **Plain datapack** means vanilla JSON: `placed_feature`, `configured_feature`, `configured_carver`, `structure_set`, `noise_settings`, biome files. All are datapack registries. The pack's `kubejs/data` folder already loads them (0012's injectors and the ores prove it), so no new loader is needed; Paxi is there if one is wanted.
- **KubeJS itself has no worldgen events** in 2101.7: the jar has none. The addon WorldJS exists, but it can't edit existing objects until an unreleased version, and JSON in `kubejs/data` does the job.
- **TerraBlender** is config only here: its regions and surface rules are Java at 4.1.0.8. Data-driven regions exist upstream for a later Minecraft.
- **BCLib and WorldWeaver don't touch the overworld.** In the BetterX test world the overworld is plain `minecraft:noise` with `minecraft:overworld` settings under the Lithostitched injector; only the Nether and End use `wover:betterx`.[^world] Their tools matter for B-013, not here. This also means Tectonic and Terralith's overwrites do reach this pack's overworld.

## What levels 2 and 3 could do for the fae world

These come from the jar and the router's structure. None has been tried here.

- **Biomes moved without moving land.** Wrapping the router's `continents` field changes what the biome source reads; the terrain reads the registered function. Bigger biomes work the same way, through the `xz_scale` of `temperature` and `vegetation`.
- **Zones that ignore climate.** An injector can test any density function. A ring around spawn or a Seelie and Unseelie split are ordinary injector files, if the method holds with TerraBlender. Lithostitched's own regions (cells of about 500 blocks, shown on the debug screen) do similar, and `dispatch_alternate_layout` swaps a whole climate table inside one. How regions behave beside TerraBlender isn't documented anywhere read.

## Rare oversized biomes with their own terrain

**Refined (2026-11-19):** the author now wants every biome's patches on a bell curve from small to massive, with these oversized biomes as its rare tail, and smaller pools inside hosts as a second step; [Biome distribution](/archive/proposals/biome-distribution.md) carries that plan. The mechanism below still applies to the tail.

The author's request (2026-11-05): players stumble into rare, oversized biomes that keep their usual features but have a different terrain style, flatter or more mountainous. It looks possible with installed tools and no new mod. Every part below is read from the jar and none is tested.

Terrain can't read the biome, but it doesn't need to: **terrain and biome can both read one shared noise**. Vanilla matches its peaks to its mountains this way. One new density function, the "zone", marks rare areas, and three things read it:

| Part | Tool | What it does |
|---|---|---|
| The zone | Lithostitched cellular noise, `fast_noise` or `cellular` | Splits the world into cells of a chosen size. A per-cell random value picks the rare few, and distance from the cell's centre gives a round area that fades at its edge |
| Its terrain | `wrap_density_function` on `minecraft:overworld/offset`, `factor` and `jaggedness`, using `mix` | Inside the zone, blends the terrain toward a flat or towering style, and the fade makes the slope back to normal land |
| Its biome | `force_placement` with the zone as a density function parameter | Fills the zone with one chosen biome, whatever the climate says, so it comes out oversized |

- **Curated, not random.** Each zone kind is one injector file naming its biome and a range of the cell value, so `willow_forest` can have a vast flat form and another biome a towering one. A land test in the same parameters keeps zones out of the sea.
- **Use the real biome, not a copy.** The features, trees and surface rules then come with no extra work. A `faetouched:` copy would show its own name on screen, but it needs its own surface rules, tags and Dynamic Trees entries, so it's a later choice for a few standout zones.
- **Things to expect:** rivers stop at the edge if the flat style removes their valleys, and structures and Stony Cliffs react to the new slopes. It applies to new chunks only.
- **It depends on the terrain owner.** Terralith overwrites these three functions, and wrapping by ID should still work on its versions. Tectonic's chain wasn't traced that far; if it bypasses them, `final_density` is the fallback, at more cost, since that runs in 3D. So it comes after the same-seed comparison.
- **Not tested:** that a density function parameter works in `force_placement` beside TerraBlender, how a `mix` looks at the edge, and the cost. A prototype of about five files would answer all three.

# Mods built for this

Checked on Modrinth, in repos and, for Tectonic, Terralith and Continents, in the jars. Dates are the newest NeoForge 1.21.1 build.

| Mod | Build | Licence | What it is | Verdict |
|---|---|---|---|---|
| **Tectonic** | 3.0.28, 2026-09-11 | MIT | Terrain only: named settings for land, oceans, rivers, caves and climate scale. Adds no biomes | **The candidate** |
| **Terralith** | 2.6.2, 2026-06-09 | Modrinth says Stardust Labs, the jar says MIT | Terrain, 95 biomes, structures | B-028 decides; see below |
| Continents | 1.1.14, 2026-07-08 | Stardust Labs | One density function file, no config | Tiny and safe, but Tectonic covers it, and a wrap could too |
| Lithosphere | 1.8.2, 2026-08-28 | All rights reserved | Replaces noise settings | No: settings undocumented, no public source |
| Larion | 4.3.0, 2025-03-17 | Apache-2.0 | Terrain and biome layout | No: stale; says every terrain mod conflicts |
| Hydrological | 1.3.2, 2026-07-05 | MIT | Own continents and biomes, beta | No |
| William Wythers', Geophilic | 2.6.7; 3.7 | NC-ND; all rights reserved | Biomes, not terrain | No: more biomes to trim |
| Big Globe | None | | Fabric only | Ruled out |
| Featurify | 2.0.17, 2026-10-12 | CC-BY-NC-ND | Structurify's sibling for placed features | Not yet: empty wiki, and data files do it in git |
| Polytone | 5.3.4, 2026-10-28 | GPL-3 | Client-side colours and fog | Later, if mist needs fog distance |
| Biome Replacer | 3.1, 2026-06-18 | MIT | Swaps biomes | Already rejected in 0012 |
| WorldJS | 1.1.1, 2026-10-02 | MIT | KubeJS worldgen addon | No: young, and JSON already works |
| Ore Generation Disabler, Reduced Ores | 1.0.1; 1.1 | MIT; all rights reserved | Blunt ore switches | No: `remove_features` is exact |
| Noisium | 2.3.0, 2024-08-21 | LGPL-3 | Claims 1:1 faster noise | Measure first; a 2024 build beside an alpha C2ME |
| **Chunky, spark** | 1.4.23; 1.10.124 | GPL-3 | Pregeneration, profiling | **Adopt for testing**; already proposed in [worldgen](/systems/worldgen.md) |
| World Preview ports | 1.3.1 and 1.5.6 | Apache-2.0 | Map on the create-world screen | Not needed yet: `/biomeshare` gives shares; a map would help with level 2 |

Tectonic's interactions: its page names BOP, RU and BWG as compatible through TerraBlender (confirmed text, not tested here).[^tecwiki] It doesn't name BetterX, and WorldWeaver's maintainer calls it "not officially supported" in a report on another Minecraft version. Its Lithostitched use is narrow. Its only published speed figure is a changelog's "30%" faster chunk generation, with no method given; older versions drew slowness reports.[^notes]

# What Terralith changes here

Read from the 2.6.2 jar. It wasn't installed when this was researched; B-028 installed it during the writing, with Terralith: No Structures. It has been in the pack since (B-028, done 2026-11-18): its biomes were reviewed in game and 49 disabled in [0012](/decisions/0012-disabling-biomes.md)'s round 2, its noise settings own the overworld terrain and caves ([Caves](/archive/proposals/caves.md)), No Structures switches its structures off, and [Biome distribution](/archive/proposals/biome-distribution.md) measured its shares. It acts on six levels at once:

| Level | What it brings | Consequence |
|---|---|---|
| 2 Shape | Overwrites the overworld noise settings and the router's functions | It becomes the terrain owner. Tectonic then runs its own `terratonic` variant, or not at all |
| 3 Placement | A 970 KB parameter list with 1,713 points, 148 biomes, in a Lithostitched extension format | It fills TerraBlender's vanilla region (region 0, weight 6) and BWG's fall-through, not BOP's regions (read in the jars); probes then measured that region's land after 0012: BWG 20%, RU 18%, Terralith 11.5% ([Biome distribution](/archive/proposals/biome-distribution.md), step 3) |
| 4 Contents | 84 surface and 11 cave biomes | Every new biome needs the review 0012 gave the others, and it has no list yet |
| 7 Surface | Its own surface rules inside `noise_settings` | Stacks on the surface problem below |
| 8 Caves | Rewrites cave entrances and pillars | Overlaps Better Caves and Underground Rivers |
| 9 Structures | 173 structure files, with a config switch to turn them off; Terralith: No Structures, now in the mod list, is a second route | Adds to B-025 |

**Three warnings for B-028:**

1. **A crash report on these exact versions.** Lithostitched issue 152, closed 2026-11-04: Terralith 2.6.2 with BWG 2.6.3 hangs world creation at 0% on "Feature order cycle found". The developer's answer is Feature Recycler, which is already in the pack at 2.0.0.[^lith152] **Answered since:** worlds with Terralith 2.6.2 and BWG 2.6.3 generate (0012's test worlds since New World (7)), and Feature Recycler's log lines show reorders for Twilight biomes only, none between BWG and Terralith (the game logs of 2026-11-20 to 23).
2. **Terralith with Tectonic can shrink biomes to about 50 blocks** (issue 516, open, 1.21.1).[^tec516]
3. **It can't come out.** Its page says it can't be removed from an existing world. That's no issue for test worlds, but it is one once real play starts.

# Existing worlds, cost and risk

**What reaches a world already made:**

| Applies at once, after a restart | New chunks only, with a seam | Don't change on a world in play |
|---|---|---|
| Colours, fog, sounds (`replace_effects`) | Terrain and noise caves | World height |
| Rain or snow and foliage tint (`replace_climate`); snow already on the ground stays | Biome placement | Adding or removing Terralith |
| Spawn tables and In Control rules | Surface rules, carvers, features, ores | |
| | Structures | |

Settings are global: Tectonic's config, Structurify's and the injector folder hit every world in the instance, so a change reaches a live world's new chunks too.[^tec540] Worldgen settles before the pack's first real world, and the saves today are test worlds.

**Performance:** nothing here has been measured, and worldgen costs only while chunks generate, not during play.

- Costliest: anything in `final_density`, which runs for every cell. Added noise, world height and Tectonic's features fall here.
- Moderate: a long surface rule list, which runs for every column, and many features per biome.
- Cheap: injectors, per biome sample.
- Free once generated: climate, colours, spawn tables, ore counts.

For a small private server, pregenerating with Chunky takes most of this cost out of play.

**What compounds with this many biomes from several mods** (114 in the overworld after 0012, from three biome mods and vanilla):

- **Surface rules were misbehaving: found and fixed 2026-11-05.** Saved chunks showed deserts as mostly grass: TerraBlenderFix ran Climate Rivers' unguarded grass rule ahead of every biome's own rules; it is disabled and sand is back ([TerraBlenderFix](/archive/mods-legacy/terrablenderfix.md), [0012](/decisions/0012-disabling-biomes.md)).
- **Feature order cycles** grow with biomes times mods; the Terralith report above is one. Feature Recycler is the guard, so keep it.
- **Climate assumptions.** Biomes placed on narrow climate ranges vanish when a terrain mod moves those ranges (Tectonic issue 415).[^tec415] After any shape change, check all 114 biomes still appear.
- **Too many river schemes.** Vanilla, Climate Rivers, RU's rivers, Streams Reflowing and Underground Rivers are all live, and Tectonic adds its own underground rivers and river settings. Pick before adding.
- **Reach through tags.** Cinnabar's loss in 0012 will repeat wherever a modifier aims at a tag. 76 of the 222 overworld biomes lacked climate tags before 0012 ([0010](/decisions/0010-pack-visualizer.md)), so prefer explicit lists or Lithostitched's `biome/climate` target.
- **Trees.** Dynamic Trees is expected to replace tree features (not checked here), so level 10 tree edits may not reach the world. B-029 should settle this first.

# Options

| | A. Data only | **B. Tectonic, then data** | C. Terralith, then data |
|---|---|---|---|
| New mods | None (Chunky and spark to test) | Tectonic | Terralith |
| Terrain control | Full, by hand; slow to tune, each try a new world | Named settings, an in-game screen | Whatever it ships; few settings |
| Biomes to review | 0 | 0 | Up to 95 |
| Risk | Own maths, own bugs | Biome shares move; 120 open issues; "not officially supported" by WorldWeaver (said of another Minecraft version) | BWG crash, surface rules, not removable |
| Fit for a curated world | Highest, slowest | High: shape only, the curation stays yours | Lowest: real-world biomes, though some may suit |
| Rough cost | Long: several sessions per terrain goal | One test session, then tuning | B-028, then a second biome review |

# Recommendation

**Option B, as a test first.** Tectonic gives shape without adding anything that needs curating, and its settings let the author try ideas in minutes. Option A stays open for what Tectonic can't do, because the two stack. Terralith should win its place through B-028's shots: if a few of its biomes earn it, weigh that against owning its terrain too.

In order:

| Step | Tool | Helps | Why here |
|---|---|---|---|
| 1. Add test tools | Chunky, spark | All | The cost questions need numbers |
| 2. Find the surface fault | No new tool | B-031 | Nothing at level 7 can be trusted until deserts are sand |
| 3. Same-seed comparison: today's terrain, Tectonic, and Terralith if B-028 clears it | Tectonic; `/biomeshare` | B-031 | Pick one terrain owner, and judge cost, shares and missing biomes |
| 4. Tune placement | Injectors, already in use; biome size wraps if wanted | **B-031** | Its shares are valid only after step 3 |
| 5. Remap structures | Structurify for biomes and spacing; Lithostitched for pools and palettes | **B-025** | Needs final biomes. Structurify is installed, in git and has a screen |
| 6. Readjust ores | `add_features`, `remove_features`, Lithostitched `ore` and placement conditions | **B-026** | Needs final biomes and height. Tectonic's height option would move every ore band |
| 7. Fae character pass | `replace_effects`, `replace_climate`, `add_surface_rule`; Polytone only if needed | B-031 | Cheap and reversible, works on live worlds, so it can come last |

**The order changes B-031.** Tectonic rewrites the climate functions, so 0012's measured shares won't hold if it's adopted. The draft rows for `willow_forest` and `grassland` should wait for step 3, or be expected to change.

**For B-025:** Structurify has disabled 16 structures since the project began (`minecraft/config/structurify.json`, read 2026-11-25): the five vanilla villages, five BWG villages (`forgotten`, `red_rock`, `salem`, `skyris`, `swamp`), five Beautify botanist houses and Supplementaries' road sign ([Structurify](/mods/structurify.md)). 0012 lists some of those villages as thinned or lost, so if the setting works they were never generating; no world has been searched. Check that first; it changes what B-025 has to save.

**For B-026:** the deep iron and copper veins are noise, not features, so `remove_features` can't touch them. Removing them is a separate `wrap_noise_router` job, if the author ever wants that.

## How this serves the pillars

- **Two tracks (1):** the fiance's building needs land worth building on: open ground, gentle hills, views. Levels 2 and 7 give that, and colours and fog give the realm its look.
- **Factorio scale without the lag (2):** flatter land for factories is a Tectonic setting (`flat_terrain_skew`, `rolling_hills`), and pregeneration keeps generation cost out of play.
- **Every recipe discoverable (5):** ores added by feature appear in EMI Ores and the visualizer as before; none of this touches recipes.
- **The story:** ores "adapted to the realm" and a world that looks like Faerie are level 5 and level 10 work, all in data files, as the vision's constraints ask.

# Questions for the author

1. Should Tectonic go in for a same-seed test? It adds one mod, removable while worlds are only tests. **The author's answer (2026-11-19): no.** They looked at Tectonic and don't think it's worth adding; terrain adjustments come separately, later, once biome generation is solved ([Biome distribution](/archive/proposals/biome-distribution.md)).
2. Which is the terrain owner if Terralith's shots appeal: keep only its biomes' ideas, or take its terrain too? Its biomes can't be taken without its terrain, short of rebuilding them. *Where it stands (2026-11-25):* Terralith's terrain is what the pack runs (installed; its noise settings own the overworld terrain and caves, [Caves](/archive/proposals/caves.md)), and the author put terrain work off with no Tectonic (2026-11-19). Whether Terralith is the terrain owner for good is still the author's call.
3. What should the land feel like: one big realm with few oceans, or islands and coasts? That sets Tectonic's first values. *Since Tectonic is out (2026-11-19), this no longer sets its values; the question carries into the later terrain work ([Biome distribution](/archive/proposals/biome-distribution.md), and the relief seed in [ideas](/ideas.md)).*
4. Are zones of interest (Seelie and Unseelie, or a ring around spawn), or is climate alone enough? They're the least tested idea here. *The author's answer in part (2026-11-19):* not climate alone: the goal includes "the possibility of interesting zones", as pools of a completely random biome, climate ignored, inside larger biomes ([Biome distribution](/archive/proposals/biome-distribution.md)). Seelie and Unseelie zones or a ring around spawn are still undecided.
5. Should river schemes be cut to one or two?

[^notes]: [Research notes](../../reference/research/2026-11-04-worldgen-tuning.md): part 1 for the jars, parts 2 and 3 for every mod, with versions, sources and what stayed unconfirmed.
[^litho]: `LithostitchedBuiltInRegistries` and each type's codec, read with `javap` from the 1.8.1 jar. The wiki's changelog stops at 1.6.1, so the jar is the authority.
[^world]: `WorldGenSettings.dimensions` in `New World (7)`'s `level.dat`.
[^lith152]: Lithostitched issue 152, with NeoForge 21.1.265, Lithostitched 1.8.1 and TerraBlender 4.1.0.8, as here.
[^tec516]: Tectonic issue 516, open since 2026-07-12, with no maintainer reply seen; Tectonic version not stated.
[^tec415]: Tectonic issue 415, about Alex's Caves biomes.
[^nfdocs]: NeoForge 1.21.1 docs and `NeoForgeMod`: the nine built-in biome modifier types cover features, spawns, spawn costs and carvers; climate and effects need a custom Java modifier.
[^tec540]: Tectonic issue 540, open, reported against a later Minecraft version.
[^tecwiki]: Tectonic's Modrinth page and config wiki, and the 3.0.28 jar: `pack.mcmeta` overlays, `tectonic:worldgen/world_preset/incompatible` (Large Biomes and Amplified only).
