---
type: Mod
title: Particle Rain
description: Replaces vanilla weather rendering with particle effects.
resource: https://modrinth.com/mod/nrikgvxm
tags: [visuals-audio, decoration]
mods: { particlerain: "4.0.5" }
integrates: [iris]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:32:20Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/particlerain-4.0.5+1.21.1-neoforge.jar
    title: Installed jar, class compat/IrisCompat (read 2026-12-17)
  - id: modrinth
    resource: https://modrinth.com/mod/particle-rain
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: crash1
    resource: ../../../minecraft/crash-reports/crash-2026-01-10_00.16.56-client.txt
    title: Crash report crash-2026-01-10_00.16.56-client.txt (not in git)
  - id: crash2
    resource: ../../../minecraft/crash-reports/crash-2026-01-10_00.18.01-client.txt
    title: Crash report crash-2026-01-10_00.18.01-client.txt (not in git)
files: [../../../minecraft/config/particlerain.json, ../../../minecraft/config/particlerain/config.json]
---

# What it adds

- Replaces weather with prettier particle effects.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Config

- [particlerain.json](../../../minecraft/config/particlerain.json)
- [particlerain/config.json](../../../minecraft/config/particlerain/config.json)

`particlerain.json` was read on 2026-10-26 for its haze and mist settings only; `particlerain/config.json` was not read.

# Integration points

- [Iris](/mods/iris.md): its `compat/IrisCompat` class checks whether Iris is loaded and a shader pack is in use, so it can change its rendering under shaders.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: decoration).

# History

The author disabled it on 2026-10-26 while tracking down the ground fog that appeared after that day's update (see [Now](/now.md)). Its mist and haze effects were already off in `particlerain.json`.[^config] Whether it comes back depends on what the fog turns out to be.

Switched back on by the author in his mod revamp of 2026-12-17, which also updated it from 4.0.2 to 4.0.5.

# Open questions

- Test how the particle weather looks with and without shaders.
- Re-enable it once the fog is identified, or remove it? Answered 2026-12-17: the author re-enabled it in his mod revamp.
- While rendering the loading overlay, Particle Rain's config (`ConfigManager.config`) was null when its `SpriteLoaderMixin` ran; Sinytra Connector was loaded (two crash reports, about a minute apart). Both conditions are back: Particle Rain is enabled again since 2026-12-17 (now 4.0.5), and Sinytra Connector is in the mod list; whether 4.0.5 still crashes this way is untested.[^crash1][^crash2]

[^jar]: Installed jar `particlerain-4.0.5+1.21.1-neoforge.jar`, class `pigcart/particlerain/compat/IrisCompat`, read 2026-12-17: `irisLoaded` asks `VersionUtil.isModLoaded` for `iris`, and `shadersEnabled` then asks `IrisApi.isShaderPackInUse`.
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^config]: `minecraft/config/particlerain.json`: `rain_haze`, `snow_haze`, `dust_haze`, `mist` and `mist_after_rain` all have `"enabled": false` (read 2026-10-26).
[^crash1]: `minecraft/crash-reports/crash-2026-01-10_00.16.56-client.txt`, read 2026-11-03.
[^crash2]: `minecraft/crash-reports/crash-2026-01-10_00.18.01-client.txt`, read 2026-11-03.
