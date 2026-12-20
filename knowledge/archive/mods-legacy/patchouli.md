---
type: Mod
title: Patchouli
description: A data-driven in-game documentation book system for mods and modpacks.
resource: https://modrinth.com/mod/nU0bVIaL
tags: [pack-tooling, library, utility]
mods: { patchouli: "1.21.1-93-NEOFORGE" }
integrates: [jei]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-29T23:57:34Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Patchouli-1.21.1-93-NEOFORGE.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/patchouli
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/patchouli-client.toml]
---

# What it adds

- Accessible, data-driven, dependency-free documentation for mod and pack makers.[^modrinth]
- Registers one item.[^meta]

# Role in the pack

A library. [Cosmetic Armours](/mods/cosmeticarmoursmod.md) needs it. The pack also has a patchouli_books folder, but no concept records how it's used.

# Dependencies

- **Required by:** [Cosmetic Armours](/mods/cosmeticarmoursmod.md).[^meta]

# Config

- [patchouli-client.toml](../../../minecraft/config/patchouli-client.toml)

# Integration points

- [JEI](/mods/jei.md): a JEI plugin (`vazkii/patchouli/client/jei/PatchouliJeiPlugin`).[^jar]
- The other direction: [BetterEnd](/mods/betterend.md) ships a Patchouli guidebook it hands out when Patchouli is loaded, and [BetterNether](/mods/betternether.md), [Dynamic Trees](/mods/dynamictrees.md) and [Dynamic Trees Plus](/mods/dynamictreesplus.md) ship Patchouli books too (see their concepts).

# Test pack

`test`: adds 1 item, no recipe types.

# Open questions

- Whether the pack plans its own guidebook with it is not decided.

[^jar]: Installed jar `Patchouli-1.21.1-93-NEOFORGE.jar`: META-INF/neoforge.mods.toml (description, dependencies) and its compat classes.
[^modrinth]: Modrinth project summary for `patchouli`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
