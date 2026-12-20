---
type: Mod
title: Quest Giver
description: A data-driven quest system for mods and modpacks, made as Feywild's library (removed 2026-10-29).
resource: https://modrinth.com/mod/C3F7F9TB
tags: [library, adventure, game-mechanics]
integrates: []
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-30T00:08:45Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/quest_giver-1.21.1-1.5.3.jar
    title: Installed jar, META-INF/neoforge.mods.toml and data files
  - id: modrinth
    resource: https://modrinth.com/mod/quest-giver
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: b018
    resource: ../../../reference/research/2026-10-28-fae-mobs-rowan.md
    title: "Researcher report for B-018 (2026-10-28): fae mob mods, Feywild and what it brings"
  - id: dumps
    resource: ../../../reference/dumps/
    title: Registry dumps (entity_type.txt, item.txt)
---

# What it adds

- A data-driven quest system for modders and modpack makers; the jar's own description is just "Quest Giver Mod."[^modrinth][^jar]
- By SaphieNyako, under MIT.[^jar]
- Registers one entity type, `quest_giver:quest_villager`, and one item, `quest_giver:quest_scroll`.[^meta][^dumps]
- Its data holds example quest lines (`example_quest`, `villager_quest`, `wolf_quest`) with quest-line names, links and special task actions.[^jar]
- Feywild requires it.[^b018]

# Role in the pack

None. It was installed with the 2026-10-29 mod changes and removed the same day. It is Feywild's library, but the author rejected Feywild ([0011 Fae and fantasy mobs](/decisions/0011-fae-and-fantasy-mobs.md)), and no installed mod requires it (its `required_by` is empty).[^meta] Pack quests are planned in FTB Quests ([contracts](/systems/contracts.md)), not here.

# Dependencies

- It requires no other pack mod, and no pack mod requires it.[^meta]

# Config

No config files in `minecraft/config/` or `defaultconfigs/`, under its name or another.[^meta]

# Integration points

- None found.

# Test pack

`test`: adds 1 item, 1 entity type, no recipe types.

# Removed

Removed from the instance on 2026-10-29 by the author, after the concept found it orphaned: Feywild, which it serves, is not in the pack, and no pack mod requires it. The jar and its `.index` entry are gone, so the `jar` source in the frontmatter no longer exists.

# Why it's disabled

Nothing in the pack used it ([0011 Fae and fantasy mobs](/decisions/0011-fae-and-fantasy-mobs.md) rejects Feywild).

# Open questions

- None while it stays out of the pack.

[^jar]: Installed jar `quest_giver-1.21.1-1.5.3.jar`: mod metadata (author, licence, description) and `data/quest_giver/` files.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, `required_by`, configs and registry counts.
[^b018]: `reference/research/2026-10-28-fae-mobs-rowan.md`, section 1 (Feywild's clutter: it requires Patchouli and Quest Giver).
[^dumps]: `reference/dumps/`: entity and item IDs.
