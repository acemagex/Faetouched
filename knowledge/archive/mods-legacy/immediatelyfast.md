---
type: Mod
title: ImmediatelyFast
description: Speeds up and optimises immediate-mode rendering in Minecraft.
resource: https://modrinth.com/mod/5ZwdcRci
tags: [performance, optimization]
mods: { immediatelyfast: "1.6.15+1.21.1" }
integrates: [appleskin, iris, journeymap]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-28T18:22:48Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/ImmediatelyFast-NeoForge-1.6.15+1.21.1.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/immediatelyfast
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/immediatelyfast.json]
---

# What it adds

- Speeds up and optimises immediate-mode rendering.[^jar][^modrinth]
- Client-side only: Modrinth marks the client as required and the server as unsupported.[^modrinth]
- Its jar has compatibility code named after AppleSkin, Iris and Journeymap.[^meta]
- Bundles a small Reflect library jar.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [AppleSkin](/mods/appleskin.md), [Iris](/mods/iris.md), [Journeymap](/mods/journeymap.md) (the jar has compat folders named after them).[^meta]

# Config

- [immediatelyfast.json](../../../minecraft/config/immediatelyfast.json) - ImmediatelyFast's settings.

# Integration points

- [AppleSkin](/mods/appleskin.md): a HUD-batching mixin into AppleSkin's HUD overlay handler, so its hunger overlay is drawn in ImmediatelyFast's batched HUD pass.[^meta][^jar]
- [Iris](/mods/iris.md): compat code and a mixin into Iris's shadow renderer, so ImmediatelyFast's rendering changes work with shaders on.[^meta][^jar]
- [Journeymap](/mods/journeymap.md): a HUD-batching mixin into Journeymap's minimap.[^meta][^jar]
- Also has compat mixins for REI, FTB Chunks and Xaero's Minimap, which are not in the pack.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: optimization).

# Open questions

- What each compat mixin changes in detail has not been read; only the class names are known.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for immediatelyfast, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
