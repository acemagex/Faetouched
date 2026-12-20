---
type: Mod
title: Longwings
description: Ambient butterflies and moths in many species, with nets, jars, feeders and lures for keeping them.
resource: https://modrinth.com/mod/YXWD6pbz
tags: [mobs, adventure, decoration]
mods: { longwings: "0.9.5" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/Longwings-v0.9.5-1.21.1-NeoForge.jar
    title: Installed jar, META-INF/neoforge.mods.toml, lang, biome modifiers and tags
  - id: modrinth
    resource: https://modrinth.com/mod/longwings
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: survey
    resource: ../../reference/research/2026-10-29-fae-fantasy-mob-survey.md
    title: "Researcher report (2026-10-29): fae and general fantasy mob mods for 1.21.1 NeoForge, read from their jars"
  - id: dumps
    resource: ../../reference/dumps/
    title: Registry dumps (entity_type.txt, item.txt, block.txt)
  - id: latestlog
    resource: ../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
---

# What it adds

- Butterflies and moths, plus blocks and items for butterfly keeping.[^jar][^modrinth]
- Two entity types, `longwings:butterfly` and `longwings:moth`; the lang file names 61 butterfly species and 25 moth species (Monarch, Blue Morpho, Brimstone, Luna Moon Moth, Atlas Moth and more).[^jar][^dumps]
- Spawns from two NeoForge biome modifiers across overworld biomes: butterflies singly (weight 9), moths in groups of 1 to 3 (weight 8). A biome banlist tag keeps them out of oceans, rivers, beaches and mushroom fields.[^jar]
- Keeping gear: a catching net, glass jars, netting, butterfly feeders, sugar-water and honey-water bowls, fruit butterfly brews, drip-lures, eggs and a Butterfly & Moth Handbook. Registers 25 items and 21 blocks, and two recipe serializers of its own (`longwings:empty_bottle_custom`, `longwings:handbook_duplicate`).[^meta][^dumps][^jar]
- Its tags name blocks butterflies feed on, land on and puddle on, light sources moths seek, and crops that resist or are banned from pollination.[^jar]

# Role in the pack

Chosen by the author for atmosphere ([0011 Fae and fantasy mobs](/decisions/0011-fae-and-fantasy-mobs.md), 2026-10-29): ambient butterflies and moths for the fae realm, standing in for Whisperwoods' moths, which have no 1.21.1 build.[^survey] Its defaults are kept for now.

# Dependencies

- It requires no other pack mod, and no pack mod requires it.[^meta]

# Config

No config files: none in `minecraft/config/` or `defaultconfigs/` under its name or any other, and the jar has no config classes. Its spawns are changed through its biome modifiers and the `longwings_biome_banlist` biome tag, by datapack.[^meta][^jar]

# Integration points

- None found.

# Test pack

`test`: adds 25 items, 21 blocks, 2 entity types, no recipe types.

# Open questions

- What pollination does to crops (its tags name pollination-resistant and pollination-banned crops); not read.
- Not yet tested in game.
- latest.log: 2 "Invalid path in pack" lines (`net.minecraft.Util`) for a moth texture whose file name contains a space (hummingbird clearwing); the texture is ignored. Still seen in latest.log of 2026-11-23 (both lines, for `longwings:textures/entity/moth/hummingbird _clearwing.png`).[^latestlog]

[^jar]: Installed jar `Longwings-v0.9.5-1.21.1-NeoForge.jar`: mod metadata, `en_us.json`, `neoforge/biome_modifier/butterfly_spawns.json` and `moth_spawns.json`, and its block, item and biome tags.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs, recipe types used and registry counts.
[^survey]: `reference/research/2026-10-29-fae-fantasy-mob-survey.md`, section A (Longwings) and "Excluded or dead" (Whisperwoods).
[^dumps]: `reference/dumps/`: entity, item and block IDs, and `recipe_serializer.txt`.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
