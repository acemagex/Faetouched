---
type: Mod
title: Apothic Attributes
description: Adds 22 combat and utility attributes with working effects, an attributes screen, and its own armour and protection formulas.
resource: https://modrinth.com/mod/DGaH8Rh0
tags: [gear-magic, adventure, equipment, library]
mods: { apothic_attributes: "2.11.0" }
integrates: [curios, jei]
testpack: full
status: stable
generated: { by: claude-code/claude-fable-5-2, at: 2026-11-28T06:48:30Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/ApothicAttributes-1.21.1-2.11.0.jar
    title: Installed jar (SHA-512 equal to Prism's index entry), META-INF/neoforge.mods.toml, apothic_attributes.mixins.json, the data folder, the English language file and the compat class names, read 2026-11-27
  - id: research
    resource: ../../reference/research/2026-11-27-apothic-mods.md
    title: "Research note of 2026-11-27: Apothic Attributes 2.11.0 read in its jar and its published source jar, and checked against the pack's jars"
  - id: cfg
    resource: ../../minecraft/config/apotheosis/apothic_attributes.cfg
    title: The config file as the first launch wrote it (2026-11-27), every key at its default
  - id: afix
    resource: ../../minecraft/config/attributefix/apothic_attributes/
    title: The 21 range files AttributeFix wrote for this mod's attributes on the first launch
  - id: log
    resource: ../../minecraft/logs/latest.log
    title: Game log of the first launch with the mod, 2026-11-27 23:24 (not in git)
  - id: modrinth
    resource: https://modrinth.com/mod/apothic-attributes
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/apotheosis/apothic_attributes.cfg, ../../minecraft/config/attributefix/apothic_attributes/]
---

# What it adds

By Shadows_of_Fire, MIT in the jar; its own description: "A library mod providing Attributes and related things".[^jar] It registers no items, blocks, fluids or entities.[^meta] Everything below about behaviour is what the code says ([the research note](../../reference/research/2026-11-27-apothic-mods.md)); only loading has been seen in game.

**22 attributes on every living entity.**[^research] The IDs are confirmed by the range files AttributeFix wrote for them and by this mod's config.[^afix][^cfg] "Percent" means 1.0 = 100%.

| ID | Kind | Default | Range | What it does |
|---|---|---|---|---|
| `apothic_attributes:armor_pierce` | number | 0 | 0 to 1000 | Subtracts this much of the target's armour before the armour formula |
| `apothic_attributes:armor_shred` | percent | 0 | 0 to 2 | Removes this share of the target's armour first |
| `apothic_attributes:arrow_damage` | percent | 1 | 0 to 10 | Multiplies an arrow's base damage when the owner fires it (tridents count as arrows) |
| `apothic_attributes:arrow_velocity` | percent | 1 | 0 to 10 | Multiplies an arrow's speed, and so its damage |
| `apothic_attributes:cold_damage` | number | 0 | 0 to 1000 | Extra magic damage on melee hits that also slows the target |
| `apothic_attributes:crit_chance` | percent | 0.05 | 0 to 10 | Chance that any damage dealt by this entity is multiplied by its crit damage; above 100% it can crit more than once |
| `apothic_attributes:crit_damage` | percent | 1.5 | 1 to 100 | The multiplier for those crits; vanilla jump crits use the larger of this and their own 1.5 |
| `apothic_attributes:current_hp_damage` | percent | 0 | 0 to 1 | Extra physical damage on melee hits equal to this share of the target's current health |
| `apothic_attributes:dodge_chance` | percent | 0 | 0 to 1 | Chance to cancel a melee hit from within reach, or a projectile impact |
| `apothic_attributes:draw_speed` | percent | 1 | 0 to 4 | How fast bows, crossbows and tridents charge (players only) |
| `apothic_attributes:experience_gained` | percent | 1 | 0 to 1000 | Multiplies experience from mob kills and broken blocks |
| `apothic_attributes:fire_damage` | number | 0 | 0 to 1000 | Extra magic damage on melee hits that also sets the target on fire |
| `apothic_attributes:ghost_health` | number | 0 | 0 to 1000 | Nothing: no handler exists, and its description in the language file is "Not Yet Implemented" |
| `apothic_attributes:healing_received` | percent | 1 | 0 to 1000 | Multiplies all healing the entity receives; at 0 healing is cancelled |
| `apothic_attributes:life_steal` | percent | 0 | 0 to 10 | Heals the attacker by this share of physical damage dealt |
| `apothic_attributes:mining_speed` | percent | 1 | 0 to 10 | Multiplies block breaking speed |
| `apothic_attributes:overheal` | percent | 0 | 0 to 10 | Turns this share of physical damage dealt into absorption hearts |
| `apothic_attributes:projectile_damage` | percent | 1 | 0 to 10 | Multiplies damage from any projectile this entity owns |
| `apothic_attributes:prot_pierce` | number | 0 | 0 to 34 | Subtracts this many of the target's protection-enchantment points |
| `apothic_attributes:prot_shred` | percent | 0 | 0 to 0.9 | Removes this share of the target's protection points first |
| `apothic_attributes:elytra_flight` | on/off | off | | On means the entity can glide as if wearing an elytra; the vanilla elytra item gets a modifier that turns it on in the chest slot |
| `apothic_attributes:cooldown_reduction` | percent | 0 | -10 to 0.95 | Shortens cooldowns that other mods track through this mod's cooldown helper |

At their defaults only `crit_chance` and `crit_damage` change anything.[^research]

- **Seven effects:** bleeding (1 + level damage every two seconds, ignoring armour), detonation (on expiry, damage from the target's remaining fire time), grievous (-40% healing a level), knowledge (more experience; the multiplier is a config key), sundering (+20% damage taken a level, the reverse of Resistance), vitality (+20% healing a level) and flying (creative flight).[^research][^jar]
- **Potions with brewing recipes:** 37 recipe files in `data/apothic_attributes/brewing_mixes/` (Placebo's format) for Resistance, Absorption, Haste, Mining Fatigue, Wither, Sundering, Ancient Knowledge, Bursting Vitality, Grievous Wounds, Levitation and **Flying**: slow falling, then levitation, then flying with `minecraft:popped_chorus_fruit`, with long and extra-long steps (up to 30 minutes of creative flight, by the note).[^jar][^research] The log shows Placebo registering all 37.[^log]
- **Five damage types** (`bleeding`, `cold_damage`, `current_hp_damage`, `detonation`, `fire_damage` under `apothic_attributes:`) and two damage-type tags of its own, `cannot_critically_strike` and `is_non_physical`; it also adds entries to `#minecraft:bypasses_armor`, `#neoforge:is_magic` and `#neoforge:is_physical` (damage-type tags, which the dumps don't hold).[^jar]
- **An attributes screen** behind a button in the inventory, merged attribute tooltips on items, and description tooltips on potions.[^research]
- **A command,** `/apoth add_bonus_modifier` (permission level 2), and an item component `apothic_attributes:bonus_stack_attribute_modifiers` that puts extra modifiers on one stack, with slot groups that can include Curios slots (its JSON shape has not been read).[^research][^jar]
- **No worldgen, loot or structures.**[^jar]

# What it changes just by being installed

From [the research note](../../reference/research/2026-11-27-apothic-mods.md), read in the source; none of it has been measured in game.[^research]

| Change | Where | Can it be undone? |
|---|---|---|
| Armour formula becomes `a / (a + armor)` with a = 10 for hits under 20 damage; toughness no longer reduces damage, it only resists armour pierce and shred. No cap at 20 armour points | `CombatRulesMixin` overwrites both methods of vanilla `CombatRules` | Yes: key `Armor Formula` (group `combat_rules`); the config comment gives vanilla's expression. A custom expression is evaluated by an expression engine on every hit, which the source calls far slower than the built-in code |
| Protection enchantments: 2.5% a point up to 85% (vanilla 4% up to 80%) | same | Yes: key `Protection Formula` |
| **5% chance of x1.5 damage on every hit by any living attacker**, mob or player, melee or ranged | `AttributeEvents.apothCriticalStrike` | No config key; three ways out, **none tested** (next section) |
| Vanilla jump crits use `crit_damage` if it is higher than 1.5 | `vanillaCritDmg` | Only matters once something raises the attribute |
| Fall damage scales with the gravity attribute | `EntityMixin` | No. No effect at default gravity |
| A sneaking player never steps down more than 0.6 blocks at an edge, whatever their step height | `PlayerMixin` | No |
| Thrown tridents deal their base damage x4 instead of a fixed 8 | `ThrownTridentMixin` | No. Same 8 at defaults |
| Mobs' follow range is re-read on every target search, so follow-range modifiers work at once; Blindness cuts follow range by 75% | `NearestAttackableTargetGoalMixin`; the mod's init | No |
| Any chest item that does not decide for itself can glide when the wearer has `elytra_flight` | `IItemExtensionMixin` overwrites two default methods of NeoForge's `IItemExtension` | No |
| Sundering is wired into the Resistance calculation | `LivingEntityMixin` | No. Does nothing without the effect |
| Attributes button and screen, potion tooltips, merged attribute tooltips | client classes | Button and potion tooltips: config. Merged tooltips: no key |
| New potions and their brewing recipes, the Flying potion among them | registered in code; the recipes are data | The recipes are one JSON file each; whether a datapack override can remove one is untested. The potions stay registered |

Two worked examples of the armour change, by arithmetic from the two formulas (not measured): a 10-damage hit on full iron (15 armour) is reduced by 40% in vanilla and 60% here; on full diamond (20 armour, 8 toughness) by 70% in vanilla and 67% here. Four pieces of Protection IV (16 points) block 64% in vanilla and 40% here.[^research]

**Mixins** (the installed jar's list): `CombatRules`, `Entity`, `IItemExtension`, `LivingEntity`, `NearestAttackableTargetGoal`, `Player`, `ThrownTrident`; client: `AbstractContainerScreen`.[^jar]

## The random critical hits: three ways out, none tested

There is no config key for the 5% base chance. The research note found three routes in the code:[^research]

1. **Base value 0 per entity.** `crit_chance` is an ordinary attribute with base 0.05, so setting its base to 0 on an entity ends it for that entity: [EntityJS](/mods/entityjs.md)'s attribute events, [AttributeSetter](/archive/mods-legacy/attributesetter.md)'s datapack entries, or a script on entity join.
2. **Cap `crit_damage` at 1.0 through AttributeFix.** The crit loop only runs while `crit_damage` is above 1.0. [AttributeFix](/archive/mods-legacy/attributefix.md) has written `minecraft/config/attributefix/apothic_attributes/crit_damage.json` (now `modify_range: false`, min 1.0, max 100.0):[^afix] a maximum of 1.0 with `modify_range: true` would switch random crits off for everything while vanilla jump crits keep their x1.5. It would also make any gear bonus to crit damage useless.
3. **Tag the damage types.** Damage types in `apothic_attributes:cannot_critically_strike` never crit (it ships holding `apothic_attributes:current_hp_damage` and `#bypasses_invulnerability`):[^jar] a datapack tag file can add the attack damage types.

# Role in the pack

Adopted for general use, as a lever for how combat and gear feel (the author's call, 2026-11-27); the author installed it with [Placebo](/archive/mods-legacy/placebo.md) the same day. Nothing in the pack uses its attributes yet, and how it is set up (the two formulas, the random crits, the Flying potion) is not decided: every config key is at its default.[^cfg]

It is also one of the two libraries Gateways to Eternity needs, but that is not why it is here: the claim raids are to be built in KubeJS, not on Gateways (the author's call, 2026-11-27). Apotheosis and Apothic Combat, read in the same research note, are not installed and nothing is decided about them.

What it offers the pack, from the research note: attribute IDs work anywhere vanilla takes one (the `attribute_modifiers` item component, mob NBT, `/attribute`, Curios), so a metal tier, a trinket or a mob can be given pierce, life steal, dodge or elemental damage as plain data, with tooltips; and armour above 20 points keeps counting, which vanilla's formula stops.[^research]

# Dependencies

- **Requires:** [Placebo](/archive/mods-legacy/placebo.md) 9.9.0 or newer (installed: 9.9.4), NeoForge 21.1.235 or newer (the pack's is 21.1.265).[^jar]
- **Optional / integrates with:** [Curios](/mods/curios.md), [JEI](/archive/mods-legacy/jei.md).[^jar]

# Config

- [apotheosis/apothic_attributes.cfg](../../minecraft/config/apotheosis/apothic_attributes.cfg): the mod writes its file into an `apotheosis` folder though Apotheosis is not installed. All at defaults.[^cfg]
  - `general`: `Enable Attributes GUI` (true), `Enable Potion Tooltips` (true), both client-side; `Hidden Attributes`, a list of attribute IDs, `namespace:*` wildcards and `!` negations hidden from the screen (default: two NeoForge attributes, `elytra_flight` and `ghost_health`).
  - `effects`: `Ancient Knowledge Multiplier` (4.0, synced).
  - `client`: the button's anchor point and X and Y offsets (`top_right`, -3, 3).
  - `combat_rules`: `Protection Formula` (`1 - min(0.025 * protPoints, 0.85)`), `A-Value Formula` (`if(damage < 20, 10, 10 + (damage - 20) / 2)`), `Armor Formula` (`a / (a + armor)`; the comment gives vanilla's: `1 - min(max(armor - damage / (2 + toughness / 4), armor / 5), 20) / 25`), `Armor Toughness Formula` (`min(toughness * 0.02, 0.6)`) and `Negative Armor Factor` (0.015). The formulas are EvalEx expressions.
- [attributefix/apothic_attributes/](../../minecraft/config/attributefix/apothic_attributes/): AttributeFix's 21 range files for this mod's ranged attributes (`elytra_flight` is on/off, so it has none), each `modify_range: false`, so they change nothing as written.[^afix]

# Integration points

- [Curios](/mods/curios.md): compat classes (`CuriosCompat`, `CurioEquipmentSlot`); by the research note it reads Curios modifiers into its attributes screen and bridges its stack-modifier event to Curios' modifier event.[^jar][^research]
- [JEI](/archive/mods-legacy/jei.md): a JEI plugin class (`AttributesJEIPlugin`); what it adds has not been read.[^jar]
- Checked against the pack's jars by the research note (shared mixin targets, none expected to fail; the pack has since loaded with all of them, with no mixin failure in the log):[^research][^log]
  - [KubeJS](/mods/kubejs.md) injects into the same two `IItemExtension` methods this mod overwrites (`canElytraFly`, `elytraFlightTick`).
  - [Better Combat](/mods/bettercombat.md) changes calls in the player's attack method where this mod wraps the two `hurt` calls; how the 5% crits, elemental damage and dual wielding add up was not worked out.
  - [AttributeFix](/archive/mods-legacy/attributefix.md): no overlap in code; it writes a range file for each of this mod's attributes (above).
  - [Caelus](/archive/mods-legacy/caelus.md), [Icarus](/mods/icarus.md) and Icarus Rewinged: no shared target; `elytra_flight` is a second, independent "can glide" attribute beside Caelus's.
  - Alex's Mobs' and BCLib's elytra items decide for themselves, so the new attribute is ignored for them.
  - Rolling Down in the Deep, Critters and Companions and Mowzie's Mobs touch the same methods or the vanilla crit event at other points; no clash found.
- The pack's own scripts deal damage in two places. The gas script uses a fire-type damage type with no attacker, so no crit can apply there, but the armour formula changes how much armour blocks of it.[^research] The EntityJS smoke flyer (summon-only, `minecraft/kubejs/startup_scripts/smoke_entities.js`) passes a hit on its tail on to its body with the original damage source, attacker included, so a random crit could roll on the passed-on hit too (read from the script, not tested; the research note missed this script). No pack script reads or sets attributes.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (a gameplay change with no content).

# Open questions

- **Seen in game so far: only that it loads.** The pack started with it on 2026-11-27 (23:24) and a world opened; the log has no mixin failure, AttributeFix wrote its range files, and Placebo registered the 37 brewing recipes.[^log] No behaviour (armour, crits, gliding, the screen) has been checked.
- For the author to decide: vanilla's armour and protection formulas or the new ones; whether the random crits stay, and by which of the three routes they go; whether the Flying potion's recipe stays, beside the pack's wings, jetpacks and gliders.
- Untested: the three crit routes; whether a datapack can remove a brewing recipe; a KubeJS `NativeEvents` listener for the mod's `StackAttributeModifiersEvent`; gliding with every flight item now that a second glide attribute exists; what the attributes button looks like beside the Curios button.
- Not read: the JSON shape of the bonus-modifier item component; what the JEI plugin adds; AttributeSetter's datapack format (its concept).
- The research note read the mod's published source jar and compared only the attribute list with the class file line by line.

[^jar]: Installed jar `ApothicAttributes-1.21.1-2.11.0.jar` (its SHA-512 equals the hash in `minecraft/mods/.index/apothic-attributes.pw.toml`): neoforge.mods.toml (author, licence, dependencies), apothic_attributes.mixins.json, the `data/` folder (37 brewing mixes, five damage types, the tag files), the English language file's effect keys, and the class names under `compat/` and `commands/`; `bonus_stack_attribute_modifiers` found in `api/ALObjects$Components`.
[^research]: `reference/research/2026-11-27-apothic-mods.md`, sections "Apothic Attributes 2.11.0" and "Against the installed pack": read in the jar and the published source jar of this version, nothing run in game.
[^cfg]: `minecraft/config/apotheosis/apothic_attributes.cfg`, as written by the first launch.
[^afix]: `minecraft/config/attributefix/apothic_attributes/`: 21 files named after the attributes; `crit_damage.json` read.
[^log]: `minecraft/logs/latest.log` of 2026-11-27 23:24: the mod list, no mixin apply failure, Placebo's "Registered 37 brewing_mixes".
[^modrinth]: Modrinth project summary for apothic-attributes, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, data namespaces, registry counts (none).
