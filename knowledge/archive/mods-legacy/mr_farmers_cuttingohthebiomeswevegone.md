---
type: Mod
title: "Farmer's Cutting: Oh The Biomes We've Gone"
description: Adds Farmer's Delight cutting recipes for Oh The Biomes We've Gone.
resource: https://modrinth.com/mod/ickBpNUE
tags: [farming-food, adventure, decoration]
mods: { mr_farmers_cuttingohthebiomeswevegone: "1.21.1-2.1-neoforge" }
integrates: [biomeswevegone, farmersdelight]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T01:59:16Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/farmers-cutting-oh-the-biomes-weve-gone-1.21.1-2.1-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/farmers-cutting-oh-the-biomes-weve-gone
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Adds Farmer's Delight cutting recipes for Oh The Biomes We've Gone content.[^modrinth]
- Server-side; it adds data only (namespace `fcbwg`), with no items or blocks. Its jar describes it as Farmer's Delight cutting recipes for Oh The Biomes We've Gone.[^meta][^jar]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [Farmer's Delight](/mods/farmersdelight.md), [Oh The Biomes We've Gone](/mods/biomeswevegone.md) (named in its description; no declared dependency).[^jar]

# Config

No config files.

# Integration points

- [Farmer's Delight](/mods/farmersdelight.md): all 165 of its recipes are `farmersdelight:cutting` recipes for the Cutting Board.[^meta]
- [Oh The Biomes We've Gone](/mods/biomeswevegone.md): the recipes cut BWG blocks and items, such as doors back into planks.[^modrinth][^jar]

# Test pack

`test`: data-only: Cutting Board recipes for Oh The Biomes We've Gone, a test-pack mod.

# Open questions

- The mod ID is `mr_farmers_cuttingohthebiomeswevegone` but its data namespace is `fcbwg`; harmless, but worth knowing when searching.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
