---
type: Mod
title: Zombies Break & Build
description: Lets listed mobs (by default every monster) break, pillar and bridge to reach a target, and see targets through walls.
resource: https://modrinth.com/mod/z1e0VLjL
tags: [game-mechanics, mobs]
integrates: []
testpack: full
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:58Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/ZombiesBreak&Build-neoforge-1.21.1-1.7.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml, zbb.mixins.json and the class list, read 2026-11-28
  - id: research
    resource: ../../../reference/research/2026-11-27-claim-raid-mods.md
    title: "Claim-raid mod research (2026-11-27), section \"Zombies Break & Build read in its jar\": the same jar read class by class and against the installed mob mods"
  - id: modrinth
    resource: https://modrinth.com/mod/zombies-break-and-build
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: cfg
    resource: ../../../minecraft/config/zombies-break-build.toml
    title: The config file as the first launch wrote it (2026-11-28), with its own comments
  - id: log
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the first launch with the mod, 2026-11-28 00:58 (not in git)
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/zombies-break-build.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.7.0, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists.

# What it adds

By TiK, LGPL-3.0-only; Modrinth lists it as "Zombie Break & Build", the jar as "Zombies Break & Build", mod ID `zbb`.[^jar][^modrinth] No items, blocks or entities: it changes how existing mobs behave. What the code does, from the jar read of 2026-11-27 (the installed jar is the file that was read: same SHA-512 as Prism's index entry); none of it has been seen in game:[^research]

- **Which mobs:** `ai.affectedEntityIdList`, default `["@monster"]`: every entity type in the monster spawn category, bosses included. Entries are full IDs, `namespace:*`, `*:path`, `@category`, and `!` to exclude. **The entity type is the only filter:** no entity tag, scoreboard tag, dimension or area test exists.
- **When a mob digs or builds:** only while it has a living target and its path fails (stuck, no path, or a path ending within 6 blocks of the target). Then four tactics run, each with its own switch: pillar up or dig down to the target's height, break the block in the way, bridge gaps, and cover or break dangerous blocks beside it (fire, lava, cactus, cobweb and the like).
- **Breaking:** any block with hardness 0 or more, block entities included (chests, machines, the ward block); only unbreakable blocks such as bedrock are safe by default. One hit a second: stone takes about 3 s, obsidian about a minute. Drops fall.
- **Building:** one block a second into any replaceable block, with dirt in the overworld, netherrack in the Nether, end stone in the End and stone elsewhere. No item is used up.
- **Seeing through walls:** on by default: an affected mob picks a target through up to 3 solid blocks and keeps one through up to 6. `alwaysSeeNearestPlayer` (off) would let it target the nearest survival player at any distance.
- **Restoring:** off by default. When on, broken blocks come back and built blocks vanish after a set time (30 s each), kept in saved data across restarts.
- **Command:** `/zbb config` (permission level 2) reads, changes and reloads the config with no restart.
- **For scripts:** nothing to listen to. It breaks and places blocks by direct calls, with no NeoForge or KubeJS break or place event, and its own events go through a private bus.
- Nine mixins, all required: `NearestAttackableTargetGoal`, `TargetGoal`, `LevelChunk` (an internal event on every server block change), `FallingBlockEntity`, and five accessors.[^jar]

# Role in the pack

Installed by the author on 2026-11-28. It was read on 2026-11-27 as a candidate for the claim-raid idea ([Now](/now.md), "Claim raids"), where the open question was whether it goes in with a narrowed mob list. No narrowing has been made: the config is at its defaults, so as installed it applies to every monster in the pack (next section). What it is for in the pack beyond raids has not been said.

# As installed: defaults apply to every monster

With `affectedEntityIdList = ["@monster"]` and no hardness limit, the research's reading of the defaults against this pack is:[^research]

- Every monster-category mob that walks (39 vanilla types and about 200 modded ones in the mob export of 2026-11-22) can dig through anything but bedrock toward a target, players' bases and machines included, and leaves dirt pillars and holes that never heal.
- **Bosses and dungeon mobs are included:** Twilight Forest's bosses and labyrinth, tower and courtyard mobs can break their structures' walls; Mowzie's bosses can dig and pillar out of their arenas. Twilight's own protection of unbeaten structures was not read.
- **Easy NPC:** 43 of its NPC types are in the monster category, so an NPC with a target would dig unless excluded (`!easy_npc:*`).
- **[Zombie Awareness](/mods/zombieawareness.md) stacks with it:** no shared mixin target, but Zombie Awareness gives its listed mobs targets through walls within 16 blocks (`seeThroughWalls` in the pack's config) and a mob with a target is what this mod lets dig; this mod's block-place sound is also a sound Zombie Awareness turns into a trace that draws more mobs.
- **Flying, swimming and burrowing mobs** from Alex's Mobs, Alex's Caves and Mowzie's Mobs have their own navigation; the mod's stuck tests were written for walkers, so these may pillar or dig when they shouldn't.
- **Gas clouds** are replaceable, so a mob can build dirt into one and delete it without the gas script knowing; the script also hears nothing when a mob breaks or places a block ([gases](/systems/gases.md)).
- **The ward block** (B-064, hardness 3) breaks in about 5 s.

The settings that narrow it, none applied (the author's choice):[^cfg]

- `ai.affectedEntityIdList`: list only the wanted types, for example the raid mobs' own EntityJS types ([EntityJS](/mods/entityjs.md)), or `["@monster", "!easy_npc:*", ...]` with exclusions.
- `ai.ignoreBreakEntityIdList` and `ai.ignoreBuildEntityIdList`: switch off one half per type (the build list already holds the dragon, ghast, phantom, blaze, vex, both guardians, shulker and wither).
- `balance.blockDamage.maximumBreakableBlockHardness` (0 = no limit) and `blockHealthOverrideMap` (a health per block ID; no tag list exists).
- `ai.canNoticeTargetsThroughBlocks` and `canContinueSeeingTargetsThroughBlocks`.
- `blockRestoration.brokenBlocksRestoring` and `builtBlocksDisappearing`, so the land heals.

# Dependencies

- **Requires:** NeoForge 21.1.80 or newer only; it bundles greenrobot EventBus 3.3.1.[^jar]
- Prism's index marks it server-side; in singleplayer it runs in the built-in server. No client classes.[^jar][^research]

# Config

- [zombies-break-build.toml](../../../minecraft/config/zombies-break-build.toml), all at defaults; reloadable with `/zbb config reload`. Sections: `blocks` (what mobs build with, per dimension and per mob; the dangerous-block list), `ai` (the three mob lists, seeing through blocks, the four tactics), `balance` (block health and damage, cooldowns, the 6-block activation distance), `blockRestoration`, `visualEffects`.[^cfg]
- At the first launch the mod logged every key as "missing; using default" and left an empty `zombies-break-build.toml.bak` beside the file (git-ignored): it found an empty file and filled it in.[^log]

# Integration points

- None: no compat code and no optional dependencies.[^jar] How it meets the pack's mob mods is in the section above and, mod by mod, in the research note's table "Against the installed mods".[^research]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen.

# Open questions

- Seen in game: it loads and writes its config (2026-11-28); the game was closed before any world was opened, so no mob has been seen digging or building.[^log]
- Which mobs it should apply to, and whether the land heals: the author's choices (section above). Until then every monster digs.
- For claim raids it fits only if raid mobs are their own entity types, and a raid would not trip a "no blocks modified here" test built on break and place events while the land is in fact dug up ([research note](../../../reference/research/2026-11-27-claim-raid-mods.md), "For the claim-raid idea").
- Not checked: its cost with the gas script (its `LevelChunk` mixin posts an event on every server block change, and the gas script changes many blocks a tick); restoring a block in an unloaded chunk; Create contraptions; whether a client can join a server without the mod.
- The mixin log warns that `zbb.refmap.json` could not be read; common for NeoForge builds in Mojang names and no mixin failure followed, but no world was loaded to exercise the mob mixins.[^log]

[^jar]: Installed jar `ZombiesBreak&Build-neoforge-1.21.1-1.7.0.jar`: neoforge.mods.toml (author TiK, LGPL-3.0-only, NeoForge 21.1.80 or newer, no other dependency), zbb.mixins.json (nine mixins, none client-only), the class list (`ai/`, `blockstorage/`, `command/`, `config/`).
[^research]: `reference/research/2026-11-27-claim-raid-mods.md`, "Zombies Break & Build read in its jar (2026-11-27)": what the classes do, the table against the installed mods, and what was not checked.
[^modrinth]: Modrinth project summary for zombies-break-and-build, as stored in reference/mod-meta.json.
[^cfg]: `minecraft/config/zombies-break-build.toml`, as written by the first launch, with its own comments.
[^log]: `minecraft/logs/latest.log` of 2026-11-28 00:58: the mod in the mod list, 43 "Added missing config value" warnings and "Reloaded config", the refmap warning, the datapack load, then "Stopping!" with no world opened.
[^meta]: reference/mod-meta.json: dependencies, configs and registry counts (none).
