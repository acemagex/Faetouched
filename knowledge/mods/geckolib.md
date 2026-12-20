---
type: Mod
title: GeckoLib 4
description: Animation engine for 3D keyframe animations of entities, blocks, items and armor.
resource: https://modrinth.com/mod/8BmcQJ2H
tags: [library, game-mechanics, utility]
mods: { geckolib: "4.9.6" }
integrates: []
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:07Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/geckolib-neoforge-1.21.1-4.9.4.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/geckolib
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
---

# What it adds

- Animation engine with complex 3D keyframe-based animations, over 30 easings, concurrent animations, and sound, particle and event keyframes.[^jar]
- Used for entities, blocks, items and armor.[^modrinth]

# Role in the pack

The animated renderer for showpiece [Multiblocked2](/mods/mbd2.md) machines ([MBD2 machines](/apis/mbd2-machines.md) "Rendering"); their models are made in Blockbench with the GeckoLib Models & Animations plugin, and the rules for 4.9.3 (no bezier easing, `_glowmask` textures) are in the [Blockbench playbook](/playbooks/blockbench.md). Otherwise it supports the mods that need it: required by [Oh The Biomes We've Gone](/mods/biomeswevegone.md), [Creeper Overhaul](/archive/mods-legacy/creeperoverhaul.md), [Critters and Companions](/archive/mods-legacy/crittersandcompanions.md), [Enderman Overhaul](/archive/mods-legacy/endermanoverhaul.md), [Mowzie's Mobs](/archive/mods-legacy/mowziesmobs.md), [YUNG's Cave Biomes](/archive/mods-legacy/yungscavebiomes.md).[^meta]

# Dependencies

- **Required by:** [Oh The Biomes We've Gone](/mods/biomeswevegone.md), [Creeper Overhaul](/archive/mods-legacy/creeperoverhaul.md), [Critters and Companions](/archive/mods-legacy/crittersandcompanions.md), [Enderman Overhaul](/archive/mods-legacy/endermanoverhaul.md), [EntityJS](/mods/entityjs.md) (since B-073, 2026-11-26), [Mowzie's Mobs](/archive/mods-legacy/mowziesmobs.md), [YUNG's Cave Biomes](/archive/mods-legacy/yungscavebiomes.md).[^meta]

# Config

No config files found under `minecraft/config/` for this mod.

# Integration points

- None found.

# Test pack

`light`: required by [EntityJS](/mods/entityjs.md), which is in the light pack.

# Open questions

- Whether it needs any tuning in this pack is untested.
- latest.log: 3 "Unable to parse animation" lines (sit, supernova, attack_single), each failing on the expression 'easeinoutsine'; the log does not name the mod that owns the animations. Still possible.[^latestlog]

[^jar]: Installed jar geckolib-neoforge-1.21.1-4.9.3.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for geckolib, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
