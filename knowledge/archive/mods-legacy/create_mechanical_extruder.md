---
type: Mod
title: Create Mechanical Extruder
description: A kinetic extruder that produces blocks or items from adjacent blocks and fluids.
resource: https://modrinth.com/mod/hGAlcCDJ
tags: [create-addon, technology]
mods: { create_mechanical_extruder: "1.21.1-2.2.1-6.0.10" }
integrates: [create, jei, kubejs]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:58:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/create_mechanical_extruder-1.21.1-2.2.2-6.0.10.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/create-mechanical-extruder
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/hGAlcCDJ
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/create_mechanical_extruder-server.toml]
---

# What it adds

- A mechanical extruder block that gathers blocks or items from adjacent blocks and fluids; 2 blocks and 2 items in all.[^modrinth][^meta]
- An andesite extruder (kinetic, with filter-based output selection when recipes collide) and a brass extruder that can consume source blocks.[^page]
- Extruding recipes, with per-recipe requirements. The page says it contains only very basic recipes, meant for modpacks to extend.[^page]
- One recipe type of its own.[^meta]
- A dedicated wiki exists.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Create](/mods/create.md), [Mechanicals Lib](/mods/mechanicals.md).[^meta]

# Config

- [create_mechanical_extruder-server.toml](../../../minecraft/config/create_mechanical_extruder-server.toml): server settings.

# Integration points

- [Create](/mods/create.md): an addon; the extruders run on Create rotational power, and one of its recipes is a Create mechanical crafting recipe.[^page][^meta]
- [Just Enough Items (JEI)](/mods/jei.md): a JEI plugin with an animated Extruding category.[^jar]
- [KubeJS](/mods/kubejs.md): a KubeJS plugin with a recipe schema for extruding recipes.[^jar]

# Test pack

`light`: registers the extruding recipe type (Mechanical Extruder) and a KubeJS plugin.

# Open questions

- The installed jar is named 2.2.2 but `modlist.csv` records 2.2.1 as its version, so the pin follows the list. Check which is right.

[^jar]: `neoforge.mods.toml` and compat code in the installed jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
