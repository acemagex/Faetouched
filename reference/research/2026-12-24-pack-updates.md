# What "Update everything" does to this pack (research, 2026-12-24)

Every mod in `reference/modlist.csv` with a newer file for Minecraft 1.21.1 and NeoForge, what each update changes, and which of our own fixes it touches. Written by claude-code/claude-opus-5-6. **Read only:** nothing was installed and no game ran with an update.

## In short

1. **30 of 276 mods have a newer file.** The other 13 of the 289 rows are our own or built by hand, with no page to ask.
2. **One stops the start: Create Deco 2.2.0.** It asks for NeoForge 21.1.268 and we run 21.1.265. Leave it out, or raise NeoForge first.
3. **No update is known to make a world lose things.** No name of a block, item or creature disappears from the 30 new jars.
4. **Leave Streams Reflowing 3.0.0-pre218 out for now.** It is a beta of the same day that changes how streams form in new land and moves its settings to another file.
5. **None of our fixes is tied to a mod that has an update.** Only a newer NeoForge touches them, and Faetouched Fixes 1.23.1 allows for that.

## How this was read

- **Versions:** Modrinth's public API, and CurseForge's public file list for the 20 mods that come from there. Only project IDs were sent. "Newer" means published after the installed file, for 1.21.1 and NeoForge.
- **Requirements:** each new jar's `neoforge.mods.toml` and file list, read over the network without saving the jar, then every declared range in the pack checked with all updates in place. The same check of the installed pack was the comparison: the only new refusal is Create Deco's.
- **Not read:** the changelogs of the four mods from CurseForge: the site answered 404. For three of them the known-bugs report has the changes.
- **What this can't show:** a clash that no mod declares. Only a start shows that.

## The updates

| Mod | Installed | Newest | What to know |
|---|---|---|---|
| **Create Deco** | 2.1.3 | 2.2.0 | **Won't load on NeoForge 21.1.265.** Waits for Create, which ends the item loss at its source. 30 blocks added, none removed; 12 recipes renamed; 16 tag files gone. Nothing of ours names it |
| **Streams Reflowing** | 2.17.5 | 3.0.0-pre218 (beta) | **Wait for the release.** New stream shapes in new worlds, width 75%, settings imported into `reflowing.properties`. Mends land left without streams after quitting |
| Easy NPC, Bundle, Config UI | 7.22.2 | 7.24.0 | Take all three together. The changelog says to **back up first**. Converts old fairy skins; `ON_OWNER_LOGIN` is gone; movement changes |
| Photon | 2.2.13 | 2.2.14 | Built for LDLib2 2.2.52: take both |
| LDLib2 | 2.2.51 | 2.2.52 | Changes how graph files load. Our mods accept it |
| EntityJS | 1.5.3 | 1.5.5 | The Leshy's goals can run in another order: watch it once |
| ModernFix | 5.28.0 | 5.29.1 | Rewrites `modernfix-mixins.properties`, which git tracks |
| InControl | 10.4.0 | 10.5.0 (beta) | Numeric `daycount` and counter rules change meaning. Our rule files are all empty |
| Joy of Painting | 2.0.1 | 3.0.0 | Larger canvases and 154 new recipes. No item goes |
| Just Enough Structures | 1.3.1 | 1.4.1 | Adds a creative dimension for an experimental editor |
| Structure Layout Optimizer | 1.0.13 | 1.0.14 | Trial Chambers not generated yet get another layout |
| Double Doors | 7.5 | 7.6 | Take with Collective. A switch opens only doors it powers |
| Collective | 9.2 | 9.8 | Only Double Doors uses it here |
| Supplementaries | 4.1.7 | 4.1.8 | Order in which block data loads and saves |
| Sophisticated Core | 1.5.49 | 1.5.52 | Mends a memory leak |
| Immersive Paintings | 0.8.2 | 0.8.3 | Many mends |
| Moonlight | 3.9.6 | 3.9.7 | Small mends |
| Amendments | 2.3.6 | 2.3.7 | Small, one part experimental |
| BaguetteLib | 2.0.7 | 2.0.9 | Mends a crash |
| Cyclops Core | 1.30.4 | 1.30.6 | Release 1.30.6 mends entries lost when mods load at the same time. A later build is a beta |
| MezzConfig | 0.7.4 | 0.7.6 (beta) | Nothing for 1.21.1 |
| Smooth Loading Screen | 1.1.3 | 1.1.5 | Mends |
| Dynamic Trees for BetterEnd, for BetterNether | 2.4.0h2 | 2.5.0 | Version and logo only |
| Cupboard | 4.2 | 4.4 | Mends a crash on Linux |
| FTB Quests | 2101.1.41 | 2101.1.42 | Mends scrolling in the quest screen |
| Sophisticated Building | 7.1.0 | 7.1.1 | Panes, fences and walls placed with a build mode connect |
| Explorer's Compass Enhance | 2.0.1 | 2.1.0 | Its page gives no changes; 24 new code files |

**False offers:** CurseForge's list does not keep to the version asked for. It offers newer files of Chimes, Configured, Connectivity, Fast IP Ping, FTB Library, Load My Tags, Structure Generation Improver and Twilight Forest, and all are for other Minecraft versions.

## Our fixes

Each fix runs only on the exact versions in `Fixes.java`. On another version it is off, and the log says so.

| Fix | Tied to | After "Update everything" | After NeoForge 21.1.268 too |
|---|---|---|---|
| All six `immersive_portals_*` | Immersive Portals 6.0.7; Sodium 0.8.15; Flywheel 1.0.6; Entity Culling 1.12.3; BadOptimizations 3.0.1; Unium 2.1 | Unchanged: all are at their newest | Unchanged |
| `registrate_table_lock`, `registrate_listener_dedupe` | Create 6.0.10; Azimuth 1.4.10 | Unchanged | Unchanged. With Create Deco 2.2.0 the known overlap ends, but 18 more jars touch Create without waiting for it, so the lock stays |
| `create_item_rescue` | Create 6.0.10; NeoForge | Unchanged | **Off in 1.23.0, on in 1.23.1** |
| `mixin_signature_repair` | NeoForge | Unchanged | **Off in 1.23.0, on in 1.23.1.** Still needed: 21.1.268 brings the same Mixin |
| `flywheel_helpers` | Flywheel 1.0.6, inside Create | Unchanged | Unchanged |
| `c2me_opencl_lithostitched` (dormant) | C2ME alpha.0.124; Lithostitched 1.8.1 | Unchanged | Unchanged |
| `litho_parameter_order` | Lithostitched 1.8.1 | Unchanged | Unchanged |
| `unium_dt_preview` | Unium 2.1; Dynamic Trees 1.7.2 | Unchanged | Unchanged |
| `caelus_flight_gate`, `emi_search_order`, `attributesetter_apothic_id`, `citadel_tick_rate`, `zombieawareness_data_lock`, `commonnetworking_packet_queue` | Their own mods | Unchanged: all are at their newest | Unchanged |

**If Sodium gets an update later, look at Immersive Portals before taking it.** With another Sodium, `immersive_portals_sodium` is off, two mixins of Immersive Portals no longer find their target, and the game stops at the start.

**NeoForge 21.1.266 to 21.1.268**, from [its source](https://github.com/neoforged/NeoForge/compare/624c929f49...2ffbdab6d4): one line in the mod list screen, one network error text and 27 language files. The published library lists of all four versions are the same, Mixin included. So both fixes apply as they are.

## Against the known-bugs report

[The report](2026-12-24-known-bugs.md) names 12 updates worth making.

- **All 12 are in the table above, at the same or a newer version.** Its order still holds.
- **Changed since:** Cyclops Core 1.30.6 is out and mends lost entries during parallel loading, the same kind of fault as Create's. The report saw 1.30.5 and advised leaving it.
- **It advises waiting for or skipping** Streams Reflowing, InControl, Joy of Painting, Just Enough Structures, Explorer's Compass Enhance, ModernFix, Photon with LDLib2, Moonlight, MezzConfig and the two Dynamic Trees add-ons. "Update everything" takes these too. Of them, only Streams Reflowing changes the world.

## After updating

1. Back up the world before the first start.
2. In `latest.log`, look for `is not a tested version`: each hit is a fix of ours that is off.
3. Look for `create_item_rescue: all … Create entries`: that line means that no Create item is missing.
4. Write the new versions into `reference/modlist.csv` and take the new game export, since item and recipe lists change (Create Deco, Joy of Painting).
