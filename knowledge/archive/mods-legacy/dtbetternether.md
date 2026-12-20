---
type: Mod
title: Dynamic Trees - BetterNether
description: Dynamic Trees compat for BetterNether, with Dynamic Trees species for its trees and mushrooms.
resource: https://modrinth.com/mod/STvBgZH8
tags: [worldgen, adventure, technology]
mods: { dtbetternether: "2.4.0h2" }
integrates: [betternether, dynamictrees, dynamictreesplus]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/dtbetternether-1.21.1-2.4.0h2.jar
    title: Installed jar, META-INF/neoforge.mods.toml, tree data, data files and classes
  - id: modrinth
    resource: https://modrinth.com/mod/dynamictrees-betternether
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Compatibility between Dynamic Trees and BetterNether.[^jar][^modrinth]
- Registers 25 items and 56 blocks (registry dumps, 2026-11-26).[^meta]
- Its `trees/dtbetternether/` data defines 12 tree families and 13 species (Gloomwood's family and species arrived between 2.2.0 and 2.4.0h2, with `dtbetternether:gloomwood_branch`, `gloomwood_seed`, `gloomwood_leaves`, `gloomwood_root`, `gloomwood_sapling` and `stripped_gloomwood_branch`; its releases carry no changelog), with soil, leaves and mushroom-cap properties and worldgen, plus soil properties under Dynamic Trees' own namespace; its loot tables cover branches, leaves and voluntary drops.[^jar]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [BetterNether: New Dawn](/mods/betternether.md), [Dynamic Trees](/mods/dynamictrees.md).[^meta]
- **Optional / integrates with:** [Dynamic Trees Plus](/mods/dynamictreesplus.md).[^meta]

# Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.[^meta]

# Integration points

- [BetterNether: New Dawn](/mods/betternether.md): an addon for it; its classes and tree data reference BetterNether content throughout.[^jar]
- [Dynamic Trees](/mods/dynamictrees.md): an addon, with tree families, species and worldgen data for Dynamic Trees and tags under its namespace.[^meta][^jar]
- [Dynamic Trees Plus](/mods/dynamictreesplus.md): optional; its mushroom classes register Dynamic Trees Plus mushroom types.[^jar]

# Test pack

`test`: adds 25 items, 56 blocks, no recipe types.

# History

Disabled in commit 5eb630f (2026-10-09) together with BetterEnd, BetterNether and their libraries, with no reason recorded. Re-enabled by the author on 2026-10-29, together with BetterNether.

# Open questions

- Whether its trees replace all of BetterNether's in generation; not tested in game.

[^jar]: Installed jar `dtbetternether-1.21.1-2.2.0.jar`: mod metadata, `trees/` data, `data/` loot tables and tags, and its classes.
[^modrinth]: Modrinth project summary for `dynamictrees-betternether`, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs, registry counts and data namespaces.
