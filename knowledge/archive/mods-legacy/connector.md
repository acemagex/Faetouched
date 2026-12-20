---
type: Mod
title: Sinytra Connector
description: Lets Fabric mods run on NeoForge; Terrastorage, a Fabric jar, loads through it.
resource: https://modrinth.com/mod/u58R1TMW
tags: [library, cursed, utility]
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:56:03Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/connector-2.0.0-beta.17+1.21.1-full.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/connector
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/connector.json]
---

# What it adds

- Lets you play Fabric mods on NeoForge.[^modrinth]
- A container jar with no mod ID of its own. It bundles the mod `connector` (plain text, nested in this jar) and a runtime jar.[^meta]
- It adds no items, blocks or recipes.[^meta]
- Documentation is at [connector.sinytra.org](https://connector.sinytra.org).[^modrinth]

# Role in the pack

Needed by [Terrastorage](/mods/terrastorage.md), a Fabric jar that can only load through it, and by [Surveyor](/mods/surveyor.md), which declares it as a dependency.[^meta] No pack-specific role decided yet.

# Dependencies

**Required by:** [Surveyor](/mods/surveyor.md), [Terrastorage](/mods/terrastorage.md).[^meta]

Bundled jars (plain text, nested inside this jar): `org.sinytra.connector` 2.0.0-beta.17+1.21.1-mod and `runtime` 1.0.0+1.21.1.[^meta]

# Config

- [connector.json](../../../minecraft/config/connector.json): Connector's settings. Not read here; `configs` in the metadata does not list it because it is not named after a mod ID.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: cursed, library, utility).

# Open questions

- The jar has no mod ID, so its version is not pinned in `mods`; the filename gives 2.0.0-beta.17.
- Whether Connector costs startup time or compatibility with other pack mods is not tested.

[^jar]: Installed jar connector-2.0.0-beta.17+1.21.1-full.jar: its mod metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
