---
type: Mod
title: "Create: Power Loader"
description: Andesite and brass chunk loaders that work on the ground, on trains and on contraptions.
resource: https://modrinth.com/mod/wPQ6GgFE
tags: [create-addon, game-mechanics, technology, utility]
mods: { create_power_loader: "2.0.5-mc1.21.1" }
integrates: [create]
testpack: test
status: stable
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-01T20:38:00Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/create_power_loader-2.0.5-mc1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/create-power-loader
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/wPQ6GgFE
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/create_power_loader-server.toml]
---

# What it adds

- Two chunk loader tiers: brass, with a configurable range from 1x1 to 5x5, and andesite, which loads a single chunk.[^page]
- They work on the ground, on trains and on contraptions, and can attach to train stations for lag-friendly loading.[^page]
- 4 blocks and 4 items.[^meta]
- A wiki and Ponder scenes exist.[^page]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Create](/mods/create.md).[^meta]
- **Bundled in the jar:** MixinExtras (`mixinextras`) and Sable Companion (`sablecompanion`).[^meta]

# Config

- [create_power_loader-server.toml](../../../minecraft/config/create_power_loader-server.toml): server settings, such as loading behaviour.

# Integration points

- [Create](/mods/create.md): an addon. The loaders work on Create trains and contraptions and attach to train stations, and are in Create's `contraption_controlled` item tag; one recipe is a Create mechanical crafting recipe.[^page][^jar][^meta]
- Also has compat for Sable, which is not in the pack.[^jar]
- **A chunk it holds gets random ticks with nobody near** (seen in game by the test world, 2026-12-01: with a turning andesite loader, wheat in its chunk reached a mean age of 6.0 of 7 in three minutes at `randomTickSpeed` 100 while a control patch stayed at 0, the loader's chunk being loaded in 180 of 180 one-second samples and no player near; the pack's gas kept moving there too). Recorded as check A7 in [the spike plan](/proposals/systems-suite-spike.md); gas sites that hold their chunks rest on it.
- **For scripts:** a ground loader's block entity says what it holds through `getForcedChunks()`. Its `isLoaderActive` follows only a loader attached to a train station, and read false for a ground loader turning at 64 RPM (the test world's first run, 2026-12-01; [the A7 test](../../../minecraft/kubejs/server_scripts/test_world/tests/a7_held_chunk_ticks.js)).

# Test pack

`test`: adds 4 items, 4 blocks, no recipe types.

# Open questions

- Chunk loading raises tick cost, which cuts against the pack's lag goals. Whether to restrict it is undecided.

[^jar]: `neoforge.mods.toml`, compat code and data files in the installed jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
