---
type: Mod
title: Keeper Wisps
description: On death, wisps hold your inventory rows and some experience where you died until you take them back.
resource: https://modrinth.com/mod/1l6SUAKR
tags: [exploration, game-mechanics, mobs, utility]
mods: { keeper_wisps: "1.0.4+1.21.1+neoforge" }
integrates: [curios]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:07Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/keeper-wisps-1.0.2+1.21.1+neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml, keeper_wisps.mixins.json, the file list, the language file and class string constants, read 2026-11-27
  - id: modrinth
    resource: https://modrinth.com/mod/keeper-wisps
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: modrinth-page
    resource: https://api.modrinth.com/v2/project/1l6SUAKR
    title: Modrinth project page body, read 2026-11-27
  - id: cfg
    resource: ../../minecraft/config/keeper_wisps.json5
    title: The config file as the first launch wrote it (2026-11-27)
  - id: log
    resource: ../../minecraft/logs/latest.log
    title: Game log of the first launch with the mod, 2026-11-27 23:24 (not in git)
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/keeper_wisps.json5]
---

# What it adds

By ZipeStudio and NaffyZacky (the jar's authors field); "All Rights Reserved" in the jar, with the licence terms in the project's own LICENSE file.[^jar][^modrinth-page] One entity type, `keeper_wisps:wisp`, and no items or blocks.[^meta] How it plays, from its mod page (not yet tried in game):[^modrinth-page]

- **Wisps instead of scattered drops.** A player who dies with at least 8 levels leaves wisps at the spot; below level 8 items drop as in vanilla. Each wisp holds one part of the inventory, and each needs one more level:

  | Wisp | Level | Holds |
  |---|---|---|
  | 1st | 8 | Hotbar |
  | 2nd | 9 | Armour and offhand, and accessories from other mods |
  | 3rd | 10 | Bottom row |
  | 4th | 11 | Middle row |
  | 5th | 12 | Top row |

  Rows without a wisp drop on the ground.
- **Experience:** the player gets back what vanilla gives (7 points a level, up to 100); the wisps hold the first 7, 9, 11, 13 and 15 points and the rest drops as orbs. Above level 12 the wisps also keep 10% of the experience vanilla would destroy.
- **Taking items back:** look a wisp in the eyes while it looks back; after about a second it grows and sparkles, and a right-click returns the items to the slots they came from. Punching a wisp kills it at once and drops everything on the ground.
- **Wisp behaviour:** they never despawn, only players can hurt them, they float through blocks and stay within 3 blocks up or down and 8 across of the death spot. Colour shows the load: orange for 1 to 5 slots, blue for 6 or more, green for experience only.
- **Limits:** Survival only, and off while the `keepInventory` game rule is on. Needed on client and server.
- Two mixins, `LivingEntity` and `ServerLevel`, both required.[^jar]

# Role in the pack

One of the author's picks from the November mod-scout dry run, as a possible replacement for [Gravestone Mod](/archive/mods-legacy/gravestone.md) with its config to be tested ([Now](/now.md), "Daily mod scout"). The author installed it on 2026-11-27 and disabled Gravestone and [Gravestone Curios Compatibility](/archive/mods-legacy/gravestonecurioscompat.md) the same day. Whether the swap is final has not been said.

# Dependencies

- **Requires:** nothing beyond NeoForge.[^jar]
- **Optional / integrates with:** [Curios](/mods/curios.md).[^jar]

# Config

- [keeper_wisps.json5](../../minecraft/config/keeper_wisps.json5), read at start (changes need a restart), all at defaults:[^cfg]
  - `excess_xp_refund` (0.1): the share of the experience above the last wisp's level that the wisps keep, 0.0 to 1.0.
  - `first_wisp_level` (8): the level needed for the first wisp.
  - `levels_per_wisp` (1): extra levels for each next wisp.
  - `require_eye_contact` (true): whether the wisp has to look back before items can be taken.

# Integration points

- [Curios](/mods/curios.md): a `CuriosCompat` class, switched on when Curios is loaded (the log: "Enabled curios compat"); by the mod page the second wisp holds accessories with the armour.[^jar][^log][^modrinth-page]
- Also has compat for Accessories (and, by its page, Trinkets), neither in the pack.[^jar][^modrinth-page]

# Test pack

`test`: adds 1 entity type.

# Open questions

- Seen in game: it loads and its Curios compat switches on (2026-11-27).[^log] No death has been tried with it.
- The level gate is the main thing to judge: with defaults a player under level 8 loses items to the ground as in vanilla, where Gravestone kept everything at any level. `first_wisp_level` and `levels_per_wisp` can lower it (whether 0 is accepted was not read).
- To test, as the scout pick asked: Curios items returning to their slots; a death in lava or the void; a death inside a [ward](/gameplay/index.md)'s column or under a gas cloud; wisps against the pack's mob mods (the page says only players can hurt them); what happens to the wisps of a player who dies again before collecting.
- The wisp is an entity that never despawns: whether it counts toward mob caps or shows in the visualizer's Mobs tab is unknown.
- The author still has Gravestone's and its Curios addon's jars and configs (disabled); remove or keep is the author's call.

[^jar]: Installed jar `keeper-wisps-1.0.2+1.21.1+neoforge.jar`: neoforge.mods.toml (authors, licence "ARR", no dependencies beyond NeoForge and Minecraft), keeper_wisps.mixins.json, the class list (`compat/CuriosCompat`, `compat/AccessoriesCompat`, `death/`, `entity/`), the config class's keys and the language file.
[^modrinth]: Modrinth project summary for keeper-wisps, as stored in reference/mod-meta.json.
[^modrinth-page]: Modrinth project page body for keeper-wisps, read 2026-11-27.
[^cfg]: `minecraft/config/keeper_wisps.json5`, as written by the first launch.
[^log]: `minecraft/logs/latest.log` of 2026-11-27 23:24: "Enabled curios compat", "Keeper Wisps Initialized", no mixin apply failure.
[^meta]: reference/mod-meta.json: dependencies, configs and registry counts (1 entity type).
