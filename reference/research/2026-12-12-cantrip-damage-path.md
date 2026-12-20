# The damage path, Apothic Attributes, Better Combat and Curios, read for Cantrip's contract (B-148)

Read on 2026-12-12 by a `model-router:researcher` subagent of the B-148 session (Claude Code, claude-opus-5-5 delegating), for [Cantrip's contract](../../knowledge/apis/suite-cantrip.md). Read-only: the installed jars, Prism's library jars and the source clones in `reference/source/` (git-ignored, main folder only). Below is the researcher's report as it came back, with headings kept and nothing changed but this header. Nothing in it was run in the game.

Sources it names:

- `MC`: Prism's `libraries/net/minecraft/client/1.21.1-20240808.144430/client-...-srg.jar` and `-extra.jar` (Mojang names).
- `NF`: `libraries/net/neoforged/neoforge/21.1.265/neoforge-21.1.265-universal.jar` and `-client.jar`. The patched `LivingEntity` is in the NeoForge client jar; event and container classes in the universal jar. Bytecode read with `javap` from Prism's bundled JDK; offsets are into its dump of `LivingEntity` (kept in the session's scratchpad, not in the repository).
- Apothic Attributes: the installed jar's `data/` listing, matched against `reference/source/apothic_attributes` (`gradle.properties` version 2.11.0), code in `src/main/java/dev/shadowsoffire/apothic_attributes/impl/AttributeEvents.java`.
- Better Combat: `minecraft/config/bettercombat/fallback_compatibility.json` in this repository; `reference/source/bettercombat/common/src/main/java/net/bettercombat/logic/WeaponAttributesFallback.java`, `utils/PatternMatching.java` and `WeaponRegistry.java` (source clone, Yarn names; not decompiled from the installed jar); `data/bettercombat/weapon_attributes/*.json` in the installed jar.
- Curios 9.6.1: the installed jar, read with `javap`.

## 1. Installed versions (`reference/modlist.csv`, all enabled "True")

| Mod | id | Version |
|---|---|---|
| Apothic Attributes | apothic_attributes | 2.11.0 |
| Curios API | curios | 9.6.1+1.21.1 |
| LowDragLib2 | ldlib2 | 2.2.49 |
| Photon | photon | 2.2.12 |
| Multiblocked2 | mbd2 | 21.1.3 |
| Better Combat | bettercombat | 2.4.0+1.21.1 |
| playerAnimator | playeranimator | 2.0.4+1.21.1 |
| FTB Teams | ftbteams | 2101.1.12 |
| Keeper Wisps | keeper_wisps | 1.0.2+1.21.1+neoforge |
| Easy NPC | easy_npc | 7.21.0 |
| GeckoLib 4 | geckolib | 4.9.4 |
| EntityJS | entityjs | 1.5.2 |
| KubeJS | kubejs | 2101.7.2-build.381 |
| Jade | jade | 15.10.6+neoforge |
| EMI | emi | 1.1.24+1.21.1+neoforge |

- Easy NPC also installs as `easy_npc_bundle`, `easy_npc_config_ui` (both 7.21.0) and `easynpc_ftbq_compat` (1.0.2).
- Jars that declare a dependency on `ldlib2` in `META-INF/neoforge.mods.toml`: Multiblocked2 and Photon (every jar in `minecraft/mods` scanned).
- Multiblocked2's toml requires `ldlib2 [2.2.46,)` and `kilagraph [21.1.0.16,)`; Photon is optional to it, `[2.2.5,)`.
- (Added by the B-148 session, read the same day with `node tools/jar.js read ldlib2 META-INF/neoforge.mods.toml`: LDLib2 2.2.49 requires only `neoforge [21.1.216,)`; `jei` is optional.)

## 2. Vanilla `LivingEntity.hurt` (1.21.1 with NeoForge's patches)

Order:

1. `isInvulnerableTo(src)` returns false.
2. Client side returns false; dead or dying returns false.
3. If `src.is(IS_FIRE)` and the entity has fire resistance, return false.
4. NeoForge pushes a new `DamageContainer(src, amount)` and posts `CommonHooks.onEntityIncomingDamage(this, container)`. If cancelled, `hurt` returns false.
5. `amount = container.getNewDamage()`.
6. Shield: `LivingShieldBlockEvent` through `CommonHooks.onDamageBlock`, then `container.setBlockedDamage`. `blockUsingShield` runs unless the source is in `IS_PROJECTILE`. The blocked amount is subtracted.
7. If `src.is(IS_FREEZING)` and the entity type is in `freeze_hurt_extra_types`, amount x5.
8. If `src.is(DAMAGES_HELMET)` and the head slot is filled, `hurtHelmet` and amount x0.75; `container.setNewDamage(amount)`.

The hurt cooldown:

- Condition: `(float)invulnerableTime > 10.0F && !src.is(DamageTypeTags.BYPASSES_COOLDOWN)`.
  - If `amount <= lastHurt`, `hurt` returns false.
  - Otherwise `container.setReduction(Reduction.INVULNERABILITY, lastHurt)`, `actuallyHurt(src, amount - lastHurt)`, `lastHurt = amount`. Only the difference lands.
- Else branch: `lastHurt = amount`; `invulnerableTime = container.getPostAttackInvulnerabilityTicks()` (replacing vanilla's fixed 20; the container's constructor defaults it to 20); `actuallyHurt(src, amount)`; `hurtDuration = 10`, `hurtTime = 10`.
- `bypasses_cooldown` is real at 1.21.1: `DamageTypeTags.BYPASSES_COOLDOWN` is checked at the condition above. Vanilla ships no file for it (the `-extra.jar` has no `data/minecraft/tags/damage_type/bypasses_cooldown.json`), so it is empty in vanilla; Alex's Caves ships one. A mod adds its types with its own `data/minecraft/tags/damage_type/bypasses_cooldown.json` (`replace: false`).

Knockback, impact and anger:

- `NO_ANGER` guards `setLastHurtByMob`.
- `NO_IMPACT` guards `markHurt` (the velocity impact).
- `NO_KNOCKBACK` guards the whole knockback block. Inside it the direction comes from `Projectile.calculateHorizontalHurtKnockbackDirection`, else `getSourcePosition`, else random; `knockback(0.4, dx, dz)`.
- NeoForge does not change the cooldown rule except that `invulnerableTime` comes from the container.

`actuallyHurt` order:

1. `isInvulnerableTo`.
2. Armour: `getDamageAfterArmorAbsorb`, nothing when `src.is(BYPASSES_ARMOR)`; `hurtArmor`, `CombatRules.getDamageAfterAbsorb`; `setReduction(ARMOR, ...)`.
3. `getDamageAfterMagicAbsorb`: return if `BYPASSES_EFFECTS`; the Resistance effect unless `BYPASSES_RESISTANCE` (`MOB_EFFECTS` reduction); return if `BYPASSES_ENCHANTMENTS`; otherwise enchantment protection (`ENCHANTMENTS` reduction).
4. `CommonHooks.onLivingDamagePre`.
5. Absorption.
6. `combatTracker.recordDamage`, `setHealth`, `gameEvent`.
7. `onDamageTaken(container)`, then `CommonHooks.onLivingDamagePost`.

Vanilla 1.21.1 damage type tags (31 files in `data/minecraft/tags/damage_type/`): always_hurts_ender_dragons, always_kills_armor_stands, always_most_significant_fall, always_triggers_silverfish, avoids_guardian_thorns, burn_from_stepping, burns_armor_stands, bypasses_armor, bypasses_effects, bypasses_enchantments, bypasses_invulnerability, bypasses_resistance, bypasses_shield, bypasses_wolf_armor, can_break_armor_stand, damages_helmet, ignites_armor_stands, is_drowning, is_explosion, is_fall, is_fire, is_freezing, is_lightning, is_player_attack, is_projectile, no_anger, no_impact, no_knockback, panic_causes, panic_environmental_causes, witch_resistant_to, wither_immune_to; and `bypasses_cooldown` in code with no file.

Contents read: `no_knockback` includes `magic`, `generic`, `wither`, `fall`, `explosion`, `drown` and others, not `indirect_magic`, `thorns`, `player_attack` or `mob_attack`. `bypasses_armor` includes `magic`, `indirect_magic`, `generic`, `wither`, `dragon_breath`, `fall`, `freeze`, `on_fire`, `starve`, `drown`, `sonic_boom` and others. `bypasses_shield` is `#bypasses_armor` plus `falling_anvil` and `falling_stalactite`. `bypasses_invulnerability` and `bypasses_resistance` are `out_of_world` and `generic_kill`. `bypasses_effects` is `starve`; `bypasses_enchantments` is `sonic_boom`.

NeoForge's tags (`data/neoforge/tags/damage_type/`): `is_environment`, `is_magic`, `is_physical`, `is_poison`, `is_technical`, `is_wither`, `no_flinch`. `is_poison` holds `neoforge:poison`. `is_magic` = `magic`, `indirect_magic`, `thorns`, `dragon_breath`, `#is_poison`, `#is_wither`. `is_physical` = cactus, stalagmite, falling_stalactite, falling_block, falling_anvil, cramming, fly_into_wall, sweet_berry_bush, fall, sting, mob_attack, player_attack, mob_attack_no_aggro, arrow, thrown, trident, mob_projectile, sonic_boom, in_wall, generic. `is_technical` = generic_kill, outside_border, out_of_world. NeoForge also adds entries to some vanilla tags (not read in full).

## 3. NeoForge 21.1.265's damage events

- `DamageContainer`: `getOriginalDamage`, `getSource`, `setNewDamage`, `getNewDamage`, `addModifier(Reduction, IReductionFunction)`, `getBlockedDamage`, `getShieldDamage`, `setBlockedDamage`, `setPostAttackInvulnerabilityTicks(int)`, `getPostAttackInvulnerabilityTicks()`, `getReduction`, `setReduction`. `Reduction`: INVULNERABILITY, ARMOR, ENCHANTMENTS, MOB_EFFECTS, ABSORPTION, INNATE_RESISTANCE.
- `LivingIncomingDamageEvent` (cancellable): `getContainer`, `getSource`, `getAmount`, `getOriginalAmount`, `setAmount`, `addReductionModifier`, `setInvulnerabilityTicks(int)`.
- `LivingDamageEvent.Pre`: `getContainer`, `getSource`, `getNewDamage`, `getOriginalDamage`, `setNewDamage`; not cancellable.
- `LivingDamageEvent.Post`: read-only (`getNewDamage`, `getBlockedDamage`, `getShieldDamage`, `getPostAttackInvulnerabilityTicks`, `getReduction`).
- `LivingShieldBlockEvent` (cancellable).

Order: `LivingIncomingDamageEvent` before the cooldown check, the shield, freeze and helmet steps, armour, enchantments and absorption; then the shield event; then the cooldown check; then, in `actuallyHurt`, armour, effects and enchantments, `LivingDamageEvent.Pre`, absorption, `LivingDamageEvent.Post`.

Per-hit cooldown: `LivingIncomingDamageEvent.setInvulnerabilityTicks(n)` (or the container's setter) is read only in the else branch, so it applies when the hit is not itself a difference hit; default 20. A cancelled incoming event skips the cooldown logic and sets no `invulnerableTime`.

## 4. Damage types as data

- A mod registers a damage type at `data/<ns>/damage_type/<name>.json` and its own tags at `data/<ns>/tags/damage_type/` (Apothic Attributes, Create and Twilight Forest do both).
- Fields: `message_id` (required), `scaling` (`never`, `when_caused_by_living_non_player`, `always`), `exhaustion`, `effects` (`hurt` default, `thorns`, `drowning`, `burning`, `poking`, `freezing`), `death_message_type` (`default`, `fall_variants`, `intentional_game_design`).
- `DamageSource` holds one `Holder<DamageType>`, a causing entity, a direct entity and a source position; its constructors take the holder plus optional direct, causing and position. `getWeaponItem()` exists.

## 5. Apothic Attributes 2.11.0

Damage types (`apothic_attributes:`): bleeding (scaling never, exhaustion 0.1), cold_damage (when caused by living non-player, 0.1), current_hp_damage (never, 0.3), detonation (never, 0.2), fire_damage (when caused by living non-player, 0.1).

Tags: `apothic_attributes:cannot_critically_strike` = `[current_hp_damage, #bypasses_invulnerability]`; `apothic_attributes:is_non_physical` = `[#neoforge:is_magic, #neoforge:is_poison, #neoforge:is_wither, #is_fire, #is_explosion, #is_lightning, #is_freezing]`; it adds detonation, fire_damage and cold_damage to `neoforge:is_magic`, current_hp_damage to `neoforge:is_physical`, and bleeding, detonation, fire_damage and cold_damage to `minecraft:bypasses_armor`. (One file's pairing of name and contents was taken from the printed order, not re-checked per file.)

Handlers in `AttributeEvents.java` (NeoForge bus):

- `projDmg`, `LivingIncomingDamageEvent` at HIGHEST (line 284): if `src.getDirectEntity() instanceof Projectile && src.getEntity() instanceof LivingEntity`, the amount is multiplied by the owner's `PROJECTILE_DAMAGE` attribute (default 1.0, range 0 to 10), whatever the damage type, a mod's own `Projectile` subclass included.
- `dodge`, `LivingIncomingDamageEvent` at HIGH (line 296): cancels when the direct entity is a player within interaction range or a mob within melee range and the target's `DODGE_CHANCE` roll succeeds (default 0). A direct entity that is neither (a spell entity) is not dodged there. A second handler on `ProjectileImpactEvent` at HIGH (line 320) cancels a projectile's impact on a living entity when the roll succeeds.
- `apothCriticalStrike`, `LivingIncomingDamageEvent` at HIGH (line 193): the causing entity must be living and the source not in `cannot_critically_strike`; base `CRIT_CHANCE` 0.05. So any spell damage with a living causing entity can crit unless its type is in that tag.
- `meleeDamageAttributes`, `LivingIncomingDamageEvent` at LOWEST (line 153): extra current-health, fire and cold hits only when the direct entity is living and `isPhysicalDamage(src)` (`neoforge:is_physical` and not `is_non_physical`). Life steal and overheal (`LivingDamageEvent.Post`) and `recordPreDamageHealth` (`Pre`, LOWEST) use the same test.
- Armour and protection by mixins: `CombatRulesMixin` replaces `getDamageAfterAbsorb`, `LivingEntityMixin` redirects `getDamageAfterMagicAbsorb`; the armour formula applies to everything not in `bypasses_armor`. Protection is 2.5% a point, capped at 85% (overridable by a config expression, not read), and still skipped by `bypasses_enchantments` and `bypasses_effects`. Armour of 0 or less multiplies damage up (`negativeArmorFactor`).
- To make a mod's type count as magic and non-physical: put it in `neoforge:is_magic` (enough, since `is_non_physical` includes it and the type is not in `is_physical`). To stop crits: `apothic_attributes:cannot_critically_strike`. To skip armour: `minecraft:bypasses_armor`. Whether `#neoforge:is_magic` matters to Apothic anywhere else was not read.

## 6. Better Combat 2.4.0

In `minecraft/config/bettercombat/fallback_compatibility.json` (first match wins): `"battlestaff|battle_staff"` maps to `bettercombat:battlestaff` (10th entry, before `staff`); `"staff|wand|sceptre|stave|rod"` maps to `bettercombat:wand`; the top-level `blacklist_item_id_regex` is `"pickaxe"`; later `"mace|hammer|flail"` → `mace`, `"axe"` → `axe`, `"sword|blade"` → `sword`; `ranged_weapons` covers only `two_handed_crossbow` and `two_handed_bow`.

Mechanism (`WeaponAttributesFallback.java`, source clone): blacklisted IDs are skipped; items whose default attribute modifiers hold `GENERIC_ATTACK_DAMAGE` use the fallback list; ranged weapon items use `ranged_weapons`; anything else is skipped. The regex is matched case-insensitively with `find()` (a substring) against the full `namespace:path`. For each entry in order, if the item has no attributes yet and the regex matches, it is registered and the loop stops.

Overrides (`WeaponRegistry.java`): a data file `data/<ns>/weapon_attributes/<item_path>.json` registers by item ID, and the fallback skips an item already registered; a stack with the `WEAPON_PRESET_ID` component gets that preset first; a container's `parent` is resolved.

`wand.json` (installed jar): `range_bonus` -0.5, category `wand`, no `two_handed` key (one-handed), one attack (`FORWARD_BOX`, damage multiplier 1, upswing 0.5, animation `bettercombat:one_handed_stab`, sound `bettercombat:wand_swing`). For comparison `staff.json` is two-handed with three attacks, range bonus +0.25; `battlestaff.json` two-handed, six attacks, +0.5. In this pack's config a plain `staff` match goes to `wand`; whether the pack changed that from the mod's default was not checked.

## 7. Curios 9.6.1

- `CuriosApi.getCuriosInventory(LivingEntity)` returns `Optional<ICuriosItemHandler>`; also `getCurio(ItemStack)`, `isStackValid(SlotContext, ItemStack)`, `getSlot(String)`, `getSlots()`. Capabilities in `CuriosCapability`: `INVENTORY`, `ITEM_HANDLER`, `ITEM`.
- `ICuriosItemHandler`: `getCurios()` (`Map<String, ICurioStacksHandler>`), `getStacksHandler(String)`, `getEquippedCurios()`, `isEquipped(...)`, `findFirstCurio(...)`, `findCurios(...)`, `findCurio(String, int)`, `getWearer()`.
- Events (`top.theillusivec4.curios.api.event`): `CurioChangeEvent extends LivingEvent` with `(LivingEntity, String identifier, int slotIndex, ItemStack from, ItemStack to)` and getters; `CurioCanEquipEvent`, `CurioCanUnequipEvent`, `CurioAttributeModifierEvent`, `CurioDropsEvent`, `DropRulesEvent`, `SlotModifiersUpdatedEvent`.

## Not confirmed

- Where `neoforge:no_flinch` is consumed.
- Whether `kilagraph` is in `reference/modlist.csv`.
- Whether the cancelled-incoming branch pops the container.
- Whether other installed mods add entries to `bypasses_cooldown` (only the source clones were listed).
- The name of Apothic's armour and protection expression setting.
- `CurioCanUnequipEvent`'s constructor and which bus the Curios events are posted on.
