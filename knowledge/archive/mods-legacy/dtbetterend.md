---
type: Mod
title: Dynamic Trees - BetterEnd
description: Dynamic Trees compat for BetterEnd, with Dynamic Trees species for its trees and mushrooms.
resource: https://modrinth.com/mod/hsutGSf2
tags: [worldgen, adventure, technology]
mods: { dtbetterend: "2.4.0h2" }
integrates: [betterend, dynamictrees, dynamictreesplus]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/dtbetterend-1.21.1-2.4.0h2.jar
    title: Installed jar, META-INF/neoforge.mods.toml, tree data, data files and classes
  - id: modrinth
    resource: https://modrinth.com/mod/dynamictrees-betterend
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A compatibility addon between Dynamic Trees and BetterEnd.[^jar][^modrinth]
- Registers 23 items and 51 blocks.[^meta]
- Its `trees/dtbetterend/` data defines 11 tree families and 12 species, with soil, leaves and mushroom-cap properties and worldgen; its loot tables cover branches, leaves, caps and voluntary drops.[^jar]
- Overrides two BetterEnd block loot tables (mossy glowshroom hymenophore, tenanea outer leaves).[^jar]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [BetterEnd: New Dawn](/mods/betterend.md), [Dynamic Trees](/mods/dynamictrees.md).[^meta]
- **Optional / integrates with:** [Dynamic Trees Plus](/mods/dynamictreesplus.md); [BetterNether: New Dawn](/mods/betternether.md) is declared optional, but nothing in the jar references it.[^meta][^jar]

# Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.[^meta]

# Integration points

- [BetterEnd: New Dawn](/mods/betterend.md): an addon for it; its tree data names BetterEnd's trees and mushrooms, and it replaces two BetterEnd loot tables.[^jar]
- [Dynamic Trees](/mods/dynamictrees.md): an addon, with tree families, species and worldgen data for Dynamic Trees and tags under its namespace.[^meta][^jar]
- [Dynamic Trees Plus](/mods/dynamictreesplus.md): optional; its mushroom classes register Dynamic Trees Plus mushroom types.[^jar]

# Test pack

`test`: adds 23 items, 51 blocks, no recipe types.

# History

Disabled in commit 5eb630f (2026-10-09) together with BetterEnd, BetterNether and their libraries, with no reason recorded. Re-enabled by the author on 2026-10-29, together with BetterEnd.

# Open questions

- Whether its trees replace all of BetterEnd's in generation; not tested in game.

[^jar]: Installed jar `dtbetterend-1.21.1-2.2.0.jar`: mod metadata, `trees/dtbetterend/` data, `data/` loot tables and tags, and its classes.
[^modrinth]: Modrinth project summary for `dynamictrees-betterend`, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs, registry counts and data namespaces.
