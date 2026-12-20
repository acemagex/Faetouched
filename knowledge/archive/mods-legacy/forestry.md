---
type: Mod
title: "Forestry: CE"
description: Forestry community edition with trees, bees and more (removed 2026-10-28).
resource: https://modrinth.com/mod/2oORTOi2
tags: [worldgen, game-mechanics, technology]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-03T20:10:00Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/forestry-1.21.1-3.0.0-alpha6.jar.disabled
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/forestry-community-edition
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: history
    resource: ../../../reference/modlist.csv
    title: reference/modlist.csv as of the project's first commit 32591bb (2026-10-09), read with git show
---

# What it adds

- Forestry bees, trees and more on modern Minecraft.[^jar][^modrinth]
- Version 3.0.0-alpha6, an alpha build.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Patchouli](/mods/patchouli.md)
- **Optional / integrates with:** [JEI](/mods/jei.md)

# Config

- `forestry-client.toml` and `forestry-server.toml` (client and server settings) were moved to the Recycle Bin when the mod was removed (2026-10-28).

# Integration points

- The jar has `curios`, `jei`, `kubejs` and `patchouli` compat folders.[^meta]

# Removed

Removed from the instance on 2026-10-28 by the author, cleaning up the pack; it was already disabled. The jar and its `.index` entry are gone, so the `jar` source in the frontmatter no longer exists.

# Why it's disabled

Reason not recorded. Neither the log, Now, a decision nor the git history says why it is disabled. It was already disabled when the project's history begins: the first commit's mod list has its jar as `.disabled`, so the choice was made before git and the log could record it.[^history]

# Open questions

- Why was it disabled? Record the reason here.
- Does it fit the pack's design? Nothing recorded says.

[^jar]: Installed jar `forestry-1.21.1-3.0.0-alpha6.jar.disabled`, META-INF/neoforge.mods.toml (description, dependencies).
[^modrinth]: Modrinth project summary for `forestry-community-edition`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
[^history]: `git show 32591bb:reference/modlist.csv`, the project's first commit (2026-10-09), read 2026-11-03.
