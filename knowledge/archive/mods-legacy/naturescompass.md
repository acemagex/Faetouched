---
type: Mod
title: Nature's Compass
description: Compass that searches for a biome and shows information about it (removed 2026-10-28).
resource: https://modrinth.com/mod/fPetb5Kh
tags: [exploration, adventure, equipment, utility]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-03T20:10:00Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/NaturesCompass-1.21.1-3.4.0-neoforge.jar.disabled
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/natures-compass
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: history
    resource: ../../../reference/modlist.csv
    title: reference/modlist.csv as of the project's first commit 32591bb (2026-10-09), read with git show
files: [../../../minecraft/config/naturescompass-client.toml, ../../../minecraft/config/naturescompass-common.toml]
---

# What it adds

- Search for a biome and get information about it; locates biomes anywhere in the world.[^jar][^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Config

- [minecraft/config/naturescompass-client.toml](../../../minecraft/config/naturescompass-client.toml): client settings
- [minecraft/config/naturescompass-common.toml](../../../minecraft/config/naturescompass-common.toml): common settings

# Removed

Removed from the instance on 2026-10-28 by the author, cleaning up the pack; it was already disabled. The jar and its `.index` entry are gone, so the `jar` source in the frontmatter no longer exists.

# Why it's disabled

Reason not recorded. No log entry, decision or commit message explains it. It was already disabled when the project's history begins: the first commit's mod list has its jar as `.disabled`, so the choice was made before git and the log could record it.[^history]

# Open questions

- Why was it disabled? Reason not recorded; confirm with the author.

[^jar]: Installed jar metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
[^history]: `git show 32591bb:reference/modlist.csv`, the project's first commit (2026-10-09), read 2026-11-03.
