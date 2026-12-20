---
type: Mod
title: "Create: Liquid Fuel"
description: Lets blaze burners take liquid fuel piped in through pumps and pipes.
resource: https://modrinth.com/mod/sH9tXU9f
tags: [create-addon, utility]
mods: { createliquidfuel: "3.0.0-1.21.1" }
integrates: [create]
testpack: light
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/createliquidfuel-3.0.0-1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/create-liquid-fuel
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/sH9tXU9f
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- One feature: fluid fuel can be input into blaze burners with pumps and pipes.[^jar]
- Which fluids count as fuel is set by a datapack API described on the mod's page.[^page]
- No items or blocks of its own appear in the registry dumps.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Create](/mods/create.md).[^meta]

# Config

No config files.

# Integration points

- [Create](/mods/create.md): an addon. Lets Create's blaze burners burn fluid fuel piped in; its default fuel data map covers lava.[^jar]
- Also has fuel entries for Create Crafts & Additions (seed oil, bioethanol) and Garnished (peanut oil), loaded only when those mods are present; neither is in the pack.[^jar]

# Test pack

`light`: blaze burner liquid fuel for factories, a data map; see [recipe types](/apis/recipe-types.md).

# Open questions

- The pack registers no burner fuel: no data map or script does (`minecraft/kubejs/data/` and `datapacks/` checked 2026-11-25), so only the mod's default lava entry applies. Open, as a design choice: which fluids to add; diesel and gasoline from [Create Diesel Generators](/mods/createdieselgenerators.md) are possible candidates.

[^jar]: `neoforge.mods.toml` description and data files in the installed jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
