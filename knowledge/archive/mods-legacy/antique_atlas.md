---
type: Mod
title: Antique Atlas 4
description: Hand-drawn client-side world map with biomes, structures and waypoints (Fabric mod, disabled).
resource: https://modrinth.com/mod/Y5Ve4Ui4
tags: [exploration, adventure, social, utility]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:56Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/antique-atlas-3.1.2+1.21.jar.disabled
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/antique-atlas-4
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-01-10_21.28.19-fml.txt
    title: Crash report crash-2026-01-10_21.28.19-fml.txt (not in git)
  - id: history
    resource: ../../../reference/modlist.csv
    title: reference/modlist.csv as of the project's first commit 32591bb (2026-10-09), read with git show
files: [../../../minecraft/config/antique-atlas.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 3.1.2+1.21, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

- A hand-drawn clientside world map with map sharing and structure discovery.[^modrinth]
- A map frontend for Surveyor, based on hunternif's Antique Atlas.[^modrinth]
- It is a Fabric mod, so it depends on Fabric API and a Connector layer under NeoForge.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Sinytra Connector](/mods/connector.md) (bundles id connector), [Fabric API](/mods/fabric_api.md), [Surveyor](/mods/surveyor.md)[^meta]

# Config

- [minecraft/config/antique-atlas.toml](../../../minecraft/config/antique-atlas.toml)

The config file was found by hand, because its name differs from the mod ID. It remains from when the mod was enabled.

# Why it's disabled

Reason not recorded. No log entry, decision or commit message explains it. It was already disabled when the project's history begins: the first commit's mod list has its jar as `.disabled`, so the choice was made before git and the log could record it.[^history]

# Open questions

- Why was it disabled? Reason not recorded; confirm with the author.
- Journeymap is the enabled map mod; whether Antique Atlas was meant as an alternative is not recorded.
- Antique Atlas 3.1.2 required Connector, which was not installed. Its jar paths point to another Prism instance (Rawr goes the dinosaur xd), so it came from that instance's mod set. Not possible with the current mod list: Antique Atlas is disabled, and [Sinytra Connector](/mods/connector.md) is installed now.[^crash]

[^jar]: Installed jar metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
[^crash]: `minecraft/crash-reports/crash-2026-01-10_21.28.19-fml.txt`, read 2026-11-03.
[^history]: `git show 32591bb:reference/modlist.csv`, the project's first commit (2026-10-09), read 2026-11-03.
