---
type: Mod
title: Explorer's Compass
description: Original Explorer's Compass for locating structures anywhere in the world (removed 2026-10-28).
resource: https://modrinth.com/mod/RV1qfVQ8
tags: [exploration, adventure, equipment, utility]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-03T20:10:00Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/ExplorersCompass-1.21.1-3.4.0-neoforge.jar.disabled
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/explorers-compass
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: history
    resource: ../../../reference/modlist.csv
    title: reference/modlist.csv as of the project's first commit 32591bb (2026-10-09), read with git show
---

# What it adds

- Allows you to locate structures anywhere in the world.[^jar][^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Config

No config files.

It shares the mod ID explorerscompass with the enabled [Explorer's Compass Enhance](/mods/explorerscompass.md), so config files named after that ID are described on that concept.

# Removed

Removed from the instance on 2026-10-28 by the author, cleaning up the pack; it was already disabled. The jar and its `.index` entry are gone, so the `jar` source in the frontmatter no longer exists.

# Why it's disabled

Reason not recorded. No log entry, decision or commit message explains it. Both jars use the mod ID explorerscompass, so only one can be loaded; the Enhance version is enabled. Both were already in that state when the project's history begins: the first commit's mod list has this jar as `.disabled` and Enhance 1.6.0 enabled.[^history]

# Open questions

- Why was it disabled? Reason not recorded; confirm with the author.
- Was the Enhance version chosen to replace this one? Not recorded.

[^jar]: Installed jar metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
[^history]: `git show 32591bb:reference/modlist.csv`, the project's first commit (2026-10-09), read 2026-11-03.
