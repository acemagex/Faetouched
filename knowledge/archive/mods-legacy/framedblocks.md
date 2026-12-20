---
type: Mod
title: FramedBlocks
description: Adds blocks in many shapes that can be made to look like almost any other block.
resource: https://modrinth.com/mod/wbgfS34j
tags: [building, decoration]
mods: { framedblocks: "10.6.3" }
integrates: [amendments, athena, create, emi, jade, jei, searchables]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-18T13:18:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/FramedBlocks-10.6.3.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/framedblocks
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/wbgfS34j
    title: Modrinth project page text (body field)
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/framedblocks-client.toml, ../../../minecraft/config/framedblocks-server.toml]
---

# What it adds

- Adds blocks of various shapes that can be made to look like almost any other block.[^page]
- Shapes include slopes, corners, slabs, stairs, walls, doors, trapdoors, ladders and torches.[^page]
- Registers 236 blocks and 214 items.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Optional / integrates with:** [amendments](/mods/amendments.md), [athena](/mods/athena.md), [create](/mods/create.md), [emi](/mods/emi.md), [jei](/mods/jei.md), [searchables](/mods/searchables.md).

# Config

- [minecraft/config/framedblocks-client.toml](../../../minecraft/config/framedblocks-client.toml): client settings
- [minecraft/config/framedblocks-server.toml](../../../minecraft/config/framedblocks-server.toml): server settings

# Integration points

- [Amendments](/mods/amendments.md): built-in compat code (`compat/amendments/AmendmentsCompat`).[^meta][^jar]
- [Athena](/mods/athena.md): built-in compat code (`compat/athena/AthenaCompat`) for Athena's connected textures.[^meta][^jar]
- [Chipped](/mods/chipped.md): its `frameable` block tag includes `#chipped:glass`, so Chipped glass can camouflage framed blocks.[^jar]
- [Create](/mods/create.md): built-in compat for Create's contraption movement checks, safe NBT writing and item requirements for framed blocks.[^meta][^jar]
- [EMI](/mods/emi.md): an EMI plugin with a Framing Saw recipe category.[^meta][^jar]
- [Jade](/mods/jade.md): a Jade plugin with tooltip providers for framed blocks and the framed item frame.[^meta][^jar]
- [JEI](/mods/jei.md): a JEI plugin with a Framing Saw recipe category and transfer handlers.[^meta][^jar]
- [Searchables](/mods/searchables.md): built-in compat code (`compat/searchables/SearchablesCompat`).[^meta][^jar]
- Also has compat for Additional Placements, Applied Energistics 2, Atlas Viewer, Building Gadgets, Diagonal Blocks, Diagonal Windows, REI and Mekanism (its configurator in the `complex_wrench` item tag), which are not in the pack.[^meta][^jar]

# Test pack

`light`: registers the `framedblocks:frame` recipe type (Framing Saw).

# Open questions

- Not yet tested in game.

[^jar]: Installed jar `FramedBlocks-10.6.3.jar`: mod metadata, its data files and the compat classes under `compat/`.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^page]: Modrinth project page text, summarised.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
