---
type: Mod
title: Ponder for KubeJS
description: Lets KubeJS scripts create Ponder scenes and tags.
resource: https://modrinth.com/mod/5A34Stj8
tags: [pack-tooling, game-mechanics, utility]
mods: { ponderjs: "1.21.1-2.4.0" }
integrates: [kubejs]
testpack: light
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-03T19:13:37Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/ponderjs-neoforge-1.21.1-2.4.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/ponder
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-01-08_17.50.59-client.txt
    title: Crash report crash-2026-01-08_17.50.59-client.txt (not in git)
---

# What it adds

- Allows creating Ponder scenes and tags with KubeJS.[^jar]
- The jar bundles Flywheel and Ponder.[^meta]

# Role in the pack

Covered by the [KubeJS](/mods/kubejs.md) concept, which describes the pack's scripting.

# Dependencies

- **Requires:** [KubeJS](/mods/kubejs.md).[^jar]
- Bundled in the jar (plain text, no concept): flywheel and ponder.[^meta]

# Config

- No config files matched by name. [ponder-client.toml](../../../minecraft/config/ponder-client.toml) exists and probably belongs to the bundled Ponder; this was not checked.

# Integration points

- [KubeJS](/mods/kubejs.md): a KubeJS addon (hard dependency) that lets scripts create Ponder scenes and tags.[^jar]
- The Ponder and Flywheel it builds on are bundled inside its jar, not separate mods.[^meta]

# Test pack

`light`: KubeJS plugin (ponder scenes from scripts); scripts using it need it loaded.

# Open questions

- Whether the pack has custom Ponder scenes is not recorded.
- While rendering a screen, an `IllegalAccessError` was thrown: Ponder for KubeJS's mixin handler on Ponder's `PonderInstruction$Simple` constructor wrote its final `callback` field. The report had Ponder for KubeJS 1.21.1-2.3.0, Ponder 1.0.81 and Create 6.0.9; the pack now has Ponder for KubeJS 1.21.1-2.4.0 and Create 6.0.10. Still possible: unknown, not seen since.[^crash]

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `ponder`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
[^crash]: `minecraft/crash-reports/crash-2026-01-08_17.50.59-client.txt`, read 2026-11-03.
