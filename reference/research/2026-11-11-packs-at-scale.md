# How modern packs handle scale (F4, 2026-11-11)

Research for B-012 (train-linked ore outposts), the factories system and the market. Six packs from the author's shortlist, read on 2026-11-11 from each pack's own listing or repository and from a few linked mod pages and issues. **This is a thin report and says so:** the packs' configs were not read, and almost no player praise or complaints could be found through search (see "What could not be confirmed"). Everything a pack says about itself is a claim, not a test. Read it beside the F8 report (`2026-11-11-stack-limits.md`), which has the code-level findings these packs are compared against.

## Summary

1. **None of the four Create packs tunes Create for scale.** As far as their listings show, they handle scale with a general performance stack, a chunk-loading mod with claims (FTB Chunks or Open Parties and Claims), and in one case a train-threading mod. No listing mentions limits on trains, drills or loaded chunks.[^chi][^cia][^cu]
2. **The two GregTech packs handle scale by design, not by performance mods:** nearly every machine has a multiblock version that runs up to 256 recipes in parallel, and late-game resources come from a machine (micro miners), not from mining the world.[^nomi]
3. **Train cost is known to depend on what carriages are made of.** A long-standing Create spike came from rebuilding a train's collision shape when doors open at a station; it is reported fixed in Create 6.0.9, and Faetouched runs 6.0.10.[^i5685][^cot]
4. **Two train performance mods exist for our version** (Create: Threaded Trains; Create: Tick Control, seen in search only). Neither is in Faetouched; both are things to weigh only after a profile shows trains as the cost.[^ctt][^s-atm10lag]

## Versions and fit

| Pack | Version | Fits the question? | Source |
|---|---|---|---|
| Create Homestead & Industry | Minecraft 1.21.1, NeoForge 21.1.234; 173 mods | Yes: trains, Create Ore Excavation, Power Loader, Numismatics, chunk loading | [^chi] |
| Create is all | Minecraft 1.21.1, NeoForge 21.1.230 | Yes: Create Ore Excavation, trains, FTB Chunks, a server performance stack | [^cia] |
| Create Unbound v2 | Minecraft 1.21.1, NeoForge 21.1.248; 121 mods | Trains yes; ore outposts not confirmed (Ore Excavation is not named in its description, and its paged mod list could not be searched) | [^cu] |
| Monifactory | Forge 47.4.13 (Minecraft 1.20.1), GregTech CEu Modern; the repository moved to `Omicron-Industries/Monifactory` | Factory scale yes; Create is only an optional add-on | [^moni] |
| Nomifactory (read as Nomifactory CEu, its maintained GregTech CEu fork) | 1.12.2 per the shortlist; the README does not state it | Factory scale yes; old, so only its design ideas carry over | [^nomi] |
| All The Mods 10 | Minecraft 1.21.1, NeoForge (21.1.191 at release 4.4, July 2025), about 500 mods: **from search summaries only**, pages not opened | Kept, weakly: its version checks out, but nothing specific about its trains or factories was found | [^s-atm] |

No pack was dropped. All The Mods 10 adds little: it stays only for the chunk-claim settings below.

## Pack by pack

### Create Homestead & Industry[^chi]

- **Trains and outposts.** Steam 'n' Rails and Create Railways Navigator for the network; Create Ore Excavation, a mechanical extruder and ore doubling for materials. The pack ships **no biome, dimension or ore-generation mods on purpose**, so extraction is a machine question.
- **Chunk loading.** FTB Chunks, whose claims also force-load: "FTB Chunks keeps your factories running while you're away". Create: Power Loader is in the Create list too.
- **Factories and logistics.** Two storage networks with separate jobs: Refined Storage inside a factory, Applied Energistics 2 as the long-range network. Long-distance transport therefore does not need trains at all.
- **Performance.** Embeddium, Lithium, ScalableLux, ModernFix, FerriteCore, Entity Culling, ImmediatelyFast, Clumps. 6 to 8 GB of memory recommended. No design limits stated.
- **Praise and complaints.** None found.

### Create is all[^cia]

- **Trains and outposts.** Create Ore Excavation and Create Railways Navigator are in its exported mod list; the pack leans further toward airships (Create Aeronautics) than rail.
- **Chunk loading.** FTB Chunks.
- **Performance.** The largest stack of the three: ModernFix, FerriteCore, Lithium, Sodium, ServerCore, ImmediatelyFast, Entity Culling, MoreCulling, Dynamic FPS, AI Improvements, Let Me Despawn, Clumps, spark, FastSuite, Create Better FPS, NoisiumForked. Several of these act on mobs and entities (AI Improvements, Let Me Despawn, ServerCore), which says where its author expects server cost.
- **Design.** Quest-guided, default recipes, "without forcing a strict expert-pack grind".
- **Praise and complaints.** None found.

### Create Unbound v2[^cu]

- **Trains.** The most train-centred pack: Steam 'n' Rails, Railways Navigator, more rolling stock, overhead wires, and **Create: Threaded Trains**, which its listing says "keeps large networks from eating your tick rate".
- **Chunk loading and claims.** Open Parties and Claims.
- **Economy.** Create: Numismatics, as in Faetouched.
- **Performance.** Sodium, Lithium, FerriteCore, ModernFix, BadOptimizations, Entity Culling, Immersive Optimization, Create Better FPS. 4 GB minimum, 6 recommended.
- **Praise and complaints.** None found.

### Monifactory[^moni] and Nomifactory CEu[^nomi]

- **Factories.** Nomifactory CEu lists multiblock versions of nearly all machines, running up to 256 recipes in parallel. Growth means a bigger machine, not more machines.
- **Resources.** In its Expert mode the easy unlimited-resource source is removed and Stabilized Micro Miners become the late-game source: resources from a multiblock, with no world mined and no chunks loaded for it.
- **Modes.** Both packs keep Normal and Hard or Expert as switchable modes of one pack; Monifactory adjusts optional mods' recipes when they are present (Create and Steam 'n' Rails among them).
- **Performance.** Nothing was found on how either performs late in the game, or on any limit they set. Nomifactory CEu's README claims only "super-performant" emissive rendering.
- **Praise and complaints.** Search summaries only: a listing site shows Monifactory at 4.1 of 5 from 7 ratings; a long Expert-mode video review is summarised as liking GregTech power and the logistics challenge and disliking how two helper mods work.[^s-moni] Too thin to build on.

### All The Mods 10[^s-atm]

- Only one concrete finding, from a search summary of an issue in the pack's repository: its chunk claims are FTB Chunks settings named `max_claimed_chunks`, `max_force_loaded_chunks` and `force_load_mode`, and a server owner found that per-team values saved in the world override the config file.[^s-atm1753] So the kitchen-sink answer to "how many chunks may a player keep loaded" is a per-team cap.
- A hosting company's guide for the pack recommends pre-generating the world and lowering simulation distance (it suggests 4); it is advice, not a measurement.[^s-atm10lag]

## What the train-performance mods show

These are not in any plan; they are evidence of where others found train cost.

- **Create: Threaded Trains** (server-side; Create 0.5.1 and all Create 6 versions).[^ctt] It runs the railway network's calculations on a second thread started at the beginning of the server tick and joined before the tick ends. Its author reports tests on a server with over 700 trains and 200 mods, and warns that add-ons which touch Create's train code can freeze or crash the server. It is used in over 1,500 listed packs. This matches F8: all trains tick in one place (`GlobalRailwayManager#tick`), once per server tick. Create: Power Loader adds a mixin to `Train#tick`, which is exactly the kind of add-on the warning is about; untested.
- **Create Optimized Trains** (Forge 1.20.1 only, so not usable here).[^cot] Its feature list: levels of detail by distance from players (full physics, simplified, none, data only, updated every 1, 3, 8 or 20 ticks), carriages stored as one record until a player approaches, chunks loaded ahead of a train and dropped behind it with protection against load/unload thrashing, fewer sync packets, and stronger measures when TPS drops under 18 and under 15. A search summary of its other page adds that Create's collision check between trains gets expensive past about 20 trains, which agrees with F8's R1, and that trains stop while chunks load, which differs from F8's reading (only when a player is riding).[^s-cot]
- **The door spike.**[^i5685][^cot] In Create issue #5685 (Create 0.5.1c) a large train arriving at a station near a player took server and client CPU to 100%. The reporter narrowed it to many doors plus many blocks with complex collision shapes: about 250 such blocks with 30 doors was the worst case; 32 doors alone did nothing. A Create developer explained that one combined collision shape is computed per moving structure when it loads and again whenever a door opens. Create Optimized Trains' page says Create 6.0.9 for 1.21.1 replaced that algorithm (issue #6902). Faetouched is on 6.0.10; not checked in the jar.

## Faetouched beside them

From `reference/modlist.csv`: Faetouched already has Sodium, Lithium, ModernFix, FerriteCore, EntityCulling, ImmediatelyFast, ScalableLux, Clumps, C2ME, Chunky and spark, so its general stack is level with these packs. It has Create: Power Loader and no claims mod, so nothing caps how many chunks a player keeps loaded. It has no train performance mod.

## Lessons for Faetouched

1. **Cap loaded chunks by design, because no mod here does it.** The Create packs lean on a claims mod with a per-team force-load cap. Power Loader has no such cap (F8, section 4), so the cap has to be a pack rule: how many loaders a player can make (recipe cost, a stage, a contract reward) and what range they have.
2. **Keep ore a machine question, and say so.** Homestead removes ore worldgen and lets Ore Excavation carry it; Nomifactory CEu moves late resources into a multiblock. B-012 is the same idea. The stronger form (less or no late ore in the ground) is a design choice for the author, noted here because both packs made it.
3. **Scale factories up, not out.** The 256-parallel multiblock is how the GregTech packs let a base grow without the machine count growing. MMR supports the same (parallel hatches, up to 256), and F8 found each MMR controller carries a fixed overhead: a factory tier that upgrades a machine is cheaper than one that asks for ten copies.
4. **Do not ship a second long-range logistics system if trains should matter.** Homestead gives Applied Energistics 2 that job, which makes rail optional. Faetouched has no such network mod now (none in `modlist.csv`); keep it that way, or gate any future one behind the rail stage.
5. **Give cargo carriages a building rule.** Train cost depends on carriage blocks: doors and complex shapes were the historic spike. Even with the 6.0.9 fix, simple cargo carriages are the safe default; add "a detailed passenger train stopping at a station" to F8's spark scenario S1 to see whether the fix holds.
6. **Know the two train mods exist, and profile first.** If F8's scenario S1 shows `GlobalRailwayManager.tick` as the cost, Create: Threaded Trains is the first candidate, with a compatibility test against Power Loader before anything else. Adding a mod is the author's call.
7. **Server settings are part of the design.** The only concrete server advice found is pre-generation and a lower simulation distance. Chunky is installed; a recommended simulation distance belongs in the pack's server notes once profiles exist.

## What could not be confirmed

- **Player praise and complaints: almost nothing.** Six searches returned no Reddit, forum or comment thread about any of the six packs' performance. CurseForge comment sections, Discord servers and Reddit were not reached.
- **No pack's configs were read:** Create train settings, Ore Excavation vein definitions, FTB Chunks limits and server properties are all unknown. The server packs would have to be downloaded, which this run may not do.
- **Mod lists:** complete for none. Homestead's and Unbound's lists are paged on ModpackIndex; whether Unbound v2 has Create Ore Excavation is unknown.
- **All The Mods 10:** version and settings names come from search summaries; no page was opened.
- **Monifactory and Nomifactory late-game performance:** nothing found. Their wikis were not read. The original Nomifactory (not the CEu fork) was not read at all.
- **Create: Tick Control** and **Load My Chunks** were seen in search results only.
- **The 6.0.9 collision fix** is another mod author's account; not checked in Create's changelog or the 6.0.10 jar.
- **CurseForge pages** were not opened (ModpackIndex mirrors were used instead).

## Questions for the author

1. Should a later run download the three Create packs' server files to read their configs? That is the only way found to learn their real limits.
2. Is "less ore in the ground once outposts exist" (lesson 2) wanted, or should worldgen ore stay as it is?
3. Should Create: Threaded Trains go on the list of mods to evaluate if profiling points at trains?

## Sources

All read on 2026-11-11. "Search summary" means the search tool's summary of a page that was not opened.

[^chi]: Create Homestead & Industry on ModpackIndex, description and mod count: https://www.modpackindex.com/modpack/154157/create-homestead-industry (CurseForge page: https://www.curseforge.com/minecraft/modpacks/create-homestead-industry, not opened).
[^cia]: Create is all on ModpackIndex, description and the first part of "Full Mod List from Export": https://www.modpackindex.com/modpack/120449/create-is-all
[^cu]: Create Unbound v2 on ModpackIndex, description and mod count: https://www.modpackindex.com/modpack/157726/create-unbound-v2
[^ctt]: Create: Threaded Trains on ModpackIndex, description and "Used in Modpacks" count: https://www.modpackindex.com/mod/90048/create-threaded-trains
[^cot]: Create Optimized Trains on ModpackIndex, description (first 4,000 characters): https://www.modpackindex.com/mod/104478/create-optimized-trains
[^i5685]: Create issue #5685, the report and first replies: https://github.com/Creators-of-Create/Create/issues/5685
[^moni]: Monifactory's README: https://github.com/Omicron-Industries/Monifactory
[^nomi]: Nomifactory CEu's README: https://github.com/Nomi-CEu/Nomi-CEu
[^s-atm]: Search summaries of https://www.curseforge.com/minecraft/modpacks/all-the-mods-10/files/6763727/changelog and https://all-themods-web.pages.dev/mod-list (unofficial).
[^s-atm1753]: Search summary of https://github.com/AllTheMods/ATM-10/issues/1753
[^s-atm10lag]: Search summaries of https://space-node.net/blog/all-the-mods-10-atm10-server-optimization-lag-fix-2026 (a hosting company's guide) and https://www.modpackindex.com/mod/93729/create-tick-control
[^s-cot]: Search summary of https://www.curseforge.com/minecraft/mc-mods/create-optimized-trains
[^s-moni]: Search summaries of https://moddex.gg/modpack/monifactory and https://www.youtube.com/watch?v=dbtq71iZLpA
