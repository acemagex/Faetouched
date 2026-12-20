---
type: Mod
title: Dynamic FPS
description: Lowers the frame rate and volume while the game is in the background or idle, to save resources.
resource: https://modrinth.com/mod/LQ3K71Q1
tags: [performance, client]
mods: { dynamic_fps: "3.11.4" }
integrates: [cloth_config]
testpack: full
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:42:30Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/dynamic-fps-3.11.4+minecraft-1.21.0-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml, its mixin configs and compat classes (string constants), read 2026-12-17
  - id: index
    resource: ../../../minecraft/mods/.index/dynamic-fps.pw.toml
    title: Prism's index file for the mod (Modrinth project ID)
---

# What it adds

- By juliand665 and LostLuma, MIT; the jar describes it as reducing resource usage while Minecraft is in the background or idle. Client side only.[^jar]
- Client mixins on the window, game renderer, GUI, loading overlay, options, sound engine and toasts; no blocks, items or entities.[^jar]
- Its settings, from the config screen's keys: a frame rate target, volume and graphics state per window state, an idle time and condition, volume fade speeds, toasts, a garbage-collector run, an uncapped menu frame rate, and a battery tracker with notifications (it bundles a `battery-2.0.0` library for that).[^jar]

# Role in the pack

Added by the author in his mod revamp of 2026-12-17; no pack-specific role recorded.

# Dependencies

- **Requires:** nothing beyond Minecraft (1.21.0 to 1.21.1).[^jar]

# Config

Written by the first launch on 2026-12-17, in the main folder's `minecraft/config/` (not in git when this page was written): `dynamic_fps.json`, holding `{}`, so every setting is at its default.[^cfg]

# Integration points

- [Cloth Config](/mods/cloth_config.md): a `compat/ClothConfig` class builds its config screen.[^jar]
- Its NeoForge compat class also names RRLS and Optimized Overlay, neither in the pack.[^jar]

# Test pack

`full`: client only, with no blocks, items, fluids, entities or worldgen.

# Open questions

- Whether lowering the volume and frame rate while the window is unfocused gets in the way of in-game checks run beside another window is untested.

[^jar]: Installed jar `dynamic-fps-3.11.4+minecraft-1.21.0-neoforge.jar`: neoforge.mods.toml (authors, licence, description, Minecraft range, client side), dynamic_fps-common.mixins.json, `META-INF/jars/battery-2.0.0.jar`, and the string constants of `dynamic_fps/impl/compat/ClothConfig` and `impl/neoforge/service/NeoForgeModCompat`.
[^cfg]: `minecraft/config/dynamic_fps.json` as the launch of 2026-12-17 wrote it.
