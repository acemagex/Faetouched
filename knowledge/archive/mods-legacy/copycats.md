---
type: Mod
title: "Create: Copycats+"
description: Copycat blocks that take on the look of any block placed into them.
resource: https://modrinth.com/mod/UT2M39wf
tags: [create-addon, decoration, utility]
mods: { copycats: "3.0.11+mc.1.21.1-neoforge" }
integrates: [athena, create, emi, jei]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/copycats-3.0.11+mc.1.21.1-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/copycats
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/UT2M39wf
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/copycats-client.toml, ../../../minecraft/config/copycats-common.toml, ../../../minecraft/config/copycats-server.toml]
---

# What it adds

- Many copycat shapes in one mod: blocks, slabs, panes, byte panels, corner slices, sliding and folding doors and more. About 46 blocks and 45 items.[^page][^meta]
- Connected textures between copycats that share a matching block face.[^page]
- A feature toggle that switches each copycat on or off.[^page]
- A wiki exists at the project's GitHub.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Create](/mods/create.md).[^meta]

# Config

- [copycats-client.toml](../../../minecraft/config/copycats-client.toml): client settings.
- [copycats-common.toml](../../../minecraft/config/copycats-common.toml): shared settings, likely including the feature toggles.
- [copycats-server.toml](../../../minecraft/config/copycats-server.toml): server settings.

# Integration points

- [Athena](/mods/athena.md): compat classes (`compat/AthenaCompat`, `compat/neoforge/AthenaCompatImpl`) for Athena's connected textures; Athena is not required.[^jar]
- [Create](/mods/create.md): an addon (Create is required). It puts its blocks and items into Create's tags (fan-transparent, movable empty collider, and contraption-controlled for its doors).[^meta][^jar]
- [EMI](/mods/emi.md): a built-in EMI plugin (`CopycatsEMI`).[^meta][^jar]
- [JEI](/mods/jei.md): a built-in JEI plugin (`CopycatsJEI`).[^meta][^jar]
- Also has compat for Diagonal Fences and Diagonal Walls (tags), Quark (a door tag), Double Slabs, Rubidium, Radium and vertical-slab mods (mixins), which are not in the pack.[^meta][^jar]

# Test pack

`test`: adds 45 items, 46 blocks, no recipe types.

# Open questions

None recorded.

[^jar]: `neoforge.mods.toml`, data files and compat code in the installed jar.
[^modrinth]: Modrinth summary and wiki link stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
