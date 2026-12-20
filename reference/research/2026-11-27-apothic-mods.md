# Apotheosis, Apothic Attributes and Apothic Combat (2026-11-27)

Research for the author's interest in Apothic Attributes as a lever for how combat and gear feel, widened to the Apotheosis family. None of these mods is installed, nothing here is decided, and **nothing was run in game**: every statement about behaviour is what the code or data says.

How to read the sources: **jar** means read in the mod's jar with `node tools/jar.js`; **source** means read in the `-sources.jar` that the author publishes beside each jar on Modrinth (same version, same CDN; Apothic Attributes' attribute list was compared with the class file and matched, the others were not compared line by line); **page** means a field or text from Modrinth's API. Each jar was found through Modrinth's API (`/v2/project/<slug>/version`, NeoForge and 1.21.1), downloaded from its CDN into its own scratch folder for reading only, and its SHA-512 matched the API's. Checks against the pack were made in the jars in `minecraft/mods/`.

## Recommendation in short

- **Apothic Attributes with Placebo is the only part worth a closer look**, and mostly as one decision with Gateways to Eternity (the claim-raid note): Gateways needs exactly these two, so if Gateways goes in, Apothic Attributes is in the pack anyway and the question becomes how to set it up. It gives 22 working combat attributes that plain item components, mob NBT and Curios can use. Its forced changes can nearly all be neutralised (table below), the random critical hits included.
- **Apotheosis itself fits the pack poorly.** It is a random-loot layer (affixes, rarities, gems, bosses, world tiers) that puts gear into every chest and mob drop, adds spawner rooms and towers to worldgen, and runs its own progression beside the pack's stages and quests. Everything is data, so it could be cut down, but that is hundreds of files of work against the mod's grain.
- **Apothic Combat is not a combat mod.** It is an 11 KB tooltip patch for packs that run Apotheosis and Better Combat together. It only matters if Apotheosis goes in.
- Apothic Enchanting and Apothic Spawners (the split-off modules) are optional and each collides with something the pack has (Easy Anvils and AStages' enchanting hook; the pack's spawn and structure work).

## The builds

All seen through Modrinth's API on 2026-11-27 (page), dependencies from each jar's `META-INF/neoforge.mods.toml` (jar).

| Mod (mod ID) | Newest 1.21.1 NeoForge file | Needs | Optional | Licence in the jar |
|---|---|---|---|---|
| Placebo (`placebo`) | 1.21.1-9.9.4, 2026-10-13 | NeoForge 21.1.187 or newer | none | MIT |
| Apothic Attributes (`apothic_attributes`) | 1.21.1-2.11.0, 2026-09-29 | Placebo 9.9.0+, NeoForge 21.1.235+ | Curios (page; a compat class in the jar) | MIT (Modrinth's field says All Rights Reserved) |
| Apotheosis (`apotheosis`) | 1.21.1-8.9.0, 2026-09-27 | Placebo 9.9.2+, Apothic Attributes 2.10.0+, NeoForge 21.1.235+ | Apothic Spawners 1.4.0+, Apothic Enchanting 1.6.2+, Curios 9.5.1+, Gateways 5.1.0+ (jar); Patchouli, Twilight Forest and GameStages are tested with `isLoaded` (source); JEI, Jade, Enchantment Descriptions, Max Health Fix (page) | "MIT License (code) / All Rights Reserved (assets)" |
| Apothic Combat (`apothiccombat`) | 1.2.1+1.21.1, 2025-01-19 | Apotheosis (any version), Better Combat 2.1.3+ | none | "All Rights Reserved" (Modrinth's field says MIT) |
| Apothic Enchanting (`apothic_enchanting`) | 1.21.1-1.6.4, 2026-10-08 | Placebo 9.9.0+, Apothic Attributes 2.4.0+ | none | MIT |
| Apothic Spawners (`apothic_spawners`) | 1.21.1-1.4.0, 2026-07-20 | Placebo 9.9.0+ | none | MIT |

- **Apothic Combat exists for 1.21.1 NeoForge**: four files, all NeoForge 1.21.1, the last from January 2025.
- Against `reference/modlist.csv`: installed already are Better Combat 2.4.0, Curios 9.6.1, Patchouli, JEI, Jade, Enchantment Descriptions, Twilight Forest and the pack's NeoForge 21.1.265. **Missing are only Placebo and Apothic Attributes** (and Max Health Fix, optional: Apotheosis carries a copy of its fix). GameStages is not installed; the pack's stage mod is AStages, which Apotheosis does not know.
- Modrinth's dependency field for Apotheosis lists Patchouli, Apothic Spawners and Apothic Enchanting as required; the jar marks the last two optional and tests for Patchouli at run time. The jar is what the loader enforces.
- All of them are needed on client and server (page, and jar: they register synced attributes, registries and network payloads).

## Apothic Attributes 2.11.0

### The attributes (source, `api/ALObjects.java`; matched against the class file)

All 22 are added to every living entity type (`EntityAttributeModificationEvent`, source). "Percent" is NeoForge's `PercentageAttribute` (1.0 = 100%).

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
| `apothic_attributes:ghost_health` | number | 0 | 0 to 1000 | Nothing: no handler exists, and its description in the lang file is "Not Yet Implemented" |
| `apothic_attributes:healing_received` | percent | 1 | 0 to 1000 | Multiplies all healing the entity receives; at 0 healing is cancelled |
| `apothic_attributes:life_steal` | percent | 0 | 0 to 10 | Heals the attacker by this share of physical damage dealt |
| `apothic_attributes:mining_speed` | percent | 1 | 0 to 10 | Multiplies block breaking speed |
| `apothic_attributes:overheal` | percent | 0 | 0 to 10 | Turns this share of physical damage dealt into absorption hearts |
| `apothic_attributes:projectile_damage` | percent | 1 | 0 to 10 | Multiplies damage from any projectile this entity owns |
| `apothic_attributes:prot_pierce` | number | 0 | 0 to 34 | Subtracts this many of the target's protection-enchantment points |
| `apothic_attributes:prot_shred` | percent | 0 | 0 to 0.9 | Removes this share of the target's protection points first |
| `apothic_attributes:elytra_flight` | on/off | off | | On means the entity can glide as if wearing an elytra; the vanilla elytra item gets a modifier that turns it on in the chest slot |
| `apothic_attributes:cooldown_reduction` | percent | 0 | -10 to 0.95 | Shortens cooldowns that other mods track through this mod's cooldown helper (Apotheosis uses it) |

At their defaults only `crit_chance` and `crit_damage` change anything.

**Effects** (source): `apothic_attributes:bleeding` (1 + level damage every two seconds, ignores armour), `detonation` (on expiry, damage from the target's remaining fire time), `grievous` (-40% healing a level), `knowledge` (more experience, multiplier in config), `sundering` (+20% damage taken a level, the reverse of Resistance), `vitality` (+20% healing a level), `flying` (creative flight). **Potions with brewing recipes** (jar, `data/apothic_attributes/brewing_mixes/`, 37 files): Resistance, Absorption, Haste, Mining Fatigue, Wither, Sundering, Ancient Knowledge, Bursting Vitality, Grievous Wounds, Levitation and **Flying** (slow falling, then levitation, then flying with popped chorus fruit; up to 30 minutes of creative flight). Five damage types: `bleeding`, `detonation`, `fire_damage`, `cold_damage`, `current_hp_damage` under `apothic_attributes:`.

### What it changes just by being installed

| Change | Where (source) | Can it be undone? |
|---|---|---|
| Armour formula becomes `a / (a + armor)` with a = 10 for hits under 20 damage; toughness no longer reduces damage, it only resists armour pierce and shred. No cap at 20 armour points | `CombatRulesMixin` overwrites both methods of vanilla `CombatRules` | Yes: `config/apotheosis/apothic_attributes.cfg`, group `combat_rules`, key `Armor Formula`; the config comment gives vanilla's expression. A custom expression is evaluated by an expression engine on every hit, which the source calls far slower than the built-in code |
| Protection enchantments: 2.5% a point up to 85% (vanilla 4% up to 80%) | same | Yes: same file, key `Protection Formula` |
| **5% chance of x1.5 damage on every hit by any living attacker**, mob or player, melee or ranged | `AttributeEvents.apothCriticalStrike` | **No config key, but three ways out, none tested.** (1) It is an ordinary attribute with base 0.05, so a base of 0 on an entity ends it for that entity (EntityJS's attribute event, the installed AttributeSetter, or a script on entity join). (2) The loop only runs while `crit_damage` is above 1.0, and the installed AttributeFix writes a range file for every ranged attribute (`config/attributefix/<namespace>/<name>.json`): a maximum of 1.0 for `crit_damage` would switch random crits off for everything while vanilla jump crits keep their x1.5. It would also make any gear bonus to it useless. (3) Damage types in the tag `apothic_attributes:cannot_critically_strike` never crit: a datapack tag file can add the attack damage types |
| Vanilla jump crits use `crit_damage` if it is higher than 1.5 | `vanillaCritDmg` | Only matters once something raises the attribute |
| Fall damage scales with the gravity attribute | `EntityMixin` on `Entity.checkFallDamage` | No. No effect at default gravity |
| A sneaking player never steps down more than 0.6 blocks at an edge, whatever their step height | `PlayerMixin` on `maybeBackOffFromEdge` | No |
| Thrown tridents deal their base damage x4 instead of a fixed 8 | `ThrownTridentMixin` | No. Same 8 at defaults |
| Mobs' follow range is re-read on every target search, so follow-range modifiers work at once; Blindness cuts follow range by 75% | `NearestAttackableTargetGoalMixin`; `ApothicAttributes.init` | No |
| Any chest item that does not decide for itself can glide when the wearer has `elytra_flight` | `IItemExtensionMixin` overwrites two default methods of NeoForge's `IItemExtension` | No |
| Sundering is wired into the Resistance calculation | `LivingEntityMixin`, three redirects in `getDamageAfterMagicAbsorb` | No. Does nothing without the effect |
| Attribute tooltips are merged, an attributes button and screen appear in the inventory, potions get description tooltips | `enableMergedAttributeTooltips`, client classes | Button and potion tooltips: `Enable Attributes GUI`, `Enable Potion Tooltips`, `Hidden Attributes` (group `general`), `GUI Button Offset` (group `client`). Merged tooltips: no key |
| New potions and their brewing recipes, the Flying potion among them | registered in code; recipes are data | The recipes are one JSON each; whether an override can remove one was not tested. The potions stay registered |
| `/apoth add_bonus_modifier` (permission 2) | `BonusModifierCommand` | No |

Two worked examples of the armour change, by arithmetic from the two formulas (not measured): a 10-damage hit on full iron (15 armour) is reduced by 40% in vanilla and 60% here; on full diamond (20 armour, 8 toughness) by 70% in vanilla and 67% here. Four pieces of Protection IV (16 points) block 64% in vanilla and 40% here.

**Mixins** (jar, `apothic_attributes.mixins.json`): `CombatRules`, `Entity`, `IItemExtension`, `LivingEntity`, `NearestAttackableTargetGoal`, `Player`, `ThrownTrident`; client: `AbstractContainerScreen`. The earlier note missed `NearestAttackableTargetGoal` and `IItemExtension`.

**Data and scripts.** Attribute IDs work anywhere vanilla takes one: the `attribute_modifiers` item component, mob NBT, `/attribute`, Curios. The mod adds an item component `apothic_attributes:bonus_stack_attribute_modifiers` (extra modifiers on one stack, with slot groups that can include Curios slots; its JSON shape was not read) and posts `StackAttributeModifiersEvent` on the NeoForge bus. Datapack folders: `brewing_mixes` (Placebo's format) and damage-type tags. No worldgen, no loot, no structures. For KubeJS 7: KubeJS has an attribute builder of its own and EntityJS has attribute creation and modification events (class names seen in both jars, not exercised), so a script can set these attributes' base values per entity type and put modifiers on items; a native-event listener for the stack event is untested.

**Placebo 9.9.4** (source): four common mixins (`AnvilBlock` to post an anvil-landing event, `ItemStack` to cache objects, two datagen classes) and two client ones. Its client starts a thread at launch that downloads `PatreonWings.txt` from the author's GitHub, and a second class names `PatreonTrails.txt` there (no config key). Its config has two keys, both about clearing wandering trader lists. It also starts NeoForge's event bus early in its constructor, with a source comment calling that an experiment. It carries the data-driven registries the family uses (brewing mixes, gear sets, wandering trader trades).

## Apotheosis 8.9.0

**What it is now.** One mod, the old "adventure module" (the config title still says so); there are no module switches. Enchanting lives in Apothic Enchanting, spawner editing in Apothic Spawners (both optional; Apotheosis hides its spawner rune items without the latter). What it adds (jar data counts, source classes):

- **Affixes and rarities:** 99 affix files (armour, boots, breaker, melee, ranged, shears, shield, weapon, generic) and 5 rarities (common to mythic), each with a salvage material. Any item whose "loot category" matches (sword-like, tools, bows, tridents, shields, armour) can roll them.
- **Gems and sockets:** 23 gems with purities, sockets on gear, and tables for salvaging, gem cutting, reforging (two) and augmenting, plus gem cases.
- **Bosses:** 31 "invaders" (12 overworld, 6 Nether, 5 End, 8 Twilight Forest), 4 "elites", and one augment that gives 12% of naturally spawned monsters a random affix item.
- **World tiers:** five per-player tiers (`haven`, `frontier`, `ascent`, `summit`, `pinnacle`), unlocked by advancements and chosen on a screen; they weight loot and add 27 "tier augments" (armour, pierce, luck, damage reduction and so on).
- **Worldgen:** rogue spawner rooms (9 kinds), two boss dungeon features, and a structure set of four towers (spacing 26, separation 18).
- **Loot:** six global loot modifiers (below), 36 wandering trader trades, 48 gear sets for mobs.
- **Other:** potion charms (a Curios `charm` tag entry), a Patchouli book, 3 music discs, 5 paintings, smithing templates, five tiered gateways when Gateways is installed, and built-in Twilight Forest content (46 loot entries, 8 invaders, 2 gems).

**What it changes just by being installed** (source unless marked):

| Change | Can it be undone? |
|---|---|
| Raises the armour attribute's maximum to 200 and toughness to 100, by reflection in the mod's constructor | No key |
| Affix items are injected into chest loot: 35% of `minecraft` chest tables, 30% of every other mod's `chests.*` tables and of Twilight Forest's `structures.*`; gems likewise at 25%, 20%, 20%; monsters drop gems (0.5% when killed by a player, 4% more for a real player); 35% of other loot rolls can be converted to affixed items (jar, `data/apotheosis/loot_modifiers/`) | Data: each modifier is a JSON file a datapack can override. Not tested |
| 12% of naturally spawned monsters carry a random affix item | Data (`apothic_augments/random_affix_items.json`) |
| Invader bosses spawn naturally with a chance per world tier and dimension; the chance is 0 in `haven`, the starting tier (jar, `data_maps/dimension_type/invader_spawn_rules.json`) | Data map, and config group `bosses` (`Boss Spawn Cooldown`, `Boss Auto-Aggro`, `Boss Glowing On Spawn`, `Boss Announcement Range`) |
| Rogue spawners and boss dungeons generate in the dimensions of `Generation Dimension Whitelist` (group `worldgen`, default overworld) | Config; an empty list should stop all three features (read from the three callers, not tested). **The four towers are not behind this key**: they need a datapack or Structurify |
| Wandering trader: spawn odds and despawn time changed by constants in `WanderingTraderSpawner` (75 to 90, 10 to 4, 48000 to 28000), may spawn underground, gets the mod's trades | Underground: `Underground Trader` (group `wanderer`); trades are data and Placebo can clear the vanilla lists; the constants have no key |
| Skeletons can fire crossbows; the ender dragon and withers go through the spawn-finalize event; glowing mobs glow in their name colour; action bar messages stay 8 s instead of 3 | No keys |
| A copy of Max Health Fix's mixin (health no longer resets on load when gear raises max health) | No key |
| Stage gating of affixes, gems and bosses works only with GameStages; with AStages nothing is gated | No |

Config: `config/apotheosis/apotheosis.cfg` and `name_generation.cfg`; the other groups are `affixes`, `spawners`, `augmenting`, `potion_charms`, `quality_of_life`, `flair` and `world_tiers` (`Enable Manual World Tier Changes`).

**Data-driven parts** (all reload from `data/<namespace>/<folder>/`, jar): `affixes`, `affix_loot_entries`, `rarities`, `rarity_override`, `gems`, `gear_sets`, `apothic_invaders`, `apothic_elites`, `apothic_augments`, `tier_augments`, `rogue_spawners`, `wanderer_trades`, `purity_weights`, `loot_modifiers`, two data maps (invader spawn rules, loot category overrides), plus ordinary recipes, loot tables, structures and worldgen. KubeJS can ship replacements for any of them as data files. On the NeoForge bus it posts `CanSocketGemEvent` (cancellable), `GetItemSocketsEvent` and `ItemSocketingEvent`. No KubeJS addon for Apotheosis was found on Modrinth (a search for "kubejs apotheosis" on 1.21.1 NeoForge gave 0 hits, which proves little).

**Mixins** (jar): `AbstractSkeleton`, `AnyHolderSet`, `AttributeInstance`, `BaseSpawner` (accessor), `DamageSource`, `EnchantmentHelper`, `EndDragonFight`, `Entity`, `GlobalLootModifierProvider`, a Quark class, `ItemStack` (priority 500), `LivingEntity` (three classes, one the Max Health Fix copy), `Mob`, `SmithingMenu`, `WanderingTraderSpawner`, `WitherSkullBlock`; client: `EntityRenderer`, `GuiGraphics` (accessor), `Gui`, `MultiPlayerGameMode`, `SkeletonModel`.

## Apothic Combat 1.2.1

Read whole (jar: three classes, one mixin, no source published). It contains **no reference to any Apotheosis or Apothic Attributes class**; "requires Apotheosis" is only a line in its mods file. What it does: its one mixin cancels Better Combat's own tooltip method (`WeaponAttributeTooltip.modifyTooltip`), and a tooltip handler rebuilds the attack-range lines so that Better Combat's range bonus and entity-reach modifiers read correctly inside merged attribute tooltips. Client-side in effect, no config, no data, no gameplay change. The installed Better Combat 2.4.0 still has a method with the signature the mixin needs (jar); the mixin's target string itself was not read. Its last release is from January 2025, before most of Apotheosis 8.

## The two split-off mods, briefly

- **Apothic Enchanting 1.6.4** (jar, mixin targets from source): replaces the enchanting table's behaviour and screen and the anvil's, with 17 common mixins (`AnvilMenu`, `Blocks`, `EnchantingTableBlockEntity`, `Enchantment` at priority 1500, `Item`, `ItemStack`, `ShearsItem`, `Sheep`, `TridentItem`, `CrossbowItem` and more), 20 enchantments, shelves with stats. Three config keys, all client.
- **Apothic Spawners 1.4.0** (jar): mixins on `Blocks` and `Items` to replace the spawner; silk-touchable spawners, 32 modifier recipes; five config keys in group `general`.

## Against the installed pack

A search of every jar in `minecraft/mods/` (290 jars, disabled ones included, 321 nested jars opened; one non-jar asset inside Effortless Building could not be opened) for the classes and methods the three mods change, one pattern at a time, then a read of each hit that was a mixin.

| Installed mod | Result | What was compared |
|---|---|---|
| AttributeFix 21.1.3 | **Overlap with Apotheosis, no clash found.** No overlap with Apothic Attributes | Jar: one accessor mixin on `RangedAttribute`; when it initialises (the moment was not traced) it walks the attribute registry and applies `config/attributefix/<namespace>/<name>.json` to every ranged attribute. The pack's file for armour already sets a maximum of 1,000,000 and Apotheosis sets 200 on the same field; which write lands last was not traced, and both are above vanilla's 30. It would create range files for the Apothic attributes too (the route to capping `crit_damage` above) |
| AttributeSetter 2.3 | Shared targets, plain injections | Jar: it mixes into `AttributeInstance` (two injections) and `LivingEntity` (tick, save, load); Apotheosis injects at the head of `AttributeInstance.setDirty` and `LivingEntity.getAttributeValue`. It is also the installed tool for changing base attributes by datapack; its file format is still undocumented in its concept |
| Better Combat 2.4.0 | Shared targets with both mods, plain injections; behaviour unknown | Jar: its `LivingEntityMixin` injects into `getAttributeValue` (as Apotheosis does, both cancellable at the head), and its `PlayerEntityMixin` changes the sweep flag and two calls in the player's attack; Apothic Attributes wraps the two `hurt` calls in the same method with `require = 1`. Nothing removes the other's target. How 5% crits, elemental damage and dual wielding add up was not worked out |
| KubeJS 2101.7.2 | **Same two methods as Apothic Attributes; expected to coexist** | Jar: `IItemExtensionMixin` injects into `canElytraFly` and `elytraFlightTick`, the two methods Apothic Attributes overwrites. Mixin merges overwrites before it applies injections, so both should load; not run |
| Caelus 7.0.1, Icarus 4.8.1, Icarus Rewinged | No shared target; two separate "can glide" attributes | Jar: Caelus mixes into `LivingEntity` (the fall-flying update) and `LocalPlayer` and decides through its own attribute; Icarus's wings are Curios items and its NeoForge mixin is on its own wing item. Apothic's attribute is a second, independent way to allow gliding |
| Aileron 1.1.4, Do a Barrel Roll, Hang Glider, Create Jetpack, Longwings | No shared target found | Jar: Aileron and Do a Barrel Roll mix into `Player.tryToStartFallFlying` and call `canElytraFly`; none touches `IItemExtension` or `CombatRules`. Create Jetpack and Longwings had no hit in the search |
| Alex's Mobs 1.22.10, BCLib 21.0.30 | Their elytra items decide for themselves | Jar: `ItemTarantulaHawkElytra` and `BCLElytraItem` override `canElytraFly`, so the new attribute is ignored for them, as the Apothic source says |
| Curios 9.6.1 | Supported | Source: Apothic Attributes reads Curios modifiers into its screen and bridges its stack event to Curios' modifier event; Apotheosis adds its potion charm to the `charm` slot tag (its wider Curios code is commented out) |
| Lithium 0.15.4, Forgified Fabric API | No shared target | Jar: both mix into `LivingEntity.updateFallFlying`; neither Apothic mod does |
| Supplementaries 4.1.4 | Shared target with Apotheosis, plain injections | Jar: `RedMerchantSpawnerMixin` injects into `WanderingTraderSpawner.tick` and `spawn`, where Apotheosis changes three constants. Both change trader spawning |
| Rolling Down in the Deep 0.2.1 | No clash found | Jar: its `PlayerMixin` changes another call in `maybeBackOffFromEdge` than the one Apothic Attributes wraps |
| Critters and Companions 2.7.0 | No clash found | Jar: its mixin injects into the constructor of `NearestAttackableTargetGoal`; Apothic Attributes injects at the constructor's tail and the head of `findTarget` |
| Mowzie's Mobs 1.8.2 | No clash found; note | Jar: it listens to the vanilla crit event and sets the multiplier; Apothic Attributes then takes the larger value |
| Twilight Forest 4.8.3345 | Built-in compat would switch on | Source: Apotheosis registers Twilight gem bonuses and loads Twilight invaders, gems and 46 loot entries when the mod is present; the two classes it names exist in the installed jar. The pack plans to turn the Twilight dimension off, so most of it would be dead data |
| Easy Anvils 21.1.0, Mending Rework, Reliable Recipes, Reliable Remover, BCLib | Likely trouble with **Apothic Enchanting** only | Jar: Easy Anvils swaps in its own anvil menu and screen and the others mix into `AnvilMenu`; Apothic Enchanting mixes into `AnvilMenu` and `AnvilScreen` too. Not traced |
| AStages 2.5.3 | Likely bypassed by **Apothic Enchanting** only | Jar: its enchanting restriction is a mixin on vanilla's `EnchantmentMenu`; whether Apothic Enchanting still goes through that class was not read |
| Tooltip Overhaul 2.1.1, Sophisticated Backpacks, Amendments | Carry Apotheosis compat | Jar: a hook class, a compat data file and enchanting-stat data files. Which Apotheosis version each expects was not read |
| In Control 1.21-10.3.1, Zombie Awareness, Artifacts 13.2.5, Spice of Life: Onion, Clumps, Gravestone, EMI Loot | No hit in the search | They were not read one by one |
| The pack's scripts | Two small effects | The gas script deals damage (`ent.attack` with a fire-type damage type and no attacker): no crit can apply, but the armour formula change alters how much armour blocks of it. Corrected 2026-11-27 (a reviewer): this row first said the gas script was the only one, but `minecraft/kubejs/startup_scripts/smoke_entities.js` (the summon-only EntityJS smoke flyer, B-073) passes a tail hit on to the body with the original damage source, so a random crit could roll on the passed-on hit too (not tested). No script reads or sets attributes |
| No installed mod | mixes into `CombatRules` or `getDamageAfterMagicAbsorb` | The search's only hits were mapping files and one entity's own override (Supplementaries' Red Merchant) |

## Related mods

Builds from Modrinth's API (page) unless marked; none was opened.

| Mod | 1.21.1 NeoForge build | What it would add | Needs |
|---|---|---|---|
| Gateways to Eternity | 1.21.1-5.1.0, read earlier (claim-raid note) | Wave fights from data files, with events on the NeoForge bus | Placebo, Apothic Attributes |
| GatewaysJS | CurseForge only (project 1508814), unconfirmed: its description says "Minecraft 1.20.1 Forge" while the earlier note saw a file named for 1.21.1 NeoForge | KubeJS events and an API for gateways | Unread |
| Better Gateways, Gateway Spawners | on Modrinth for 1.21.1 NeoForge (search), versions not queried | Rebalanced gateways; a block that opens a gateway | Gateways |
| Apotheosis Balance Configurator | 2.1.0, 2026-08-24 | One TOML file that scales every Apotheosis number | Apotheosis; All Rights Reserved |
| Apothic Category Compat | 2.1.0, 2026-06-17 | Loot categories for modded weapons and armour (names Twilight Forest), through a data map; server side | Apotheosis |
| Apotheotic Creation | 2.0.0, 2026-07-08 (Create 6) | Create attribute filters for rarities and affixes | Apotheosis, Create |
| Create: Apokinetics | 1.0.12, 2026-11-01 | Sockets and "machine gems" on Create machines, charged with rotation | Apotheosis, Create (older file's fields; the newest lists only optional ones); All Rights Reserved |
| Apothic Attributes: More Customize | 1.7.0, 2026-08-01 | Client-side control of how attribute tooltips are merged and formatted | Apothic Attributes |
| Apothic Tooltip Cleanup, Apothic Renaming, Ancient Reforging, Apothic Materials, Apothic Equipment, Apotheosis Bags, Apotheosis Addon Compat (names Rotten Creatures, which the pack has), Apotheosis Arrow Compatibility | each has a 1.21.1 NeoForge file | Small quality-of-life or content addons | Apotheosis |
| Apothic Flux, Enchantment Library Standalone, Immersive Apothic, Simulated Apothic Spawners | each has a 1.21.1 NeoForge file | Addons to Apothic Enchanting or Spawners | those mods |
| Max Health Fix | 21.1.4, 2024-10-19 | The fix Apotheosis already copies | Two required projects on its page, not resolved to names |
| "Apothic Curios" | No Modrinth project under that slug | | |

Create: Apokinetics is the one that speaks to the pack's theme (tuning machines with gems), but it changes machine rates, which the pack means to own through its factory design, and it needs Apotheosis.

## Fit with the pack

The vision is a factory pack: Create as the one backbone, production with a purpose, every recipe visible in the viewer, vanilla progression largely untouched, built from configs, scripts and datapacks, for a small group that includes a newcomer who wants to build in peace. Combat is not a pillar. It enters through the mobs work, the wards and the claim-raid idea, and through the 15 metals if they become tool and armour tiers.

**What Apothic Attributes would give that KubeJS alone does not do cleanly.** KubeJS can register attributes, but a registered attribute does nothing: every effect (pierce, life steal, dodge, elemental damage, draw speed) would be a script in the damage events, with its own tooltips. Here they exist, show in tooltips and in a screen, and work on mobs as well as players, so a raid boss, a metal tier, a Curios trinket or the "cold iron against the fae" seed in `knowledge/ideas.md` can be written as plain data. The armour formula is the larger lever: vanilla's stops counting armour at 20 points, so armour tiers above diamond cannot differ in vanilla, and here they can. **What it costs:** two more mods on every client (one of which fetches a file from GitHub at launch), a changed armour and protection curve unless the config restores vanilla's, the random crits unless neutralised, an attributes button, a brewable creative-flight potion beside the pack's wings, jetpacks and gliders, and five behaviour changes with no switch (gravity and fall damage, edge sneaking, tridents, follow range, the glide default). The clash checks found shared targets with KubeJS and Better Combat but nothing that should fail to load.

**What Apotheosis would give.** A complete loot game: random gear, gems, bosses, difficulty tiers. **What it costs:** it works against four of the pack's lines at once. Gear power would come from drops, not from what the player builds. Its loot goes into every chest, the Twilight structures included, while the pack is deciding which structures and loot stay (B-025). Its spawner rooms and towers land in worldgen the pack is curating, and its bosses and affix mobs in spawns the wards are meant to control. Its world tiers are a second progression beside AStages and the quest book, and it cannot be gated by AStages. All of it is data, so it can be cut to a core (say, sockets and gems as a merchant reward), but that means overriding most of its several hundred files and keeping them in step with its updates.

**Options**

1. **Nothing from the family.** Raids and gear stay KubeJS and vanilla attributes. No forced changes; every special combat effect is a script.
2. **Placebo and Apothic Attributes, neutralised** (vanilla formulas in the config or the new ones by choice, random crits capped or tagged out, the Flying potion's recipe handled). This is also exactly what Gateways to Eternity needs.
3. **Option 2 plus a cut-down Apotheosis, with Apothic Combat for the tooltips.** A large datapack job and a standing upkeep cost.
4. **The whole family with Apothic Enchanting and Spawners.** Adds the anvil and enchanting collisions on top of option 3.

**Recommendation.** Option 2 is the one worth the author's closer look, decided together with Gateways: if the raids are built on Gateways, take Apothic Attributes as a tool and set it up deliberately; if the raids stay KubeJS-only and the metals do not need armour past 20 points, option 1 is cheaper and loses little. Options 3 and 4 are not recommended. If option 2 is of interest, the next step is a throwaway instance to check, in this order: that the pack loads with both mods (the KubeJS and Better Combat overlaps), gliding with every flight item, the `crit_damage` cap through AttributeFix, vanilla's armour expression in the config, and what the attributes screen looks like beside Curios.

## Not done

- Nothing was run in game or loaded; no jar was installed.
- The three ways to neutralise the random crits, the datapack overrides of Apotheosis's loot modifiers and of the brewing recipes, and the empty worldgen whitelist are read from code and untested.
- Apotheosis: the affix, gem and invader files were counted, not read one by one; the world-tier unlock advancements were only sampled; the world tier command's syntax was not read; EMI's handling of its JEI plugin was not looked at.
- Apothic Combat's mixin target string was inferred from the class it names and the method signature.
- Apothic Enchanting and Spawners: mixin targets, data folders and config keys only.
- The order in which AttributeFix and Apotheosis write the armour maximum; how Better Combat's attack path adds up with crits and elemental damage; Tooltip Overhaul's, Sophisticated Backpacks' and Amendments' compat versions.
- In Control, Zombie Awareness, Artifacts, Spice of Life: Onion, Clumps, Gravestone and EMI Loot had no hit in the search and were not read one by one. AttributeSetter's datapack format is still unread.
- CurseForge was not queried through its own API (no key); GatewaysJS stays unconfirmed. Related mods were read at page level only.
- Upstream GitHub was not used: the source jars from Modrinth made it unnecessary.
