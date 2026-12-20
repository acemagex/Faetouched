---
type: Mod
title: Artifacts
description: Adds uncraftable treasure items found through exploration, archaeology and mimics.
resource: https://modrinth.com/mod/P0Mu4wcQ
tags: [gear-magic, adventure, worldgen]
mods: { artifacts: "13.2.5" }
integrates: [curios]
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:31:56Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/artifacts-neoforge-13.2.5.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/artifacts
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/P0Mu4wcQ
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../../minecraft/config/artifacts/client.toml, ../../../minecraft/config/artifacts/general.toml, ../../../minecraft/config/artifacts/items.toml]
---

# What it adds

- Powerful items that cannot be crafted; they turn up in chests in vanilla structures, through archaeology, or rarely worn by mobs.[^page]
- Adds an underground campsite structure where mimics can spawn instead of chests; a mimic drops a random artifact when killed.[^page]
- Every item has its own model when equipped. Adds about 49 items and one entity type.[^page][^meta]

# Role in the pack

No pack-specific role decided yet. Campsites are off (`campsiteCount = 0`, which the config's comment says stops them) under [0016 Structure keep list](/decisions/0016-structure-keep-list.md) (B-025, 2026-11-28). The vanilla structures whose chests and suspicious sand held artifacts are gone too, so mob-worn artifacts are the only source left until B-078 gives them a new route.

# Dependencies

- **Bundled in the jar:** "expandability" (plain text); not separate pack mods.[^meta]
- **Optional / integrates with:** [Curios](/mods/curios.md).[^meta]

# Config

- [artifacts/client.toml](../../../minecraft/config/artifacts/client.toml) - Client settings.
- [artifacts/general.toml](../../../minecraft/config/artifacts/general.toml) - General settings.
- [artifacts/items.toml](../../../minecraft/config/artifacts/items.toml) - Per-item settings.

# Integration points

- [Curios](/mods/curios.md): its items are worn in Curios slots (belt, feet, hands, head, necklace), set up by a `curios` integration folder, its own Curios slot definitions (`data/artifacts/curios/`) and item tags under the `curios` namespace.[^meta][^jar]
- Also has compat for Accessories, Apoli, Hardcore Revival, Lootr, Origins and Trinkets, which are not in the pack.[^jar]

# Test pack

`test`: adds 49 items, 1 entity type, worldgen, no recipe types.

# Why it's disabled

Switched off by the author in his mod revamp of 2026-12-17 (its jar now ends in `.disabled`); he gave no reason beyond finalising the mod list.

# Open questions

- None yet.

[^jar]: Installed jar contents (compat code, data and metadata).
[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
