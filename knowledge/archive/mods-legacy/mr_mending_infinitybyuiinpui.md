---
type: Mod
title: Mending + Infinity
description: Lets the Mending and Infinity enchantments coexist on the same bow.
resource: https://modrinth.com/mod/uINnzDDM
tags: [gear-magic, equipment, utility]
mods: { mr_mending_infinitybyuiinpui: "1.21-26.2" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T01:59:16Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/mending-+-infinity-(by-uiinpui)-1.21-26.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/mending-+-infinity-(by-uiinpui)
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Allows a bow to carry both Mending and Infinity, which vanilla forbids.[^modrinth]
- The jar adds nothing to the registries and has data under the `minecraft` namespace, so it is presumably a small datapack-style tweak.[^meta]
- Its jar describes it the same way: mending and infinity allowed together on one bow.[^jar]

# Role in the pack

No pack-specific role decided yet.

# Config

No config files.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: equipment, utility).

# Open questions

- How does it lift the restriction (datapack under the minecraft namespace)? Not read.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
