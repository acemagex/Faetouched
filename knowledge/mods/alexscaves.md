---
type: Mod
title: Alex's Caves Neo
description: Six cave biomes under the overworld, each with its own mobs, blocks, structures and machines; in this pack three are disabled and the pack places the other three.
resource: https://modrinth.com/mod/EWeLZ8Wp
tags: [mobs, worldgen]
mods: { alexscaves: "2.0.4" }
integrates: [bettercombat, create, jei]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/alexscaves-2.0.4.jar
    title: Installed jar, META-INF/neoforge.mods.toml, lang, compat classes, biome tags and data
  - id: modrinth
    resource: https://modrinth.com/mod/alexscavesneo
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: report
    resource: ../../reference/research/2026-11-20-alexscaves.md
    title: "Jar survey (2026-11-20): Alex's Caves Neo 2.0.4, its biomes, worldgen, mobs, machines, materials and integration"
  - id: config
    resource: ../../minecraft/config/alexscaves-general.toml
    title: The generated general config (generation, mobs, Nuclear Furnace, nuke, loot and trades)
  - id: dumps
    resource: ../../reference/dumps/
    title: Registry dumps (entity_type.txt, item.txt, block.txt, fluid.txt, recipe_type.txt, tag-names.txt)
  - id: review
    resource: ../../reference/research/2026-11-21-alexscaves-disabled-content.md
    title: "Review list (2026-11-21): the content of the three disabled biomes, from the jar"
files: [../../minecraft/config/alexscaves-general.toml, ../../minecraft/config/alexscaves-client.toml, ../../minecraft/config/alexscaves_biome_generation/]
---

# What it adds

- An independent community port of Alex's Caves to 1.21.1 NeoForge, not by the original author.[^report][^modrinth] Six rare cave biomes below the overworld's surface: Magnetic Caves, Primordial Caves, Toxic Caves, Abyssal Chasm (on the deep ocean floor), Forlorn Hollows and Candy Cavity. A mixin on the overworld's multi-noise biome source swaps one in after the normal choice, in sparse cells (mean width 300 blocks, separation 900), where the climate's depth and continentalness fit (temperature too for Abyssal Chasm), and no nearer to spawn than 400 to 650 blocks, by biome; TerraBlender and biome modifiers play no part.[^report][^config]
- Registers 555 items, 352 blocks, 4 fluids (acid and purple soda, each with a flowing form), 83 entity types and one recipe type.[^meta] Each biome has its own blocks, features and structures (15 structures in all, among them the underground cabin outside the biomes, which leads into them), and four ores generate, each only inside its own biome: `alexscaves:galena_iron_ore` (Magnetic Caves), `alexscaves:radrock_uranium_ore` (Toxic Caves), `alexscaves:coprolith_coal_ore` and `alexscaves:guanostone_redstone_ore` (Forlorn Hollows).[^report][^dumps]
- Creatures by biome, by their lang names; each is registered as `alexscaves:` plus its name in lowercase with underscores (`alexscaves:deep_one_knight`). Most spawn from the biome files, in two new mob categories (cave creatures and deep-sea creatures), so only inside its biomes; each biome also lists vanilla mobs.[^report][^jar][^dumps]
  - **Magnetic Caves:** Magnetron, Teletor, Boundroid, Notor, Ferrouslime.
  - **Primordial Caves:** the dinosaurs Subterranodon, Vallumraptor (raids chests for meat), Grottoceratops, Tremorsaurus, Relicheirus (knocks trees over), Atlatitan (its stomps break blocks) and Trilocaris; the boss Luxtructosaurus.
  - **Toxic Caves:** Brainiac, Nucleeper (explodes and irradiates), Gammaroach, Raycat, Radgill; Tremorzilla, hatched from an egg, whose beam breaks blocks.
  - **Abyssal Chasm:** Deep One, Deep One Knight and Deep One Mage (they barter and trade), Hullbreaker, Lanternfish, Tripodfish, Sea Pig, Gossamer Worm; the Mine Guardian in its ruins.
  - **Forlorn Hollows:** Underzealot, Corrodent (digs), Vesper, Gloomoth, Watcher (takes over the player's camera), Forsaken.
  - **Candy Cavity:** Caniac, Gumbeeper, Gum Worm (large, digs), Caramel Cube, Sweetish Fish, Candicorn, Gummy Bear, Gingerbread Man, Licowitch.
- Machines and functional blocks: the Nuclear Furnace (`alexscaves:nuclear_furnace`, its own recipe type: a multiblock fuelled by `alexscaves:uranium_rod` that smelts like a fast blast furnace and goes critical without barrels for its waste), the Spelunkery Table (cave maps and tablets), the Conversion Crucible (changes the biome in a small area), the Confection Oven (spawns gingerbread men on a redstone signal), the magnetic quarry, and scarlet and azure magnets that move up to 27 metal blocks; also a nuclear bomb and a submarine.[^report][^dumps]
- Radiation and acid: the irradiated effect, radiation and acid damage, acid lakes and vents in Toxic Caves; no layered gas blocks. Cave tablets and a cabin map are added to vanilla structure loot, and cabin maps to cartographer and wandering trader trades.[^report][^config]

# Role in the pack

Added by the author on 2026-11-20 for mobs that are more interesting and difficult to deal with than stat buffs. Spawn rules belong to B-022 (InControl), as in [0011](/decisions/0011-fae-and-fantasy-mobs.md).

**Placement since 2026-11-21** ([Caves](/archive/proposals/caves.md), option A):
- **Three biomes disabled** for thematic reasons (the author's call): Magnetic Caves, Toxic Caves and Candy Cavity, each with `"disabled_completely": true` in its file in `minecraft/config/alexscaves_biome_generation/`.
- **The other three are placed by the pack**, not by the mixin: the pack's negated climate depth makes the mixin's depth test fail everywhere. Primordial Caves and Forlorn Hollows take even slices of the cave zones, and Abyssal Chasm takes every zone under deep ocean (`minecraft/kubejs/data/faetouched/lithostitched/biome_injector/cave_zone/`). The spawn distance and the `[generation]` rarity settings no longer apply.
- **All six stay in the biome source's list.** Read from the 2.0.4 jar (2026-11-25), not seen in game: on server start `CommonEvents` adds every biome in the fixed list `ACBiomeRegistry.ALEXS_CAVES_BIOMES` (six) to the overworld biome source without reading `disabled_completely`, so Magnetic, Toxic and Candy stay in it though disabled. Tools that list biomes see six more, and anything keyed to the biome tags it puts them in reaches them (Toxic Caves is wasteland; Magnetic, Toxic and Forlorn are sparse; Primordial and Candy have no default monsters; Abyssal Chasm is deep ocean).[^report][^jar]
- **Spawn control.** Its mob spawns can be controlled by overriding its biome files in `minecraft/kubejs/data/alexscaves/worldgen/biome/`, by InControl, or by KubeJS `checkSpawn`; its cave creatures also spawn at chunk generation at 1.75x (`cave_creature_spawn_count_modifier`). Read from the 2.0.4 jar (2026-11-25: `NaturalSpawnerMixin` spawns cave creatures at chunk generation, with a chance modifier times the creature's probability), not seen in game.[^jar]
- **The disabled biomes' items stay visible.** The author reviews them later ([B-041](/backlog.md)). [The review list](../../reference/research/2026-11-21-alexscaves-disabled-content.md) shows what they take away:
  - Uranium: Toxic-only, apart from a Tremorzilla boss route (rods stay craftable that way). The Nuclear Furnace can't be built: its component needs `alexscaves:charred_remnant`, which only the Brainiac drops, and the Brainiac lives only in Toxic Caves.
  - Neodymium, the magnets and the quarry.
  - The candy chain, the Confection Oven and the Conversion Crucible.
  - 19 mobs and about 59 advancements.

# Dependencies

- **Requires:** [Citadel](/archive/mods-legacy/citadel.md).[^meta]
- **Optional / integrates with:** [Better Combat](/mods/bettercombat.md).[^jar]

# Config

- [alexscaves-general.toml](../../minecraft/config/alexscaves-general.toml): `[generation]` sets the biomes' rarity and size (`cave_biome_mean_width` 300, `cave_biome_mean_separation` 900, two randomness values) and `warn_generation_incompatibility`. Other keys cover mobs (`cave_creature_spawn_count_modifier` 1.75, `pathfinding_threads` 5, `devastating_tremorzilla_beam`, `watcher_possession`), the Nuclear Furnace (`nuclear_furnace_blasting_only`), the nuke (`nuke_max_block_explosion_resistance` 1000, `nuke_spawn_item_drops`), cave map searches, loot chances and the cabin-map trades (`cartographers_sell_cabin_maps`, `wandering_traders_sell_cabin_maps`).[^config]
- [alexscaves_biome_generation/](../../minecraft/config/alexscaves_biome_generation/): one JSON file per biome: `disabled_completely`, `distance_from_spawn`, `alexscaves_rarity_offset`, the climate ranges and `dimensions` (the overworld only).[^report]
- [alexscaves-client.toml](../../minecraft/config/alexscaves-client.toml): client settings.

# Integration points

- [Better Combat](/mods/bettercombat.md): `server/compat/BetterCombatCompat` calls Better Combat's combat-flags API to turn a player's attacks off (what triggers it wasn't read).[^jar]
- [Create](/mods/create.md): acid and purple soda join Create's `#create:bottomless/allow` fluid tag, so they count as bottomless sources, and it adds to Create's `not_potion` item tag.[^jar][^report][^dumps]
- [JEI](/archive/mods-legacy/jei.md): a JEI plugin (`compat/jei`) with categories for the Nuclear Furnace and the Spelunkery Table, and subtypes for cave tablets and jelly beans. There is no EMI plugin, so these reach [EMI](/mods/emi.md) through its JEI support: the log of 2026-11-23 shows EMI's JEI bridge loading "Nuclear Furnace Blasting" and "Spelunkery Table Translation" (whether the pages draw right in EMI wasn't checked).[^jar][^report]
- Other pack mods carry data or config for it: Supplementaries' common config maps its cave paintings to smooth limestone, EntityCulling's config already lists the gum worm, and Just Enough Breeding has taming and transformation pages for its mobs ([recipe types](/apis/recipe-types.md)).[^report]

# Test pack

`test`: adds 555 items, 352 blocks, 4 fluids, 83 entity types and worldgen; its recipe type `alexscaves:nuclear_furnace` is not on the closed light list.

# Open questions

- **Biome placement:** since 2026-11-21 the pack places the three remaining biomes itself (see "Role in the pack"), by its cave-zone injectors; the mixin no longer places any. Whether its remaining cave structures still fit the zones is unchecked ([Caves](/archive/proposals/caves.md)).
- `/biome share` sampled the biome source at Y 64 until 2026-11-20, where these biomes could count as land shares under high ground (unconfirmed); since commit `0b9cea1` it reads each column's surface, where their depth conditions shouldn't hold (unchecked).
- **Ores:** of its four ores, galena iron ore (Magnetic Caves) and radrock uranium ore (Toxic Caves) went with those biomes' disabling (2026-11-21); coprolith coal ore and guanostone redstone ore (Forlorn Hollows, which the pack still places) remain. The coal ore is tagged `#minecraft:coal_ores` and `#c:ores/coal`, against [materials](/gameplay/materials/index.md)' coal-less overworld.[^report][^dumps] The biome files of the three remaining biomes (Primordial Caves, Forlorn Hollows, Abyssal Chasm) list vanilla's coal and iron ore features (read from the jar's biome files; the game's export, `minecraft/local/visualizer/biomes/alexscaves.json`, shows the same, before biome modifiers run). The pack removes vanilla coal and iron from `#minecraft:is_overworld` by biome modifier ([remove_coal_and_iron.json](../../minecraft/kubejs/data/faetouched/neoforge/biome_modifier/remove_coal_and_iron.json)); none of the three biomes is in that tag (the same export; the mod adds Abyssal Chasm to `#minecraft:is_deep_ocean`) and no pack file overrides them, so coprolith coal and vanilla coal and iron very likely generate there. To check in game.[^report][^jar]
- **Name clash:** its "galena" (`alexscaves:galena`) is a stone, while the pack's Galena is the lead ore. Its sulfur and limestone overlap materials the [profession palette](/archive/professions/profession-palette.md) plans (brimstone, which BOP and BetterEnd already add as blocks; limestone).[^dumps]
- **Machines:** the Nuclear Furnace, the Spelunkery Table, the Conversion Crucible, the Confection Oven, the magnetic quarry and the block-moving magnets. The vision runs technical content through one shared mechanical backbone, currently Create ([the vision](/vision/pack-vision.md)), factories run on [Multiblocked2](/mods/mbd2.md), and BetterEnd's and BetterNether's machines are to be disabled and hidden ([processing techniques](/gameplay/processing/index.md)). The disabled biomes' machines are on the review list for [B-041](/backlog.md) (see "Role in the pack"); the Spelunkery Table, and which of these stay, are still the author's call. Its recipe viewer plugin is JEI only, and EMI shows its categories through JEI's support.
- **World-changing:** the nuclear bomb, Tremorzilla's beam and several block-breaking mobs (Atlatitan, Luxtructosaurus, Corrodent, Relicheirus) change the world; config keys limit some of them (`nuke_max_block_explosion_resistance`, `nuke_spawn_item_drops`, `devastating_tremorzilla_beam`, `watcher_possession`).[^report][^config]
- Acid, radiation and the irradiated effect resemble the pack's [gas engine](/gameplay/gases/index.md) in theme; there are no layered gas blocks.[^report]
- Its three saplings (`alexscaves:pewen_sapling`, `alexscaves:ancient_sapling`, `alexscaves:thornwood_sapling`) and its trees are outside [Dynamic Trees](/mods/dynamictrees.md).[^report][^dumps]
- **Performance:** the caves runs measured the cave biomes as a whole (Alex's Caves' three among them) at about a quarter to a third more generation time, 122 s against 91-99 s for 288 chunks, likely from their features and structures, though run-to-run noise is at least 25 s ([Caves](/archive/proposals/caves.md), "Revision"). Its own share is unmeasured: a mixin adds a structure check to every ore placement in every biome; the ocean trench structure is dense (spacing 2); `pathfinding_threads` is 5 for its big mobs; chunk generation is already CPU-bound ([findings](../../reference/research/2026-11-19-chunkgen-profile.md)).[^report][^config]
- Cave tablets and the cabin map go into vanilla structure loot (abandoned mineshafts, bastions, jungle temples, underwater ruins, woodland mansions, witch huts, suspicious sand) and cabin maps into cartographer and wandering trader trades; underground cabins generate in biomes tagged `#minecraft:stronghold_biased_to`.[^report][^config]
- Beside [YUNG's Better Caves](/archive/mods-legacy/bettercaves.md), [YUNG's Cave Biomes](/archive/mods-legacy/yungscavebiomes.md) and [Underground Rivers](/archive/mods-legacy/underground_rivers.md) it generates together under option A: the pack places every cave biome, its three remaining ones included, in its own zones, with Better Caves' two cave carvers' `noise_threshold` lowered by 0.03 (to 0.92 and 0.79, in `minecraft/kubejs/data/bettercaves/worldgen/configured_carver/better_cave.json`) and Underground Rivers on; headless runs measured them together and the author played it ([Caves](/archive/proposals/caves.md)). The mod list behind its generation-incompatibility warning (`warn_generation_incompatibility`, still true) wasn't traced.[^report]
- What the port changed from the original 1.20.1 mod is unknown beyond the 2.0.4 changelog.[^report]
- Not yet tested in game.

[^jar]: Installed jar `alexscaves-2.0.4.jar`: `META-INF/neoforge.mods.toml`, `en_us.json` entity names, `compat/jei` and `server/compat/BetterCombatCompat` classes, `data/create` and biome tags.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
[^report]: `reference/research/2026-11-20-alexscaves.md`, sections 1 to 8 and "Flags for the pack".
[^config]: `minecraft/config/alexscaves-general.toml` as generated by 2.0.4.
[^dumps]: `reference/dumps/`: entity, item, block, fluid and recipe type IDs, and `tag-names.txt` for the tags.
