---
title: Dynamic Trees - Terralith
summary: "Dynamic Trees compat for Terralith's biomes and trees."
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/dtterralithconfig.toml
---

# Dynamic Trees - Terralith

**Mod ID:** `dtterralith` `1.3.0` (`dtterralith-1.3.0.jar`)

## What it adds

- Tree families, 77 species and worldgen data (`world_gen/default.json`, `feature_cancellers.json`) that turn Terralith's trees into dynamic ones.
- Two fix packs that override Terralith files, each with a switch in its config: `replace_tree_features_fix` and `skylands_winter_fix`.

## Role in the pack

Added by the author on 2026-11-04 with [Terralith](terralith.md), so its forests match the pack's other [Dynamic Trees](dynamictrees.md) biomes.

## Dependencies

- **Requires:** [Terralith](terralith.md) 2.5.8 or later, [Dynamic Trees](dynamictrees.md) 1.6.0 or later. The pack's versions pass.
- **Optional / integrates with:** [Dynamic Trees Plus](../../../archive/mods-legacy/dynamictreesplus.md) 1.3.1-BETA01 or later.

## Config

- [dtterralithconfig.toml](../../../../minecraft/config/dtterralithconfig.toml), left in the folder since January 2026: both fixes on, the defaults.

## Integration points

- [Terralith](terralith.md): its fix packs hold copies of 5 biome files (`fractured_savanna`, `siberian_grove`, `siberian_taiga`, `skylands_summer`, `skylands_winter`). Their tree features are removed on purpose. `fractured_savanna`'s spawners also differ from 2.6.2's, so that copy is older than the installed Terralith; it makes no difference, because `terralith:fractured_savanna` is disabled ([0012](../../../decisions/0012-disabling-biomes.md)) and its slot is retargeted to `terralith:savanna_badlands` (`retarget_terralith_fractured_savanna.json`, 2026-11-20), so the copy's spawners never apply.
- [Dynamic Trees](dynamictrees.md): an addon, with its species, families and worldgen data.
- [Dynamic Trees Plus](../../../archive/mods-legacy/dynamictreesplus.md): optional.

## Test pack

`test`: adds Dynamic Trees content.

## Open questions

- Species load errors, like `dtbop`'s: check the log of the first launch.
- Registry counts wait for the next dump.

## Sources

- Installed jar `dtterralith-1.3.0.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/dtterralithconfig.toml`.
