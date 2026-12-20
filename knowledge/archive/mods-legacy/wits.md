---
type: Mod
title: WITS
description: Command that shows the registry names of the structures at your position.
resource: https://modrinth.com/mod/AVo2esap
tags: [recipe-info, utility]
mods: { wits: "1.3.1" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/wits-neoforge-1.3.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/wits
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Adds a `wits` command that gives the registry name of every structure you are standing in.[^jar] It names other mods' structures too (seen in game, January 2026: the logs of 2026-01-09 and 2026-01-11 show its reply naming `biomeswevegone:village/salem` and `pumpkin_patch`, and "no structures" elsewhere; those logs predate the project's git history, the WITS version then wasn't checked, and the reply text is in `WITSCommand` in 1.3.1).

# Role in the pack

No pack-specific role decided yet.

# Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: utility).

# Open questions

- Whether the pack uses it for B-025 or B-047 (structure audits) is a judgement.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `wits`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
