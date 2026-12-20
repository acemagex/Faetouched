---
type: Mod
title: Create cobblestone
description: A kinetic block that generates cobblestone and other stone types, replacing laggy cobblestone generators.
resource: https://modrinth.com/mod/ihpnEd80
tags: [create-addon, technology, utility]
mods: { createcobblestone: "1.5.1+neoforge-1.21.1-160" }
integrates: [create]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-28T18:22:48Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/createcobblestone-1.5.1+neoforge-1.21.1-160.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/create-cobblestone
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/ihpnEd80
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/createcobblestone-common.toml]
---

# What it adds

- One mechanical generator block that generates cobblestone using stress units, so cobblestone generators stop eating frames.[^jar]
- Clicking the generator with a valid item sets its type. By default these are cobblestone, stone, basalt, limestone and scoria.[^page]
- Each generator type can be enabled or disabled in the config.[^page]
- One item and one block in total.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Create](/mods/create.md).[^meta]

# Config

- [createcobblestone-common.toml](../../../minecraft/config/createcobblestone-common.toml): generator toggles, according to the mod's page.

# Integration points

- [Create](/mods/create.md): an addon. The generator runs on Create stress units, and its block is in Create's `safe_nbt` block tag.[^jar][^meta]

# Test pack

`light`: a factory machine (the generator), data-driven rather than recipe-driven; see [recipe types](/apis/recipe-types.md).

# Open questions

- Its page mentions a separate deepslate generators datapack. Whether the pack uses it isn't recorded.

[^jar]: `neoforge.mods.toml` description and data files in the installed jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
