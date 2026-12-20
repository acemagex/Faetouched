# Phase 2b reads, 2026-12-10: what can remove a vein block of destroy speed -1

Read-only research for phase 2b of the systems suite (B-132), finishing the reads the spike left open ([the spike plan](../../knowledge/proposals/systems-suite-spike.md), "B3's finding"). A `model-router:researcher` read the installed jars with `node tools/jar.js` and the Create, Effortless Building and Alex's Caves source clones in `reference/source/` (Create's clone is `mod_version = 6.0.10`, the installed version; Effortless Building's classes were confirmed present in the 4.2 jar, not byte for byte; Alex's Caves' clone was spot-checked against the jar's tag files and the pack's config). Vanilla 1.21.1 was read with `javap` from Prism's bundled JDK on `libraries/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar` (Mojang names). Nothing was run in the game.

Marks: a row is read in code unless it says **inferred** (from a grep or an API, not read through).

## Standing facts

- **`BlockEvent.BreakEvent` fires only for a break a player drives.** Create's `BlockHelper.destroyBlockAs` (Create source, `foundation/utility/BlockHelper.java`, line 223) posts it only when its player is not null; Create's drill, saw, roller, harvester and block-breaker contraption actors, and the pipe-collision path in `FluidReactions` (line 32), pass none. A BreakEvent listener cannot stop those.
- **Vanilla's `BlockBehaviour.getDestroyProgress` returns 0 for destroy speed -1** (bytecode). Every path that breaks by progress (a player's mining, Create's deployer) never finishes such a block.
- **`create:non_breakable` is a Create block tag** (`AllTags.java`, line 107), empty by default (the jar ships no file for it). Create's breakers refuse it.

## What each thing does to a block of destroy speed -1

| Thing | Removes it? | What it checks | Fires BreakEvent? | Source |
|---|---|---|---|---|
| Effortless Building 4.2, survival break and replace | Only a position the tracker holds | `survivalOnlyPlacedBlocks` (default true) needs the position in `PlacedBlockTracker`; `survivalMaxHardness` defaults to -1 ("no limit"), and a limit set would still pass -1 (`hardness > max` is false); `survivalRequireTools` defaults false | No: survival sets air with `level.setBlock(pos, AIR, 3)`, creative uses `level.destroyBlock` | `ConstraintSystem` (source lines 102 to 141), `PacketHandler` (412 to 430), `PlacedBlockTracker` |
| Effortless Building's tracker | | A position counts as placed only when a block item placement, or Effortless Building's own build or undo, added it for that player in this session (`MixinBlockItem`); world generation and scripts never do. Per player, at most 10,000 positions, oldest dropped first, cleared on disconnect. The tracker holds positions, not blocks | | `PlacedBlockTracker`, `MixinBlockItem` |
| Sophisticated Building 5.1.2 | Refuses in survival (the spike's read); in creative only | `PlaceChecker` and `BreakToolHelper` read `getDestroySpeed` | Yes: its copy of Create's `BlockHelper.destroyBlockAs` posts it through `IBlockEventHelper.fireBlockBreakEvent` and honours a cancel | `sophisticated/building/create/foundation/utility/BlockHelper`, `NeoForgeBlockEventHelper` |
| Sophisticated Core 1.5.43 | No | No break or destroy calls in the jar | | grep |
| Create's worldshaper | Yes, but creative only in practice | Its Clear and Place tools set blocks with no check; Replace and Fill check only `canBeReplaced`; only the Dynamic brush checks -1. Neither `activate` nor `use` checks creative. The jar has no recipe for it and no pack script adds one | No | `TerrainTools.run` (55 to 105), `WorldshaperItem.activate`, `DynamicBrush` (106) |
| Create's wand of symmetry (survival-craftable) | **Yes, by mirror** | `SymmetryWandItem.remove` mirrors a real break: in survival the mirrored position only has to hold the same `Block` as the one the player broke. No -1 check, no resistance check, no event per mirrored position; it sets air | Triggered by the player's own BreakEvent; mirrored positions get none | `SymmetryWandItem.remove` (259 to 305), `SymmetryHandler` (63 to 72); recipe `data/create/recipe/mechanical_crafting/wand_of_symmetry.json` |
| Create's schematicannon | No | Refuses a target of destroy speed -1 (`SchematicPrinter.shouldPlaceBlock`, 239 to 240); never places air | | `SchematicPrinter` |
| Create's deployer with a pickaxe | No | Progress is `getDestroyProgress` × 16, 0 for -1; also checks `mayInteract` and `LeftClickBlock`; when it does break it calls `CommonHooks.fireBlockBreak` | Yes | `DeployerHandler` (242 to 283, 375 to 382) |
| Create's drill, saw, harvester, block-breaker actors | No | `isBreakable`: not liquid, not air, hardness not -1, not `create:non_breakable` | No | `BlockBreakingKineticBlockEntity` (136), `BlockBreakingMovementBehaviour.canBreak` |
| Create's roller | No | The same, plus no collision shape and portals | No | `RollerMovementBehaviour` (105 to 113, 232 to 241) |
| Create's plough | Yes, any block with no collision shape (the spike's read) | Collision shape only | Not read | |
| Create's pistons, assembly, rope pulley, bearing | No (the spike's read) | Immovable and -1 refused | | |
| Create Mechanical Extruder 2.2.2 (installed; `reference/modlist.csv` says 2.2.1-6.0.10 in its version field) | No, inferred | Sets blocks only where a recipe matches | | `AbstractExtruderBlockEntity` |
| Create Cobblestone 1.5.1 | No, inferred | No `setBlock` or `destroyBlock` in the jar | | grep |
| Create Ore Excavation 1.6.8 | No, inferred | Touches only its own multiblock parts; its veins are data, not blocks | | grep |
| Dynamic Trees 1.7.2 and its addons | No, inferred | Block changes only in its own tree classes; its dirt bucket only where `canBeReplaced` | | grep, `DirtBucket` |
| Harvest with Ease 9.4.0 | No, inferred | Crops only | | `HarvestHandler` |
| Lighting Wand 9.0.3 | No, inferred | Places only where `canBeReplaced` | | `WandItem` |
| The wither | **Yes, unless `#minecraft:wither_immune`** | `WitherBoss.canDestroy`: not air and not in the tag; no hardness check; under the mob-griefing rule | No | `WitherBoss.canDestroy`, `aiStep` |
| The wither's blue skull | **Yes, whatever its blast resistance**, unless in the tag | `WitherSkull.getBlockExplosionResistance` cuts resistance to at most 0.8 for a block `canDestroy` allows | No | `WitherSkull` |
| The ender dragon | **Yes, unless `#minecraft:dragon_immune`** | `checkWalls`: not air, mob griefing; NeoForge's `canEntityDestroy` defaults to the tag | No | `EnderDragon.checkWalls`, `IBlockExtension.canEntityDestroy` |
| Ravager | No | Leaves only | | `Ravager` |
| Endermen (vanilla, Enderman Overhaul 2.0.3) | Only blocks in their holdable tags | `#minecraft:enderman_holdable`; Overhaul's own tags | | `EnderMan$EndermanTakeBlockGoal`, `BaseEnderman` |
| Silverfish | No | A fixed map of host blocks | | `Silverfish` goals |
| Explosions (TNT, creepers, Creeper Overhaul 4.0.6) | Only by blast resistance | `ExplosionDamageCalculator`: the larger of the block's and the fluid's resistance, no hardness. NeoForge's `ExplosionEvent.Detonate` lets a listener edit the list (inferred from the API) | No | `ExplosionDamageCalculator`, `BaseCreeper.explode` |
| Supplementaries 4.1.4 bombs | Only by blast resistance | The big bomb allows every block, so only resistance protects | No | `BombExplosion$BombExplosionDamageCalculator` |
| Falling blocks, fluids, fire | No (fluids and fire inferred) | `canBeReplaced`, flammability | | |
| Alex's Caves 2.0.4, nuclear explosion | Yes, below the resistance limit, unless nuke-proof | Not `#alexscaves:nuke_proof`, and resistance below `nuke_max_block_explosion_resistance` (1000 in `minecraft/config/alexscaves-general.toml`). `nuke_proof` holds only `#alexscaves:unmovable`, which holds only `#minecraft:wither_immune` | No | `NuclearExplosionEntity` (188 to 223), the jar's tag files |
| Alex's Caves, other breakers | Mostly no | Atlatitan, Hullbreaker and Tremorzilla refuse `unmovable` (Tremorzilla's nuke mode skips its resistance test but not the tag); the quarry smasher refuses `unmovable` and destroy speed below 0; the burrowing arrow refuses -1 | No | `SauropodBaseEntity` (333), `HullbreakerEntity` (308), `TremorzillaEntity` (891, 924), `QuarryBlockEntity.isMinable` |
| Alex's Mobs 1.22.10 | No | Only blocks in their own breakable tags (lily pads, leaves, ice, wood); the mantis shrimp needs destroy speed 0 or more | No | `data/alexsmobs/tags/block/*`, `MantisShrimpAIBreakBlocks` |
| Twilight Forest 4.8.3345, bosses and mobs | No | `EntityUtil.canDestroyBlock`: destroy speed from 0 to under 50 | No | `EntityUtil` |
| Twilight Forest's troll | Only `#minecraft:base_stone_overworld` | | No | `Troll` |
| Twilight Forest's cube of annihilation | No | Its own list, or resistance under 8 and destroy speed 0 or more | Yes | `CubeOfAnnihilation` |
| Mowzie's Mobs 1.8.2, geomancy tunnelling (Earthrend Gauntlet) | **Yes, for a block in its tags or copying a tagged block's properties** | `#mowziesmobs:geomancy_tunnelable` takes in `#c:ores`, `#c:stones`, `#c:cobblestones`, `#c:obsidians`; `EffectGeomancy.checkBlock` also takes a block whose properties were copied from a tagged one (`ICopiedBlockProperties`). No hardness check | No | `TunnelingAbility`, `EffectGeomancy.checkBlock`, `EntityBlockSwapper` |
| Create Power Loader 2.0.5, Zombie Awareness 1.13.2 | No | | | grep |

## What stays open for a vein block of destroy speed -1, very high blast resistance and a full solid shape, and how each closes

1. **The wither and its blue skull:** the tag `#minecraft:wither_immune`. Resistance does not help. The same tag closes Alex's Caves' nuclear explosion and its big mobs (through `unmovable`).
2. **The ender dragon:** the tag `#minecraft:dragon_immune`.
3. **Create's wand of symmetry:** the vein blocks are blocks of their own (their own IDs, never a state of a block a player can break), so no legitimate break has the same `Block` to mirror. Otherwise only a mixin or removing the wand's recipe closes it.
4. **Create's worldshaper:** creative only (no recipe); nothing short of a mixin closes it, so it stays out of survival loot.
5. **Effortless Building:** closed by its default (`survivalOnlyPlacedBlocks`; no world in the instance has a `server_config.json` that changes it). Open if a world's config turns that off, or at a position a player placed a block on in the same session that then becomes a vein block (the tracker keeps positions). A hardness cap does not help.
6. **Mowzie's geomancy tunnelling:** the vein blocks are never tagged `c:ores` or `c:stones` and never copy a tagged block's properties. How Mowzie's `ICopiedBlockProperties` sees a block KubeJS makes is **not read**: a first step of the segment that makes the blocks.
7. **Explosions:** a bedrock-like blast resistance (vanilla bedrock's 3,600,000). A listener on `ExplosionEvent.Detonate` is the hard close (inferred).
8. **Create's plough:** a full solid shape.
9. **Create's breakers:** they refuse -1 already; the tag `create:non_breakable` closes them without code, and is the only close, since they post no BreakEvent.
10. **Anything that posts a BreakEvent** (a player, the deployer, Sophisticated Building, Twilight Forest's cube and horn): a listener that cancels the break of a vein block.

## Not read

Bits 'n' Bobs 2.3.5's chain pulley (only its `getDestroySpeed` call seen); Twilight Forest's `SmashBlocksEffect`, `CrumbleHornItem` and `ProgressionEvents` beyond a grep; Mowzie's other block swappers and its `ServerEventHandler` break hook; whether the Earthrend Gauntlet is obtainable in survival; Sophisticated Building's `PlaceChecker` bytecode (the spike's read is relied on). Skimmed by grep only, so a mechanic that removes blocks through other calls or a mixin would not show: BetterNether, BetterEnd, Rotten Creatures, Amendments, Farmer's Delight, Copycats+, Easy NPC. The pack's KubeJS and EntityJS scripts were not searched for scripted breaking.

Seen in passing: `minecraft/config/effortless.toml` and `effortless-client.toml` use an older option format; Effortless Building 4.2 reads each world's `server_config.json` instead, so those two files look stale (inferred from the source).
