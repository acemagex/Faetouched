---
type: Mod
title: Reliable Remover
description: Completely removes items through simple JSON configuration.
resource: https://modrinth.com/mod/pLxsKvNt
tags: [pack-tooling]
mods: { reliable_remover: "3.10.1+1.21.1" }
integrates: [emi, emi_loot, jei, reliable_recipes, yet_another_config_lib_v3]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/reliable_remover-3.9.4+1.21.1-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/reliable-remover
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: cl
    resource: https://modrinth.com/mod/pLxsKvNt/changelog
    title: Reliable Remover 3.8.4 to 3.9.4 changelogs, read 2026-11-26
files: [../../../minecraft/config/reliable_remover.json, ../../../minecraft/config/reliable_remover/]
---

# What it adds

- A lightweight utility for completely removing items via simple JSON configuration.[^modrinth]
- Since 3.9.0 `remove_recipe` rules remove the recipes that make the item, and removing or restoring an item no longer refreshes EMI, JEI or RRV on its own; it needs Reliable Recipes 3.9.0 or newer. The pack has no active rules: `config/reliable_remover/` holds only `removal_example.json.disabled` (2026-11-26).[^cl]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Reliable Recipes](/mods/reliable_recipes.md).[^jar]
- **Optional / integrates with:** [YACL](/mods/yet_another_config_lib_v3.md).[^jar]
- Bundled in the jar (plain text, no concept): mixinconstraints.[^meta]

# Config

- [reliable_remover.json](../../../minecraft/config/reliable_remover.json)
- [reliable_remover/removal_example.json.disabled](../../../minecraft/config/reliable_remover/removal_example.json.disabled), a disabled example

# Integration points

- [EMI](/mods/emi.md): a `mixin/emi` package hooks EMI's registry, stack list, tags and screen manager, and `compat/EmiBlacklistHelper` uses EMI's stack API, so removed items are hidden from EMI.[^jar]
- [EMI Loot](/mods/emi_loot.md): `mixin/emi/LootTableParserMixin` targets EMI Loot's loot-table parser, applied only when EMI Loot is loaded.[^jar]
- [JEI](/mods/jei.md): a JEI plugin (`compat/ReliableRemoverJeiPlugin`) that works with JEI's ingredient and recipe managers.[^jar]
- [Reliable Recipes](/mods/reliable_recipes.md): built on it (hard dependency); it calls `ReliableRecipesAPI` and Reliable Recipes' config sync and toast overlay.[^jar]
- [YACL](/mods/yet_another_config_lib_v3.md): an optional dependency; `config/YaclConfigIntegration` builds its config screen with YACL.[^jar]
- Also has compat mixins for the mods `rrv`, `clutternomore` and `jeed`, none of which is in the pack.[^jar]

# Known issues

- EMI logs an `UnsupportedOperationException` on the client whose stack points at this mod's `EmiRegistryImplMixin` in `EmiRegistryImpl.addEmiStack` (still in latest.log of 2026-11-23: 4 times, tagged FATAL). It crashed nothing and was left unfixed: known and harmless. game-watch doesn't filter it.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (no Modrinth categories).

# Open questions

- Which items the pack removes with it, if any, is not recorded. Item Obliterator overlaps in purpose.

[^jar]: Installed jar `reliable_remover-3.8.3+1.21.1-neoforge.jar`: META-INF/neoforge.mods.toml (description, dependencies) and its compat classes and mixins.
[^modrinth]: Modrinth project summary for `reliable-remover`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
[^cl]: Reliable Remover 3.8.4 to 3.9.4 changelogs on Modrinth, read 2026-11-26; config entries as written by the first launch on the new version.
