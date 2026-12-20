---
type: Proposal
title: Fae glades and wandering side quests
description: A custom fae glade biome placed as patches inside chosen host biomes (Lithostitched replace_partially on a host tag), with its own sky, flowers, mobs and structure, and a roster of side-quest NPCs who appear in glades, each with one short optional questline tracked per team in FTB Quests. Most links checked in the installed jars; the rest need an in-game test or weren't read (Open questions). Recommends four slices.
tags: [worldgen, biomes, npc, quests, story, design]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:09Z }
mods: { lithostitched: "1.8.1", regions_unexplored: "0.6.3", bclib: "21.0.35", yungsapi: "1.21.1-NeoForge-5.1.9", structurify: "2.0.43", explorerscompass: "1.21.1-neoforge-2.0.01", easy_npc: "7.22.2", easynpc_ftbq_compat: "1.0.2", ftbquests: "2101.1.41", ftbxmodcompat: "21.1.15", kubejs: "2101.7.2-build.381", dynamictrees: "1.7.2" }
sources:
  - id: litho
    resource: ../../minecraft/mods/lithostitched-1.8.1-neoforge-21.1.jar
    title: Lithostitched 1.8.1 (InjectorBiomeSource.getNoiseBiome and possibleBiomes, ForcePlacement, ReplacePartially, ParameterMap, RegionManager; data/lithostitched/lithostitched/region/overworld.json), read with tools/jar.js by a researcher 2026-11-24
  - id: bclib
    resource: ../../minecraft/mods/bclib-21.0.30.jar
    title: BCLib 21.0.28 (mixin/client/FogRendererMixin, client/render/CustomFogRenderer), class inventory read 2026-11-24
  - id: compat
    resource: ../../minecraft/mods/easynpc-x-ftb-quests-compat-neoforge-1.21.1-1.0.2.jar
    title: EasyNPC x FTB Quests Compat 1.0.2 (integration/EasyNPCTask fields npcUuid and dialogId and matches(); EasyNPCBaseMixin, NpcQuestRules, QuestDialogHandler), read 2026-11-23 and 2026-11-24
  - id: easynpc
    resource: ../../minecraft/mods/easy_npc-neoforge-1.21.1-7.21.0.jar
    title: Easy NPC Core 7.18.0 (ConditionType, ActionDataEntry, CommandPermissionLevel, CommandExecutor.executeEntityCommand, PresetImportCommand, PresetHandler.importPresetData and createAndImportNewEntity; default_preset/villager/bank_teller.npc.snbt), read 2026-11-24
  - id: ftbq
    resource: ../../minecraft/mods/ftb-quests-neoforge-2101.1.39.jar
    title: FTB Quests 2101.1.38 (FTBQuestsCommands change_progress, QuestObjectBase.forceProgress, Quest property keys), read 2026-11-24
  - id: xmod
    resource: ../../minecraft/mods/ftb-xmod-compat-neoforge-21.1.14.jar
    title: FTB XMod Compat 21.1.14 (KubeJS bindings FTBQuests, FTBQuestsKubeJSTeamData, FTBQuestsKubeJSEvents), read 2026-11-24
  - id: ru
    resource: ../../minecraft/mods/regions-unexplored-0.6.3-neoforge-21.1.jar
    title: Regions Unexplored 0.6.3 (lithostitched/RULithostitched, config/state/common/BiomeTarget), read by a reviewer 2026-11-24
  - id: pools
    resource: ../../prototypes/biome-pools/build.js
    title: The pool generator (equal pick slices per pool biome; writes the 104 pool_*.json files), read 2026-11-24
  - id: configs
    resource: ../../minecraft/config/
    title: Installed configs read 2026-11-24 (regions_unexplored/common.json, easy_npc/security.cfg, explorerscompass-common.toml, structurify.json, lithostitched.json, bclib/client.json, incontrol/spawn.json)
  - id: npcs
    resource: /playbooks/custom-npcs.md
    title: Custom NPCs playbook (text presets, import_new, permission levels for server imports)
---

# Fae glades and wandering side quests

The author's request (2026-11-23 and 2026-11-24): a fae glade, a biome covered in flowers where the sky changes, that appears as portions of other biomes and has its own mobs and structures; in it, a few discreet NPCs, not the main quest givers, each with one questline that gives a non-essential reward. It must work with different numbers of NPCs and many glades, and players must not feel locked out by chance.

A researcher checked the links below against the installed jars and configs, and a reviewer rechecked the strongest (2026-11-24); each claim says whether it is confirmed there, still needs a test in game, or wasn't read. Nothing is built.

## The short answer

All of it can be built from data files, text presets and KubeJS, with no new mod. Two parts of the first sketch were wrong and are corrected here:

- **Keeping glades inside their hosts** can't be done by copying the hosts' climate ranges into a pool (Lithostitched's `force_placement` never looks at the biome underneath). Lithostitched's `replace_partially` does exactly this: it replaces only where the base biome is in a tag.[^litho]
- **The compat mod's "talk to this NPC" quest task** doesn't have to be bound to one NPC: left without a UUID, it completes for any NPC that opens a dialog with a given label.[^compat] Every copy of a character then counts.

## Part 1: the glade biome

**The biome file.** `minecraft/kubejs/data/faetouched/worldgen/biome/fae_glade.json`, shaped like the pack's `twilightforest/worldgen/biome/spooky_forest.json` (feature lists, spawners, `spawn_costs`, effects, carvers). Biomes are a data-driven registry, so no startup script is needed; the pack already loads structures, noises and density functions from the same folder. A brand-new biome ID loading from it is untested in this pack (B-035's twelve replaced existing IDs), so slice 1 checks it first.

| Wanted | Field | Notes |
|---|---|---|
| Flowers everywhere | `features` | Existing flower placed features (vanilla, BOP, BWG) or pack ones |
| A changed sky | `effects.sky_color`, `fog_color` | BCLib's fog mixins replace only the fog's distance (`fog_density = 0.3`), not biome colours, so the sky colour shows and the fog colour shows at BCLib's distance.[^bclib] A tint, not a new skybox |
| Colours | `water_color`, `grass_color`, `foliage_color` | |
| Floating motes | `effects.particle` | |
| Mood | `music`, `ambient_sound`, `mood_sound` | Sounds are the author's |
| Its own mobs | `spawners`, `spawn_costs`, `creature_spawn_probability` | Passive mobs spawn mostly at chunk generation; In Control has no rules (`spawn.json` is `[]`)[^configs] |

**Tags it must join.**[^litho]
- `minecraft:is_overworld` (in `minecraft/kubejs/data/minecraft/tags/worldgen/biome/is_overworld.json`, as B-035 did): the pack's ore modifiers and the coal and iron removal select that tag. It also brings other mods' biome modifiers that select it; leaving it out leaves the glade with no pack ores.
- `faetouched:glade_hosts` (the hosts, below) and `faetouched:has_structure/fae_glade` (only the glade).
- The ID goes into `reference/dumps/extra-ids.txt` before any pack file names it (the ID guard).

TerraBlender isn't involved: Lithostitched's biome source adds injected biomes to the list that drives feature generation.[^litho] Dynamic Trees may need a `world_gen/default.json` entry for the glade, as the Twilight biomes did; not checked for a new biome.

## Part 2: placing glades inside hosts

**The author's call (2026-11-24, after this was drafted):** each custom biome gets its own explicit list of host biomes rather than a shared tag (so an `is_forest`-style host tag isn't needed), and building the custom biomes is on hold until the author has a concrete plan for all custom biomes, structures and NPCs (recorded for structures in B-047). The host tag below stays as drafted; read it as one list per biome.

**How.** One injector file, `minecraft/kubejs/data/faetouched/lithostitched/biome_injector/glade/fae_glade.json`, of type `lithostitched:replace_partially`:[^litho]

- `targets: "#faetouched:glade_hosts"`: the hosts, which must be **base** biomes (what vanilla, Terralith or TerraBlender put there before any injector). A biome that exists only through an injector (a pool biome, a Regions Unexplored placement) can't host. Hosts must also avoid biomes the pack replaces entirely (`replace_fully`: 12 of the 45 `retarget_*` files and 43 files for 0012's disabled biomes): such a base biome never shows, yet a glade over it would survive (the glade isn't a `replace_fully` target) and appear inside the replacing biome.
- A new glade noise field of its own, `faetouched:glade/dist` and `faetouched:glade/pick` (built like the pools' `faetouched:pool/*` density functions, with a new salt and a larger grid), with `faetouched:glade/dist` at or below the glade's radius.
- The pools' two guards, `continentalness >= 0.03` and `depth <= 0.15`. Only continentalness does work here (it keeps glades on land): the pack's `lithostitched/worldgen_modifier/cave_depth.json` rewrites depth as `-max(depth, 0) - 0.01`, so `depth <= 0.15` passes at every height and glades reach underground beneath their footprint, as the pools do ([caves](/archive/proposals/caves.md), "Pools extend underground"), except where a cave zone takes the cell. For glades only near the surface, add a depth `min_inclusive` near -0.2, where the cave zones begin.
- `priority: 1100` (recommended; see "Priority" below).

**Why not a pool.** The 104 pool files are written by `prototypes/biome-pools/build.js`, which gives each pool biome an equal slice of `faetouched:pool/pick`; a 105th would reslice them all, the next build would overwrite a hand edit, and pools draw any biome anywhere.[^pools] Separate files take no share from the pools.

**What the engine does.** For every point Lithostitched first takes the base biome, then runs the injector kinds in order: `force_placement` (the first match returns at once), `dispatch_alternate_layout` (a match swaps the biome and carries on), `replace_partially` (the first match is kept), then `replace_fully` (run on whatever came before). A lower `priority` goes first, but only within one kind.[^litho] Consequences:

- **Pools and cave zones clip glades**: every `force_placement` (the 104 pools, about 3% of land, 3.1% measured, and the 25 cave-zone injectors) returns before any `replace_partially` runs, so where a pool blob overlaps a glade the pool wins, whatever either's priority. Acceptable, or the glade gets its own exclusion from the pool noise.
- **A glade straddling a host's edge** is cut at the edge, since only host cells are replaced. Glades in small hosts come out smaller.

**Priority.** The glade's priority places it among the other `replace_partially` injectors: the pack's 90 at 900 (43 `balance_*`, 33 `retarget_*`, 2 `rare_borealis_*`, 12 in `twilight/`) and Regions Unexplored's own placements at the default 1000. Because the first match is kept:

- **At 800** the glade takes every cell whose base biome is a host, including the patches other injectors cut out of hosts: `balance_01.json` turns a weirdness band of `minecraft:forest` into `twilightforest:dense_mushroom_forest`, and a forest-hosted glade at 800 would show inside it.
- **At 950** the glade runs after the pack's patches but before Regions Unexplored's (registered through its `AddBiomeInjectorsEvent` with no priority, so 1000)[^ru]: a forest-hosted glade would take cells RU makes willow forest (`regions_unexplored:willow_forest` replaces `minecraft:forest` in `minecraft/config/regions_unexplored/common.json`).
- **At 1000** it would tie with Regions Unexplored's placements, broken by hash-map order. Avoid.
- **At 1100** (recommended) it runs after every other `replace_partially` injector and still before `replace_fully` (which the host rule above already keeps out of the way): glades appear only where the host is still the biome the player sees, so a glade always sits inside the host it belongs to.

**Not a custom region.** Lithostitched regions could also restrict injectors, but Regions Unexplored places its biomes through its own regions; a new region over the hosts would take cells (about 500 blocks across) from it.[^litho]

**Found while checking:** the 104 pool files carry no `priority`, so they sit at Lithostitched's default 1000, though `now.md` said every pack injector is at 900 ([biome distribution](/archive/proposals/biome-distribution.md) limited its claim to the 143 main and Twilight injectors of 2026-11-21). The pools therefore sort behind the 25 cave-zone `force_placement` injectors (24 at 900, `alexscaves_abyssal_chasm.json` at 890). Their `depth` limits (pools `<= 0.15`, cave zones `<= -0.2`) overlap on paper for 24 of them (the abyssal chasm's `continentalness <= -0.455` never meets the pools' `>= 0.03`); whether any cell changes hands hasn't been measured. It has no effect on a glade.

## Part 3: the glade structure

A structure through the Structure Dev pipeline (YUNG's API jigsaw, like `faetouched:fae_treehouse_village`), with a structure set and the biome tag `faetouched:has_structure/fae_glade`.

- **Starts per glade are a matter of chance.** A `random_spread` set picks one candidate chunk per `spacing x spacing` cell and keeps it only if the biome at that spot is in the tag (Lithostitched's biomes count).[^litho] A glade of radius 85 is about 89 chunks: spacing 8 gives about 1.4 starts per glade, spacing 12 about 0.6. Some glades will have none, which part 4 is built to survive.
- **Structurify** has `prevent_structure_overlap: true` and mixins into YUNG's jigsaw; how it treats a new structure isn't read.[^configs]
- **Explorer's Compass Enhance** lists every structure that can generate (`structureBlacklist = []`, `hideStructuresThatCannotGenerate = true`), so the glade structure appears once it has a structure set; its biome search samples every 32 blocks, fine for a glade.[^configs] (The treehouse village is hidden from it today: it has no structure set.)

## Part 4: side-quest NPCs

### A character, not an entity

Each side-quest NPC is one **character**: one Easy NPC text preset, one FTB Quests questline. Every copy of "Thistle", in any glade, is the same preset, so meeting any copy continues the same story. In the fiction, the glade folk wander between glades.

| Piece | How | Checked |
|---|---|---|
| The character | `faetouched:easy_npc/preset/<type>/<name>.npc.snbt`, `Invulnerable:1b`, `PersistenceRequired:1b`, `access: RESTRICTED` ([custom NPCs](/playbooks/custom-npcs.md)) | The example greeter carries both fields;[^npcs] that an `import_new` keeps them (the import goes through `PresetHandler.createAndImportNewEntity` and `importPresetData`)[^easynpc] and long-term persistence are test T3 |
| Its questline | An FTB Quests chapter for glade folk (one short line of 2 to 5 quests per character), per team | Progress is team data[^ftbq] |
| First meeting | The first quest's task is the compat's NPC task with **no `npcUuid`** and a unique dialog label, such as `thistle_meet` | `matches()`: with no UUID, any NPC opening that label counts[^compat] |
| What the NPC says | The compat's quest rules on the preset (`easynpc_ftbq_rules`: quest, dialog, priority, condition `COMPLETED`, `STARTED`, `STARTABLE` or `NOT_COMPLETED`), read against the talking player's team | Stored per entity in its NBT, not by UUID;[^compat] whether a preset import keeps the key is test T3 |
| Turning in | A button with `HAS_ITEM_IN_INVENTORY`, actions `/clear @initiator <item> <n>` and `/ftbquests change_progress @initiator complete <quest hex ID>` | Pattern from Easy NPC's bundled `bank_teller`; syntax from FTB Quests' command class[^easynpc][^ftbq] |

**Permissions.** An NPC's command action runs at the lower of the action's level (default 2) and the NPC's (3 for NPCs imported by server code, per `security.cfg`), and `ftbquests` isn't on Easy NPC's unsafe list.[^easynpc][^configs] The level `change_progress` asks for wasn't read; if 2 isn't enough, the action gets `PermLevel:3` (test T4). Whether `complete` also claims rewards depends on the quest's auto-claim setting (test T4).

### Who appears where: seats

A glade doesn't store its NPCs in the structure file. It has **seats**, 2 to 4 marked spots, filled by a KubeJS server script the first time a player comes near:

1. Once a second per player, the script reads the biome under them (`player.serverLevel().getBiome(pos)`; the pack's biome shot and gas scripts do the same).[^xmod]
2. In a glade it hasn't filled yet (keyed by the glade's noise cell, kept in `server.persistentData`), it picks characters from the roster for the seats:
   - first, characters whose questline the arriving player's team hasn't finished (`FTBQuests.getServerDataFromPlayer(player).isCompleted(<id>)` from FTB XMod Compat);[^xmod]
   - then characters not yet seated nearby;
   - then any.
3. It places each with `server.runCommandSilent('execute in minecraft:overworld run easy_npc preset import_new data <preset> x y z')` and records the glade as filled.[^npcs]

Seats can be fixed spots in the glade structure (a marker block the script looks for), or ground spots the script picks around the glade's centre when the glade has no structure. A glade's people then stay put between visits; letting them move on later (a weekly reshuffle) is an option for the author.

### Not locked out by chance

1. **The seat choice does most of the work**: any glade a team finds offers someone they haven't finished, so what matters is finding *a* glade, not the right one.
2. **Glades can be found on purpose**: Explorer's Compass Enhance finds the biome and the structure;[^configs] the merchant can sell a glade map; a finished character's goodbye can point to the nearest other glade.
3. **Referrals**: finishing Thistle's line can set a tag that puts Bramble first in the next glade's seats.
4. **The quest book shows the gaps**: unmet characters stay hidden with a hint until met (FTB Quests' `hide_details_until_startable`, `hide_until_deps_visible`, `invisible_until_tasks` and similar keys exist in 2101.1.38;[^ftbq] how "hidden with a hint" looks is test T8).
5. **Rewards stay optional by design** (the author's request): decoration, comfort, lore, a pleasant tool, never something the main line needs.
6. **Glades are common enough**: the glade noise's grid and radius set how many there are, measured headless with `/biomeshare` like the distribution work.

## Options

| | A: biome only | B: biome and seated NPCs (recommended) | C: biome, NPCs and the structure |
|---|---|---|---|
| What | Part 1 and 2 | Parts 1, 2 and 4, NPCs seated on open ground | Everything, NPCs seated in the structure |
| New files | Biome, tags, injector, glade noise | Plus presets, a quest chapter, the seat script | Plus Structure Dev pieces and a structure set |
| Art | Colours only | Plus NPC skins or models | Plus the author's builds |
| Risk | New-biome loading | Plus T3, T4, T6 | Plus Structurify, starts per glade |
| Cost | S | M | L |

## Recommendation

Option B first, in four slices, then C once the author has built the structure:

1. **The biome** (S): biome file, tags, glade noise and the injector, two or three hosts. Check T1, T2, T7 in a new world; measure the glade count headless.
2. **One character** (S): one preset with quest rules, a three-quest line, placed by hand. Check T3, T4, T6, T8.
3. **Seats** (M): the seat script and a roster of three, with the team-progress choice. Check by visiting several glades with two teams.
4. **The structure** (M): a glade structure through Structure Dev with seat markers; then T5.

## How it serves the pillars

- **Two tracks**: side quests are content for the builder track. A player who never builds a machine can wander, meet glade folk and earn decoration (pillar 1 allows finding and trading for non-technical blocks).
- **The story**: glades make the realm feel inhabited beyond the merchant and the nobles, and glade folk can foreshadow them.
- **Every recipe discoverable**: rewards are ordinary items EMI already shows; anything new gets an explicit `faetouched:` recipe ID only if it is crafted.

## In-game tests

| Test | Steps | Settles |
|---|---|---|
| T1 | New world: `/locate biome faetouched:fae_glade`, fly over a host and read F3; the Lithostitched log's injector count goes up by one | The new biome loads and places |
| T2 | Two copies of a test world, the glade injector at priority 800 and at 1100; look at glades in forest hosts near `balance_*` patches and Regions Unexplored's willow forests | Whether glades sit inside patches cut from hosts (800) or only in the visible host (1100) |
| T3 | `/execute in minecraft:overworld run easy_npc preset import_new data <preset> ~ ~ ~`, then `/data get entity @e[type=easy_npc:humanoid,limit=1,sort=nearest]` | The preset keeps `easynpc_ftbq_rules`, `Invulnerable`, `PersistenceRequired` |
| T4 | Press the turn-in button; read the log for a permission message; check the reward | `change_progress` runs from an NPC; reward claiming |
| T5 | `/locate structure <glade structure>`, walk a few glades, read the log for Structurify | Structure starts and overlap |
| T6 | Open the labelled dialog from an `import_new` NPC, once as the default dialog and once from a button | The NPC task completes for any copy, both ways |
| T7 | Stand in a glade at noon and at dusk | Sky and fog colours with BCLib on |
| T8 | Open the quest book before meeting a character | How a hidden quest looks |

## Questions for the author

1. Which biomes host glades (a short list of base biomes), and how big and common should glades be?
2. Which sky look: a soft tint is possible now; a new skybox would need a client mod, a mod decision.
3. Should glade folk stay put once seated, or move on now and then?
4. What kind of rewards: decoration, cosmetic items, lore, small tools?
5. Should glades be safe (no hostile spawns), or fae-dangerous at night?
6. Pools clipping glades: accept, or keep pools out of glades?

## Open questions

- Whether a new biome ID loads from KubeJS's data folder (T1), and whether Dynamic Trees needs an entry for it.
- Whether Easy NPC's preset import keeps the compat's `easynpc_ftbq_rules` key (T3).
- The permission level `change_progress` requires (T4) and whether `complete` claims rewards.
- Whether a dialog opened from a button fires the compat's NPC task (T6).
- How Structurify treats a new structure (T5); BCLib's `CustomFogRenderer.applyFogDensity` internals; the Easy NPC entity's mob category for spawn caps.

[^litho]: Lithostitched 1.8.1: `InjectorBiomeSource.getNoiseBiome` takes the base biome from its resolver, then tries force_placement, dispatch_alternate_layout, replace_partially, replace_fully, each list sorted by ascending `priority` (default 1000); `ForcePlacement.matches` calls only `ParameterMap.matches` (climate point, density-function keys, optional region); `ReplacePartially.matches` is `targets.contains(baseBiome)` plus the parameter map; `targets` is a `HolderSet<Biome>`, and the mod's own `region/overworld.json` uses `#minecraft:is_overworld` in that field type; `possibleBiomes()` adds the injectors' biomes; `RegionManager` picks regions from cell noise at frequency 0.002, and Regions Unexplored registers its own regions. Structure placement is vanilla's `random_spread` checked against the level's biome source. Read with tools/jar.js by a researcher, 2026-11-24.
[^bclib]: BCLib 21.0.28: `FogRendererMixin` copies the fog colour into its own state and at `setupFog` replaces vanilla's fog shape; no client mixin touches biome effect colours. `minecraft/config/bclib/client.json` has `custom_fog_rendering: true`, `fog_density: 0.3`. `CustomFogRenderer.applyFogDensity` itself wasn't read.
[^compat]: EasyNPC x FTB Quests Compat 1.0.2: `EasyNPCTask` has fields `npcUuid` and `dialogId`; `matches()` checks the UUID only when `npcUuid` is set, needs one of the two, and otherwise compares `dialogId` with the dialog's UUID or label, ignoring case. `EasyNPCBaseMixin` stores `NpcQuestRules` (fallback dialog, rules of quest, dialog, priority, condition) in the NPC's NBT as `easynpc_ftbq_rules`; `QuestDialogHandler.openRuleDialog` reads the interacting player's team data.
[^easynpc]: Easy NPC Core 7.18.0: `ConditionType` includes `SCOREBOARD`, `EXECUTION_LIMIT`, `HAS_ITEM_IN_INVENTORY`, `HAS_ITEM_IN_HAND`, `ADVANCEMENT`, `PLAYER_TAG`, `TEAM`, `RELATIONSHIP`; `ActionDataEntry` defaults `PermLevel` to GAMEMASTERS (2); `CommandExecutor.executeEntityCommand` runs with the capped level; `PresetHandler.importPresetData` updates an existing entity or calls `createAndImportNewEntity`, which registers the default data, calls `PresetDataCapable.importPresetData` and adds the entity; the bundled `villager/bank_teller.npc.snbt` pairs a `HAS_ITEM_IN_INVENTORY` condition with a `/clear @initiator` command action.
[^ftbq]: FTB Quests 2101.1.38: `FTBQuestsCommands` registers `change_progress <players> <reset|complete> <quest_object>` (players an entity selector, the object a hex ID or `#tag`); `complete` calls `QuestObjectBase.forceProgress`; the `Quest` class reads `hide_until_deps_visible`, `hide_until_deps_complete`, `invisible`, `invisible_until_tasks`, `hide_details_until_startable`, `hide_text_until_complete`, `optional` and others. The command's `requires` level wasn't read.
[^xmod]: FTB XMod Compat 21.1.14: the KubeJS global `FTBQuests` has `getServerDataFromPlayer(player)`, `getData(...)`, `getObject(...)`; its team data has `isCompleted`, `isStarted`, `canStartQuest`, `complete`, `reset`, `addProgress`; events `FTBQuestsEvents.customTask`, `customReward`, `completed`, `started`. KubeJS 2101.7.2 has `PlayerEvents.tick`, `server.persistentData` and `level.persistentData`; `getBiome(pos)` is used by `minecraft/kubejs/server_scripts/zz_biome_shots.js` and `faetouched_gases.js`.
[^ru]: Regions Unexplored 0.6.3: `RULithostitched` adds its enabled placements through Lithostitched's `AddBiomeInjectorsEvent`, building each with `replacePartially` and never calling `priority()`, so they fall back to Lithostitched's `DEFAULT_PRIORITY` 1000; `minecraft/config/regions_unexplored/common.json` enables `regions_unexplored:willow_forest` with `can_replace: ["minecraft:forest"]`. The game log counts 303 overworld injectors: the pack's 274 files and 29 RU placements.
[^pools]: `prototypes/biome-pools/build.js` gives each of the pool biomes an equal slice `[k*w, (k+1)*w)` of `faetouched:pool/pick` and writes the 104 `pool_*.json` files, none with a `priority` key (checked 2026-11-24).
[^configs]: Installed configs, 2026-11-24: `explorerscompass-common.toml` (`structureBlacklist = []`, `hideStructuresThatCannotGenerate = true`, `biomeSampleSpacing = 32`); `structurify.json` (`prevent_structure_overlap: true`); `incontrol/spawn.json` (`[]`); `easy_npc/security.cfg` (`maxAdminImportedCommandLevel=ADMINS`, `serverTrustedCommandLevel=ADMINS`, `blockUnsafeNpcCommands=true`, `ftbquests` not on the unsafe list).
[^npcs]: [Custom NPCs](/playbooks/custom-npcs.md): presets imported by server code get command level ADMINS; `import_new` gives a fresh UUID; `example_greeter.npc.snbt` carries `Invulnerable:1b` and `PersistenceRequired:1b`.
