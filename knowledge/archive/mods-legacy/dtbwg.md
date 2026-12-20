---
type: Mod
title: Dynamic Trees - Oh The Biomes We've Gone
description: Dynamic Trees compat for Oh The Biomes We've Gone.
resource: https://modrinth.com/mod/z5yJOJnS
tags: [worldgen, decoration]
mods: { dtbwg: "1.1.0-BETA02" }
integrates: [biomeswevegone, dynamictrees, dynamictreesplus, ohthetreesyoullgrow]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T00:44:54Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/dtbwg-1.1.0-BETA02.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/dynamic-trees-bwg
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Compatibility mod between Dynamic Trees and Oh The Biomes We've Gone.[^jar][^modrinth]
- Registers 97 items and 239 blocks.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Oh The Biomes We've Gone](/mods/biomeswevegone.md), [Dynamic Trees Plus](/mods/dynamictreesplus.md)
- **Optional / integrates with:** [Dynamic Trees](/mods/dynamictrees.md)

# Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.

# Integration points

- [Oh The Biomes We've Gone](/mods/biomeswevegone.md): a compat mod between it and Dynamic Trees; its tree data references Oh The Biomes We've Gone content throughout.[^modrinth][^jar]
- [Dynamic Trees](/mods/dynamictrees.md): an addon (the dependency is declared optional), with tree families, species and worldgen data for Dynamic Trees and tags under its namespace.[^meta][^jar]
- [Dynamic Trees Plus](/mods/dynamictreesplus.md): required; its mushroom species and cactus worldgen use Dynamic Trees Plus mushroom and cactus types.[^jar]
- [Oh The Trees You'll Grow](/mods/ohthetreesyoullgrow.md): its registries use that mod's tree-from-structure feature configuration.[^jar]

# Test pack

`test`: adds 97 items, 239 blocks, no recipe types.

# Open questions

- It is a beta build (1.1.0-BETA02). Watch for worldgen or tree-growth bugs.

[^jar]: Installed jar `dtbwg-1.1.0-BETA02.jar`, META-INF/neoforge.mods.toml (description, dependencies), its tree data and classes.
[^modrinth]: Modrinth project summary for `dynamic-trees-bwg`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
