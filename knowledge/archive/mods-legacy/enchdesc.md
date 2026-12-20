---
type: Mod
title: EnchantmentDescriptions
description: Adds descriptions of enchantment effects to enchantment tooltips.
resource: https://modrinth.com/mod/UVtY3ZAC
tags: [recipe-info, magic, utility]
mods: { enchdesc: "21.1.11" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T00:44:54Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/enchdesc-neoforge-1.21.1-21.1.11.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/enchantment-descriptions
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/enchdesc.json]
---

# What it adds

- Adds descriptions of enchantment effects to their descriptions.[^jar]
- Provides a way to get enchantment descriptions from enchanted books.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Bookshelf](/mods/bookshelf.md), [Prickle](/mods/prickle.md).[^jar]

# Config

- [enchdesc.json](../../../minecraft/config/enchdesc.json)

# Integration points

- Its English language file also has descriptions for enchantments from eleven other mods, none of them in the pack (for example `dungeonsenchantments`, `improved_exp` and `shieldsplus`).[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: magic, utility).

# Open questions

- Not yet tested in game.
- Its language file has no descriptions for enchantments from the pack's own mods; whether those mods ship their own description keys is unchecked.[^jar]

[^jar]: Installed jar `enchdesc-neoforge-1.21.1-21.1.11.jar`, META-INF/neoforge.mods.toml (description, dependencies) and `assets/enchdesc/lang/en_us.json`.
[^modrinth]: Modrinth project summary for `enchantment-descriptions`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
