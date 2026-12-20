---
type: Mod
title: Drippy Loading Screen
description: A FancyMenu addon that customizes the loading screen.
resource: https://modrinth.com/mod/v3CYg2V9
tags: [pack-tooling, utility]
mods: { drippyloadingscreen: "3.2.1" }
integrates: [fancymenu]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/drippyloadingscreen_neoforge_3.1.5_MC_1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/drippy-loading-screen
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/drippyloadingscreen/options.txt]
---

# What it adds

- An addon for FancyMenu that customizes the loading screen.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [FancyMenu](/mods/fancymenu.md), [Konkrete](/mods/konkrete.md).[^jar]

# Config

- [drippyloadingscreen/options.txt](../../../minecraft/config/drippyloadingscreen/options.txt)

# Integration points

- [FancyMenu](/mods/fancymenu.md): an addon for FancyMenu that customizes the loading screen, and requires it.[^modrinth][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: utility).

# Open questions

- Whether the pack uses a custom loading screen is not recorded.
- [Smooth Loading Screen](/mods/smoothloadingscreen.md) (installed 2026-11-28) draws on the loading and title screens too, with nothing in its jar naming this mod (it has some FancyMenu-aware code, not traced); how they look together is untested.

[^jar]: Installed jar `drippyloadingscreen_neoforge_3.1.5_MC_1.21.1.jar`, META-INF/neoforge.mods.toml (description, dependencies).
[^modrinth]: Modrinth project summary for `drippy-loading-screen`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
