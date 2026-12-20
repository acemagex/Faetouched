---
type: Mod
title: Terrastorage
description: Brings Terraria's storage features to Minecraft; the jar is a Fabric mod.
resource: https://modrinth.com/mod/terrastorage
tags: [storage-inventory]
mods: { terrastorage: "1.3.2" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T05:23:38Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Terrastorage-1.3.2+1.21-1.21.1.jar
    title: Installed jar, fabric.mod.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: cfg
    resource: ../../../minecraft/config/terrastorage.toml
    title: Terrastorage config file
files: [../../../minecraft/config/terrastorage.toml, ../../../minecraft/config/terrastorage_client.toml]
---

# What it adds

- Described only as bringing Terraria's storage features to Minecraft.[^jar]
- The jar is a Fabric mod (loader fabric in the mod list, with a `fabric-api` dependency), so it presumably runs through Sinytra Connector.[^jar][^meta]
- Its config includes a cooldown for all storage actions (default 10 ticks).[^cfg]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Forgified Fabric API](/mods/fabric_api.md) (its `fabric.mod.json` depends on `fabric-api`) and [Sinytra Connector](/mods/connector.md), since it is a Fabric jar.[^jar][^meta]

# Config

- [terrastorage.toml](../../../minecraft/config/terrastorage.toml) - Common settings, including `action_cooldown`, the cooldown of all storage actions in ticks.
- [terrastorage_client.toml](../../../minecraft/config/terrastorage_client.toml) - Client settings.

# Integration points

- Also has compat for Mod Menu (a `modmenu` entrypoint, `integration/ModMenuIntegration`), which is not in the pack.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (no Modrinth categories).

# Open questions

- Which storage features does it add? Not read; check in game.

[^jar]: Installed jar contents (compat code, data and metadata).
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
[^cfg]: Config file `minecraft/config/terrastorage.toml`, read for the cooldown option.
