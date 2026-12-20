---
type: Mod
title: Easy NPC
description: The Easy NPC bundle jar; here it holds no code and only requires the Core and Config UI jars, which are installed separately.
resource: https://modrinth.com/mod/CgGEe1h3
tags: [pack-tooling, adventure]
mods: { easy_npc_bundle: "7.22.2" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:06Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/easy_npc_bundle-neoforge-1.21.1-7.21.0.jar
    title: Installed jar, file list and META-INF/neoforge.mods.toml, read 2026-11-17
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, nested jars)
---

# What it adds

- Its description says it bundles [Easy NPC: Core](/mods/easy_npc.md) and [Easy NPC: Config UI](/mods/easy_npc_config_ui.md) as nested jars, so one file is enough.[^meta]
- The installed jar holds no nested jars: only one class, a logo and its metadata, which requires the two mods. Both are installed as their own jars, so nothing is loaded twice.[^jar][^meta]

# Role in the pack

Part of the Easy NPC set; see [Easy NPC: Core](/mods/easy_npc.md).

# Dependencies

- **Requires:** [Easy NPC: Core](/mods/easy_npc.md), [Easy NPC: Config UI](/mods/easy_npc_config_ui.md).[^meta]

# Config

None.

# Integration points

- None.

# Test pack

`full`: adds no blocks, items, fluids or entities.

# Open questions

- Whether the bundle jar is needed at all beside the two separate jars.

[^jar]: Installed jar `easy_npc_bundle-neoforge-1.21.1-7.18.0.jar`, file list read 2026-11-17.
[^meta]: `reference/mod-meta.json`: description, dependencies, no nested jars.
