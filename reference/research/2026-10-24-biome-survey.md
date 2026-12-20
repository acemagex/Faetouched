# Faetouched biome and terrain survey (1.21.1 NeoForge 21.1.x)

Researched 2026-10-23. Sources: Modrinth API (project/version endpoints, filtered 1.21.1 + neoforge), Modrinth pages, GitHub issue trackers (gh api), installed jars/configs, moddex.gg, TerraBlender and Tectonic wikis. CurseForge not fetched. "Ver/date" = newest file tagged 1.21.1 + neoforge (or datapack where noted) and its Modrinth publish date. Nothing tested in game. Unbacked claims are marked UNCONFIRMED.

## 0. moddex.gg
- Usable but thin. Community rating and tag catalog (326k projects, ~4.3k ratings) merging CurseForge and Modrinth. Filters: loader (NeoForge, Datapack), MC version, genre/theme/feature tags ("World Gen Improvements" ~8.1k, "Biomes" ~1.9k, "Custom Dimensions", "Cave Improvements"), sorts by rating/downloads/dependents.
- NO compatibility matrix, NO performance data (its guidelines forbid compat ratings). Rating counts tiny (Regions Unexplored 4.6 from 7, Terralith 4.3 from 7, Spawn 4.3 from 8). URL filters I tried (/projects?feat=77&type=mod) did not apply loader/version, so it cannot list "NeoForge 1.21.1 worldgen" cleanly.
- Verdict: tag browser only. Modrinth API was the real discovery source (~280 worldgen hits over ~60 queries).

## 1. Installed state
- TerraBlender 4.1.0.8 (same as latest). config/terrablender.toml: overworld_region_size 4, vanilla_overworld_region_weight 6, nether_region_size 2, vanilla_nether_region_weight 8, [end] sizes and vanilla weights (10 each).
- Lithostitched 1.8.0 (latest 1.8.1). Required by RU 0.6+, Terralith 2.6+, Tectonic 3.x, Nature's Spirit.
- Biomes O' Plenty 21.1.0.14: config/biomesoplenty/biome_toggles.json (per-biome; currently off: auroral_garden, bayou, bog, coniferous_forest, dead_forest, dryland, fir_clearing, jacaranda_glade, jade_cliffs, lavender_field, lush_desert) and generation.toml (overworld primary 10 / secondary 8 / rare 2; nether 13 / rare 2).
- Oh The Biomes We've Gone 2.6.2 (latest 2.6.3): config/biomeswevegone/world_generation.json, per-biome toggles plus region_1/2/3_weight 8. Jar has NO nether/end biomes (~55 overworld).
- Regions Unexplored 0.6.2 (latest 0.6.3): Lithostitched-based, not TerraBlender. config/regions_unexplored/common.json: biome_groups (enabled + weight) and biome_placements with climate parameters per dimension (has Nether entries).
- YUNG's Cave Biomes 3.1.1 (only frosted_caves, lost_caves), Better Caves 3.1.6. Amplified Nether 1.2.16 (author: NOT compatible with Incendium). C2ME 0.4.0-alpha.0.122 (latest .123, 2026-10-11).
- BetterEnd 21.0.36, BetterNether 21.0.27, WorldWeaver 21.0.26, BCLib 21.0.26, WunderLib 21.0.10: all .jar.disabled. Latest: BetterEnd 21.0.38, BetterNether 21.0.29, WorldWeaver 21.0.29, BCLib 21.0.28. Configs remain under config/betterend, betternether, wover, bclib.
- Dynamic Trees 1.7.2 + Plus 1.3.2; addons enabled dtbop 3.4.0, dtbwg 1.1.0-BETA02, dtru 1.1.2; disabled dynamictrees-betterend 2.2.0, dynamictrees-betternether 2.2.0.
- Structurify 2.0.42. TerraBlenderFix 0.0.1 (what it fixes UNCONFIRMED).
- Orphans: config/biome_replacer.properties removes ~14 vanilla overworld biomes (`> null`) but Biome Replacer is NOT in modlist.csv (does nothing). dtterralithconfig.toml likewise.
- NOT installed: Chunky, spark, Noisium, Fast Noise. Distant Horizons 3.3.3 present but disabled.

## 2. Biome management and library tools
- TerraBlender 4.1.0.8 (2025-01-05, beta tag; project touched 2026-10-04): each biome mod gets a region, weight sets frequency (https://github.com/Glitchfiend/TerraBlender/wiki/Getting-started). terrablender.toml is the global vanilla-vs-modded dial per dimension incl. End.
- Lithostitched 1.8.1 (2026-10-14): biome injectors, feature types, density function injection, structure modifiers (https://github.com/Apollounknowndev/lithostitched/wiki).
- WorldWeaver New Dawn 21.0.29 (2026-10-20), solo maintainer Reijin2312 (https://github.com/Reijin2312/WorldWeaver-New-Dawn/issues). Open: #13 on NeoForge 1.21.1 (21.0.21) biomes of No Man's Land and Alex's Caves also appear in the Nether; #8 Biolith + TerraBlender + WorldWeaver = IllegalStateException; #7 BOP biome_toggles not honoured (BOP issue 2449); #15 Lithostitched crash fixed in latest per maintainer (reported on 1.21.11 Fabric). Maintainer also said Fast Noise has caused NeoForge crash reports and Tectonic "isn't officially supported".
- Biome Replacer 3.1-hippo-neo (2026-06-18, beta, 1.20.5-1.21.1): server-side `old > new` rules, `null` removes, tags allowed, cannot change terrain. Good for deleting biomes from datapack worldgens (Terralith, Incendium).
- Featurify neoforge-2.0.17 (2026-10-12, needs YACL): UI to disable/replace biomes and placed features. BetterNether issue #47: replacing overworld biomes with BetterNether biomes via Featurify leaves netherrack surfaces; same for BetterEnd. Not a safe bridge.
- Structurify 2.0.43 and Structure Control 1.8.5: structure control; redundant.
- Terrasect 0.2.4+1.21.1-neoforge (2026-10-05, 803 dl): named regions (hex/Voronoi) with per-region terrain, climate, structures, mobs, loot. Too new; interaction with TerraBlender/Lithostitched UNCONFIRMED.
- Better Biome Reblend 1.5.2 (client colour blend). Nature's Compass 3.4.0 (biome locate, test aid). Improved Village Placement 1.2.0. Biome Spawn Point (UNCONFIRMED). Worldgen Patches 1.1.0, WorldgenFeatureFix 1.0.1 (only if needed).

## 3. Overworld
### 3a. Biome content
- Biomes O' Plenty (installed) 21.1.0.14 (2026-06-20; project updated 2026-10-14). ~64 biomes plus nether/end. Fae fit HIGH: mystic_grove, ominous_woods, old_growth_woodland, glowing_grotto, fungal_jungle, moor, bog (off now), marsh, wetland, muskeg, auroral_garden (off), snowblossom_grove, origin_valley. Customize: biome_toggles.json, generation.toml. DT: dtbop. Nether names in jar: crystalline_chasm, erupting_inferno, undergrowth, visceral_heap, withered_abyss; End: end_wilds, end_reef, end_corruption (dimension assignment UNCONFIRMED).
- Oh The Biomes We've Gone (installed) 2.6.3 (2026-10-10). Fit HIGH: enchanted_tangle, forgotten_forest, weeping_witch_forest, pale_bog, cika_woods, black_forest, white_mangrove_marshes, cypress_wetlands/swamplands, skyris_vale, ebony_woods, overgrowth_woodlands, sakura_grove, temperate_grove. Toggles + 3 region weights. DT: dtbwg (beta).
- Regions Unexplored (installed) 0.6.3 (2026-10-19). ~75 biomes incl. caves (bioshroom_caves, redstone_caves, scorching_caves, prismachasm) and nether ones (infernal_holt, inferno, blackstone_basin, redstone_abyss; set UNCONFIRMED). Fit HIGH: alpha_grove, fen, fungal_fen, glistering_meadow, hyacinth_deeps, magnolia_woodland, mauve_hills, wisteria_grove, willow_forest, spires, bioshroom_caves. Customize common.json; datapack overrides. DT: dtru. Add-on "RU: Expansion" 1.0.1 (2025-08) UNCONFIRMED.
- Nature's Spirit 2.3.1-1.21.1 (2026-10-19): realistic-ish; needs Lithostitched; fit LOW-MEDIUM; DT addon 1.3.
- Wetland Whimsy 2.1.0-1.21.1 (2026-10-20): overhauled swamps, Marsh, Bald Cypress, ruins. Fit HIGH for bogs. Uses biome modifiers on vanilla Swamp so coexists with other swamp mods (tested with Nature's Spirit per page). No DT addon seen.
- Ecologics 2.3.7: light, fit LOW-MEDIUM. Alex's Magical Biomes 1.1.1 (2025-03, stale, 5k dl): quality UNCONFIRMED. Wild Aside 2.2.2 (2025-10, 5k): Glowing Hickory Forest, needs TerraBlender, fit MEDIUM. Amaranth 1.3.2 (2026-10, 2k; deps TerraBlender, Twigonometry, Kotlin for Forge) fit LOW-MEDIUM. Mystic's Biomes 3.5.3 fit MEDIUM-LOW. Spawn 4.0.8 (wilderness mobs/biomes). Hydrological 1.3.2 (beta, replaces vanilla biomes; unlikely to coexist with BOP/BWG/RU).
- Terralith 2.6.2 neoforge (2026-06-09): ~95 biomes, skylands, caves. Fit MEDIUM (Moonlight Grove, Amethyst Rainforest) but real-world flavour dilutes Faerie. terralith.json toggles (custom structures, fog, skylands, terrain slabs). Needs Lithostitched; page says OK with TerraBlender mods; cannot be removed from an existing world. DT: Dynamic Trees - Terralith 1.3.0.
- CliffTree 3.3 backport (2026-09-11): vanilla-style tweaks; Tectonic tweaks bundled. Geophilic 3.7 (2026-09-24, includes 1.21.1): subtle vanilla biome upgrades, compatible with Tectonic/Lithosphere per page, fit MEDIUM. WWOO 2.6.7: fit LOW. Larion 4.3.0 (2025-03, stale, 1.21.1-1.21.4): terrain/layout only, height -128..512, updates break continuity.
- Eternal Starlight 0.9.1 (2026-09-20, 756k dl): separate dimension. Faerie and the Fae 0.0.1 (2026-09-04, 100 dl): far too early. Feywild 5.6.3: summons, biomes UNCONFIRMED.

### 3b. Terrain shapers
- Tectonic 3.0.28-neoforge-21.1 (2026-09-11; project updated 2026-10-18). Very active; supported lines 1.21.1 and 26.1. Continents/islands, huge mountain ranges, deep oceans, underground rivers, lava tunnels, canyons, dunes, plateaus, wetlands. Needs Lithostitched. In-game config (https://github.com/Apollounknowndev/tectonic/wiki/Config): vertical scale, increased height (to Y640), ultrasmooth (can break deep oceans/windswept), continent/erosion/ridge scale, ocean offset/depth, temperature and vegetation multiplier/scale/offset, cave toggles (cheese, noodle, spaghetti, carvers, lava tunnels), underground rivers. Page: compatible with TerraBlender/Biolith mods (BOP, RU, NS, BWG named); integrated Terralith version; CliffTree tweaks bundled. Not officially supported with BetterX libs. Performance: no author numbers (UNCONFIRMED).
- Lithosphere 1.8.2+mod (2026-08-28, includes 1.21.1): cinematic continents, karst, cliffs. Replaces noise_settings (overworld-changing datapacks incompatible). Says BOP, NS compatible. Recommends C2ME and Noisium. Likely exclusive with Tectonic (UNCONFIRMED).
- Epic Terrain 0.1.4 (beta), Epic Terrain Compatible 1.0.3, Cascades 1.0.4.1 (2024-12): UNCONFIRMED.

### 3c. Caves
- YUNG's Cave Biomes, Better Caves (installed; Better Caves overlaps Tectonic cave toggles, UNCONFIRMED). Galosphere 1.5.5 (2026-06): crystal cave biomes, good fit. Alex's Caves Continued 1.1.3 (2026-10-19): rare cave biomes, not fae. Spelunkery 0.4.4, Caves & Canyons 2.0 (datapack), Caverns & Chasms 3.0.1, Immersive Caves 1.4.2 (stale).
- No dedicated fairy crystal cave mod found. Best sources: RU prismachasm/bioshroom_caves, Galosphere, Terralith amethyst caves, BOP crystalline_chasm (nether).

## 4. Nether (Unseelie)
- BetterNether New Dawn 21.0.29 (2026-10-19; installed 21.0.27 disabled). Solo maintainer, 15 open issues (https://github.com/Reijin2312/BetterNether-New-Dawn/issues). Many biomes (new Gloomwood), 3D blocks, tools, structures, mega lava lakes. Needs BCLib, WunderLib, WorldWeaver. Fit HIGH but heavy and cluttered style. Config: biomes_toggle.json, structures_toggle.json, world.json, game rules. TerraBlender compat claimed. Issues: #47 Featurify surfaces; #42/#49 hang on "Preparing world generation" (1.21.11 Fabric; not confirmed on 1.21.1). DT: dynamictrees-betternether 2.2.0.
- Incendium Legacy 5.4.4 (2024-12-04, alpha, gv 1.21-1.21.4): datapack, 8 biomes (Quartz Flats, Withered Forest, Infernal Dunes), 9+ structures, items, mobs. Fit HIGH. NOT compatible with Amplified Nether (author). Incendium Biomes Only v3.1.0 (2025-11-25) strips items/mobs/structures; 1.21.1 support per API, UNCONFIRMED in game.
- Amplified Nether 1.2.16 (installed): terrain only, 256 tall; "often compatible with Better Nether" per its page.
- Abyssaline Nether 1.0.1+mod (2026-07-22, includes 1.21.1): terrain overhaul (lava rivers, valleys, 256 height) + 7 biomes + revamped vanilla. Author: do not use with other biome mods/datapacks (names Incendium, BOP). Recommends C2ME and Noisium.
- Pyrellium 0.4.1-1.21.1-neo (2026-10-08, native NeoForge, beta, 14k): 9 biomes (Flaming Forests, Icy Depths, Spider Sanctuaries, crystal forest). Author: works with all major Nether mods. Fit MEDIUM-HIGH.
- Gardens of the Dead 5.0.2 (2025-12-08): Soulblight Forest, Whistling Woods; eerie, light; BetterNether New Dawn adds explicit compat. Fit MEDIUM-HIGH.
- Eternal Nether v21.1.3 (updated 2026-09-27) structures/mobs; Jaden's Nether Expansion 2.4.1 (2026-08) content heavy; Hearths 1.0.5 (2025-10) improves 3 vanilla biomes (compatible with Amplified Nether); Even Better Nether 1.3.0 (2025-05, stale; incompatible with BCLib/BetterNether/BetterEnd); Atmospheric Nether 2.0.0 (UNCONFIRMED); Nether Depths Upgrade 3.3 (fauna).
- Structures only: YUNG's Better Nether Fortresses (installed), Formations Nether, MNS Nether Structures, Dungeons Dimensions: Nether.
- BOP and RU already add nether biomes (BOP nether weight 13/2); overlap with a full overhaul needs a test. No Cinderscapes-like port found on Modrinth for 1.21.1 NeoForge.

## 5. End (edge of the realm)
- BetterEnd New Dawn 21.0.38 (2026-10-19; installed 21.0.36 disabled; 367k dl; 20 open issues https://github.com/Reijin2312/BetterEnd-New-Dawn/issues). 24+ biomes, 9 wood types, configurable End generator, infusion rituals, Eternal Portals. Needs BCLib, WunderLib, WorldWeaver. Fit HIGH (Crystal Mountains, Foggy Mushroomland, Lantern Woods, Umbra Valley). Config: biomes_toggle.json, structures_toggle.json, generator.json, portals.json, client.json. Page: TerraBlender compat added, only partial C2ME compat. Issues: #98 crash entering the End (platform UNCONFIRMED), #76 stuck at world prep (Fabric 1.21.11), #117 flower_islets not found (26.3). Changelog: fixed server freezes from synchronous chunk gen in Eternal Portal search and concurrent plant generation crashes. DT: dynamictrees-betterend 2.2.0 (installed disabled); a separate dtbetterend 1.0.2 by another project also exists.
- Unusual End 2.3.1b-neo (2026-09-11, 1.58M dl): reworks vanilla End biomes, adds Gloopy Plains, Warped Reef, structures, mobs; designed to coexist with vanilla and modded End. Fit MEDIUM. Lowest conflict risk. Needs a library (name UNCONFIRMED).
- Stellarity 3.1.0+mod / datapack (2026-10-10, tagged 1.21 and 1.21.1): 23 End biomes, new terrain, magic-fantasy tone, items. Fit HIGH on tone. Page text describes 26.x, 1.21.1 build may differ (UNCONFIRMED). Stellarity Lite latest is tagged 1.21.8+.
- The Beyond 1.0.1 (2026-10-21, 33k, early access): full End terrain, lighting, mobs; install Isleweaver 0.0.3b-InDev with other End mods. Aesthetic UNCONFIRMED.
- Astrological 1.7.1 (2026-10-05, 21k): extra island layers, start on outer islands; may fight the Veil story.
- Nullscape 1.2.14 (2025-10-07, includes 1.21.1): barren huge End, 384 height. Author: incompatible with most End worldgen except Better End.
- Enderscape: NeoForge 1.21.1 file only 1.0.9 beta (2025-08); newer are Fabric-only on 1.21.1 or 26.1+, "no backports". Not viable.
- YUNG's Better End Island 3.1.2 (installed; compat with BetterEnd's central island UNCONFIRMED). MES End Structures 2.1.1. Outer End Wilds 2.0, Cool End 0.3.0, End Expanse 1.0.0, The End Reimagined 0.5.4: small/new, UNCONFIRMED.
- TerraBlender [end] config shares End biome space (edge, highlands, midlands, island sizes + vanilla weights).

## 6. Performance
- Tectonic and Lithosphere raise generation cost (height, mountains, caves). Lithosphere and Abyssaline authors recommend C2ME + Noisium. No Tectonic benchmarks found.
- C2ME 0.4.0-alpha.0.123: parallel worldgen, vanilla parity by default; mod worldgens "usually run well but may cause issues"; thread-safety sanitizers. BetterEnd: partial compat only.
- Fast Noise 1.0.13: author claims 10-18% overworld, much more Nether/End; WorldWeaver maintainer reports NeoForge crashes. NoisiumForked 2.7.0 (2026-02). Tpsum 0.0.3 UNCONFIRMED. Benchmark before stacking.
- Biome count effect UNCONFIRMED. Heavy features named by authors: BetterEnd custom generator, BetterNether mega lava lakes, Terralith structures/skylands (toggle).
- "Preparing world generation" hangs in New Dawn repos are on 1.21.11/26.x Fabric.

## 7. Dynamic Trees addons (1.21.1 NeoForge)
Available: BOP, BWG (beta), RU, Nature's Spirit 1.3, Terralith 1.3.0, BetterEnd 2.2.0 (id hsutGSf2), BetterNether 2.2.0 (id STvBgZH8). Not found: Wetland Whimsy, Pyrellium, Gardens of the Dead, Eternal Starlight, Stellarity, The Beyond, Unusual End. Dynamic Trees Universal Compat (2026-09-12) auto-detects modded wood; reliability UNCONFIRMED.

## 8. Conflicts summary
- TerraBlender and Lithostitched coexist in all documented combos.
- WorldWeaver: update to 21.0.29 first. Remaining: wrong-dimension biomes #13, BOP toggles #7, Biolith combo #8.
- Tectonic with BOP/RU/NS/BWG documented OK; with BetterX libs unsupported; with Terralith/CliffTree needs bundled tweaks. Terrain owners compete: Tectonic, Lithosphere, Larion, Hydrological, Terralith.
- Datapack vanilla-biome rewriters (Geophilic, WWOO, Terralith, CliffTree): at most one.
- Nether: Incendium vs Amplified Nether conflict; Abyssaline exclusive; BetterNether "often compatible" with Amplified Nether.
- End: Nullscape exclusive except BetterEnd; Stellarity, The Beyond, Astrological each own End terrain; Unusual End and BetterEnd most layerable.
- Featurify cannot move BetterX biomes between dimensions cleanly. C2ME alpha: partial with BetterEnd.

## 9. Shortlists to test
Overworld
1. BOP + BWG + RU curated for fae biomes + Wetland Whimsy + Tectonic. Fae pool: BOP mystic_grove, ominous_woods, old_growth_woodland, glowing_grotto, moor, bog, fungal_jungle, auroral_garden; BWG enchanted_tangle, forgotten_forest, weeping_witch_forest, pale_bog, cika_woods; RU alpha_grove, fen, fungal_fen, glistering_meadow, hyacinth_deeps, magnolia_woodland, mauve_hills, wisteria_grove, willow_forest, bioshroom_caves. Dials: vanilla_overworld_region_weight, BOP/BWG weights, RU group weights.
2. Same without Tectonic (cost control), or Lithosphere instead.
3. Terralith + Tectonic + Wetland Whimsy (judge whether too real-world).
4. Curated trio + Geophilic + Tectonic.
Nether
1. BetterNether New Dawn (libs updated), BOP/RU nether biomes off, optionally Amplified Nether.
2. Incendium Biomes Only + Gardens of the Dead + Pyrellium, Amplified Nether removed.
3. Abyssaline Nether alone.
4. Pyrellium + Gardens of the Dead + Amplified Nether (lowest conflict).
End
1. BetterEnd (+ DT BetterEnd) trimmed to eerie biomes; keep or drop YUNG's Better End Island after testing.
2. Unusual End + BOP end biomes.
3. Stellarity (verify the 1.21.1 build).
4. Nullscape (+ BetterEnd only) for a stark void.

## 10. Test method
- Chunky: NeoForge 1.21.1 file Chunky-NeoForge-1.4.23.jar (2025-04-04) on Modrinth (1.4.40 exists only for Bukkit/Folia/Sponge). /chunky world, radius, start, progress; compare "Task finished" times, same seed, fresh world, same JVM args; C2ME config is config/c2me.toml.
- spark: spark-1.10.124-neoforge-1.21.1 (2025-02-23). /spark profiler start --thread * during pregen; /spark health; /spark tickmonitor; look at NoiseBasedChunkGenerator, surface rules, features, biome source.
- Neither is installed; adding them needs the author's approval.
- Record per combo: world creation time, chunks/sec per dimension, log warnings, /locate biome for each fae biome (Nature's Compass helps), memory, tick time. Test client and dedicated server.

## 11. Open questions
1. End and Nether scope: terrain/biomes only, or content mods with items/rituals needing progression integration?
2. Do BetterNether/BetterEnd/WorldWeaver 21.0.x coexist with Lithostitched 1.8, RU 0.6 and Tectonic on NeoForge 1.21.1? Only Fabric 1.21.11 evidence found.
3. Why was BetterEnd disabled (knowledge/mods/betterend.md records no reason)?
4. Is Tectonic's cost acceptable on a small server? No numbers found.
5. Which of C2ME, Fast Noise, Noisium to keep; needs a benchmark.
6. Could fairy rings/glowing woods be Lithostitched/datapack features instead of more mods?
7. Bog iron needs a custom ore feature in bog-type biomes (BOP bog, BWG pale_bog, RU fen, WW marsh).
8. Dimension assignment of BOP/RU nether/end biomes is from jar file lists only.
9. Distant Horizons (disabled) and Voxy WorldGen interplay not examined. CurseForge-only mods not searched.