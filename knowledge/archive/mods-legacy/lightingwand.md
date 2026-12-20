---
type: Mod
title: Lighting Wand
description: A wand that places invisible light sources.
resource: https://modrinth.com/mod/lak1V0eP
tags: [building, decoration, utility]
mods: { lightingwand: "9.0.3+neoforge" }
integrates: [jei]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-03T19:13:37Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/LightingWand-1.21.1-NeoForge-9.0.3.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/lighting-wand
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
files: [../../../minecraft/config/lightingwand-common.yaml]
---

# What it adds

- A wand that places invisible light sources; its Modrinth summary says it also supports Colored Lighting.[^jar][^modrinth]
- Registers 1 item, 2 blocks and an entity type.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Requires:** [Kiwi Library](/mods/kiwi.md).

# Config

- [minecraft/config/lightingwand-common.yaml](../../../minecraft/config/lightingwand-common.yaml): common settings

# Integration points

- [JEI](/mods/jei.md): a JEI plugin (`snownee/lightingwand/compat/JEICompat`) that shows the wand's repair recipe.[^meta][^jar]
- Also has compat for REI and for Shimmer (the "Colored Lighting" in its summary), which are not in the pack.[^jar][^modrinth]

# Test pack

`test`: adds 1 item, 2 blocks, 1 entity type, no recipe types.

# Open questions

- Not yet tested in game.
- Without Shimmer, the colored-lighting feature presumably does nothing; not checked.
- latest.log: Fabric Resource Conditions could not parse the condition on its repair recipe (unknown resource condition key). Still possible.[^latestlog]

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
