---
type: Mod
title: "WunderLib: New Dawn"
description: An unofficial continuation of WunderLib's UI, config screen, maths and networking library, used by the BetterX mods.
resource: https://modrinth.com/mod/HZmhgdJk
tags: [library, technology, utility]
mods: { wunderlib: "21.0.12" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/wunderlib-21.0.11.jar
    title: Installed jar, META-INF/neoforge.mods.toml and package names
  - id: modrinth
    resource: https://modrinth.com/mod/wunderlib-neoforge
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- An unofficially maintained continuation of WunderLib for Fabric and NeoForge, providing automated configuration screens, grid-based UI layouts, simplified networking and other utilities used by BetterX mods.[^modrinth]
- The jar describes itself as "A UI, Math and Networking Library"; its packages are configs, maths, networking and UI.[^jar]
- No registry entries and no data files.[^meta]

# Role in the pack

A library: [BCLib](/mods/bclib.md), [BetterEnd](/mods/betterend.md), [BetterNether](/mods/betternether.md) and [WorldWeaver](/mods/wover.md) need it.[^meta] Their own role is open (B-013).

# Dependencies

- **Required by:** [BCLib: New Dawn](/mods/bclib.md), [BetterEnd: New Dawn](/mods/betterend.md), [BetterNether: New Dawn](/mods/betternether.md), [WorldWeaver: New Dawn](/mods/wover.md).[^meta]

# Config

No config files in `minecraft/config/` or `defaultconfigs/`.[^meta]

# Integration points

- None found.

# Test pack

`test`: required by [BCLib](/mods/bclib.md), [BetterEnd](/mods/betterend.md), [BetterNether](/mods/betternether.md) and [WorldWeaver](/mods/wover.md), which are in the test pack.

# History

Disabled in commit 5eb630f (2026-10-09) together with BCLib, BetterEnd, BetterNether, WorldWeaver and the Dynamic Trees addons for them, with no reason recorded. Removed from the instance on 2026-10-28 by the author during a cleanup (it was already disabled). Installed again by the author on 2026-10-29, at 21.0.11, when BetterEnd and BetterNether were re-enabled.

# Open questions

- Not yet tested in game at 21.0.11.

[^jar]: Installed jar `wunderlib-21.0.11.jar`: mod metadata and package names.
[^modrinth]: Modrinth project summary for `wunderlib-neoforge`, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `data_namespaces`, `registry` and `configs`.
