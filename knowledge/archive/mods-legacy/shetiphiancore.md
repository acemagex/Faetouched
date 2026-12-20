---
type: Mod
title: ShetiPhianCore
description: The core library required by ShetiPhian's mods, with a few optional tweaks.
resource: https://modrinth.com/mod/oX7uP2kS
tags: [library]
mods: { shetiphiancore: "1.21.1-1.1" }
integrates: [jade]
testpack: light
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/shetiphiancore-neoforge-1.21.1-1.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/shetiphiancore
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
files: [../../../minecraft/config/shetiphiancore.toml, ../../../minecraft/config/shetiphiancore-client.toml]
---

# What it adds

- Core files needed by ShetiPhian's mods, plus some optional tweaks and features.[^jar]
- One entity type and one recipe type.[^meta]
- Data under its own namespace and under `minecraft` and `c`, so it adds to vanilla and common data.[^meta]
- All Rights Reserved licence.[^jar]

# Role in the pack

A library needed by [multibeds](/mods/multibeds.md).[^meta] No pack-specific role decided yet.

# Dependencies

**Required by:** [multibeds](/mods/multibeds.md).[^meta]

# Config

- [shetiphiancore.toml](../../../minecraft/config/shetiphiancore.toml): common settings; what the optional tweaks are is not read here.
- [shetiphiancore-client.toml](../../../minecraft/config/shetiphiancore-client.toml): client settings.

# Integration points

- [Jade](/mods/jade.md): a Jade plugin (`modintegration/jade/JadePlugin`, annotated `@WailaPlugin`) that adds tooltip components for its blocks.[^jar]
- Also has compat for The One Probe, which is not in the pack.[^jar]

# Test pack

`light`: required by [MultiBeds](/mods/multibeds.md), which is in the light pack.

# Open questions

- Which optional tweaks are on by default, and whether any change gameplay in the pack, is not checked.
- latest.log: ModernFix reported "A mod is calling registerReloadListener at the wrong time" twice, with stack traces through this library: `shetiphian.core.client.model.PackTextureOverrideHandler.init` at client setup, and `AbstractModelCacheBuilder.<init>` called from [MultiBeds](/mods/multibeds.md). ModernFix warns this causes random concurrency crashes when ModernFix is not installed; it is installed. Still seen in latest.log of 2026-11-23.[^latestlog]

[^jar]: Installed jar shetiphiancore-neoforge-1.21.1-1.1.jar: its mod metadata (description, authors, license, dependencies), plus its compat code and data.
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
