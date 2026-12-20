---
type: Mod
title: What Are They Up To (Watut)
description: Shows other players typing, idle or in a GUI, with in-game visuals.
resource: https://modrinth.com/mod/AtB5mHky
tags: [interface, social, utility]
mods: { watut: "1.21.0-1.2.7" }
integrates: [farmersdelight, iris]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:32:01Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/watut-neoforge-1.21.0-1.2.7.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/what-are-they-up-to
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-01-08_17.30.57-client.txt
    title: Crash report crash-2026-01-08_17.30.57-client.txt (not in git)
files: [../../../minecraft/config/watut-client.toml, ../../../minecraft/config/watut-common.toml, ../../../minecraft/config/watut-item-arm-adjustments.json, ../../../minecraft/config/watut-server.toml]
---

# What it adds

- Lets you see whether players are typing, in a GUI or idle.[^modrinth]
- Shows the state with in-game visuals.[^modrinth]
- Runs on both client and server.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [coroutil](/mods/coroutil.md)[^meta]

# Config

- [watut-client.toml](../../../minecraft/config/watut-client.toml) (client settings)
- [watut-common.toml](../../../minecraft/config/watut-common.toml) (settings shared by client and server)
- [watut-item-arm-adjustments.json](../../../minecraft/config/watut-item-arm-adjustments.json)
- [watut-server.toml](../../../minecraft/config/watut-server.toml) (server settings)

Only the file names were checked, not their contents.

# Integration points

- [Artifacts](/mods/artifacts.md): its item-arm config (`assets/watut/config/watut-item-arm-adjustments.json`) has a held-item rule for Artifacts' umbrella (`artifacts:umbrella`).[^jar]
- [Iris](/mods/iris.md): `client/screen/RenderHelper` reaches Iris (`net.irisshaders.iris.Iris`, `IrisConfig`) by reflection to adjust its rendering under shaders.[^jar]
- [Farmer's Delight](/mods/farmersdelight.md): a GUI config inside the jar (`config/watut/gui/farmersdelight.json`) sets how Farmer's Delight's cooking pot screen is shown when a player has it open.[^jar]
- Also has rendering compat for Xaero's World Map screen (`client/screen/RenderHelper`), GUI configs for Ender IO, and held-item arm rules for TaCZ and for Not Enough Animations, which are not in the pack.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: social, utility).

# Open questions

- Mostly useful for multiplayer; whether the pack targets multiplayer is not decided.
- While rendering the loading overlay, `com.corosus.watut.ShaderInstanceBlur` failed to load the vanilla particle core shader ("Invalid shaders/core/particle.json: File not found"). Not seen again: no crash report or log after 2026-01-08 has the shader error, across 85 launch logs from 2026-10-06 to 2026-11-23 with the same Watut 1.2.7 loading (searched 2026-11-25; the logs are git-ignored). The cause is still unknown (which mod or resource pack hid that shader), so keep it as a watch item.[^crash]

[^jar]: Installed jar `watut-neoforge-1.21.0-1.2.7.jar`: its mod metadata, description, classes, bundled GUI configs (`config/watut/gui/`) and item-arm config (`assets/watut/config/`).
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
[^crash]: `minecraft/crash-reports/crash-2026-01-08_17.30.57-client.txt`, read 2026-11-03.
