---
title: Better Combat
summary: "Melee combat overhaul with attack animations, weapon collision, combos and dual wielding."
kind: reference
status: active
updated: 2026-12-29
covers:
  - minecraft/config/bettercombat/client.json5
  - minecraft/config/bettercombat/fallback_compatibility.json
  - minecraft/config/bettercombat/server.json5
  - minecraft/config/bettercombat/weapon_trails.json
---

# Better Combat

**Mod ID:** `bettercombat` `2.4.0+1.21.1` (`bettercombat-neoforge-2.4.0+1.21.1.jar`)

## What it adds

- Attack animations for one-handed, two-handed and dual-wielded weapons, with upswing phases and weapon combos.
- Accurate weapon hit detection, so swings hit whatever is in the way instead of needing cursor precision.
- Dual wielding of one-handed weapons, a reworked Sweeping Edge (multi-target hits deal reduced damage without it), hold-to-attack and swinging through zero-hardness blocks such as grass.
- Weapons from other mods work automatically; a matching preset is assigned by item ID, and dedicated behaviour is added with JSON data files.
- Bundles `tiny_config` inside its jar.

## Role in the pack

No pack-specific role decided yet.

## Dependencies

- **Requires:** [Cloth Config](../../../archive/mods-legacy/cloth_config.md), [Player Animator](../../../archive/mods-legacy/playeranimator.md).
- **Bundled in the jar:** "tiny_config" (plain text); not separate pack mods.

## Config

- [bettercombat/client.json5](../../../../minecraft/config/bettercombat/client.json5) - Client settings.
- [bettercombat/fallback_compatibility.json](../../../../minecraft/config/bettercombat/fallback_compatibility.json) - By its name, the fallback weapon presets; not read.
- [bettercombat/server.json5](../../../../minecraft/config/bettercombat/server.json5) - Server settings. `entity_scale_attack_range_influence` is 0, where the mod has 1: [Dwindle](../../../../suite/dwindle/README.md) sets a small player's reach already, and Better Combat would shrink it a second time.
- [bettercombat/weapon_trails.json](../../../../minecraft/config/bettercombat/weapon_trails.json) - By its name, weapon trail settings; not read.

## Integration points

- **Switching it off for one player:** `CombatFlags.setAttacksDisabled(ServerPlayer, boolean)`, or the player tag `bettercombat_disabled` ([read in the jar](../../../../reference/research/2026-12-01-spike-tier-c-code-reads.md)). Heddle's planned stand-down switch needs it.
- Also has compat for Pehkui, First-person Model, Real Camera, Spell Engine and FTB Teams, which are not in the pack.

## Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: adventure, equipment, library).

## Open questions

- With [Apothic Attributes](apothic_attributes.md) installed (2026-11-27): both mods change the player's attack method (this mod the sweep flag and two calls, Apothic Attributes the two `hurt` calls) and both inject into `LivingEntity.getAttributeValue`; the pack loads with both, but how Apothic's 5% random crits and elemental damage add up with this mod's combos and dual wielding has not been worked out or tried. Details in that concept's "Integration points".

## Sources

- Installed jar `bettercombat-neoforge-2.4.0+1.21.1.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/bettercombat/client.json5`, `minecraft/config/bettercombat/fallback_compatibility.json`, `minecraft/config/bettercombat/server.json5`, `minecraft/config/bettercombat/weapon_trails.json`.
