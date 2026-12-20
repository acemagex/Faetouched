---
type: Mod
title: Create Deco
description: "Industrial decoration blocks in the style of Create: catwalks, supports, sheet metal, lamps and shipping containers."
resource: https://modrinth.com/mod/sMvUb4Rb
tags: [create-addon, decoration]
mods: { createdeco: "2.1.3" }
integrates: [create]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/createdeco-2.1.3.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/create-deco
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/sMvUb4Rb
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
---

# What it adds

- About 389 blocks and 402 items.[^meta]
- Block sets in six metal materials (andesite, zinc, iron, industrial iron, copper, brass): supports, wedges, train hulls, catwalks, railings, stairs, cage lamps, sheet metal, windows, bars, fences, doors and ladders.[^page]
- Decals, bricks in several colours, and shipping containers in all 16 dye colours that work like item vaults.[^page]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Create](/mods/create.md).[^meta]

# Config

No config files.

# Integration points

- [Create](/mods/create.md): an addon. Its block sets use Create's metals, ten of its recipes are Create pressing recipes, and some blocks are in Create's `fan_transparent` block tag.[^page][^meta][^jar]
- Also ships block tags for Sable, which is not in the pack.[^meta][^jar]

# Test pack

`test`: adds 402 items, 389 blocks, no recipe types.

# Open questions

- latest.log: 1 of its recipes fails to parse (RecipeManager "Parsing error loading recipe"): `createdeco:placard`, its white dye written as `{id: ...}`, still seen in latest.log of 2026-11-23; no pack script replaces it.[^latestlog]

[^jar]: `neoforge.mods.toml` and data files in the installed jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
