---
type: Mod
title: Mending Rework
description: Server-side rework where anvil repairs cost no experience and Mending no longer repairs with experience.
resource: https://modrinth.com/mod/IEg0z2Uv
tags: [gear-magic, equipment, game-mechanics, utility]
integrates: [jei]
testpack: full
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/mendingrework-1.21.1-neo-0.4.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/mendingrework
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 0.4, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists.

# What it adds

- Repairing in anvils costs 0 experience and no longer raises later combine costs; anvils take damage half as often.[^jar]
- Mending no longer repairs items with experience, but mended items regain more durability when repaired and never damage an anvil when renaming or repairing.[^jar]
- Unbreaking on armour uses the same formula as on other items.[^jar]
- Repair materials change: netherite items use diamonds or netherite scrap, tridents diamonds, crossbows iron, bows and fishing rods string; items with no set material default to bottles o' enchanting.[^jar]
- Server-side only.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Config

No config files.

# Integration points

- [JEI](/mods/jei.md): a JEI plugin (`JEIMendingReworkPlugin`) hides the vanilla material-repair anvil recipes and adds its own anvil repair recipes, including the Mending repair.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: equipment, game-mechanics, utility).

# Open questions

- Overlaps with Easy Anvils, which also changes anvil costs, and with Mending + Infinity. Test them together.
- latest.log: 6 JEI timer lines (`PluginCallerTimerRunnable`): its JEI plugin was still registering recipes after several seconds. Still possible.[^latestlog]

[^jar]: Installed jar `mendingrework-1.21.1-neo-0.4.jar`: `META-INF/neoforge.mods.toml` and its compat code.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
