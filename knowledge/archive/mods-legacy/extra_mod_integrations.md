---
type: Mod
title: "EMI Addon: Extra Mod Integrations"
description: An EMI addon adding recipe viewer support for as many mods as possible.
resource: https://modrinth.com/mod/bpRHnWUb
tags: [recipe-info]
mods: { extra_mod_integrations: "1.0.3+1.21.1" }
integrates: [emi, farmersdelight]
testpack: full
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/extra-mod-integrations-all-neoforge-1.0.3+1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/extra-mod-integrations
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- An EMI addon adding support for as many mods as possible.[^modrinth]
- It bundles separate modules for Actually Additions, Chipped, Farmer's Delight, Iron's Spells 'n Spellbooks, PneumaticCraft, Rechiseled and Reliquary.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [EMI](/mods/emi.md).[^jar]
- Bundled in the jar (plain text, no concept): the modules named above and a core module.[^meta]

# Config

No config files.

# Integration points

- [EMI](/mods/emi.md): an EMI addon; every module adds EMI recipe support for one mod.[^jar][^modrinth]
- [Chipped](/mods/chipped.md): a bundled module (`extra-mod-integrations-chipped`) shows Chipped's recipes in EMI.[^meta][^jar]
- [Farmer's Delight](/mods/farmersdelight.md): a bundled module (`extra-mod-integrations-farmers-delight`) shows Farmer's Delight's recipes in EMI.[^meta][^jar]
- Also has modules for Actually Additions, Iron's Spells 'n Spellbooks, PneumaticCraft, Rechiseled and Reliquary, which are not in the pack.[^meta]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (no Modrinth categories).

# Open questions

- Whether the Farmer's Delight module shows correctly in EMI is untested. (Chipped was disabled on 2026-11-18, so its module no longer applies.)

[^jar]: Installed jar `extra-mod-integrations-all-neoforge-1.0.3+1.21.1.jar`: META-INF/neoforge.mods.toml (description, dependencies) and the nested module jars in META-INF/jarjar.
[^modrinth]: Modrinth project summary for `extra-mod-integrations`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
