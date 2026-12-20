---
type: Mod
title: Better Days
description: Lets you set the length of the day-night cycle and speeds up time while players sleep.
resource: https://modrinth.com/mod/tPLE214j
tags: [interface, game-mechanics, utility]
mods: { betterdays: "3.3.6.3" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/betterdays-1.21.1-3.3.6.3-NEOFORGE.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/betterdays
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-01-10_22.02.33-server.txt
    title: Crash report crash-2026-01-10_22.02.33-server.txt (not in git)
files: [../../../minecraft/config/betterdays-client.toml, ../../../minecraft/config/betterdays-common.toml]
---

# What it adds

- Customizes the length of the day-night cycle.[^modrinth]
- Changes the sleep mechanic by accelerating the speed of time instead of skipping it.[^modrinth]
- Runs on both client and server.[^modrinth]
- Bundles a nested jar, whitenoise 2.2.0, whose purpose the pack data does not describe.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Bundled in the jar (plain text):** whitenoise[^meta]

# Config

- [betterdays-client.toml](../../../minecraft/config/betterdays-client.toml) (client settings)
- [betterdays-common.toml](../../../minecraft/config/betterdays-common.toml) (settings shared by client and server)

Only the file names were checked, not their contents.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: game-mechanics, utility).

# Open questions

- Which day length and sleep speed the pack should use is not decided; the settings live in the two config files.
- Test whether the sleep acceleration works with the stock-demand day reset question in [stock demand](/systems/stock-demand.md).
- Server tick crash: `TimeService.monotonicInterpolator` was null in `TimeService.getTimeSpeed` (from `TimeServiceManager.onWorldTick`), BetterDays 3.3.6.2. Still possible: the installed 3.3.6.3 names no fix (its Modrinth changelog, read 2026-11-25, lists only a WhiteNoise update and a Fabric registry change), but no crash report since 2026-01-10 has it (reports through 2026-11-21).[^crash]

[^jar]: Installed jar `betterdays-1.21.1-3.3.6.3-NEOFORGE.jar`, its mod metadata and description.
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
[^crash]: `minecraft/crash-reports/crash-2026-01-10_22.02.33-server.txt`, read 2026-11-03.
