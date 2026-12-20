---
type: Mod
title: Create Bits 'n' Bobs
description: Decorative and mechanical additions for Create, from chain drives to dyeable pipes.
resource: https://modrinth.com/mod/T8bvmqVZ
tags: [create-addon, decoration, technology]
mods: { bits_n_bobs: "2.3.5" }
integrates: [create]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-03T19:13:37Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/bits_n_bobs-2.3.5.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/create-bits-n-bobs
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/T8bvmqVZ
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-10-07_01.43.55-fml.txt
    title: Crash report crash-2026-10-07_01.43.55-fml.txt (not in git)
files: [../../../minecraft/config/bits_n_bobs-common.toml, ../../../minecraft/config/bits_n_bobs-server.toml]
---

# What it adds

- About 148 blocks, 111 items and 2 entity types.[^meta]
- Behaviour tweaks to Create: cogwheel wood-type swapping, dyeable fluid pipes and tanks, and cogwheel chain drives.[^page]
- Kinetic blocks such as flanged cogwheels.[^page]
- Each feature can be switched off in the config, and some values can be rebalanced.[^page]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Azimuth](/mods/azimuth.md), [Create](/mods/create.md), [Struts](/mods/struts.md).[^meta]
- **Bundled in the jar:** Sable Companion (`sablecompanion`).[^meta]

# Config

- [bits_n_bobs-common.toml](../../../minecraft/config/bits_n_bobs-common.toml): shared settings, which by name should include the feature toggles.
- [bits_n_bobs-server.toml](../../../minecraft/config/bits_n_bobs-server.toml): server settings.

# Integration points

- [Create](/mods/create.md): an addon (Create is required). It ships recipes of Create's types (one `create:item_application` recipe for the chain pulley, three `create:splashing` recipes for weathered girders and brackets), tile-slab recycling recipes under the `create` namespace, and puts its blocks and items into Create's tags (brittle, safe NBT, fan-transparent, stone types and others).[^meta][^jar]
- Also has compat for ComputerCraft (a headlamp peripheral), Steam 'n' Rails (`railways`, a semaphore pole tag), Sable (block weight tags), and the cogwheel visuals of `createcasing`, `create_connected` and `createadditionallogistics`, which are not in the pack.[^meta][^jar]

# Test pack

`test`: adds 111 items, 148 blocks, 2 entity types, worldgen, no recipe types.

# Open questions

- Which features are switched off in the pack's config? Read the two config files before relying on any of them.
- Bits 'n' Bobs 2.3.5 required Azimuth 1.4.6 or later and Struts 1.0.0 or later, neither installed. Not possible with the current mod list: Azimuth 1.4.10 and Struts 1.3.1 are installed.[^crash]

[^jar]: `neoforge.mods.toml`, data files and compat code in the installed jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
[^crash]: `minecraft/crash-reports/crash-2026-10-07_01.43.55-fml.txt`, read 2026-11-03.
