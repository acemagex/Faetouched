---
type: Mod
title: Gravestone Curios Compatibility
description: Lets Gravestone return Curios items directly into their slots.
resource: https://modrinth.com/mod/NaiL8bPN
tags: [exploration]
mods: { gravestonecurioscompat: "4.2.1" }
integrates: [curios, gravestone]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:31:56Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/gravestonecurioscompat-1.21.1-NeoForge-4.2.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/gravestone-x-curios-api-compat
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: cl
    resource: https://modrinth.com/mod/NaiL8bPN/changelog
    title: Gravestone Curios Compatibility 4.2.1 changelogs, read 2026-11-26
files: [../../../minecraft/config/gravestonecurioscompat-common.toml]
---

# What it adds

- Lets you directly equip your Curios items into their respective slots when recovering from a gravestone.[^modrinth]
- Registers nothing of its own.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Baguette Lib](/mods/baguettelib.md), [Curios](/mods/curios.md), [Gravestone Mod](/mods/gravestone.md)[^meta]

# Config

- [minecraft/config/gravestonecurioscompat-common.toml](../../../minecraft/config/gravestonecurioscompat-common.toml): common settings. 4.2.1 added `blacklisted_slots` (curio slot types items are never restored into) and `swap_occupied_slots` (false), and its item blacklist now works on 1.21.1 and accepts tags.[^cl]

# Integration points

- [Curios](/mods/curios.md): puts Curios items from a grave back into their Curios slots (a mixin on Curios' slot handler).[^modrinth][^jar]
- [Gravestone Mod](/mods/gravestone.md): an addon to it, hooking its death handling and gravestone block (a mixin on the gravestone block).[^meta][^jar]

# Test pack

`test`: glue between Gravestone and Curios, both test-pack mods.

# History

Disabled by the author on 2026-11-27 together with [Gravestone Mod](/mods/gravestone.md), which it needs, when [Keeper Wisps](/mods/keeper_wisps.md) was installed to be tried in Gravestone's place (Keeper Wisps has its own Curios support). The jar and its config are still in the instance.

Switched back on by the author in his mod revamp of 2026-12-17, together with Gravestone Mod.

# Open questions

- Follows Gravestone: answered 2026-12-17, re-enabled with it in the author's mod revamp.
- [Baguette Lib](/mods/baguettelib.md) is needed again, by this mod (noted while it was off as enabled with nothing needing it).
- Nothing about this mod has been playtested; check in game what it does beyond the summary.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
[^cl]: Gravestone Curios Compatibility 4.2.1 changelogs on Modrinth, read 2026-11-26; config entries as written by the first launch on the new version.
