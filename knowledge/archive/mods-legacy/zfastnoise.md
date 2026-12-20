---
type: Mod
title: Fast Noise
description: A server-side worldgen optimization that speeds up vanilla noise generation; works beside C2ME and Lithium.
resource: https://modrinth.com/mod/OnlVIpq5
tags: [performance, optimization]
mods: { zfastnoise: "1.0.13+1.21.1+neoforge" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-17T19:15:36Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/zfastnoise-1.0.13+1.21.1+neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml and mixins, read 2026-11-17
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (Modrinth summary, categories, sides)
  - id: worldgen
    resource: /systems/worldgen.md
    title: Worldgen, its performance open questions
---

# What it adds

- "Makes improvements to noise gen": mixins into the noise chunk generator. Modrinth calls it a vanilla worldgen optimization, required on the server and unsupported on the client.[^jar][^meta]

# Role in the pack

A worldgen speed-up. [Worldgen](/systems/worldgen.md) still lists it as not installed and notes that the WorldWeaver maintainer reported NeoForge crashes with it; that note predates its install.[^worldgen]

# Dependencies

- **Optional:** [C2ME](/mods/c2me.md), [Lithium](/mods/lithium.md).[^jar]
- **Incompatible:** Moonrise and AntiXray, neither in the pack.[^jar]

# Config

Its mixin properties file lives in the main folder's `minecraft/config/`, not in git yet.

# Integration points

- None: C2ME and Lithium are declared optional, with no compat code found for them.[^jar]

# Test pack

`full`: adds no blocks, items, fluids or entities.

# Open questions

- Does the crash reported with WorldWeaver apply here? Check the first worldgen test's log.

[^jar]: Installed jar `zfastnoise-1.0.13+1.21.1+neoforge.jar`, read 2026-11-17.
[^meta]: `reference/mod-meta.json`: Modrinth summary, categories and sides.
[^worldgen]: [Worldgen](/systems/worldgen.md), "Open questions".
