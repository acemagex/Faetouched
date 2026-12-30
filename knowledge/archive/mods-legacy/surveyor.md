---
type: Mod
title: Surveyor Map Framework
description: A world map backend with multiplayer sharing and automatic structure markers, for map mods.
resource: https://modrinth.com/mod/4KjqhPc9
tags: [library, utility]
mods: { surveyor: "1.2.4+1.21" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/surveyor-1.2.4+1.21.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/surveyor
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash1
    resource: ../../../minecraft/crash-reports/crash-2026-01-11_00.41.06-fml.txt
    title: Crash report crash-2026-01-11_00.41.06-fml.txt (not in git)
  - id: crash2
    resource: ../../../minecraft/crash-reports/crash-2026-01-12_23.28.33-server.txt
    title: Crash report crash-2026-01-12_23.28.33-server.txt (not in git)
  - id: crash3
    resource: ../../../minecraft/crash-reports/crash-2026-01-12_23.31.28-server.txt
    title: Crash report crash-2026-01-12_23.31.28-server.txt (not in git)
files: [../../../minecraft/config/surveyor.toml]
---

> **Left the pack on 2026-12-30** (the author): no other mod used it. This page describes it as it was.

# What it adds

- A unified API, networking and save data for map mods.[^jar]
- A world map backend with multiplayer sharing, automatic structure and point-of-interest marking, and unified mod compatibility.[^modrinth]
- A Fabric mod, run on NeoForge through [Sinytra Connector](/mods/connector.md).[^meta]
- Data under its own namespace; no registry entries.[^meta]

# Role in the pack

No pack-specific role decided yet. No enabled pack mod lists it as a hard dependency.[^meta]

# Dependencies

**Requires:** [connector](/mods/connector.md), [fabric_api](/mods/fabric_api.md).[^meta]

# Config

- [surveyor.toml](../../../minecraft/config/surveyor.toml): Surveyor's settings.

# Integration points

- None found. It is an API that map mods build on; the jar has no compat code for other mods, and its nested jar (`META-INF/jars/kaleido-config`) is a config library.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library, utility).

# Open questions

- Which map mod, if any, uses it as a backend is not known.
- Surveyor 1.1.2 required Connector, which was not installed. Its jar paths point to another Prism instance (Rawr goes the dinosaur xd), so it came from that instance's mod set. Not possible with the current mod list: [Sinytra Connector](/mods/connector.md) is installed (`connector-2.0.0-beta.17+1.21.1-full.jar` in `reference/modlist.csv`).[^crash1]
- None open.

# History

Two server tick crashes under Surveyor 1.1.2: `IllegalStateException: Unable to calculate boundingbox without pieces` in `StructureStartSummary.getBoundingBox`, called from `Surveyor.checkStructureExploration`.[^crash2][^crash3] Read from the 1.2.4 jar (`tools/jar.js class` and `grep`, 2026-11-25): `getBoundingBox` now falls back to an empty box (`orElse`) instead of `orElseThrow`, and the message is gone from the jar, so the installed 1.2.4 can't throw it; no log or crash report since 2026-01-12 has it (the logs searched are git-ignored `.gz` files in `minecraft/logs`). No changelog or in-game test confirms it.

[^jar]: Installed jar surveyor-1.2.4+1.21.jar: its mod metadata (description, authors, license, dependencies), plus its packages and nested jars.
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
[^crash1]: `minecraft/crash-reports/crash-2026-01-11_00.41.06-fml.txt`, read 2026-11-03.
[^crash2]: `minecraft/crash-reports/crash-2026-01-12_23.28.33-server.txt`, read 2026-11-03.
[^crash3]: `minecraft/crash-reports/crash-2026-01-12_23.31.28-server.txt`, read 2026-11-03.
