---
type: Mod
title: EMIffect
description: An EMI addon listing status effects with information about each.
resource: https://modrinth.com/mod/705gWllI
tags: [recipe-info, magic, utility]
mods: { emiffect: "2.1.6+mc1.21.1" }
integrates: [emi]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T05:04:34Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/emiffect-neoforge-2.1.6+mc1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/emiffect
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- An EMI addon that appends status effects in EMI and provides information about each effect.[^jar]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [EMI](/mods/emi.md).[^jar]

# Config

No config files.

# Integration points

- [EMI](/mods/emi.md): an EMI plugin class that lists status effects in EMI, with information pages for each.[^meta][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: magic, utility).

# Open questions

- None recorded yet; not yet tested in game.

[^jar]: Installed jar `emiffect-neoforge-2.1.6+mc1.21.1.jar`, META-INF/neoforge.mods.toml (description, dependencies).
[^modrinth]: Modrinth project summary for `emiffect`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
