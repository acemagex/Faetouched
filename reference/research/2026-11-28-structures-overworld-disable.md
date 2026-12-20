# Overworld structures: keep list, inventory and disable methods (research, 2026-11-28)

Scope: Overworld and Nether-vanilla structures plus mods outside BetterEnd/BetterNether/Hearths/End/stronghold/end portal (another researcher). Nothing in the pack was changed. Scratch data: scan.txt, scan.ps1 in this folder.

Legend: READ = read in the installed jar, a config file or upstream source; INFERRED = deduced.

## 1. Re-inventory (task 1)

Method (READ): a script opened every enabled jar in reference/modlist.csv (including jar-in-jar) and listed data/*/worldgen/structure, structure_set, neoforge/biome_modifier, lithostitched and named feature files (scan.txt). Result: the structure and structure-set files match the 2026-11-22 inventory. No new structure JSON in any mod (counts equal after dropping directory entries). Alex's Caves 14, Beautify 5, BWG 18 (12 plus 6 villages), Mowzie 4, Supplementaries 2, Terralith 29, Twilight 21 (+ a pack override), YUNG BNF 1.

Things the 2026-11-22 list lacked or that changed:

| Item | Status | Source |
|---|---|---|
| `minecraft:ancient_city` | Already OFF since 2026-11-22 (commit 4867ee2): KubeJS tag file empties `#minecraft:has_structure/ancient_city`. The old table says "on". | minecraft/kubejs/data/minecraft/tags/worldgen/biome/has_structure/ancient_city.json (replace true, values []) |
| `minecraft:fortress` (vanilla) | OFF through YUNG's Better Nether Fortresses: `"Disable Vanilla Nether Fortresses" = true` (mixin DisableVanillaFortressesMixin). The old table says on. | minecraft/config/betterfortresses-neoforge-1_21.toml; jar class list |
| YUNG's Bridges (`yungsbridges` 5.1.1) | NEW, missed: no structure set; places 18 bridge pieces as a FEATURE `yungsbridges:bridge_list` through biome modifier `bridge_addition` (add_features, `#yungsbridges:has_structure/bridge`, step surface_structures). That tag = `#minecraft:is_river` + `#c:river` (optional). | jar data/yungsbridges/neoforge/biome_modifier/bridge_addition.json, tags/worldgen/biome/has_structure/bridge.json |
| Waystones wild waystones (21.1.47) | NEW, missed: a code-placed feature (`WaystoneFeature`, `WaystonePlacement` reads `chunksBetweenWildWaystones` and the dimension lists), not a structure. Village waystones are template-pool additions (lithostitched `guaranteed_waystone_*`, condition `waystones:force_spawn_in_villages`; plain `waystones:village/*/waystone` pieces). | jar worldgen classes; minecraft/config/waystones-common.toml [worldGen] |
| Alex's Caves ruin features | 4 enabled-biome features exist beyond the old list's naming: `alexscaves:deep_one_ruins` (abyssal_chasm), `forlorn_posts` and `forlorn_ruins` (forlorn_hollows), `caveman_house` (primordial_caves). The old list had these (posts/ruins/house/deep_one) as `feature:` rows. Candy/magnetic/toxic ruins sit in the three biomes the config disables. | jar data/alexscaves/worldgen/biome/*.json features arrays; minecraft/config/alexscaves_biome_generation/*.json |
| Artifacts campsites | Listed before. Biome modifier add_campsite: `#minecraft:is_overworld`, step underground_structures, features `artifacts:underground_campsite`, `artifacts:underground_minimalist_campsite`. | jar data/artifacts/neoforge/biome_modifier/add_campsite.json |
| Supplementaries urns | Listed before. Biome modifier cave_urns: `#supplementaries:has_cave_urns`, feature `supplementaries:cave_urns`, step underground_decoration. Road sign is also a structure (`supplementaries:road_sign`, already off in Structurify). | jar data/supplementaries/neoforge/biome_modifier/cave_urns.json |
| Twilight features | Besides well_placer/fancy_well/foundation/graveyard: `druid_hut`, `grove_ruins`, `simple_well` exist (dimension-only). | scan.txt; jar |
| Trial chambers add-ons | Regions Unexplored (`structure/trial_chambers/ashen.nbt`) and Variants and Ventures (`structure/trial_chambers/spawner/**`, config variantsandventures.json) add pieces to vanilla trial chambers. They go with `minecraft:trial_chambers`; they are not separate structures. | scan.txt |
| Terralith `terralith:cave/infested/dungeon_extra` | A placed feature (cave dungeon-like). Not read in detail. | scan.txt |
| YUNG's Cave Biomes, Born in Chaos, Alex's Mobs, Easy NPC, Keeper Wisps, Mowzie spawn rules | No structure or structure-like feature data. Born in Chaos is disabled (`"False"` in modlist). Yung's Cave Biomes only adds biomes to `has_structure/mineshaft` and `has_structure/stronghold` tags. | scan.txt; modlist |
| JEI-like tools: Just Enough Structures, Command Structures, Huge Structure Blocks, Structure Generation Improver, Structure Layout Optimizer | Tools, none generates structures. JES `hidden` list (server.json5) only hides entries from the browser and /locate; it does not stop generation. | minecraft/config/justenoughstructures/server.json5; SGI/SLO configs |
| Pack's own structure `faetouched:fae_treehouse_village` | yung_jigsaw in `#minecraft:is_forest`, no structure set (only /place). A "disable all" switch would also cover it once a set exists. | minecraft/kubejs/data/faetouched/worldgen/structure/fae_treehouse_village.json |
| Create data/create/structure | gametest templates only, not worldgen. | scan.txt |

Existing pack data touching structures: minecraft/kubejs/data has no structure_set overrides. Its structure-related files are: the ancient_city tag (above), twilightforest `valid_*_biomes` tags and `worldgen/structure/swamp_hollow_tree.json` (biomes []), and `minecraft/tags/worldgen/biome/is_overworld.json` (adds the 12 Twilight biomes to #minecraft:is_overworld, replace false). minecraft/datapacks is empty. Paxi datapacks only hold dev content. No `neoforge:remove_features` for structures; the one remove_features file is `faetouched/neoforge/biome_modifier/remove_coal_and_iron.json`.

## 2. Per mod: keep or go, and the disable method (task 2)

Shorthand for the generic routes (all READ in Structurify source/jar or in the pack, see section 3):
- **S** = Structurify entry `{"name": "<structure id>", "is_disabled": true}` in `structures`.
- **SS** = Structurify entry in `structure_sets` with `"is_disabled": true` (empties the set's structure list).
- **TAG** = a KubeJS data tag file with `"replace": true, "values": []` for the biome tag the structure's `biomes` field names (pack precedent: ancient_city; Twilight tags).
- **RF** = a `neoforge:remove_features` biome modifier (pack precedent: remove_coal_and_iron.json) for placed features.
All of these only affect chunks generated after the change (existing chunks keep their structures; datapack/biome-modifier registries load at world load). A new world is not required, but old chunks stay as they are; for a clean test use a new world or unexplored chunks.

### Vanilla (minecraft)
No vanilla config exists for structures. Method for every row: S or SS (set names are vanilla's) or TAG `#minecraft:has_structure/<name>` (names inferred from vanilla; not in reference/dumps/tag-names.txt, so confirm before writing).

| Structure | Keep? | Method / note |
|---|---|---|
| nether_fossil | KEEP | nothing |
| ancient_city | go | already off (TAG, 4867ee2) |
| bastion_remnant | go | S/SS |
| buried_treasure | go | S/SS |
| desert_pyramid | go | S/SS |
| fortress | go | already off (YUNG BNF config) |
| igloo | go | S/SS |
| jungle_pyramid | go | S/SS |
| mansion | go | S/SS (Regions Unexplored repalettes it via a Lithostitched modifier, no effect when off) |
| mineshaft, mineshaft_mesa | go | S/SS. Yung's Cave Biomes adds biomes to the mineshaft tag, so TAG needs care |
| monument | go | S/SS |
| ocean_ruin_cold, ocean_ruin_warm | go | S/SS |
| pillager_outpost | go | S/SS |
| ruined_portal (+ _desert, _jungle, _mountain, _ocean, _swamp, _nether) | go | S/SS (one set `ruined_portals` holds all 7) |
| shipwreck, shipwreck_beached | go | S/SS |
| swamp_hut | go | S/SS |
| trail_ruins | go | S/SS |
| trial_chambers | go | S/SS; RU's ashen chamber and V&V spawners go with it |
| village_* (5) | go | already off (Structurify) |
| end_city, stronghold | other researcher | |

Features (not removable by Structurify; section 4): `minecraft:monster_room`, `monster_room_deep`, `desert_well`, `fossil_upper`, `fossil_lower`.

### Alex's Caves 2.0.4 (alexscaves)
Own method: none for structures. READ: alexscaves-general.toml has no structure keys; `alexscaves_biome_generation/<biome>.json` only sets `disabled_completely`, spawn distance and climate per CAVE BIOME (candy_cavity, magnetic_caves, toxic_caves are `true` now; abyssal_chasm, forlorn_hollows, primordial_caves are `false`). A biome that never generates takes all its structures with it (decision basis of the 2026-11-22 note).

Confirmed namespaces (READ jar data/alexscaves/worldgen/structure/*.json): the author's "Minecraft" entries are `alexscaves:dino_bowl` (biome alexscaves:primordial_caves), `alexscaves:forlorn_canyon` (forlorn_hollows) and `alexscaves:ocean_trench` (abyssal_chasm). Set IDs equal structure names (`alexscaves:dino_bowl` etc.).

| Structure | Keep? | Method |
|---|---|---|
| dino_bowl, forlorn_canyon, ocean_trench | KEEP | nothing |
| abyssal_ruins (abyssal_chasm), forlorn_bridge (forlorn_hollows), volcano (primordial_caves), underground_cabin (tag-based, `has_underground_cabins`) | go | S/SS (the biome stays on, so S/SS is the route) |
| acid_pit, cake_cave, donut_arch, ferrocave, gingerbread_town, licowitch_tower, soda_bottle | go | already unreachable (biomes disabled); S/SS only as insurance |
| features `alexscaves:deep_one_ruins`, `forlorn_posts`, `forlorn_ruins`, `caveman_house` | go | RF on biomes `alexscaves:abyssal_chasm` / `forlorn_hollows` / `primordial_caves` |

Needs a new world: no (new chunks only). Candy, magnetic and toxic ruins features are already unreachable (biomes disabled).

### Oh The Biomes We've Gone 2.6.3 (biomeswevegone)
Own method: config `biomeswevegone/world_generation.json` toggles BIOMES only (`"biomeswevegone:<biome>": false`); misc.json has no structure keys (READ). No structure switch exists. Datapack route: all BWG structures name their own biome tags (`#biomeswevegone:has_structure/...`) that can be emptied (TAG), or S/SS.

Keep-list reachability (READ jar tags plus config): the structure only generates in the biomes of its tag; a biome set to false in world_generation.json is replaced by a vanilla one.

| Structure | Keep? | Biome tag (biomes) | Enabled now? |
|---|---|---|---|
| dripstone_arch | KEEP | dead_sea | yes (true) |
| ironwood_gour_plateau | KEEP | ironwood_gour | yes (true) |
| lush_arch | KEEP | lush_stacks | yes (true) |
| large_cold_lake | KEEP | crimson_tundra, maple_taiga, overgrowth_woodlands | NO: all three false, so it likely never generates |
| red_rock_arch | KEEP | red_rock_peaks, red_rock_valley | NO: both false |
| rugged_fossil | KEEP | rugged_badlands | NO: false |
| sharpened_rock | KEEP | rugged_badlands | NO: false |
| aspen_manor_1, aspen_manor_2 | go | aspen_boreal group | S/SS (`aspen_manors`) |
| abandoned_prairie_house, prairie_house | go | | S/SS (`prairie_houses`) |
| bog_trial | go | | S/SS |
| village/pumpkin_patch | go | | S (still ON; the other five villages are already in Structurify). Set `biomeswevegone:villages` holds all six: SS covers it |

Needs a new world: no. Open: enabling a biome again (4 keepers have none) is a design call; the "biomes disabled" per decision 0012 are config values, whether another mod's biome of the same name can host them was not checked.

### Mowzie's Mobs 1.8.2 (mowziesmobs)
Own method: the config's `generation_distance`, `generation_separation`, `avoid_structures` are marked "NO LONGER USED! USE DATAPACK INSTEAD" (READ mowziesmobs-common.toml lines 223-246, same text for each boss). Data route (READ jar): every structure uses `#mowziesmobs:has_structure/has_mowzie_structure` (jar tag has_mowzie_structure.json), one shared tag for all four, plus set overrides.

| Structure | Keep? | Method |
|---|---|---|
| frostmaw_spawn (set frostmaw_spawns), monastery (monasteries), umvuthana_grove (umvuthana_groves), wrought_chamber (wrought_chambers) | go | S/SS, or TAG the shared tag (one file kills all four) |

Needs a new world: no.

### Supplementaries 4.1.4
READ: config supplementaries-common.toml has `building.way_sign.road_signs.enabled` ("Entirely disables them from spawning"), `functional.urn.cave_urns = true`, and `galleon = true` (line 271, comment "Galleons are automatically disabled if 'rope' feature is disabled"). Code: the jar defines GALLEONS_ENABLED and URN_PILE_ENABLED suppliers, but I found no reader of them in worldgen (GALLEONS_ENABLED is referenced from the creative tab class only), so whether they stop generation is NOT confirmed.

| Structure/feature | Keep? | Method |
|---|---|---|
| galleon (set galleons; biomes `#supplementaries:has_galleons`) | go | S/SS or TAG; config `galleon=false` unconfirmed |
| road_sign | go | already off (Structurify) (config `road_signs.enabled` also exists) |
| feature `supplementaries:cave_urns` (urns_patch) | go | RF (`#supplementaries:has_cave_urns`, step underground_decoration) or TAG |

### Artifacts 13.2.5
READ minecraft/config/artifacts/general.toml `[campsite] campsiteCount = 40`, comment "Set this to 0 to prevent campsites from generating" (range > 0 shown, so confirm 0 is accepted). Alternative: RF on `artifacts:underground_campsite` and `artifacts:underground_minimalist_campsite`. Both campsites are features: Structurify cannot touch them. Keep? go. No new world needed.

### Terralith 2.6.2 and Terralith No Structures 1.1
READ: minecraft/config/terralith.json `modules.custom_structures: true`; lang text "Spawns custom structures, such as Fortified Villages and Mage Towers"; the jar holds an overlay folder `disable.custom_structures/data/terralith/worldgen/structure_set/*.json` (mage, rare_dungeon, rare_village, regular, rubble, underground, underground_dungeon) applied by `ConfigResourceCondition` when the module is off. So the native switch is `custom_structures: false`. Terralith No Structures (enabled) already empties the same sets: redundant but harmless. All 29 Terralith structures are already off. The vanilla-structure replacement (e.g. `terralith:igloo`, `witch_hut`) is covered by the same sets. Desert wells in Terralith/vanilla biomes: see section 4.

### Twilight Forest 4.8.3345 and Beautify, YUNG BNF, YUNG Bridges, Waystones, others

| Mod | Structures | Own disable method | Pack state / recommendation |
|---|---|---|---|
| Twilight Forest | 21 (+ pack override swamp_hollow_tree, biomes []) | none (twilightforest-common.toml holds no structure keys; READ). Biome tags `twilightforest:valid_*_biomes` are the data route | They generate only in the Twilight dimension; B-022 closes it. Existing tag overrides: camp and hedge_maze tags are set to a single `twilightforest:oak_savannah`, not emptied (READ kubejs files; whether that biome exists in the dimension was not checked) |
| Beautify | 5 botanist houses | none found | already off (Structurify). READ `beautify` jar has 6 structure files / 6 sets vs 5 listed: one extra entry not identified (open question) |
| YUNG's Better Nether Fortresses 3.1.5 | `betterfortresses:fortress` (set fortress, biomes `#betterfortresses:has_structure/better_fortress`, placement `yungsapi:enhanced_random_spread`) | config `"Disable Vanilla Nether Fortresses"` only governs the VANILLA fortress (keep it true). README: "many of the structure's settings ... can only be modified via data pack" | go: S/SS or TAG the better_fortress tag |
| YUNG's Bridges 5.1.1 | feature `yungsbridges:bridge_list`, rivers only | none: no config class or file in jar or minecraft/config (READ) | go: RF on `yungsbridges:bridge_list` (step surface_structures) or TAG empty `#yungsbridges:has_structure/bridge` |
| Waystones 21.1.47 | wild waystone feature, village waystone pieces | `chunksBetweenWildWaystones = 0` disables ("Set to 0 to disable generation", READ config comment; WaystonePlacement reads it, READ class); `spawnInVillages = "DISABLED"` for village pieces | wild waystones: author's call (see Open questions) |
| Variants and Ventures 1.0.30 | none own; trial spawner variants | variantsandventures.json flags `enable*SpawnersInTrialChambers` | follows trial_chambers |
| Regions Unexplored 0.6.3 | none own; ashen trial chamber piece; mansion repalette | | follows vanilla |
| Farmer's Delight | village compost piles | | villages off |

Correction to the Beautify row: the "6 files" count included the folder entry; Beautify has 5 structures (READ scan.txt), nothing is unexplained.

## 3. Structurify 2.0.43 (task 3)

Sources: installed jar (class strings: StructurifyConfigSerializer, ChunkGeneratorMixin, StructureSetMixin, StructureData/StructureSetData/StructureNamespaceData), the pack's config and log (latest.log: "Disabled 16 structures: [...]"), and upstream source on GitHub master (faboslav/structurify; its tags for 1.21.1 are the old 1.0.x line, so master is newer than 2.0.43; logic and JSON keys match the jar's strings, but the exact code is not the installed version). Wiki pages (.github/wiki) are screenshots only and give no detail.

- `is_disabled` on a `structures` entry (READ source ChunkGeneratorMixin, jar references StructureData.isDisabled): when the generator tries to start that structure, it returns false, so no structure start is made; the same check hides it from /locate (a locate on a set whose members are all disabled returns null). Existing chunks keep their structures. It applies to structures of any mod (the hook is on the generic chunk generator, covering jigsaw, YUNG jigsaw and custom structure types).
- It does NOT touch placed features or biome modifiers (READ: no code path outside structure start/sets/locate). Confirms the 2026-11-22 note: urns, campsites, ruins features, wells, dungeons, fossils, YUNG bridges, wild waystones are out of reach.
- `structure_sets` entry with `is_disabled: true` (READ StructureSetMixin: `if(structureSetData.isDisabled()) updatedStructures = new ArrayList<>()`): the set returns no structures at all. Better for sets with several members (e.g. `minecraft:villages`, `biomeswevegone:villages`, `minecraft:ruined_portals`). Other per-set keys: `salt`, `frequency`, `override_global_spacing_and_separation_modifier`, `spacing`, `separation`, `placement_attempts`, `structure_weights`.
- Global switch: `general.disable_all_structures` (true disables every structure and /locate). There is no "disable all except" list. `structure_namespaces` entries (`name` = namespace, plus distance/overlap/flatness/biome-check keys) exist, but I found no code reading a namespace-level `is_disabled` (serialized and stored; READ source: StructuresConfigScreen uses namespaces only for the check groups; StructureData.setDisabled is the only disable setter in the screen). So there is no confirmed per-namespace disable switch: do not rely on it.
- Per-structure keys (READ StructureDataSerializer): `name`, `is_disabled`, `biomes` (replaces the biome set) or `whitelisted_biomes` / `blacklisted_biomes`, `step`, `terrain_adaptation`, plus jigsaw and distance-from-world-center, overlap, flatness and biome-check sub-blocks. The serializer reads each key only `if (has(...))`, so a minimal entry `{"name": "...", "is_disabled": true}` should load (source guard; not run in the game).
- Shape of an existing entry (READ minecraft/config/structurify.json, 16 entries, all `is_disabled: true`):
```
{
  "name": "minecraft:village_desert",
  "is_disabled": true,
  "whitelisted_biomes": [],
  "blacklisted_biomes": [],
  "step": "surface_structures",
  "terrain_adaptation": "beard_thin"
}
```
`structure_sets` is `[]` now, `structure_namespaces` is `[]`. File header: config_version 2.0.11 (written by an older Structurify; harmless). `prevent_structure_overlap` is true in general.
- Not confirmed: whether a hand-added set entry needs the other keys (set entries can be created by the GUI or by hand; the source loads with `has` guards for sets too, not checked in detail).
- Also READ: JES `hidden` hides browser entries only; SGI `Structure blacklist: ["minecraft.*"]` is about its terrain shaping, not disabling.

## 4. Features with loot: dungeons, desert wells, fossils (task 4)

- IDs (READ): `minecraft:monster_room`, `minecraft:monster_room_deep`, `minecraft:fossil_upper`, `minecraft:fossil_lower` are in reference/dumps/extra-ids.txt (from the 1.21.1 client jar); `minecraft:desert_well` appears in Terralith's overriding `data/minecraft/worldgen/biome/desert.json` and its own desert biomes (jar grep), but is not in extra-ids.txt (confirm and add before writing a file).
- Terralith overrides the vanilla biome JSON (desert, swamp, badlands, birch_forest, ...) with these features, so only a biome modifier that runs after the biomes load reaches them. READ pack precedent: `minecraft/kubejs/data/faetouched/neoforge/biome_modifier/remove_coal_and_iron.json` = `{"type":"neoforge:remove_features","biomes":"#minecraft:is_overworld","features":[...],"steps":"underground_ores"}`. A matching file for these features: `features` = the five IDs above, `steps` omitted or `["underground_structures","surface_structures"]` (INFERRED: vanilla puts dungeons and fossils in underground_structures and the well in surface_structures; confirm in the biome JSON). `#minecraft:is_overworld` also holds the Twilight biomes (pack tag) and RU/BWG biomes; Alex's Caves biomes are not in it (ruins there need their own modifier, section 2).
- Lithostitched is not needed: NeoForge's own biome modifier suffices and the pack already uses it. Lithostitched `worldgen_modifier` exists too if a case needs it.

## 5. Conflicts and notes (task 5)

- Decision 0012 (disabled biomes): its note names five BWG structures, the sandy waystone and mineshaft_mesa as thinned or gone. Four keep-list BWG structures (large_cold_lake, red_rock_arch, rugged_fossil, sharpened_rock) have only disabled biomes in `world_generation.json` and will likely never generate (INFERRED from config; settle with /locate in a test world). Keeping them has no effect unless a biome is re-enabled or its tag extended.
- Alex's Caves: the three keep structures sit in the three enabled cave biomes; `disabled_completely: true` biomes make candy/magnetic/toxic structures and ruin features unreachable already.
- Terralith No Structures plus `custom_structures` module: duplicates; no conflict. Terralith's structure sets are already empty.
- Twilight: dimension-only; B-022 closes it. Pack tag adds Twilight biomes to #minecraft:is_overworld, so biome modifiers keyed on it (Artifacts campsites `add_features`, any RF) also run in Twilight biomes if the dimension stays open.
- `disable_all_structures` would also remove the author's own `faetouched:fae_treehouse_village` once it has a set; per-structure disabling avoids that.
- Vanilla fortress is disabled by YUNG BNF's config, keep `"Disable Vanilla Nether Fortresses"` true.
- Yung's Cave Biomes adds its biomes to the mineshaft and stronghold `has_structure` tags: emptying those vanilla tags would be undone or confused; prefer S/SS for mineshaft and stronghold.
- Structurify `prevent_structure_overlap` true: disabling a structure frees its slot for neighbours; no conflict with the keep list.
- Loot loss (carry-over from the 2026-11-22 note): items only in structures, now already lost by ancient_city (`disc_fragment_5`, silence and ward trims) and BWG villages; see the old note's cross-reference before disabling more.

## Open questions

1. Supplementaries `galleon` and `cave_urns` config flags: I could not find any reader gating worldgen; treat as unconfirmed, use S/SS/RF.
2. Whether Structurify's namespace-level `is_disabled` does anything (no consumer found); and whether a minimal hand-written set or structure entry loads (source guards only, not run).
3. Vanilla `has_structure/*` tag names and the `desert_well` placed-feature step are not in reference/dumps (tag-names.txt has no has_structure lines); confirm in a data export.
4. Whether features other than those found place structure-like pieces: my name filter (ruin, camp, well, dungeon, bridge, urn, house, tower, temple, hut, cabin, ship, wreck, altar, statue, fossil) could miss differently named features in Terralith, BOP, RU or BWG (BWG has biome modifiers but none for ruins). Terralith's `dungeon_extra` was not read.
5. Twilight `camp` and `hedge_maze` tags point to `twilightforest:oak_savannah` (what is it, is it ever generated?).
6. Wild waystones: not on the keep list. They are the only non-village way to find waystones once villages are off (`chunksBetweenWildWaystones`, `spawnInVillages`). The author should decide.
7. Keep-list BWG entries with no enabled biome (large_cold_lake, red_rock_arch, rugged_fossil, sharpened_rock): re-enable a biome, or accept as inert?
8. Structurify master vs installed 2.0.43: source read is from master; jar strings (keys, class references) agree but are not a line-by-line match.
