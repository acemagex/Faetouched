---
type: Mod
title: "Farmer's Cutting: Regions Unexplored"
description: Adds Farmer's Delight cutting recipes for Regions Unexplored.
resource: https://modrinth.com/mod/lFKDc2ny
tags: [farming-food, adventure, game-mechanics, utility]
mods: { mr_farmers_cuttingregionsunexplored: "1.21.1-1.1b-neoforge" }
integrates: [farmersdelight, regions_unexplored]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/farmers-cutting-regions-unexplored-1.21.1-1.1b-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/farmers-cutting-regions-unexplored
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
---

# What it adds

- Adds Farmer's Delight cutting recipes for Regions Unexplored content.[^modrinth]
- Data only (namespace `fcru`), with no items or blocks. Its jar describes it as Farmer's Delight cutting recipes for Regions Unexplored.[^meta][^jar]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [Farmer's Delight](/mods/farmersdelight.md), [Regions Unexplored](/mods/regions_unexplored.md) (named in its description; no declared dependency).[^jar]

# Config

No config files.

# Integration points

- [Farmer's Delight](/mods/farmersdelight.md): all 195 of its recipes are `farmersdelight:cutting` recipes for the Cutting Board.[^meta]
- [Regions Unexplored](/mods/regions_unexplored.md): the recipes cut Regions Unexplored blocks and plants, such as flowers into dye.[^modrinth][^jar]

# Test pack

`test`: data-only: Cutting Board recipes for Regions Unexplored, a test-pack mod.

# Open questions

- latest.log: 2 of its recipes (`fcru` namespace) fail to parse (`RecipeManager`, "No key tag"): their ingredients, a dead steppe shrub and a small desert shrub, are "Unknown registry key" items, not registered by the installed Regions Unexplored. Those two cutting recipes are missing: still seen in latest.log of 2026-11-23, which logs both failing at each of its two reloads, and the item dump of 2026-11-21 has neither shrub item.[^latestlog]

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
