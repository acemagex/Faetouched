---
type: Mod
title: Extended Wrenches
description: Customise the Create wrench by swapping its head, handle, cogwheel and axis and dyeing its grip.
resource: https://modrinth.com/mod/WNRCHiE5
tags: [create-addon, cursed, equipment]
mods: { extendedwrenches: "2.0.2" }
integrates: [create, jei]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-18T13:18:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/create-extended-wrenches-1.21.1-2.0.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/extended-wrenches
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/WNRCHiE5
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Four swappable wrench parts (head, handle, cogwheel, axis) and a dyeable grip.[^page]
- Custom materials can be defined in data files, with a smithing-style recipe to apply them.[^page]
- 6 items.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Create](/mods/create.md).[^meta]
- **Optional / integrates with:** [Every Compat](/mods/everycomp.md).[^meta]

# Config

No config files.

# Integration points

- [Create](/mods/create.md): a Create addon that reworks the Create wrench, and ships a recipe of Create's `create:sequenced_assembly` type.[^meta]
- [Every Compat](/mods/everycomp.md): a compat class (`compat/WoodGood`) registers an Every Compat module that makes wrench parts for other mods' wood types.[^jar]
- [JEI](/mods/jei.md): a JEI plugin with a category for the wrench smithing recipes.[^meta][^jar]

# Test pack

`test`: adds 6 items, no recipe types.

# Open questions

None recorded.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
