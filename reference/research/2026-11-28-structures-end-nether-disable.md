# Research: End and Nether structures, intended disable routes, and the stronghold question

Date 2026-11-28. Pack versions read from reference/modlist.csv: BetterEnd 21.0.40, BetterNether 21.0.31, BCLib 21.0.30, WorldWeaver (wover) 21.0.32, YUNG's Better End Island 1.21.1-NeoForge-3.1.2, Hearths 1.0.5, Structurify 2.0.43. Nothing in the pack was changed. "Read" means I read the jar entry or config; "inferred" means I reasoned from bytecode or vanilla code; both are marked.

Jar paths below are inside minecraft/mods/BetterEnd-21.0.40.jar (BE), BetterNether-21.0.31.jar (BN), `Hearths v1.0.5.mod.jar`, YungsBetterEndIsland-1.21.1-NeoForge-3.1.2.jar (BEI), structurify-neoforge-2.0.43+mc1.21.1.jar (SF). Vanilla data was read from libraries/net/minecraft/client/1.21.1-20240808.144430/client-...-extra.jar (data) and ...-srg.jar (classes).

## Headline findings

1. **Every item on the author's BetterEnd keep list is a registered structure** (data/betterend/worldgen/structure/<id>.json in BE, mostly `minecraft:jigsaw`, a few custom types). None is only a feature or loose NBT. BetterEnd has 38 registered structures; 26 are on the keep list, 12 must go.
2. The older "biome_structures" placed features still exist in the jar (`betterend:<biome>_structures`, six of them, type `betterend:building_list_feature`) **but no biome file in the jar references them** (jar.js grep of the whole jar finds the id only in its own configured_feature/placed_feature files and the datagen .cache). They look like leftovers, replaced by the jigsaw structures. So there is no separate feature route to take out for them. Read.
3. BetterEnd's `structures_toggle.json` has only 14 keys. It can switch off 3 of the 12 pieces that must go (`end_bridge`, `eternal_portal`, `end_village`). The other 9 have no key: use Structurify, or a datapack override of their structure_set / biome tag.
4. BetterNether's `structures_toggle.json` has 10 keys and covers every Nether structure the author wants gone. `mega_lava_lake` (keep) has no key. `pyramid` and `jungle_temples` share one structure_set.
5. Hearths is a pure datapack (modLoader `lowcodefml`): it has **no config**. Disable by Structurify or by overriding its two structure_sets.
6. **Stronghold (key finding): disabling `minecraft:stronghold` per structure in Structurify is the worst of the options for eyes of ender.** It leaves the 128 ring positions in place, so a thrown eye makes the server walk the ring chunks (up to 128 `getChunk(..., STRUCTURE_STARTS)` calls) looking for a start that never comes (inferred from vanilla bytecode, below). Disabling the **structure set** `minecraft:strongholds` (Structurify) or overriding the structure_set or biome tag removes the placements entirely, so the search ends at once. In all cases the eye is neither thrown nor consumed.
7. **There is another way into the End in this pack: BetterEnd's Eternal Portal ritual** (see E3). Nothing else found; no mod structure NBT contains `end_portal_frame`.

---

## A. Better End (betterend)

### A1. Registered structures (38), mapped to the keep list

Source for all rows: data/betterend/worldgen/structure/*.json and structure_set/*.json (BE), read. Spacing/separation are the structure_set `random_spread` values.

| Keep-list name | Structure ID | Type (read) | Set (spacing/sep) | Toggle key |
|---|---|---|---|---|
| Blossoming Spires Ruins | `betterend:blossoming_spires_ruins` | jigsaw, 8 NBT pieces | own (5/2) | none |
| Chorus Forest Fallen Tree | `betterend:chorus_forest_fallen_tree` | jigsaw, 4 pieces | own (11/5) | none |
| Chorus Forest Stump | `betterend:chorus_forest_stump` | jigsaw, 3 pieces | own (12/6) | none |
| End Lake | `betterend:end_lake` | custom `betterend:end_lake` | own (6/1) | `end_lake` |
| End Lake Normal | `betterend:end_lake_normal` | custom | own (5/2) | `end_lake_normal` |
| End Lake Rare | `betterend:end_lake_rare` | custom | own (6/2) | `end_lake_rare` |
| Foggy Mushroomland Fallen Tree | `betterend:foggy_mushroomland_fallen_tree` | jigsaw, 2 pieces | own (12/6) | none |
| Foggy Mushroomland Library | `betterend:foggy_mushroomland_library` | jigsaw, 1 piece | own (16/8) | none |
| Foggy Mushroomland Ruins | `betterend:foggy_mushroomland_ruins` | jigsaw, 3 pieces | own (9/4) | none |
| Foggy Mushroomland Stump | `betterend:foggy_mushroomland_stump` | jigsaw, 2 pieces | own (12/6) | none |
| Giant Ice Star | `betterend:giant_ice_star` | custom | own (16/8) | `giant_ice_star` |
| Giant Mossy Glowshroom | `betterend:giant_mossy_glowshroom` | custom | own (16/8) | `giant_mossy_glowshroom` |
| Lantern Woods Light 1 | `betterend:lantern_woods_light_1` | jigsaw, 1 piece | own (16/8) | none |
| Lantern Woods Log | `betterend:lantern_woods_log` | jigsaw, 2 pieces (log_1, log_2) | own (12/6) | none |
| Lantern Woods Ruins | `betterend:lantern_woods_ruins` | jigsaw, 2 pieces | own (12/6) | none |
| Lantern Woods Stump | `betterend:lantern_woods_stump` | jigsaw, 3 pieces | own (9/4) | none |
| Megalake | `betterend:megalake` | custom | set `betterend:megalake` (4/1) with megalake_small | `megalake` |
| Megalake Small | `betterend:megalake_small` | custom | same set | `megalake_small` |
| Mountain (Crystal Mountains) | `betterend:mountain` | custom | set `betterend:mountain` (3/2) with painted_mountain | `mountain` |
| Painted Mountain | `betterend:painted_mountain` | custom | same set | `painted_mountain` |
| Shadow Forest Fallen Log | `betterend:shadow_forest_fallen_log` | jigsaw, 2 pieces | own (14/7) | none |
| Shadow Forest Ruins | `betterend:shadow_forest_ruins` | jigsaw, 8 pieces | own (7/3) | none |
| Shadow Forest Stump | `betterend:shadow_forest_stump` | jigsaw, 2 pieces | own (14/7) | none |
| Small Island | `betterend:small_island` | custom | own (5/2) | `small_island` |
| Sulphuric Cave | `betterend:sulphuric_cave` | custom | own (9/4) | `sulphuric_cave` |
| Umbrella Jungle Jellyshroom Cluster | `betterend:umbrella_jungle_jellyshroom_cluster` | jigsaw, 1 piece | own (16/8) | none |

Note the mountain set and megalake set each hold two structures, and the keep list keeps both of each pair, so no set has to be split.

### A2. The 12 BetterEnd structures not on the keep list (these must go)

| Structure ID | Set (spacing/sep) | Toggle key | What it is |
|---|---|---|---|
| `betterend:blossoming_spires_house` | own (24/8) | none | jigsaw, `house.nbt` |
| `betterend:chorus_forest_ruins` | own (8/4) | none | jigsaw, ruins_1..8 |
| `betterend:crashed_ship` | own (24/12) | none | jigsaw, `structure/crashed_ship.nbt`. **Also a placed feature of the same name**, see below |
| `betterend:end_bridge` | own (6/2) | `end_bridge` | custom, bridges between islands |
| `betterend:end_village` | own (34/8) | `end_village` | jigsaw, village pools (centre, houses, streets...) |
| `betterend:eternal_portal` | own (40/12) | `eternal_portal` | custom type `betterend:eternal_portal` (step raw_generation), the ruined Eternal Portal. **Alternative End access, see E3** |
| `betterend:foggy_mushroomland_tree_house` | own (16/8) | none | jigsaw |
| `betterend:lantern_woods_cabin` | own (16/8) | none | jigsaw |
| `betterend:shadow_forest_small_mansion` | own (20/10) | none | jigsaw |
| `betterend:umbrella_jungle_house_1` | own (16/8) | none | jigsaw |
| `betterend:umbrella_jungle_house_2` | own (16/8) | none | jigsaw |
| `betterend:umbrella_jungle_ruins` | own (7/3) | none | jigsaw, ruins_1..6 |

Structure sets that exist only for them are named like the structure (data/betterend/worldgen/structure_set/<name>.json).

**Crashed ship, two ways.** Besides the structure, `data/betterend/wover/worldgen/biome_modifications/defaults.json` adds the placed feature `betterend:crashed_ship` (feature type `betterend:crashed_ship`, `rarity_filter` 500, `in_square`) to every non-BetterEnd End biome tagged `wover:is_end/barrens`, `midland` or `highland` (read). A structure toggle or Structurify entry does **not** stop that feature. It has to be removed with a biome modifier (Lithostitched) or by emptying that modification's reach. Not tested whether the feature and the structure both appear in one world.

### A3. NBT pieces per structure (all pieces of the 12 to go go with the structure)

Template pools: data/betterend/worldgen/template_pool/biome/<biome>/<piece>.json (read, listing in scratch file be-pools.txt). Pieces per pool, all weight 1:

- blossoming_spires: `house` (house.nbt); `ruins` (ruins_1..8)
- chorus_forest: `fallen_tree` (1..4); `ruins` (1..8); `stump` (1..3)
- foggy_mushroomland: `fallen_tree` (1..2); `library`; `ruins` (1..3); `stump` (1..2); `tree_house`
- lantern_woods: `cabin`; `light_1`; `log` (log_1, log_2); `ruins` (1..2); `stump` (1..3)
- shadow_forest: `fallen_log` (1..2); `ruins` (1..8); `small_mansion`; `stump` (1..2)
- umbrella_jungle: `house_1`; `house_2`; `jellyshroom_cluster`; `ruins` (1..6)
- crashed_ship: `crashed_ship`; village: 6 pools (center_piece, decorations, houses, streets, street_decorations, terminators)

NBT files with **no** structure or pool in 21.0.40 (orphans, never placed by data): data/betterend/structure/biome/old_bulbis_gardens/* (3 fallen_tree, 3 tree_stump), the `structures.json` lists under data/betterend/structure/biome/<biome>/ (used only by the unreferenced `*_structures` features), and the pillars/portal NBT, which are used by code (end spikes and portal, see D).

Loot note from the 2026-11-22 inventory: `feature:betterend:biome_structures` rows (elytra, thallasium tools, templates, music discs) came from the building_list_feature chest processor. Since no biome uses those features in 21.0.40, those rows may now be stale (the same loot is in the jigsaw NBT chests); not checked per piece.

### A4. How BetterEnd's authors intend them to be disabled

**Config file** `minecraft/config/betterend/structures_toggle.json` (exists; all 14 keys `true`). Keys (read from the file and from `StructureToggleConfig`/`EndStructures`): `giant_mossy_glowshroom, megalake, megalake_small, end_lake, end_lake_normal, end_lake_rare, end_bridge, mountain, painted_mountain, eternal_portal, giant_ice_star, small_island, sulphuric_cave, end_village`.

- Mechanism (read, bytecode): `org/betterx/betterend/mixin/common/StructureMixin` injects at the head of `Structure.generate(...)`; if the structure's registry key has a config value `false`, it returns `StructureStart.INVALID_START`. A structure with **no key** is always enabled (`isEnabled` returns true when the map has no entry; `Optional.orElse(true)`).
- Granularity: per structure, all-or-nothing. It cannot disable individual NBT pieces, and the 24 jigsaw/biome structures have no toggle at all. `crashed_ship` and the six `*_ruins/house/...` jigsaw ones are not toggleable.
- Effect: checked when a chunk generates a structure start, so **only new chunks**; structures already generated stay. Config is read at startup (restart needed).
- Using the toggle for the three it covers (`end_bridge`, `eternal_portal`, `end_village`) is the authors' own route; for the other nine there is no author route.

**Biome toggle** `minecraft/config/betterend/biomes_toggle.json` (27 biomes, all `true`) removes whole biomes, and with them the structures that only live in those biomes (the structure's `biomes` tag `#betterend:has_structure/<id>` lists the biomes). It is not a per-structure route and the keep list needs those biomes.

**Generic routes (not the authors', but work):**
- Structurify, `minecraft/config/structurify.json`: `structures[].name = "betterend:<id>"`, `is_disabled: true` (works on every `Structure`, including custom types, because it hooks `ChunkGenerator.tryGenerateStructure`; read, see section E).
- Datapack/KubeJS override (the pack already uses `minecraft/kubejs/data`): either (a) `data/betterend/worldgen/structure_set/<name>.json` with `"structures": []` (keep the placement block), or (b) `data/betterend/tags/worldgen/biome/has_structure/<name>.json` as `{"replace": true, "values": []}`. The has_structure tags exist for all 38 (listing at data/betterend/tags/worldgen/biome/has_structure/). Note the pack's own B-035 precedent replaced Twilight tags with one dummy biome rather than an empty list; whether an empty `values` is safe for a structure's biome tag was not tested.
- **Per piece** (e.g. drop only `ruins_5`): only by Structurify's `structure_template_pools` section (element_weights per pool) or a Lithostitched/datapack override of the pool JSON. The keep list asks for whole structures, so this is not needed. Structurify's weight range for pool elements (MIN/MAX constants) was not read, so I do not know whether weight 0 is allowed there. In structure_sets, weight 0 in `structure_weights` removes that entry (read, `StructureSetMixin` bytecode: entries with weight 0 are `removeIf`'d).

**Files in config/bclib:** `main.json` (`patches.apply_patches`) and `client.json` (fog/UI). Neither controls structures. BCLib and WorldWeaver register no structures themselves (their jars hold no worldgen/structure data; wover only provides the `StructureKey` API and `wover:amplified_nether` noise settings). Read.

**Config also in betterend:** `generator.json` (`structure` block: `generate_central_island`, `generate_obsidian_platform`, `has_portal`, `replace_portal`, `has_pillars`, `replace_pillars`, `biome_size_caves`, `end_city_fail_chance`; `entity.has_dragon_fights`), `portals.json`, `client.json`. See D and E.

### A5. Structure-like placed features in BetterEnd (not structures, Structurify cannot touch them)

From data/betterend/worldgen/placed_feature/ (read, names only; behaviour not read): `crashed_ship`, `fallen_pillar`, `floating_spire`, `spire`, `umbralith_arch`, `thin_umbralith_arch`, `obsidian_boulder`, `obsidian_pillar_basement`, `glow_pillar`, `menger_sponge`, `silk_moth_nest`, `geyser`, `sulphur_hill`, `pond_with_waterfall`, `desert_lake`, `sulphuric_lake`, `overworld_island`, `village_chorus`, `big_aurora_crystal_placed`. Only `crashed_ship` is a building; the rest are terrain decoration. The six `*_structures` features are orphaned (A, headline 2).

---

## B. Better Nether (betternether)

### B1. Registered structures (11)

Read from data/betternether/worldgen/structure/*.json and structure_set/*.json (BN) and the biome tags under data/betternether/tags/worldgen/biome/has_structure/.

| Structure ID | Keep? | Set (spacing/sep) | Toggle key | Pieces / biomes |
|---|---|---|---|---|
| `betternether:mega_lava_lake` | KEEP | own (24/8) | **none** | custom; biome tag `has_structure/mega_lava_lake` = `betternether:gloomwood` only |
| `betternether:pillars` | KEEP | own (20/8) | `pillars` | pillar_01..06 NBT; biome tag `#betternether:has_structure/nether_decorations` |
| `betternether:nether_city` | go | own (64/32) | `nether_city` | custom, 36 NBT under structure/city/ plus loot city*, library, wither_tower; 21 biomes incl. `minecraft:nether_wastes` |
| `betternether:pyramid` | go | `betternether:pyramid` (32/8), shared with jungle_temples | `pyramid` | lava/pyramid_1..4; 20 BN biomes |
| `betternether:jungle_temples` | go | **shares the `pyramid` set**; no set of its own | `jungle_temples` | ruined_temple, jungle_temple_altar, jungle_temple_2; biome `betternether:nether_jungle` only |
| `betternether:ghast_hive` | go | own (80/32) | `ghast_hive` | ghast_hive.nbt; ceiling placement |
| `betternether:altars` | go | own (40/16) | `altars` | altar_01..08 |
| `betternether:gardens` | go | own (50/16) | `gardens` | garden_01, garden_02 |
| `betternether:portals` | go | own (40/15) | `portals` | portal_01, portal_02 (ruined Nether portals) |
| `betternether:respawn_points` | go | own (32/24) | `respawn_points` | respawn_point_01..04 |
| `betternether:spawn_altar_ladder` | go | own (40/20) | `spawn_altar_ladder` | spawn_altar_ladder.nbt |

The spec's "any NBT features in biomes": BN's other NBT (data/betternether/structure/trees/*, upside_down_forest/*, bone_01..03, jungle_bones_*, room_01) are tree/vegetation/decoration pieces used by features and these structures, not structures; there is no registered structure for them. BN's configured features (88) are vegetation, ores, patches and `lava_pit`; none is a building. Not each one inspected beyond the names.

### B2. Intended disable route

**Config** `minecraft/config/betternether/structures_toggle.json` (exists, all `true`). Keys (read): `nether_city, pyramid, ghast_hive, spawn_altar_ladder, respawn_points, pillars, gardens, portals, altars, jungle_temples`. Mechanism identical to BetterEnd's: `org/betterx/betternether/mixin/common/StructureMixin` returns `INVALID_START` for a structure set to `false` (bytecode read). Keys exist only for the 10 above; `mega_lava_lake` is registered but has no key (so it cannot be switched off by config, which suits the keep list).

So setting these 9 to `false` removes all of B1's "go" rows: `nether_city, pyramid, ghast_hive, spawn_altar_ladder, respawn_points, gardens, portals, altars, jungle_temples`, and leaving `pillars: true` keeps Pillar. This is the authors' own route and needs no Structurify.

Other BN config: `world.json` `structure.city_in_overworld` (false; if true a wover biome modification (overworld_nether_city.json) lets nether_city generate in the Overworld); `biomes_toggle.json` (23 biomes, all true); `default_game_rules.json`; `client.json`.

Caveats: new chunks only; restart for the config; BN's `has_structure` tags are the generic alternative (empty a tag with a KubeJS `replace` file) and the `pyramid` set holds two structures, so emptying that set removes both. BN also adds biomes to vanilla Nether structure tags (data/minecraft/tags/worldgen/biome/has_structure/{bastion_remnant,nether_fortress,nether_fossil,ruined_portal_nether}.json, read), see D.

---

## C. Hearths (hearths)

Read from `Hearths v1.0.5.mod.jar`. It is a datapack in a mod wrapper (`META-INF/neoforge.mods.toml`: `modLoader="lowcodefml"`, `showAsDataPack=true`); the jar has 0 class files and there is no `minecraft/config/hearths*` file. **It has no config.**

Structures (data/hearths/worldgen/structure/*.json, all `minecraft:jigsaw`, step `local_modifications`, biome is a single literal id):

| Structure ID | Biome | Structure set | Keep? |
|---|---|---|---|
| `hearths:netherrack_spiral` | `minecraft:nether_wastes` | `hearths:netherrack_spirals` (spacing 6, sep 4) | KEEP |
| `hearths:crimson_tower` | `minecraft:crimson_forest` | `hearths:towers` (16/12), shared with warped_tower | go |
| `hearths:warped_tower` | `minecraft:warped_forest` | `hearths:towers` | go |

Ways to remove the two towers: Structurify entries (`hearths:crimson_tower`, `hearths:warped_tower`), or a KubeJS override of `data/hearths/worldgen/structure_set/towers.json` with `"structures": []` (set id is `hearths:towers`; note the spiral's set id is plural `netherrack_spirals`). A `has_structure` tag cannot be used: Hearths' `biomes` fields are plain biome ids, not tags.

Other Hearths content (not structures, so Structurify ignores it): placed/configured features (`large_netherrack_pillar`, `blackstone_disk`, `tall_*_fungus`, etc.) added to vanilla `nether_wastes`, `crimson_forest`, `warped_forest` through the pack's own copies of those biome files (data/minecraft/worldgen/biome/*.json inside the jar; a `f61` overlay also ships them and an `f41` overlay ships placed_feature files; which overlay applies at pack format 48 is inferred, not checked). Because Hearths overwrites those three vanilla biome files, it conflicts with any other pack that overwrites them; not tested. `rib_armor_trim_smithing_template` and horse armor loot from the two towers (2026-11-22 inventory) go with them.

---

## D. Vanilla End and Nether content, and YUNG's Better End Island

### D1. Vanilla structures (all read from the client extra jar, data/minecraft/worldgen/)

| Thing | Kind | ID / set | Biomes | How to turn off |
|---|---|---|---|---|
| End city (and ship) | structure | `minecraft:end_city`, set `minecraft:end_cities` (spacing 20, sep 11) | tag `#minecraft:has_structure/end_city`; BE overrides that tag to its own 9 biomes (amber_land, chorus_forest, dry_shrubland, foggy_mushroomland, glowing_grasslands, lantern_woods, neon_oasis, shadow_forest, umbrella_jungle), read in BE data/minecraft/tags/... | Structurify `minecraft:end_city`; or empty the set; BE also has `generator.json structure.end_city_fail_chance` (default 1; `EndCityFeatureMixin` makes a city fail unless a random roll hits 0 when the value is above 0; the exact odds formula was not read, so 1 is not necessarily "never") |
| Nether fortress | structure | `minecraft:fortress`, set `minecraft:nether_complexes` (27/4) with `bastion_remnant` | tag `has_structure/nether_fortress`; BN adds 14 biomes | Structurify per structure, or empty the set (that removes the bastion too) |
| Bastion remnant | structure | `minecraft:bastion_remnant`, same set | tag `has_structure/bastion_remnant`; BN adds 11 | same |
| Nether fossil | structure | `minecraft:nether_fossil`, set `minecraft:nether_fossils` (2/1) | BN adds `soul_plain`, `upside_down_forest` | Structurify or empty the set |
| Ruined portal (Nether) | structure | `minecraft:ruined_portal_nether`, in set `minecraft:ruined_portals` with the six Overworld variants | BN adds 23 biomes | Structurify per structure. Emptying the set would also remove the Overworld ones |
| End gateways | not a structure | feature `minecraft:end_gateway` placed by the dragon fight code (not a datapack feature) | | cannot be turned off by datapack; BEI: config `Spawn Vanilla End Gateways` only chooses between vanilla and BEI's own NBT gateway |
| Obsidian spikes | feature | placed feature `minecraft:end_spike` in biome `minecraft:the_end` features (step 4) | | removable from the biome (Lithostitched biome modifier), or BE `has_pillars=false`; BEI replaces the generation |
| Exit portal | code | `EndPodiumFeature`, instantiated by the dragon fight, not a registry feature | | BE `generator.json structure.has_portal=false` makes the feature return false (read, `EndPodiumFeatureMixin`); BEI has no switch |
| Obsidian platform | feature | `minecraft:end_platform` in `the_end` biome (step 10) | | BE `generate_obsidian_platform`; BEI `Spawn Vanilla Obsidian Platform` |

The pack's Structurify file currently has no entries for any of these. 

### D2. YUNG's Better End Island (betterendisland)

Read: jar listing, `minecraft/config/betterendisland-neoforge-1_21.toml`, class names, mixins list.

- It registers **no structures, structure sets or features in data**. It places NBT through code: `BetterEndGatewayFeature`, `BetterEndPodiumFeature` (tower and exit portal), `BetterEndSpawnPlatformFeature`, `BetterSpikeFeature`, driven by mixins (`EndDragonFightMixin`, `EndGatewayFeatureMixin`, `EndPlatformFeatureMixin`, `EndSpikeMixin`, `SpikeFeatureMixin`, `TheEndGatewayBlockEntityMixin`). So Structurify cannot see any of it.
- NBT under data/betterendisland/structure/: `gateway`, `spawn_platform`, `tower_initial`, `tower_broken`, `tower_bottom_open`, and 9 pillar variants each of `pillar_initial_N`, `pillar_guarded_N`, `pillar_broken_N`, `pillar_bottom_N` (N=1..9).
- Its config (all six keys, read): `Resummoned Dragon Drops Egg` (false), `Spawn Vanilla Obsidian Platform` (false), `Spawn Vanilla End Gateways` (false), `Play Bell Sound` (true), `Spawn Central Tower Initially` (true), `Respawn Central Tower on Resummon` (true). Setting the central tower and the vanilla platform/gateway switches is as far as it goes; there is no option to remove the pillars or the portal.
- It also provides `/end_island reset` and `/end_island ... forceNewPortalPos` (EndIslandCommand, read).
- BEI and BetterEnd both mix into the same End feature points (spikes, podium, platform): BEI's mixin priority is 500; betterend.mixins.common.json has no priority key, so BE uses the default 1000 and BEI's mixins apply first (read). Which one wins where both are active was not tested. BEI's `data/minecraft/tags/block/dragon_immune.json` adds blocks to the vanilla tag.

---

## E. Stronghold and the End portal

### E1. What Structurify does when `minecraft:stronghold` is disabled

Read from the Structurify jar (bytecode) and the vanilla client jar:

- Structurify's per-structure `is_disabled` is applied in `ChunkGeneratorMixin.structurify$trySetStructureStart` (it checks `disableAllStructures` and `StructureData.isDisabled()` for the structure's key and skips creating the start). So the structure is **never started in new chunks**, but it stays in its structure set.
- Structurify has **no special handling of `concentric_rings`, strongholds or eyes of ender** (jar.js grep for `stronghold|concentric|eye_of_ender` in the Structurify jar: 0 hits).
- `/locate`: handled. `LocateCommandMixin` throws a friendly "structure is currently disabled" message for a disabled id, and for a tag it checks each member. Read.
- **Eye of ender: not handled, and a search runs.** Vanilla `EnderEyeItem.use` calls `ServerLevel.findNearestMapStructure(#minecraft:eye_of_ender_located, pos, 100, false)`; on null it returns `InteractionResultHolder.consume` **without shrinking the stack or spawning an eye** (bytecode: `shrink`/`consume` are only on the non-null branch). With the structure disabled but the placements intact, `ChunkGenerator.getNearestGeneratedStructure` (concentric version) iterates every ring position (128) and, while nothing has been found, calls `getStructureGeneratingAt`, which calls `level.getChunk(x, z, ChunkStatus.STRUCTURE_STARTS)` unless `checkStructurePresence` already answers "not present". That is synchronous chunk loading or generation on the server thread (inferred from vanilla bytecode; I did not run it or find a bug report). Expect a lag spike per eye throw in a fresh world; I found no source confirming a hang, so treat "lag" as likely and "hang" as unknown.
- Structurify also offers a **structure-set** switch (`structure_sets[]` with `is_disabled`, config key list read from `StructureSetDataSerializer`). `StructureSetMixin` then returns an empty structure list for that set (read). Vanilla `ChunkGeneratorStructureState.hasBiomesForStructureSet` calls `StructureSet.structures()` and drops any set with no structure whose biomes the biome source can produce (bytecode read), so a disabled `minecraft:strongholds` set is **not registered in the generator state at all**: no ring positions are generated, `getPlacementsForStructure(stronghold)` is empty, and `findNearestMapStructure` finds nothing immediately (inferred from reading that code path; matches how vanilla treats a set with no valid biomes). This is the graceful Structurify route: disable `minecraft:strongholds` in `structure_sets`, not `minecraft:stronghold` in `structures`. Whether the set-level config is applied before the generator state is built (config is loaded at mod init) was not run.
- Global `general.disable_all_structures` also exists; it covers everything, including the keep list, so it is not usable.

### E2. Alternatives by datapack/KubeJS, and what eyes of ender do

| Method | File | Effect on stronghold | Eye of ender | Notes |
|---|---|---|---|---|
| Empty the structure set | `data/minecraft/worldgen/structure_set/strongholds.json` with `"structures": []` and the same placement | set dropped from the generator state (reasoning in E1); no ring computation, also saves world-load time | no search at all; not thrown, not consumed | needs no mod; new world or new chunks only; already generated strongholds in an old world stay but become unlocatable |
| Empty the biome tag | `data/minecraft/tags/worldgen/biome/has_structure/stronghold.json`, `{"replace": true, "values": []}` | structure has no biome, so `hasBiomesForStructureSet` is false, same outcome as above | same | vanilla value is `#minecraft:is_overworld`; other mods may add to this tag, replace wins if the pack's file loads last (Terralith not checked) |
| Empty `#minecraft:eye_of_ender_located` | `data/minecraft/tags/worldgen/structure/eye_of_ender_located.json`, `{"replace": true, "values": []}` | strongholds still generate (not wanted) | `findNearestMapStructure` with an empty tag returns null at once | useful only as a belt-and-braces; vanilla content is `["minecraft:stronghold"]` |
| Structurify structure-level | structurify.json `structures[]` | no starts generated | search over 128 ring chunks, then nothing | the laggy option |
| Structurify set-level | structurify.json `structure_sets[]` | as the set override | no search | as graceful as the datapack |

Eye behaviour in every case: the use returns "consume" with no effect: the player keeps the eye, no entity is thrown, no message. (Bytecode of `EnderEyeItem`.) `/locate structure minecraft:stronghold` reports failure ("could not find", or Structurify's disabled message).

All of these affect only chunks generated after the change (and, for the set/tag overrides, only worlds loaded after it). Pack is in test worlds, per the worldgen-tuning proposal.

### E3. Every other place an End portal or frame could appear or be made

Evidence: a script (scratch scan.js, scan2.js) ran `node tools/jar.js grep` over all 276 jars in minecraft/mods for `end_portal_frame`, `end_portal`, `minecraft:stronghold`, `eye_of_ender`, plus a pass for `end_gateway`; jar.js also opens gzipped .nbt. Results:

- **No mod structure NBT contains `end_portal_frame`.** The only `.nbt` files that mention `end_portal` are BetterEnd's `data/betterend/structure/portal/end_portal_active.nbt` and `end_portal_inactive.nbt` (the replacement exit-portal podium, used when `generator.json replace_portal` is true). Vanilla stronghold portal rooms are built in code (`StrongholdPieces`), not from NBT; I did not decompile that.
- Other jar mentions, none a source of portal frames: Alex's Mobs `AMPointOfInterestRegistry.class` (mentions end_portal_frame; purpose not read), ShetiPhian Core `texture_remap.json` (texture remap), Supplementaries (map markers `end_portal`/`stronghold`, tags `un_rotatable`/`rotateable_in_creative` listing the frame), Twilight Forest `common_protections.json` (block tag), World Preview (structure icon), Explorer's Compass (its default exclusion list names stronghold), Easy NPC and EntityJS (code names for the entity), Alex's Caves (a biome tag whose value is `#minecraft:stronghold_biased_to`).
- **No recipe or loot yields the frame:** reference/dumps/item.txt has `minecraft:end_portal_frame` and `minecraft:ender_eye`, but the game's own export of every recipe (minecraft/local/visualizer/recipes/, 87 files) and every loot table (minecraft/local/visualizer/loot/, 76 files) has **0 matches** for `end_portal_frame` (exported 2026-11-22; only namespaces in that export's meta.json). KubeJS (minecraft/kubejs) has 0 matches for `end_portal`, `stronghold`, `ender_eye`, `eye_of_ender`.
  The frame item still exists for creative and `/give` and a player can place frames by hand once they have one.
- **Vanilla exit portal after the dragon:** it is the End portal block ring placed by the dragon fight (`EndPodiumFeature`), leads End to Overworld only, and is not a datapack feature. BE `has_portal=false` removes it (read); BEI draws its own (`BetterEndPodiumFeature` uses `Blocks.END_PORTAL`) and has no switch. What a player does with no exit portal is not tested (they can die or use other means).
- **BetterEnd's Eternal Portal is an alternative way into the End.** `EternalRitual.getTargetWorld` (bytecode read): if the ritual's world is the End, the target is the dimension from `config/betterend/portals.json` (currently overworld, item `betterend:eternal_crystal`); **otherwise the target is `Level.END`**. So building the ritual in the Overworld (or any non-End dimension) opens a portal to the End. Requirements (from the guidebook entry data/betterend/patchouli_books/guidebook/en_us/entries/rituals/eternal_ritual.json and the recipe): a frame of `Runed Flavolite` (betterend `runed_flavolite` recipe/infusion), six eternal pedestals, and six `betterend:eternal_crystal`. The crystal is made by the infusion ritual (`data/betterend/recipe/eternal_crystal.json`: input `minecraft:end_crystal`, catalysts crystal_shards and ender_shard, 250 ticks) and also appears in `betterend:chests/end_village_bonus_loot`. The `eternal_pedestal` block has no craft recipe (other pedestals do) but a loot table that drops itself, so the ones in the End ruins are the source. In practice a player needs End items first, so it is an access bypass only after the End is reached; but if the author later hands out an End route, expect players to carry the ritual out and back. To remove it: toggle `eternal_portal: false` (BE route), and optionally remove the `eternal_crystal` recipe, and/or the `portals.json` entry (not tested what an empty list does). Also keep in mind the structure's `has_structure` tag is pushed onto every non-vanilla End biome (`eternal_portals.json` biome modification, read).
- Other mods adding dimensions or portals into the End: not looked for beyond the grep above (which would have caught `end_portal`/`stronghold` strings in code and data; it does not catch a portal built with another block name).

### E4. What breaks with no stronghold

- **Eyes of ender:** no function (E1/E2). They still craft (vanilla recipe; no recipe in the pack removes them; not checked for a KubeJS removal because the grep found none).
- **Advancements:** vanilla `story/follow_ender_eye` ("Eye Spy") is a `minecraft:location` trigger on `structures: minecraft:stronghold`, with parent `story/enter_the_nether`; `story/enter_the_end` has `follow_ender_eye` as its parent, so both become unreachable (data read from the client jar). `end/root` triggers on `changed_dimension` to the End with no parent, so the End tab itself still works once someone gets there. BetterEnd's `betterend:root` is a bare location trigger and `enter_end`, `portal*` are in its own tree; whether any BE advancement depends on a stronghold: not found, only that `portal`, `portal_on`, `portal_travel` exist.
- **Mods that assume a stronghold:** no BetterEnd, BCLib, WorldWeaver or YUNG's Better End Island class or data references `minecraft:stronghold` (grep result above). BEI only reworks the island, the dragon fight and the exit portal; a world with no way to the End never runs them, and a world entered by command works normally. Explorer's Compass can list strongholds (its config names them); with no placements it should find nothing, behaviour not run. Supplementaries and World Preview only carry map icons.
- **Loot:** vanilla `chests/stronghold_corridor`, `stronghold_crossing`, `stronghold_library` disappear with the stronghold (the 2026-11-22 inventory lists what is only found there; this task did not recheck it).

---

## Open questions (not confirmed)

1. Whether the End actually generates the crashed ship twice (the `betterend:crashed_ship` structure and the same-named placed feature from `defaults.json`). Both exist; both are on the go list; the feature needs its own removal.
2. Whether Structurify's structure-level disable of `minecraft:stronghold` really causes a visible lag or hang in this pack (derived from vanilla bytecode; not run). A test: new world, disable the structure, throw an eye, watch the server tick.
3. Whether Structurify's `structure_sets[].is_disabled` is applied early enough to keep ring positions from being generated (reasoned; not run). The datapack override is safer because it removes the set before the generator state is made.
4. Whether an empty `values` list is accepted as a structure's biome tag in a KubeJS file, versus the B-035 pattern of one dummy biome (B-035 used a dummy; the reason is not recorded here).
5. Whether Structurify's namespace-level `is_disabled` key (present in `StructureNamespaceDataSerializer`) disables a whole namespace; I found no code that applies it to generation.
6. The weight range for Structurify's template-pool element weights (whether 0 removes a piece).
7. Whether BE or BEI wins where both replace the End podium, spikes, platform and gateways, and what `has_portal=false` does to a returning player (no exit portal).
8. The exact odds formula of `end_city_fail_chance` and whether BE's `has_pillars=false` leaves the dragon fight playable.
9. Whether the Hearths `f41` overlay (pack format 41 to 512) applies in 1.21.1, which decides which Hearths placed features are live.
10. Whether other mods open a route into the End without the strings I searched for (portal mods, teleport items, KubeJS commands).
11. Loot dependent on the structures going away (e.g. elytra, which the 2026-11-22 research tied to BE's chest copy and vanilla End ships' item frames) was not recomputed.
12. Whether the `*_structures` features would ever return (e.g. in a later BE version, or via another mod's biome modifier): none references them in the installed jar and no Lithostitched injector in `minecraft/kubejs/data/faetouched` targets betterend (only listing names read; contents not).
