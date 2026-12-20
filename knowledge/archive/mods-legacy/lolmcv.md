---
type: Mod
title: More Chests Variants (MCV)
description: Adds a chest variant for each wood type, with fuel and recipe support through Quad.
resource: https://modrinth.com/mod/HKKqmr2p
tags: [storage-inventory, decoration, storage]
mods: { lolmcv: "1.5.15" }
integrates: [create, yet_another_config_lib_v3]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/MoreChestVariants-1.5.15+1.21.1-Neo.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/more-chest-variants-lieonlion
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/HKKqmr2p
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../../minecraft/config/more_chest_variants.json5]
---

# What it adds

- Each wood type gets its own chest with a unique design.[^page]
- With Quad, chests burn as fuel (except nether woods), nether-wood chests resist fire and lava, and any chest works in vanilla recipes.[^page]
- Adds about 22 items and 22 blocks.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Quad](/mods/quad.md).[^meta]
- **Optional / integrates with:** [YetAnotherConfigLib](/mods/yet_another_config_lib_v3.md).[^meta]

# Config

- [more_chest_variants.json5](../../../minecraft/config/more_chest_variants.json5) - `displayStarWarsTextures`, the May 3-5 Star Wars textures option mentioned on its page. Named differently from the mod ID.

# Integration points

- [Create](/mods/create.md): adds its wooden chests (through a wooden-chests tag under the `lieonstudios` namespace, which the jar fills) to the `create:chest_mounted_storage` block tag, so they work as storage on Create contraptions.[^jar]
- [YACL](/mods/yet_another_config_lib_v3.md): an optional dependency; `config/MoreChestVariantsConfigYACL` builds its config screen with YACL.[^meta][^jar]
- Also has compat for Lieon Studios, which is not in the pack: the jar fills its `chests` tags with these chests.[^jar]

# Test pack

`test`: adds 22 items, 22 blocks, no recipe types.

# Open questions

- Structure chest swaps ship as data but stay inactive until a Quad that reads `block_replacement`: MoreChestVariants 1.5.15 ships `data/lolmcv/block_replacement/` (swaps keyed to `#quad:is/<wood>` tags), but no jar in the pack reads `block_replacement` (`tools/jar.js grep --all` over 284 jars), and Quad 1.2.9 has only tags and block mixins. The Modrinth page says chest generation in natural structures is "coming soon" with a newer Quad. Read from the jars (2026-11-25), not checked in a structure in game; recheck after a Quad update.

[^jar]: Installed jar contents (compat code, data and metadata).
[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
