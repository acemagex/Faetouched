---
title: Apothic Attributes
summary: Adds 22 combat/utility attributes, 7 effects, 37 brewing mixes (incl. Flying), an attributes GUI, and custom armour/protection/crit formulas (2.11.0).
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/apotheosis/apothic_attributes.cfg
  - minecraft/config/attributefix/apothic_attributes/**
relates_to:
  - knowledge/technical/mods/mobs-and-combat/bettercombat.md
  - knowledge/technical/mods/core-and-tooling/entityjs.md
---

# Apothic Attributes

**Mod ID:** `apothic_attributes` `2.11.0` (by Shadows_of_Fire, MIT; requires [Placebo](../../../archive/mods-legacy/placebo.md) `9.9.4`). Registers no items, blocks, fluids, entities, worldgen, or structures.

## Role in Faetouched

Adopted as a general combat/gear tuning lever (2026-11-27): its attributes work anywhere vanilla accepts attribute IDs (`attribute_modifiers` item components, mob NBT, `/attribute`, Curios), allowing gear tiers, trinkets, and mobs to use pierce, life steal, dodge, or elemental damage purely via data, and letting armour keep scaling past vanilla's 20-point cap. Claim raids use KubeJS rather than Gateways to Eternity. Apotheosis and Apothic Combat are not installed. No pack script or item uses its attributes yet, and all config keys remain at defaults.

## Attributes (22, on every living entity)

Percent attributes use `1.0 = 100%`. At default base values only `crit_chance` and `crit_damage` alter gameplay.

| Attribute (`apothic_attributes:`) | Kind | Default | Range | Effect |
|---|---|---|---|---|
| `armor_pierce` | flat | `0` | `0..1000` | Subtracts flat armour before the armour formula |
| `armor_shred` | pct | `0` | `0..2` | Removes a fraction of target armour first |
| `arrow_damage` | pct | `1` | `0..10` | Multiplies fired arrow/trident base damage |
| `arrow_velocity` | pct | `1` | `0..10` | Multiplies arrow launch velocity |
| `cold_damage` | flat | `0` | `0..1000` | Bonus magic melee damage + slowness |
| `crit_chance` | pct | `0.05` | `0..10` | Chance any dealt damage multiplies by `crit_damage` (multi-crits > 100%) |
| `crit_damage` | pct | `1.5` | `1..100` | Crit multiplier; vanilla jump crits take `max(1.5, crit_damage)` |
| `current_hp_damage` | pct | `0` | `0..1` | Bonus physical melee damage = share of target's current HP |
| `dodge_chance` | pct | `0` | `0..1` | Chance to negate in-reach melee or projectile hits |
| `draw_speed` | pct | `1` | `0..4` | Bow/crossbow/trident charge speed (players only) |
| `experience_gained` | pct | `1` | `0..1000` | Multiplies mob and block XP |
| `fire_damage` | flat | `0` | `0..1000` | Bonus magic melee damage + ignition |
| `ghost_health` | flat | `0` | `0..1000` | Unimplemented (no handler; lang reads "Not Yet Implemented") |
| `healing_received` | pct | `1` | `0..1000` | Multiplies all incoming healing (`0` cancels healing) |
| `life_steal` | pct | `0` | `0..10` | Heals attacker by share of physical damage dealt |
| `mining_speed` | pct | `1` | `0..10` | Multiplies block-break speed |
| `overheal` | pct | `0` | `0..10` | Converts share of physical damage dealt into absorption hearts |
| `projectile_damage` | pct | `1` | `0..10` | Multiplies damage of all owned projectiles |
| `prot_pierce` | flat | `0` | `0..34` | Subtracts protection-enchantment points |
| `prot_shred` | pct | `0` | `0..0.9` | Removes a fraction of protection points first |
| `elytra_flight` | bool | off | — | Enables elytra gliding; vanilla elytra grants it in chest slot |
| `cooldown_reduction` | pct | `0` | `-10..0.95` | Shortens cooldowns tracked via its cooldown helper |

### Effects, Potions, Damage Types & Extras
- **7 effects:** Bleeding (`1 + level` armour-ignoring damage / 2 s), Detonation (expiry damage from remaining fire ticks), Grievous (`-40%` healing/level), Knowledge (XP boost, default `4.0x`), Sundering (`+20%` damage taken/level), Vitality (`+20%` healing/level), Flying (creative flight).
- **37 brewing mixes** (`data/apothic_attributes/brewing_mixes/`, Placebo format): Resistance, Absorption, Haste, Mining Fatigue, Wither, Sundering, Ancient Knowledge, Bursting Vitality, Grievous Wounds, Levitation, and **Flying** (Slow Falling → Levitation → Flying via `minecraft:popped_chorus_fruit`, up to 30 min).
- **5 damage types:** `bleeding`, `cold_damage`, `current_hp_damage`, `detonation`, `fire_damage`, plus tags `cannot_critically_strike` and `is_non_physical`.
- **UI & commands:** Inventory attributes screen button, merged attribute tooltips, potion tooltips, `/apoth add_bonus_modifier` (perm 2), and item component `apothic_attributes:bonus_stack_attribute_modifiers` (supports Curios slots).

## Passive Vanilla Changes (Just By Being Installed)

Read from source (`reference/research/2026-11-27-apothic-mods.md`; mixins target `CombatRules`, `Entity`, `IItemExtension`, `LivingEntity`, `NearestAttackableTargetGoal`, `Player`, `ThrownTrident`, `AbstractContainerScreen`):

| Change | Configurable? |
|---|---|
| **Armour formula:** `a / (a + armor)` (`a = 10` below 20 dmg, no 20-point cap; toughness resists pierce/shred instead of flat DR). Example at 10 dmg: full iron blocks 60% vs vanilla 40%; full diamond blocks 67% vs 70%. | Yes (`combat_rules.Armor Formula`; EvalEx custom expressions are slower than built-in code) |
| **Protection formula:** `2.5%/pt` up to `85%` (vanilla `4%/pt` up to `80%`; Prot IV×4 blocks 40% vs 64%). | Yes (`combat_rules.Protection Formula`) |
| **5% random `1.5x` critical hits on every living attacker's hit** (mob or player, melee or ranged). | No config key; 3 untested workarounds below |
| Sneaking clamps step-down to `0.6` blocks; fall damage scales with gravity (no change at normal gravity); thrown tridents deal `4x` their base damage (still 8 by default); mob follow range updates dynamically (Blindness `-75%`); chest items glide under `elytra_flight`; Sundering wired into Resistance (does nothing until something gives Sundering). | No |

### Disabling Random Crits (3 Untested Routes)
1. **Set `crit_chance` base to `0`** per entity via [EntityJS](../core-and-tooling/entityjs.md), AttributeSetter datapacks, or entity-join KubeJS script.
2. **Cap `crit_damage` max to `1.0`** via AttributeFix (`minecraft/config/attributefix/apothic_attributes/crit_damage.json` `modify_range: true`) — disables random crits globally while preserving vanilla `1.5x` jump crits, but disables gear crit-damage bonuses.
3. **Tag attack damage types** into `apothic_attributes:cannot_critically_strike`.

## Config & Integrations

- **`minecraft/config/apotheosis/apothic_attributes.cfg`:** `general` (`Enable Attributes GUI`, `Enable Potion Tooltips`, `Hidden Attributes`), `effects.Ancient Knowledge Multiplier` (`4.0`), `client` button anchor, and `combat_rules` EvalEx formulas. All at defaults.
- **`minecraft/config/attributefix/apothic_attributes/`:** 21 range files (all `modify_range: false`).
- **Curios & JEI:** Reads Curios modifiers into the attributes screen; ships `AttributesJEIPlugin`.
- **Shared mixin audit (loaded cleanly):** [KubeJS](../core-and-tooling/kubejs.md) (`IItemExtension` elytra methods); [Better Combat](bettercombat.md) (player attack/hurt wrapping — interaction with 5% crits & dual wielding unchecked); Caelus/Icarus (`elytra_flight` is independent of Caelus); BCLib elytras self-manage; disabled `Critters and Companions` noted only for historical audit.
- **Pack scripts:** Gas fire damage has no attacker (no crits, but armour formula applies).

## Test Pack

`full` — no blocks, items, fluids, entities, or worldgen (`reference/testpack-tiers.json`).

## Open Questions

- **Author decisions pending:** Keep new armour/protection formulas or revert to vanilla; keep or disable 5% random crits (and which route); keep or remove the Flying potion recipe alongside wings/jetpacks/gliders.
- **In-game checks pending:** Only mod boot has been verified; test armour, crits, gliding with all flight items, Curios button overlap, datapack removal of Placebo brewing mixes, and KubeJS `NativeEvents` on `StackAttributeModifiersEvent`.

## Sources

- Installed jar `ApothicAttributes-1.21.1-2.11.0.jar`, `reference/research/2026-11-27-apothic-mods.md`, `minecraft/config/apotheosis/apothic_attributes.cfg`, `minecraft/config/attributefix/apothic_attributes/`.
- Archived full v1 note: [archive/v1-snapshots/mods/apothic_attributes.md](../../../archive/v1-snapshots/mods/apothic_attributes.md).
