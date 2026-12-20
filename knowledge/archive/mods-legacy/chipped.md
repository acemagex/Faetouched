---
type: Mod
title: Chipped
description: Adds thousands of decorative block variants, made at themed crafting tables (disabled 2026-11-18: launch time and EMI clutter).
resource: https://modrinth.com/mod/BAscRYKm
tags: [building, decoration]
integrates: [jei]
testpack: light
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/chipped-neoforge-1.21.1-4.0.2.jar.disabled
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/chipped
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/BAscRYKm
    title: Modrinth project page text (body field)
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 4.0.2, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

- Expands the variety of building blocks; every block gets variant friends.[^page]
- The page says it offers over 11,000 blocks, made at seven tables that turn vanilla blocks into chipped variants, with connected textures from Athena.[^page]
- Registers about 6,980 blocks and 6,970 items.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Requires:** [athena](/mods/athena.md), [resourcefullib](/mods/resourcefullib.md).

**Required by:** [recipesforcreate](/mods/recipesforcreate.md).

**Optional / integrates with:** [jei](/mods/jei.md).

# Config

No config files.

# Integration points

- [JEI](/mods/jei.md): a built-in JEI plugin (`ChippedJeiPlugin`, in a compat folder); JEI is an optional dependency.[^meta][^jar]
- Also has compat for REI, which is not in the pack.[^jar]
- For Every Compat's Chipped module and the tag warnings it logs, see [Every Compat](/mods/everycomp.md).

# Test pack

`light`: registers the `chipped:workbench` recipe type (the Chipped workbenches).

# Why it's disabled

The author disabled it on 2026-11-18, with Every Compat and Stone Zone, for launch time and EMI clutter: see [Every Compat](/mods/everycomp.md), Why it's disabled. Its `chipped:workbench` recipe type leaves the pack with it.

# Open questions

- Not yet tested in game.

[^jar]: Installed jar `chipped-neoforge-1.21.1-4.0.2.jar`, mod metadata and compat code.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^page]: Modrinth project page text, summarised.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
