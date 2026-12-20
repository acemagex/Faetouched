---
type: Mod
title: MultiBeds
description: "Customisable beds: pick the style, block texture, blanket pattern and colour, or use a banner."
resource: https://modrinth.com/mod/JyytxgF6
tags: [building, decoration]
mods: { multibeds: "1.21.1-1.0" }
integrates: [jade]
testpack: light
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/multibeds-neoforge-1.21.1-1.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/multibeds
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
files: [../../../minecraft/config/multibeds.toml, ../../../minecraft/config/multibeds-client.toml]
---

# What it adds

- Beds you design yourself: style, block texture, blanket pattern and colour (or a banner), with dyeable sheets and pillow case.[^jar]
- Embroidery can be chosen, or a custom one created, used and shared.[^jar]
- About 36 items, 12 blocks and 2 recipe types are registered.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [ShetiPhian Core](/mods/shetiphiancore.md)[^meta]

# Config

- [minecraft/config/multibeds.toml](../../../minecraft/config/multibeds.toml): common settings
- [minecraft/config/multibeds-client.toml](../../../minecraft/config/multibeds-client.toml): client settings

# Integration points

- [Jade](/mods/jade.md): a Jade plugin (`modintegration/jade/JadePlugin`) that adds a block tooltip component for its beds.[^jar]
- Also has compat for The One Probe, which is not in the pack.[^jar]

# Test pack

`light`: registers the `multibeds:spooling` recipe type.

# Open questions

- Whether these beds work with the pack's sleeping and spawn mechanics is untested.
- latest.log: ModernFix's "A mod is calling registerReloadListener at the wrong time" was raised while baking its bed models: `shetiphian.multibeds.client.model.CacheBuilder` (from `ModelLoader$UnbakedBed.bake`) builds on [ShetiPhianCore](/mods/shetiphiancore.md)'s `AbstractModelCacheBuilder`. Still seen in latest.log of 2026-11-23 (same stack, `CacheBuilder.<clinit>` from `ModelLoader$UnbakedBed.bake`); ModernFix is installed, so it is only the warning, and no crash followed.[^latestlog]

[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
[^jar]: Installed jar metadata (description, authors, license, dependencies) and its `modintegration` classes.
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
