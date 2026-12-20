---
type: Mod
title: EntityCulling
description: Uses async path-tracing to hide block entities and entities that are not visible.
resource: https://modrinth.com/mod/NNAgCjsB
tags: [performance, optimization]
mods: { entityculling: "1.12.3" }
integrates: [create]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:06Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/entityculling-neoforge-1.12.2-mc1.21.1.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/entityculling
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/entityculling.json]
---

# What it adds

- Uses asynchronous path-tracing to hide tile entities and entities that the player cannot see.[^jar][^modrinth]
- Client-side only: Modrinth marks the client as required and the server as unsupported.[^modrinth]
- Bundles two small libraries from the same author, transition and trender.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Bundled in the jar** (plain text, not separate mods): transition, trender.[^meta]

# Config

- [entityculling.json](../../../minecraft/config/entityculling.json) - Culling settings; contents not reviewed.

# Integration points

- [Create](/mods/create.md): its default config whitelists Create's contraption entities and block entities (contraptions, carriages, gantries, pulleys) so they are never culled.[^jar]
- The same whitelist names entities from Botania, Alex's Caves, Cinematic Cataclysm, Create Big Cannons, DRG Flares, MTS, Quark, Voidscape and avm_staff, which are not in the pack, and BetterEnd, which is in the pack (re-enabled 2026-10-29).[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: optimization).

# Open questions

- The config's culling rules and any per-entity exclusions have not been reviewed.

[^jar]: Installed jar entityculling-neoforge-1.11.3-mc1.21.1.jar, mod metadata and default config class.
[^modrinth]: Modrinth project summary for entityculling, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
