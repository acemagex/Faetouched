---
type: Mod
title: "Create: Gas canisters"
description: Portable fluid canisters in three sizes that fill from and empty into tanks, plus two fuel-burning jetpacks, as an addon for Create Diesel Generators.
resource: https://modrinth.com/mod/create-gas-canisters
tags: [create-addon, equipment]
mods: { oilcanister: "1.0.0" }
integrates: [create, createdieselgenerators]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-18T02:33:48Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/oilcanister-2.0.0.jar
    title: Installed jar (file 2.0.0, mod version 1.0.0), metadata, data files and classes read with tools/jar.js, 2026-11-18
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (licence, Modrinth project)
---

# What it adds

- **Oil canisters** in three sizes (small, medium, large), registered as blocks and items, filled from and emptied into fluid tanks by right-clicking.[^jar]
- **Gas canisters** in three sizes, items holding a fluid in a data component.[^jar]
- **A jetpack and a diesel jetpack**, crafted by the recipe type `oilcanister:jetpack_crafting`, which takes a canister holding a required fluid; with a HUD overlay, flight modes and a key binding.[^jar]
- Fluid tags of usable fuels: crude oil, and diesel and gasoline (refined), all [Create Diesel Generators](/mods/createdieselgenerators.md) fluids.[^jar]

Item IDs are in the jar's files only until the next dump: the oil canisters and the jetpack recipes use the `oil_canister` names, the gas canisters `gas_canister`, all in the `oilcanister` namespace.

# Role in the pack

Installed by the author on 2026-11-18, around the time the gases work began (B-034: gases as world blocks), where the gas session had named it as an option. Its role isn't settled: a way to carry fuel and gases by hand, and a second jetpack beside [Create Jetpack](/mods/create_jetpack.md).

# Dependencies

- **Requires:** only NeoForge and Minecraft in its metadata, though its recipes and fuel tags use [Create](/mods/create.md) and [Create Diesel Generators](/mods/createdieselgenerators.md) items and fluids.[^jar]
- License: MIT.[^meta]

# Config

No config files.

# Integration points

- [Create](/mods/create.md): the small canister's recipe uses Create's andesite alloy.[^jar]
- [Create Diesel Generators](/mods/createdieselgenerators.md): its fuel tags list that mod's crude oil, diesel and gasoline.[^jar]

# Test pack

`test`: adds items and blocks.

# Open questions

- The jar holds two code packages, an older oil-canister one (the mod's entry class) and a newer gas-canister and jetpack one that it registers; check in game that both kinds of canister appear and work.
- Its `data/minecraft/tags/blocks/` folder uses the pre-1.21 name, so the mineable tag is probably ignored and the canister blocks may break slowly or drop nothing with a pickaxe.
- Does it overlap [Create Jetpack](/mods/create_jetpack.md) enough to keep only one jetpack?
- Registry counts wait for the next dump (no world loaded since it was installed).

[^jar]: The installed jar, read 2026-11-18: `META-INF/neoforge.mods.toml`, `data/oilcanister/` recipes and tags, `com/example/oilcanister/` and `com/cdgcanisters/` classes.
[^meta]: `reference/mod-meta.json`.
