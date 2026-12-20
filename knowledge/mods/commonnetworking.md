---
type: Mod
title: Common Network
description: Library that unifies networking code across Forge and Fabric for other mods.
resource: https://modrinth.com/mod/HIuqnQpi
tags: [library, utility]
mods: { commonnetworking: "1.0.21-1.21.1" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-17T05:55:43Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/common-networking-neoforge-1.0.21-1.21.1.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/common-network
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Puts networking in a single place that works on both Forge and Fabric, so mod developers only write it once in a common module.[^jar]

# Role in the pack

A library needed by [Icarus](/mods/icarus.md)[^meta] and [JourneyMap](/archive/mods-legacy/journeymap.md), which also bundles the same version.[^users] No pack-specific role decided yet.

# Dependencies

- **Required by:** [Icarus](/mods/icarus.md)[^meta] and [JourneyMap](/archive/mods-legacy/journeymap.md).[^users]

# Config

No config files found under `minecraft/config/` for this mod.

# Integration points

- [Faetouched Fixes](/mods/faetouched_fixes.md) `commonnetworking_packet_queue` makes its queue of early registrations safe for mods that load at the same time (B-205). 1.0.21 can lose one, and the player then can't enter a world.

# Test pack

`test`: required by [Icarus](/mods/icarus.md), which is in the test pack.

# Open questions

- The lost registration is not yet reported to the library's developer (https://github.com/mysticdrew/common-networking); its draft waits, with every other fix's report, until the pack is published (the author, 2026-12-16; backlog B-222).

[^jar]: Installed jar common-networking-neoforge-1.0.21-1.21.1.jar, mod metadata, as summarised in reference/mod-meta.json.
[^users]: JourneyMap 6.0.10 jar: `META-INF/neoforge.mods.toml` (`commonnetworking`, required, `[1.0.16,)`) and the nested `META-INF/jarjar/common-networking-neoforge-1.0.21-1.21.1.jar`; `node tools/jar.js grep --all "commonnetwork/"` finds no other user, 2026-12-16.
[^modrinth]: Modrinth project summary for common-network, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
