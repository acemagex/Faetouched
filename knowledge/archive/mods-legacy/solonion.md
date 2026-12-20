---
type: Mod
title: Spice of Life Onion
description: Rewards dietary variety with configurable benefits, tracked in a food book.
resource: https://modrinth.com/mod/eHGYGKJz
tags: [farming-food, food]
mods: { solonion: "1.5.7" }
integrates: [farmersdelight]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-28T18:22:48Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Spice of Life Onion_NEOFORGE_v1.5.7_mc1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/spice-of-life-onion
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/eHGYGKJz
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../../minecraft/config/solonion.json, ../../../minecraft/config/solonion-client.json]
---

# What it adds

- Gives the player benefits depending on how varied the foods they have eaten are; a fork in the Spice of Life line.[^page]
- A food book shows the diversity score, the foods counted and the benefits unlocked; a lunchbag and lunchbox pick the food that raises diversity most.[^page]
- Commands show or clear a player's diversity and resync the food list; configuration uses the `/cmdconfig` command.[^page]
- Adds 4 items.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [CreativeCore](/mods/creativecore.md).[^meta]

# Config

- [solonion.json](../../../minecraft/config/solonion.json) - Server-side settings.
- [solonion-client.json](../../../minecraft/config/solonion-client.json) - Client-side settings.

# Integration points

- [Farmer's Delight](/mods/farmersdelight.md): `common/event/SOLOnionEvent` checks whether Farmer's Delight is loaded.[^jar]
- Also has compat for Origins (data under `origins`) and First Aid, which are not in the pack.[^jar][^meta]

# Test pack

`test`: adds 4 items, no recipe types.

# Open questions

- None yet.

[^jar]: Installed jar contents (compat code, data and metadata).
[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
