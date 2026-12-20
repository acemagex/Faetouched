---
type: Mod
title: Modest Magic
description: Magic overhaul: an altar replaces the enchanting table, and enchanting tablets replace enchanted books.
resource: https://modrinth.com/mod/sWRvoDiO
tags: [gear-magic, magic]
mods: { modestmagic: "1.4.2" }
integrates: [cloth_config, create, emi]
testpack: light
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:31:56Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/modestmagic-neoforge-1.21.1-1.4.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/modest-magic
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/sWRvoDiO
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../../minecraft/config/modestmagic.json]
---

# What it adds

- The altar replaces the enchanting table; surrounded by pedestals it runs infusing, enchanting and summoning recipes, all data-driven.[^page]
- Enchanting tablets replace enchanted books: each applies a pool of enchantments at one level each, via the smithing table.[^page]
- The page recommends EMI for viewing altar and smithing recipes.[^page]
- Adds about 22 items, 2 blocks and 3 recipe types.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [EMI](/mods/emi.md).[^meta]

# Config

- [modestmagic.json](../../../minecraft/config/modestmagic.json) - Mod settings.

# Integration points

- [Cloth Config API](/mods/cloth_config.md): `client/integration/ClothConfigIntegration` builds its config screen with Cloth Config, wired in by `ClientConfigSetup`.[^jar]
- [Create](/mods/create.md): one `create:milling` recipe, loaded only when Create is present, mills a nether star into eight stardust.[^meta][^jar]
- [EMI](/mods/emi.md): an EMI plugin (`ModestMagicEmiPlugin`) shows the altar's enchanting, infusing and summoning recipes and the tablet smithing recipes.[^meta][^jar]

# Test pack

`light`: registers the altar's infusing, enchanting and summoning recipe types.

# Why it's disabled

Switched off by the author in his mod revamp of 2026-12-17 (its jar now ends in `.disabled`); he gave no reason beyond finalising the mod list.

# Open questions

- None yet.

[^jar]: Installed jar contents (compat code, data and metadata).
[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
