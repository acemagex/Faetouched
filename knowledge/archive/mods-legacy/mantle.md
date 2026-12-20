---
type: Mod
title: Mantle
description: SlimeKnights' shared library for Ceramics, Tinkers' Construct and others (disabled; it crashes the game with Lithium 0.15.4).
resource: https://modrinth.com/mod/Cg6Uc79H
tags: [library, utility]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Mantle-1.21.1-1.12.35.jar.disabled
    title: Disabled jar, META-INF/neoforge.mods.toml, read 2026-11-27
  - id: modrinth
    resource: https://modrinth.com/mod/mantle
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs)
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-11-27_16.27.28-client.txt
    title: Crash report of the launch with Ceramics and Mantle, 2026-11-27 16:27 (not in git)
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.12.35, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

- Shared code for SlimeKnights' mods and others; by its summary the base library for Tinkers' Construct, Natura, Inspirations and Ceramics. MIT.[^jar][^modrinth]
- No mixins; it works through an access transformer, which is what clashes with Lithium (below; the transformer was read for the [Lithium](/mods/lithium.md) concept).[^meta][^crash]

# Role in the pack

None: it came in only as the library [Ceramics](/mods/ceramics.md) needs, and went out with it.

# Dependencies

- **Requires:** NeoForge 21.1.265 or newer only.[^jar]
- **Optional / integrates with:** [JEI](/mods/jei.md) 19.64.0 or newer (an optional dependency in its mods file).[^jar]

# Config

No config files.[^meta]

# Integration points

- None recorded (not read while disabled).

# Why it's disabled

With Mantle 1.12.35 installed the game crashed at start on 2026-11-27: Mantle's access transformer makes private `FlowingFluid` methods protected, and Lithium 0.15.4's fluid-flow mixin replaces two of them with private ones.[^crash] The cause, the upstream issues and the fix until Lithium 0.15.5 (`mixin.block.fluid.flow=false`, never applied here) are in [Lithium](/mods/lithium.md), "Known issues". The author disabled it together with Ceramics, the only mod that needed it; both jars are still in `minecraft/mods/`, and [Now](/now.md) records that the author removes them in Prism.

# Open questions

- None while it stays out. Any SlimeKnights mod considered later brings this clash back until Lithium ships its fix.

[^jar]: Disabled jar `Mantle-1.21.1-1.12.35.jar.disabled`: neoforge.mods.toml (authors, licence, description, dependencies).
[^modrinth]: Modrinth project summary for mantle, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: no mixins, no configs, empty registry counts.
[^crash]: `minecraft/crash-reports/crash-2026-11-27_16.27.28-client.txt`, as read for the Lithium concept on 2026-11-27.
