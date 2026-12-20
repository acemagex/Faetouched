---
type: Mod
title: KilaGraph
description: Node graph toolkit on LDLib2 for in-game logic graphs (disabled 2026-11-20: bundled in Multiblocked2 and Photon).
resource: https://modrinth.com/mod/zZO0N3W6
tags: [library]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/kilagraph-neoforge-1.21.1-21.1.0.16.jar.disabled
    title: Disabled jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/kilagraph
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 21.1.0.16, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

- Programmable node graphs in game, built on LDLib2's node graph toolkit: visual logic graphs, and ShaderGraph-style authoring of custom render types.[^modrinth]

# Role in the pack

It powers [Multiblocked2](/mods/mbd2.md)'s logic node graph. The copy that loads is the one bundled inside Multiblocked2 (21.1.0.16); [Photon](/mods/photon.md) bundles 21.1.0.15.[^meta]

# Dependencies

- **Requires:** [LDLib2](/mods/ldlib2.md).[^jar]
- **Bundled in:** [Multiblocked2](/mods/mbd2.md), [Photon](/mods/photon.md).[^meta]

# Config

No config files.

# Integration points

- None found.

# Why it's disabled

The author installed it on 2026-11-20 as Multiblocked2's dependency, then disabled it the same day as a duplicate: Multiblocked2 and Photon each carry it inside their jars.

# Open questions

- None recorded.

[^jar]: `neoforge.mods.toml` in the disabled jar: requires ldlib2 2.2.33 or later.
[^modrinth]: Modrinth project summary for kilagraph, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: `nested_jars` and `bundled_ids` of Multiblocked2 and Photon.
