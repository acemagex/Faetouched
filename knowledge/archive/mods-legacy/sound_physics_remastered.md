---
type: Mod
title: Sound Physics Remastered
description: Adds realistic sound attenuation, reverberation and absorption through blocks.
resource: https://modrinth.com/mod/qyVF9oeo
tags: [visuals-audio, adventure, utility]
mods: { sound_physics_remastered: "1.21.1-1.5.5" }
integrates: [cloth_config]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/sound-physics-remastered-neoforge-1.21.1-1.5.2.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/sound-physics-remastered
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-01-08_18.00.07-client.txt
    title: Crash report crash-2026-01-08_18.00.07-client.txt (not in git)
files: [../../../minecraft/config/sound_physics_remastered/occlusion.properties, ../../../minecraft/config/sound_physics_remastered/reflectivity.properties, ../../../minecraft/config/sound_physics_remastered/sound_rates.properties, ../../../minecraft/config/sound_physics_remastered/soundphysics.properties]
---

# What it adds

- Provides realistic sound attenuation, reverberation and absorption through blocks.[^modrinth]
- Required on the client; optional on the server.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [cloth_config](/mods/cloth_config.md)[^meta]

# Config

- [sound_physics_remastered/occlusion.properties](../../../minecraft/config/sound_physics_remastered/occlusion.properties)
- [sound_physics_remastered/reflectivity.properties](../../../minecraft/config/sound_physics_remastered/reflectivity.properties)
- [sound_physics_remastered/sound_rates.properties](../../../minecraft/config/sound_physics_remastered/sound_rates.properties)
- [sound_physics_remastered/soundphysics.properties](../../../minecraft/config/sound_physics_remastered/soundphysics.properties)

Only the file names were checked, not their contents.

# Integration points

- [Cloth Config](/mods/cloth_config.md): an optional dependency; `integration/ClothConfigIntegration` builds its in-game config screen with Cloth Config.[^meta][^jar]
- Also has compat for Simple Voice Chat (voice chat audio gets the same sound physics), which is not in the pack.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: adventure, utility).

# Open questions

- A SoundPhysicsPerfected.json5 file also sits in minecraft/config; it was not matched to this mod.
- At bootstrap a mixin injection failed: `SoundEventMixin`'s constant modifier `allowance1` (0 of 1 succeeded). The report's mod list had Sound Physics Remastered 1.21.1-1.5.1 together with Sound Physics Perfected 1.13.1; whether that mod caused the failed injection is not confirmed. Not possible with the current mod list as far as known: Sound Physics Perfected is not in `reference/modlist.csv`, and 1.21.1-1.5.2 is installed.[^crash]

[^jar]: Installed jar `sound-physics-remastered-neoforge-1.21.1-1.5.2.jar`, its mod metadata and description, plus its integration code.
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
[^crash]: `minecraft/crash-reports/crash-2026-01-08_18.00.07-client.txt`, read 2026-11-03.
