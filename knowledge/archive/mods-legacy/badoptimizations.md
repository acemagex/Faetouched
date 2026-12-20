---
type: Mod
title: BadOptimizations
description: Client optimizations aimed, by its own account, at things other than rendering; caches the lightmap, sky colour and renderers.
resource: https://modrinth.com/mod/g96Z4WVZ
tags: [performance, client]
mods: { badoptimizations: "3.0.1" }
integrates: [biomeswevegone, twilightforest]
testpack: full
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:42:30Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/BadOptimizations-3.0.1-1.20.6-1.21.8.jar
    title: Installed jar, META-INF/neoforge.mods.toml, badoptimizations-forge.mixins.json and config/ModIncompatibilities (bytecode), read 2026-12-17
  - id: index
    resource: ../../../minecraft/mods/.index/badoptimizations.pw.toml
    title: Prism's index file for the mod (Modrinth project ID)
---

# What it adds

- By Thosea, ISC; the jar describes it as an optimization mod that focuses on things other than rendering. One jar covers Minecraft 1.20.6 to 1.21.8.[^jar]
- Client-only mixins grouped by feature: lightmap, sky colour and sky angle caching, block entity and entity renderer caching, entity flag caching, the particle engine, toasts, the F3 screen, debug renderers, FOV and the tutorial; no blocks, items or entities.[^jar]
- A built-in incompatibility table switches features off when certain mods are loaded (see Integration points); a config switch, `ignore_mod_incompatibilities`, overrides it.[^jar][^cfg]

# Role in the pack

Added by the author in his mod revamp of 2026-12-17; no pack-specific role recorded.

# Dependencies

- **Requires:** nothing beyond Minecraft.[^jar]

# Config

Written by the first launch on 2026-12-17, in the main folder's `minecraft/config/` (not in git when this page was written):[^cfg]

- `badoptimizations.txt`: one switch per optimization, plus update thresholds for the lightmap and sky colour. Entity renderer caching and entity flag caching are written as false, the rest as true; the file's own comment says some options are force-disabled when certain mods are present.

# Integration points

- [The Twilight Forest](/mods/twilightforest.md): when it is loaded, entity renderer caching is switched off.[^jar]
- [Oh The Biomes We've Gone](/mods/biomeswevegone.md): when it is loaded, entity flag caching is switched off.[^jar]
- Citadel is also in the table, against sky angle caching, behind a check on the Minecraft version; whether that check applies on 1.21.1 was not read. The other mods it names are not in the pack.[^jar]

# Test pack

`full`: a client optimization with no blocks, items, fluids, entities or worldgen.

# Open questions

- The launch of 2026-12-17 logged a missing mixin target for its older toast mixin (`toast.oldv.MixinToastManager`; it ships an old and a new one), and no "Disabling ... because mod" line, though the config came out with the two features above off.[^log]
- Its effect on frame rate in this pack is unmeasured.

[^jar]: Installed jar `BadOptimizations-3.0.1-1.20.6-1.21.8.jar`: neoforge.mods.toml (authors, licence, description, Minecraft range 1.20.6 to 1.21.8), badoptimizations-forge.mixins.json, and `config/ModIncompatibilities` read with javap: entity renderer caching against `twilightforest` (and two mods not in the pack), entity flag caching against `biomeswevegone` (and one more), sky angle caching against `citadel` after a `BadMcVersion.isAtMost` check.
[^cfg]: `minecraft/config/badoptimizations.txt` as the launch of 2026-12-17 wrote it, with its own comments.
[^log]: `minecraft/logs/latest.log` of the launch at 2026-12-17 19:22 (not in git): its config dump and a mixin warning.
