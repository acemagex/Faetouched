---
type: Mod
title: Configurable
description: Config library that lets a mod declare its settings in its own code; Neruina uses it.
resource: https://modrinth.com/mod/lGffrQ3O
tags: [library]
mods: { configurable: "3.5.3" }
integrates: []
testpack: full
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:42:30Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/configurable-3.5.3+1.21.1-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml, its mixin configs and the file list, read 2026-12-17
  - id: index
    resource: ../../../minecraft/mods/.index/configurable.pw.toml
    title: Prism's index file for the mod (Modrinth project ID)
---

# What it adds

- By Bawnorton, MIT; the jar describes it as a config library that allows decentralised settings in a mod.[^jar]
- One mixin, on the game's bootstrap (`BootstrapMixin`); no blocks, items or entities. It bundles three small libraries (`auto-service-1.0`, `gson-0.3.1`, `json-0.3.1`) in `META-INF/jarjar/`.[^jar]

# Role in the pack

Added by the author in his mod revamp of 2026-12-17; no pack-specific role recorded.

# Dependencies

- **Required by:** [Neruina](/mods/neruina.md) (3.5.1 or later).[^neruina]

# Config

No config file of its own; the settings it loads belong to the mods that use it (the first launch logged it loading Neruina's).[^log]

# Integration points

- None found.

# Test pack

`full`: a library with no blocks, items, fluids, entities or worldgen; Neruina, which requires it, is `full` too.

# Open questions

- None beyond Neruina's.

[^jar]: Installed jar `configurable-3.5.3+1.21.1-neoforge.jar`: neoforge.mods.toml (authors, licence, description), configurable.mixins.json and the nested jars.
[^neruina]: Neruina's jar, neoforge.mods.toml: `configurable` required, version range `[3.5.1,)`.
[^log]: `minecraft/logs/latest.log` of the launch at 2026-12-17 19:22 (not in git): "Loading Generated Config Loaders..." then "Loaded 'neruina'".
