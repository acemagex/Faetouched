---
type: Mod
title: CosmeticArmours
description: Adds new cosmetic armour sets and accessories, documented in an in-game guidebook.
resource: https://modrinth.com/mod/H3JIzTFR
tags: [gear-magic, decoration, equipment, social]
mods: { cosmeticarmoursmod: "1.6.0.3" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/CosmeticArmours - 1.6.0.2 - 1.21.1 - NeoForge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/cosmeticarmours
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/H3JIzTFR
    title: Modrinth project page text (API body field), fetched 2026-10-10
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
  - id: cl
    resource: https://modrinth.com/mod/H3JIzTFR/changelog
    title: CosmeticArmours 1.6.0.1 and 1.6.0.2 changelogs (Modrinth), read 2026-11-26, compared with `reference/dumps/item.txt` before and after the 2026-11-26 import
---

# What it adds

- Adds a range of armour sets and accessories that favour looks but stay usable in survival.[^page]
- Armour is balanced to match the materials used to craft it, so armour progression is not skewed.[^page]
- Everything it adds is documented in its guidebook (it requires Patchouli).[^page][^meta]
- Adds about 684 items and one block.[^meta]
- The 1.6.0.1 and 1.6.0.2 changelogs list new armour styles, crowns, sheaths and 26 advancements, rename thigh-highs to stockings, change the Halloween masks' IDs, move prismarine armour to iron tier and change several recipes. Yet the registry dumps of 2026-11-21 (1.6.0.0) and 2026-11-26 (1.6.0.2) hold the same 759 `cosmeticarmoursmod:` items, so those items were already in the jar the pack had; the update added one shaped recipe.[^cl]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Patchouli](/mods/patchouli.md).[^meta]

# Config

No config files.

# Integration points

- None found. Its guidebook runs on [Patchouli](/mods/patchouli.md), a required library rather than an integration.[^meta]

# Test pack

`test`: adds 684 items, 1 block, no recipe types.

# Open questions

- The Modrinth page mentions a sister mod, CosmeticWeapons; it is not in the pack.
- latest.log: 6 of its recipes fail to parse (RecipeManager "Parsing error loading recipe"): still seen in latest.log of 2026-11-23. They are the four copper reclaimed armour pieces (`cosmeticarmoursmod:copper_*_reclaimed_rec`) and the copper and gilded netherite sword sheaths (`cosmeticarmoursmod:sword_sheath_copper_rec`, `cosmeticarmoursmod:sword_sheath_gilded_netherite_rec`), their ingredients written as `{id: ...}` stacks; no pack script replaces them.[^latestlog]

[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
[^cl]: CosmeticArmours 1.6.0.1 and 1.6.0.2 changelogs (Modrinth), read 2026-11-26, compared with `reference/dumps/item.txt` before and after the 2026-11-26 import.
