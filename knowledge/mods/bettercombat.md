---
type: Mod
title: Better Combat
description: Melee combat overhaul with attack animations, weapon collision, combos and dual wielding.
resource: https://modrinth.com/mod/5sy6g3kz
tags: [gear-magic, adventure, equipment, library]
mods: { bettercombat: "2.4.0+1.21.1" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-fable-5-2, at: 2026-11-28T06:40:07Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/bettercombat-neoforge-2.4.0+1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/better-combat
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/5sy6g3kz
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../minecraft/config/bettercombat/client.json5, ../../minecraft/config/bettercombat/fallback_compatibility.json, ../../minecraft/config/bettercombat/server.json5, ../../minecraft/config/bettercombat/weapon_trails.json]
---

# What it adds

- Attack animations for one-handed, two-handed and dual-wielded weapons, with upswing phases and weapon combos.[^page]
- Accurate weapon hit detection, so swings hit whatever is in the way instead of needing cursor precision.[^page]
- Dual wielding of one-handed weapons, a reworked Sweeping Edge (multi-target hits deal reduced damage without it), hold-to-attack and swinging through zero-hardness blocks such as grass.[^page]
- Weapons from other mods work automatically; a matching preset is assigned by item ID, and dedicated behaviour is added with JSON data files.[^page]
- Bundles `tiny_config` inside its jar.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Cloth Config](/archive/mods-legacy/cloth_config.md), [Player Animator](/archive/mods-legacy/playeranimator.md).[^meta]
- **Bundled in the jar:** "tiny_config" (plain text); not separate pack mods.[^meta]

# Config

- [bettercombat/client.json5](../../minecraft/config/bettercombat/client.json5) - Client settings.
- [bettercombat/fallback_compatibility.json](../../minecraft/config/bettercombat/fallback_compatibility.json) - By its name, the fallback weapon presets; not read.
- [bettercombat/server.json5](../../minecraft/config/bettercombat/server.json5) - Server settings.
- [bettercombat/weapon_trails.json](../../minecraft/config/bettercombat/weapon_trails.json) - By its name, weapon trail settings; not read.

# Integration points

- Also has compat for Pehkui, First-person Model, Real Camera, Spell Engine and FTB Teams, which are not in the pack.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: adventure, equipment, library).

# Open questions

- With [Apothic Attributes](/mods/apothic_attributes.md) installed (2026-11-27): both mods change the player's attack method (this mod the sweep flag and two calls, Apothic Attributes the two `hurt` calls) and both inject into `LivingEntity.getAttributeValue`; the pack loads with both, but how Apothic's 5% random crits and elemental damage add up with this mod's combos and dual wielding has not been worked out or tried. Details in that concept's "Integration points".

[^jar]: Installed jar contents (compat code, data and metadata).
[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
