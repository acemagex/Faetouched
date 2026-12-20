---
type: Mod
title: Konkrete
description: Library for Keksuccino's mods.
resource: https://modrinth.com/mod/J81TRJWm
tags: [library]
mods: { konkrete: "1.9.9" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T01:23:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/konkrete_neoforge_1.9.9_MC_1.21.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/konkrete
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/konkrete/locals/de_de.local, ../../../minecraft/config/konkrete/locals/en_us.local, ../../../minecraft/config/konkrete/locals/pl_pl.local, ../../../minecraft/config/konkrete/locals/pt_br.local]
---

# What it adds

- Library for Keksuccino's mods.[^jar]
- Ships language files under its config folder.[^meta]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [Drippy Loading Screen](/mods/drippyloadingscreen.md), [FancyMenu](/mods/fancymenu.md).[^meta]

# Dependencies

- **Required by:** [Drippy Loading Screen](/mods/drippyloadingscreen.md), [FancyMenu](/mods/fancymenu.md).[^meta]

# Config

- [de_de.local](../../../minecraft/config/konkrete/locals/de_de.local)
- [en_us.local](../../../minecraft/config/konkrete/locals/en_us.local)
- [pl_pl.local](../../../minecraft/config/konkrete/locals/pl_pl.local)
- [pt_br.local](../../../minecraft/config/konkrete/locals/pt_br.local)

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library).

# Open questions

- Whether it needs any tuning in this pack is untested.

[^jar]: Installed jar konkrete_neoforge_1.9.9_MC_1.21.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for konkrete, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
