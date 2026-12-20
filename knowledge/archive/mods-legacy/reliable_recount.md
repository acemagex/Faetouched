---
type: Mod
title: Reliable Recount
description: Shows item stack counts in the number style used by Create.
resource: https://modrinth.com/mod/KZ2nVYZL
tags: [interface, utility]
mods: { reliable_recount: "2.0.3" }
integrates: [cloth_config, emi]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T02:56:30Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/reliable_recount-neoforge-1.21.1-2.0.3.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/o123456789-backport
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/reliable_recount.json]
---

# What it adds

- Changes the item count numbers shown on stacks to those from the Create mod.[^modrinth]
- Client-side only.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Config

- [reliable_recount.json](../../../minecraft/config/reliable_recount.json)

Only the file names were checked, not their contents.

# Integration points

- [Cloth Config](/mods/cloth_config.md): `client/integration/ClothConfigIntegration` builds its config screen with Cloth Config.[^jar]
- [EMI](/mods/emi.md): its NeoForge mixin config applies `EmiRenderHelperMixin` to EMI's render helper.[^jar]
- It copies the look of Create's item counts with its own fonts; the jar has no Create code or data, so Create is not listed.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: utility).

# Open questions

- The Modrinth slug is o123456789-backport, so the project may be a backport of a mod with another name.
- Does its EMI mixin make EMI's item counts use its number style? Likely, not confirmed in game.

[^jar]: Installed jar `reliable_recount-neoforge-1.21.1-2.0.3.jar`: its mod metadata and description, mixin configs, classes and fonts.
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
