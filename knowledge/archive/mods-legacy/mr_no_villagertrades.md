---
type: Mod
title: No Villager Trades
description: Removes all villager trades.
resource: https://modrinth.com/mod/wBeSwNXu
tags: [mobs, game-mechanics]
mods: { mr_no_villagertrades: "4" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T02:42:10Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/no-villager-trades-4.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/no-villager-trades
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/wBeSwNXu
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Removes all villager trades.[^modrinth][^page]
- It is data only, with no items or blocks.[^meta]
- Its jar describes it the same way ("removes all Villager Trades").[^jar]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

None.

# Config

No config files.

# Integration points

- None found. Its data under the `sinyo.nvt` namespace is the jar's own datapack, not another mod.[^meta][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: game-mechanics, mobs).

# Open questions

- Is it here to keep villagers from competing with the pack's own economy? [Numismatics](/mods/numismatics.md) coins are meant to come from [stock demands](/systems/stock-demand.md), but no document links the two.
- Why it was installed and whether the pack's own trades replace villager trades. Not recorded.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, which repeats the summary.
[^meta]: `reference/mod-meta.json` entry for this jar.
