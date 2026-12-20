# Phase 1, segment 8 research, 2026-12-02: what a quale can do to an entity or an item, and how an entity can look by its qualia

Read-only research for the systems suite's segment 8 (backlog B-102, Qualia 0.5.0). This is evidence and options, not a design. Nothing in the pack was changed, and nothing was run in the game. It ends in [a menu](#the-menu) for the author to cut.

## Sources and how to read the marks

- **Minecraft 1.21.1 and NeoForge 21.1.265,** read in bytecode with `javap` from Prism's bundled JDK: `libraries/net/neoforged/neoforge/21.1.265/neoforge-21.1.265-universal.jar` and `-client.jar` (patched classes), and `libraries/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar` (unpatched, Mojang names).
- **EntityJS 1.5.2,** the source clone `reference/source/EntityJS/` (branch `EntityJS-1.21-neo` at `5e49bbf`; `reference/sources.json` marks the version match uncertain). Every signature this note relies on was checked against the installed jar with `tools/jar.js`, and they all matched.
- **GeckoLib 4.9.4,** the source clone `reference/source/geckolib/`, with `GeoEntityRenderer`'s class header checked in the jar.
- **Sodium 0.8.14-beta.3** (its inner jar from `META-INF/jarjar/`, extracted to the scratchpad), **Iris 1.8.14-beta.1**, **EntityCulling 1.12.2**, **ImmediatelyFast 1.6.15**, **Easy Model Entities 2.6.0**, **Highlight 3.0.0**, **Apothic Attributes 2.11.0**, **AttributeFix 21.1.3**, **AttributeSetter 2.3-neoforge**, **Better Combat 2.4.0**, **Curios 9.6.1** and **KubeJS 2101.7.2**: classes and resources read in their installed jars with `tools/jar.js`.
- The pack's config: `minecraft/config/entityculling.json` and `minecraft/config/attributefix/`.
- Qualia 0.4.0's own code on `main` (`life/Life.java`, `value/EntityValues.java`).
- Three researchers read the classes for this note, and I checked the points the recommendations rest on against their reports. **[read]** means read in a class or source file, named in the text. **[inferred]** means it follows from what was read but was not traced to the end. **[not read]** means open.

## The two halves at a glance

| | Can be done with no mixin and no replaced renderer | Cannot |
|---|---|---|
| **Effects** | Any attribute, on an entity or on a worn or held item, size included (`minecraft:generic.scale`); a mob effect; glowing, set from the server | Fire immunity as such (it belongs to the entity type); a food's nourishment per stack (not read; see the effects list) |
| **Look** | An overlay texture drawn over the model of any vanilla-style mob; a wash of colour, by drawing the mob's own texture again, tinted; size (the attribute); particles from the client; the name tag's text; every look of an EntityJS creature, from its script | Tinting the base model itself; forcing the glow outline from the client, per entity; adding a layer to a GeckoLib mob without naming GeckoLib |

---

# Effects

## An attribute changed by a quale, on an entity

**How modifiers work in 1.21.1.** An `AttributeInstance` holds modifiers keyed by a `ResourceLocation` id. `addTransientModifier` and `addPermanentModifier` both throw if the id is already there; `addOrUpdateTransientModifier` replaces it; `removeModifier(ResourceLocation)` takes one off. **Only permanent modifiers are saved:** `AttributeInstance.save()` writes the base value and the `permanentModifiers` map, never the transient ones. **[read]**

**Saved or not saved, settled by health** (corrected after three reviews, 2026-12-02; the second changed the recommendation from (a) to (c), the third fixed how long (c)'s attachment stays and what it writes before a join):

- **A transient modifier** is never saved, so what an entity has is always what the current files say about its current values, and nothing is left behind if Qualia is removed. Right for every attribute but one.
- **Health breaks with transient modifiers.** The order inside a load, read in NeoForge 21.1.265's patched `Entity` and vanilla's `LivingEntity`: `Entity.load` reads the attachments (`deserializeAttachments`, offset 554), then `readAdditionalSaveData` (637); inside it `AttributeMap.load` (offset 53) restores the saved modifiers only, then `setHealth(Health)` (150) clamps the saved health to `getMaxHealth()`. `EntityJoinLevelEvent` comes after all of it. **[read]** So a mob whose maximum was raised by a transient modifier comes back at the base maximum after every chunk reload, restart or portal (a portal rebuilds the entity by saving and loading it), and a player at 40 of 40 relogs at 20 of 40. A recompute on join restores the maximum, not the health.
- **The three ways out:**
  - **(a) A saved modifier for `generic.max_health` alone,** reconciled on join, change and reload: Qualia removes every health modifier in its own effect namespace that the current files do not make, and adds or updates the ones they do. It is in the saved attributes when `setHealth` runs, so the health survives, and a deleted effect file is cleaned up at each entity's next load. Cost: an entity saved with Qualia installed and loaded after Qualia is removed keeps its last health modifier, since nothing is left to take it off.
  - **(b) Recompute before the clamp.** `IAttachmentSerializer.read(IAttachmentHolder, Tag, Provider)` is handed the entity, and attachments are read before the attributes; `AttributeInstance.load` only puts the saved modifiers in and clears none. **[read]** So a serializer of Qualia's own could add the transient modifiers as it reads the values, and they would survive to the clamp. Clean on uninstall, but it runs only for an entity that has stored values (an effect whose curve is non-zero at the default is missed), it leans on the order inside NeoForge's patched `Entity.load`, and it puts a side effect in a deserializer.
  - **(c) Keep the health aside, and put it back after the recompute on join.** An attachment can be built from its entity and loaded with it: `AttachmentType.serializable(Function<IAttachmentHolder, T>)` applies the constructor to the holder when the attachment is created, and again when it is loaded (`AttachmentType$1.read` applies it, then calls `deserializeNBT`); saving calls `serializeNBT` on that object. **[read]** (A plain `builder(Function<IAttachmentHolder, T>)` uses the holder only at creation; with `serialize(Codec)` it loads without it. A custom `IAttachmentSerializer`, whose `read` is handed the holder, is the other way to load with it.) So a small attachment of Qualia's own **stays on an entity for as long as the entity carries one of Qualia's maximum-health modifiers**, and goes when the last one goes. Its load and save work like this:
    - **At a load** it holds the loaded health as a pending value.
    - **After the join recompute** has put the modifiers back, Qualia sets the health to the lesser of the pending value and the new maximum, and clears the pending value. The attachment stays.
    - **At a save** it writes the pending value while one is held, and otherwise the entity's health at that moment. So an entity that is loaded and saved again before it joins keeps its health: a structure template's mob placed during world generation is loaded by `StructureTemplate.createEntityIgnoreException` (`EntityType.create(tag, level)`) and saved at once by `ProtoChunk.addEntity` [the third review].
    - **A load into an entity already in a level** (`/data merge`, which saves, merges and loads a live entity) keeps no pending value. Its modifiers are still on, so nothing was clamped, and a stale value must not be written later. NeoForge's patched `Entity` tells the two loads apart: `isAddedToLevel()`, set by `onAddedToLevel` only once an entity is added to a level and cleared when its tracking ends [read, the fourth review].
  - **What (c) gains.** Every modifier stays transient, so nothing is left behind if Qualia is removed (an unknown attachment is dropped at load); it needs no stored quale values, so a curve non-zero at the default is covered; and it leans neither on the order inside `Entity.load` nor on a side effect in a deserializer. (A first version of this note turned (c) down, wrongly, because the serializer's `write(T, Provider)` is not handed the entity; the object it writes can hold it.)
- **Only health is clamped during the load itself.** Absorption is set before `AttributeMap.load` (`internalSetAbsorptionAmount`, offset 8) and lowered only at a tick, after the join recompute has put `max_absorption` back. **[read]**

**Recommended: (c). Every modifier transient,** reconciled on join, change and reload, **with the health kept aside** in an attachment that stays as long as an entity carries one of Qualia's maximum-health modifiers, its loaded value put back once after the join recompute. It beats (a), which leaves its modifier on every entity after an uninstall, and (b), which misses defaults and leans on a load order. (a) remains the fallback if (c) shows a fault in the build.

**Items keep vanilla's loss.** An item's modifiers are put on by vanilla's equipment code as transient ones, at the first tick after a load, so a health-raising armour piece loses the health it gave at every load, exactly as any vanilla health-raising armour does (`setHealth` clamps during the load, before the equipment check runs). E3 inherits that loss; the docs say so, and Qualia does not change it.

When the modifier must be computed again:

| Moment | What the game does | What Qualia would do | |
|---|---|---|---|
| A value is set or changes | Qualia's single writer (`EntityValues.put`) posts `QualeChangedEvent` once per quale that changed, on the server | Recompute the effects that read that quale on that entity | [read] |
| The entity is loaded from disk | NeoForge reads the entity's attachments in `Entity.load`, before it joins a level; `EntityJoinLevelEvent` is posted when it is added (`PersistentEntitySectionManager.addEntity`), and has `loadedFromDisk()` | Recompute every effect on any entity that joins, with or without values (an entity at every default may still have an effect whose curve gives a non-zero amount at the default) | [read]: the order, attachments (offset 554) then the rest of the load (637) then the join, and the event's flag |
| The rules reload (`/reload`, a datapack switch) | Nothing touches entities | Walk every loaded entity in every level once and recompute | design |
| A mob converts (a zombie drowning) | `Mob.convertTo` copies equipment and a few flags but **no attributes and no modifiers** | Nothing extra: Qualia 0.4.0 already copies the values onto the new mob in `LivingConversionEvent.Post` through the same writer, which posts the change events | [read] (`Mob.convertTo`, `Life.onConvert`) |
| A player respawns | `ServerPlayer.restoreFrom` copies base values only, **no modifiers**, then sets health to the base maximum, before Qualia's kept values land | **After a death** (`PlayerRespawnEvent.isEndConquered()` false): recompute when the kept values land (change events), **then fill health to the new maximum**; without the fill a player respawns at 20 of 40. **Leaving the End** is not a death: `ServerGamePacketListenerImpl.handleClientCommand` calls `PlayerList.respawn(player, true, ...)`, and `ServerPlayer.restoreFrom(old, true)` sets the old player's health, clamped to the base maximum. There Qualia **puts back the old health**, up to the new maximum, after the recompute; filling would heal a hurt player for free. Nothing extra is needed: on a clone that is not a death NeoForge copies every serializable attachment (`AttachmentInternals.copyEntityAttachments`, from `EventHooks.onPlayerClone` at offset 406 of `ServerPlayer.restoreFrom`, which `PlayerList.respawn` calls at 89, before `addRespawnedPlayer` at 423). So Qualia's values and (c)'s attachment, holding the old health as its pending value, are both on the new player when it joins, and the ordinary join step (recompute, then put the pending health back) covers it. Qualia 0.4.0's own respawn code leaves this case alone (`Life.onRespawn` returns when `isEndConquered()` is true) | [read] (the End path and the attachment copy by the second to fourth reviews) |
| A change of dimension | The same player object goes on | Nothing | [inferred]: `changeDimension` was not read to the end |

**Sync to clients.** The server sends an entity's syncable attributes, with all their modifiers, transient ones included, when a client starts tracking it, and the changed ones afterwards (`ServerEntity.sendPairingData`, `sendChanges`, `AttributeMap.getSyncableAttributes`). **[read]** Five vanilla attributes are not syncable, so the client never sees them change: `generic.attack_damage`, `generic.attack_knockback`, `generic.follow_range`, `generic.knockback_resistance` and `zombie.spawn_reinforcements`. They are all server-side quantities, so nothing a player sees is wrong. **[read]**

**Health.** Adding a `generic.max_health` modifier never heals. Lowering it is clamped at the next tick (`LivingEntity.tick` calls `refreshDirtyAttributes`, which lowers health to the new maximum). **[read]** So a zombie made tougher at spawn reaches its higher maximum with its old health, 20 of 40, unless something fills it. **This is a choice for the sketch:** an effect may say "fill health when this raises the maximum at spawn", or the pack's spawn rule does it.

**Size.** `minecraft:generic.scale` (1 by default, 0.0625 to 16) is an ordinary syncable attribute. `LivingEntityRenderer.render` draws by `LivingEntity.getScale()`, which reads it, and so does GeckoLib's `GeoEntityRenderer` (line 244). The hitbox follows too: `LivingEntity.tick` calls `refreshDimensions()` when the scale changes, and `LivingEntity.getDimensions` multiplies `getDefaultDimensions(pose)` (which applies only the age scale, `getAgeScale`) by `getScale()`. **[read]** **So size is the attribute mechanism: no client code at all.** AttributeFix leaves `generic.scale`'s range alone (`minecraft/config/attributefix/minecraft/generic.scale.json`: `modify_range` false), so 16 is the cap unless the pack changes that file. **[read]**

**The attributes in this pack.** Every ID below was read in the registering class (`Attributes.<clinit>`, `NeoForgeMod`, Apothic's `ALObjects$Attributes`).

- **Vanilla 1.21.1** (namespace `minecraft`): `generic.armor`, `generic.armor_toughness`, `generic.attack_damage`, `generic.attack_knockback`, `generic.attack_speed`, `generic.burning_time`, `generic.explosion_knockback_resistance`, `generic.fall_damage_multiplier`, `generic.flying_speed`, `generic.follow_range`, `generic.gravity`, `generic.jump_strength`, `generic.knockback_resistance`, `generic.luck`, `generic.max_absorption`, `generic.max_health`, `generic.movement_efficiency`, `generic.movement_speed`, `generic.oxygen_bonus`, `generic.safe_fall_distance`, `generic.scale`, `generic.step_height`, `generic.water_movement_efficiency`, `player.block_break_speed`, `player.block_interaction_range`, `player.entity_interaction_range`, `player.mining_efficiency`, `player.sneaking_speed`, `player.submerged_mining_speed`, `player.sweeping_damage_ratio`, `zombie.spawn_reinforcements`. (All the 1.21 additions are in 1.21.1.)
- **NeoForge:** `neoforge:swim_speed`, `neoforge:nametag_distance`, `neoforge:creative_flight`.
- **Apothic Attributes 2.11.0** (namespace `apothic_attributes`, all syncable, added to every living type): `armor_pierce`, `armor_shred`, `arrow_damage`, `arrow_velocity`, `cold_damage`, `cooldown_reduction`, `crit_chance`, `crit_damage`, `current_hp_damage`, `dodge_chance`, `draw_speed`, `elytra_flight`, `experience_gained`, `fire_damage`, `ghost_health`, `healing_received`, `life_steal`, `mining_speed`, `overheal`, `projectile_damage`, `prot_pierce`, `prot_shred`.
- Better Combat 2.4.0 registers none. AttributeFix only widens ranges (to 1,000,000 for armour, toughness, attack damage, attack knockback and max health). **[read]**
- **AttributeSetter 2.3-neoforge** is installed and already sets attributes by data, per entity type and per item (mixins into `AttributeSupplier`, `AttributeInstance`, `LivingEntity`; datapack keys `selector`, `setters`, `priority`). Its 2.3 file layout is **[not read]**: the README found upstream documents an older Fabric format. It sets fixed values by type; it cannot follow a per-entity value, so it does not cover this. It is a thing to keep apart from: both changing the same attribute on the same mob stack, which is fine as long as both add modifiers.

**What the sketch would have to settle.** The id of each modifier, in Qualia's namespace, made from the effect file, the entry, **the carrier and, for an item, the slot** (such as `qualia:effect/mypack/tough_zombie/0/entity` and `qualia:effect/mypack/keen_edge/0/mainhand`), so two files never collide, a removed file's modifier is found and taken off, and two items carrying the same effect add up. The slot is needed because vanilla's equipment code takes an old stack's modifiers off by id (`LivingEntity.collectEquipmentChanges`: `removeModifier(id)`, then `addTransientModifier`): with one id per file, four armour pieces would share one modifier, only the last would count, and taking one off would remove the others' bonus. Vanilla's enchantments add the slot to the id for the same reason (`EnchantmentAttributeEffect.idForSlot`). An entity effect and an item effect from one file on the same player get different ids too **[read]**; the operation (`add_value`, `add_multiplied_base`, `add_multiplied_total`, vanilla's three); and which entities a file applies to (an entity type or tag, as breeding and spawn files name them).

**What it cannot do.** It changes numbers the game already reads. A behaviour the game has no attribute for is not reached this way.

## An attribute changed by a quale, on an item

- **The way in:** NeoForge's `ItemAttributeModifierEvent`. `IItemStackExtension.getAttributeModifiers()` reads the stack's `minecraft:attribute_modifiers` component (or the item's defaults when it is empty) and posts the event with the stack (`CommonHooks.computeModifiedAttributes`). A listener can read any component on that stack and add modifiers for a slot group (`addModifier(Holder<Attribute>, AttributeModifier, EquipmentSlotGroup)`). **[read]**
- **Fired on every call, never cached, on both sides.** So the cost of a listener is paid every time any stack's modifiers are asked for, and it must stay a lookup by item and a few numbers. Apothic Attributes already does exactly this for its own components (`AttributeEvents.bonusModifiers` reads a component inside the event), so the pattern runs in this pack today. **[read]**
- **Held and worn both work, and a change applies at once.** The server's equipment check (`LivingEntity.collectEquipmentChanges`, every tick, every slot: main hand, off hand, four armour slots, `body` for animal armour) compares each slot's stack with the last one by `ItemStack.matches`, which compares components. So when a sword's value changes, its modifiers are taken off and put on again in the same tick. **[read]**
- **The tooltip follows by itself:** vanilla's attribute lines (merged per slot by NeoForge, which Apothic switches on with `enableMergedAttributeTooltips`) are built from the same event's result. **[read]** A blade with a better edge shows "+8 Attack Damage" with no work of Qualia's.
- **Curios slots are separate:** Curios fires its own `CurioAttributeModifierEvent` (`top.theillusivec4.curios.api.event`) and does not go through the vanilla event. **[read: the class exists; when it fires is not read]** Reaching a ring in a curio slot would mean naming Curios, so compatibility code; out of this segment unless the author asks.
- **Cost:** small. **Risk:** low. One thing to watch: the item effect and the stack's values are both read from the stack, so the modifier exists on copies too (a crafting preview, a creative tab), harmlessly.

## What else a pack maker would ask a quale to do

One line each: what it is in code, and which bucket it falls in. "Same mechanism" means the effect file can carry it beside attributes; "a rule today" means a pack can already write it with what exists; "a later mod's" names the owner by the gameplan.

| Ask | How the game does it | Bucket |
|---|---|---|
| Health, damage, armour, speed, reach, jump, gravity, step height, swim speed, crit chance, life steal... | An attribute (lists above) | **Same mechanism** |
| Size of a mob | `generic.scale` | **Same mechanism** |
| Mining speed of a tool, or of a player | `player.block_break_speed`, `player.mining_efficiency`, `apothic_attributes:mining_speed` | **Same mechanism.** Knack's Momentum and Surge are planned as attribute modifiers too (the gameplan, "Knacks and equipment"): a quale's modifier and a knack's add up and do not conflict, since each has its own id. Knack owns abilities; a tool that is simply faster by its grade is a quale's effect |
| Burns for less time | `generic.burning_time` scales ignition ticks (`LivingEntity.igniteForTicks`); 0 means a fire never takes hold | **Same mechanism.** Whether lava still hurts at 0 is **[not read]** |
| Fire immunity outright | `Entity.fireImmune()` asks the entity type; no event, no attribute | Not reachable without a mixin; a pack script can cancel fire damage in a damage event |
| A mob effect while a value holds (regeneration on a strong cow, slowness on a weak one) | `LivingEntity.addEffect` with `MobEffectInstance.INFINITE_DURATION` (-1); effects **are saved** with the entity and a milk bucket clears them | **Could be the same mechanism, at a cost:** unlike a transient modifier, an effect is saved and can be removed by something else, so Qualia would have to tag the effects it owns, put them back on join, and decide what milk means. Medium |
| Glowing | The server's glowing tag (`setGlowingTag`), or the glowing effect | Through the mob effect above. The tag is shared with commands and other mods, so a quale should not own it |
| Takes less damage of a kind (frost, fire, falls) | `LivingIncomingDamageEvent` / `EntityInvulnerabilityCheckEvent` | **A rule today:** a KubeJS script reads the quale with `Qualia` and changes the damage. A data form could come later as its own effect kind |
| Drops | Heddle 0.5.0's loot bridge (`heddle:outcome`, `heddle:rule` in loot tables) | **Done** (segment 6b) |
| Experience dropped | `LivingExperienceDropEvent`; Apothic's `experience_gained` attribute on the killer | A script today; the killer's side is an attribute |
| Knockback | `LivingKnockBackEvent`; `generic.knockback_resistance`, `generic.attack_knockback` | Attribute: same mechanism |
| What a mob does (flees, targets, wanders, breeds) | Its goals and brain | **A rule today:** EntityJS callbacks and KubeJS scripts read the quale on the server through `Qualia`, and `QualiaEvents.entityChanged` tells a script when it changes. Qualia owes nothing here beyond a cheap read on the client for look (below) |
| Durability, wear | | **Haft and Helm's** (wear), by the gameplan |
| Abilities bound to a tool (strike patterns, area mining) | | **Knack's** |
| A food's nourishment per stack | The `minecraft:food` component; no event that changes it per stack was found | **[not read]** to the end. Writing the component from a carry rule would work but duplicates state. Leave for the menu as "later", probably Hand and Hearth's cooking |
| Speed of work of a machine or station | | **Hand and Hearth's** (stations) and Multiblocked2 recipes reading a quale through Heddle |

## Its own data file, or a Heddle outcome run on a change?

**Its own file.** An outcome run when a value changes cannot carry this, for four reasons read above:

1. **Removal.** An outcome adds; when the value falls back to its default nothing runs that takes the old modifier off unless Qualia does it.
2. **Load and reload.** Transient modifiers vanish when an entity is saved; an outcome on change never runs again when the entity is loaded, nor when the files change.
3. **Items.** An item's modifiers are computed on every ask (`ItemAttributeModifierEvent`); there is no "change" on a stack (the author's call of 2026-12-02 gives stacks no change event).
4. **One owner.** With a file, Qualia knows every modifier it put on, by id, and can take each off.

A file states what holds ("while this mob has toughness T, its maximum health is the curve of T"), and Qualia keeps it true at every moment in the table above.

**The amount.** Two forms are possible:

- **A reading of the quale through `through`,** the same offset-or-points form a carry rule uses (`carry/Through.java`). Recomputed exactly when its one input changes. Small and exact.
- **Any Heddle quantity,** with the entity in the context (a curve over the quale, or over the quale and the moon phase). More general, but it is evaluated only at the moments above, so a quantity that reads the time of day or the mob's health would go stale between them. That would have to be stated as a limit, or the file would have to say which quale it follows.

My recommendation: the file names the quale and gives a `through`; a Heddle quantity can be an additive key later, if a pack needs one.

**Does it need anything from Heddle?** No. It reads Qualia's own values and Qualia's own `through`; if the Heddle-quantity form were taken, the existing `RuleReader.quantity` and a `RuleContext` with the entity are enough. Heddle stays as it is.

---

# Look

## How each kind of mob is drawn

| Mob | Renderer | Hooks a mod gets without replacing it |
|---|---|---|
| Vanilla mobs, and most other mods' (anything drawn by a `LivingEntityRenderer`) | `LivingEntityRenderer` | `EntityRenderersEvent.AddLayers` (add a `RenderLayer`), `RenderLivingEvent.Pre/Post`, `RenderNameTagEvent` |
| GeckoLib mobs (Mowzie's Mobs, and any other mod in the pack that draws with GeckoLib; not Alex's Mobs, whose renderers extend vanilla's `MobRenderer` and whose jar names no GeckoLib class, so it is in the row above), **EntityJS creatures** | `GeoEntityRenderer`, which extends `EntityRenderer`, not `LivingEntityRenderer` (`GeoEntityRenderer.java:51`; EntityJS's `KubeJSEntityRenderer` extends it) | No vanilla layer and no `RenderLivingEvent`. GeckoLib's own `GeoRenderEvent.Entity.CompileRenderLayers` (add a `GeoRenderLayer`) and `GeoRenderEvent.Entity.Pre/Post`. **Using them means naming GeckoLib:** compatibility code |

`AddLayers.getRenderer(EntityType)` returns any registered renderer, but `addLayer` exists only on `LivingEntityRenderer`, so a layer reaches GeckoLib mobs only through GeckoLib's event. **[read]**

## EntityJS creatures

**A script already chooses everything, per entity, per frame.** **[read]** In `BaseLivingEntityBuilder` (lines 73-75; setters at 981, 1013 and 1046), `textureResource`, `modelResource` and `animationResource` each take a function of the entity that returns a resource location. EntityJS's model class calls them for each entity at render time, on the client:

```js
// startup script, EntityJS's registry event
builder.textureResource(entity => isSilver(entity) ? "kubejs:textures/entity/cow_silver.png" : "kubejs:textures/entity/cow.png")
```

What else the builder gives, each a function of the entity unless noted:

- `renderType(entity => ...)`, or a fixed `setRenderType("solid"|"cutout"|"translucent")` (line 2714, 2748).
- `newGeoLayer(b => b.textureResource(entity => ...))`: **an overlay texture over the same model**, with its own per-entity texture and render type (`GeoLayerJSBuilder`). `newGlowingGeoLayer`: an emissive one. These are built only on the client (`FMLLoader.getDist() == Dist.CLIENT`, lines 428-435).
- `scaleModelForRender(ctx => ...)` (drawn size only) and `scale(entity => ...)` (overrides `getScale()`, so drawn size and hitbox; with no callback the `generic.scale` attribute rules, line 653 of `BaseLivingEntityJS`).
- `render(ctx => ...)`, a per-frame hook with the pose stack and buffers.
- **No tint method.** EntityJS does not override GeckoLib's `getRenderColor`; whether a script can tint through `render` or a layer's `preRender` is **[not read]**.
- **No particle method,** but `tick` runs on both sides, so a script checks `entity.level.clientSide` and spawns its own.
- `modifyEntity` gives other mobs a per-entity `setTextureLocation` and `setRenderType` through EntityJS's mixin into `LivingEntityRenderer.getRenderType` (`LivingEntityRendererMixin`), but not layers, the model or animations. **[read]**

**Can the script read the quale there?** Today only awkwardly. The function runs on the client, where the value is (segment 7's report: synced to every tracker). But Qualia's `Qualia` script object is bound for server scripts only, and these functions live in a **startup** script. KubeJS 7's class filter is default-allow and does not deny `dev.acemagex` (`kubejs.classfilter.txt` in the KubeJS jar, `ClassFilter.isAllowed0`), so a script could call `Java.loadClass("dev.acemagex.qualia.api.QualiaApi")` and build a `RuleContext` each frame: allowed, but heavy for once per frame per creature, and it makes every pack script spell out Qualia's Java API. **[read]**

**What Qualia would owe:** a cheap read, safe on the client, bound for startup and client scripts as well as server ones. For example a read-only `Qualia.valueOf(entity, "mypack:coat")` (the stored number) and `Qualia.is(entity, "mypack:coat", "silver")` (the test as a pack writes it), reading the synced attachment directly with no rule context. That is everything an EntityJS creature needs to look by its qualia: textures, layers, glow layers, size and particles are the script's, and the art is the author's. **Cost: small. Risk: low** (a per-frame call should not allocate; the sketch can say how it caches the parsed test).

## Vanilla and other mods' mobs

What can be done to how they look without replacing their renderer, by mechanism:

| Look | Mechanism | Survives shaders and the render mods? | What breaks it | |
|---|---|---|---|---|
| **An overlay texture** drawn over the model (a frost crust, a pattern, glowing eyes) | A `RenderLayer` added to every `LivingEntityRenderer` in `AddLayers`; it redraws the parent model (`getParentModel().renderToBuffer(...)`, the `EyesLayer`, `SheepFurLayer` and `SlimeOuterLayer` pattern) with a texture the pack names, in a vanilla render type (`entityCutoutNoCull`, `entityTranslucent`, or `eyes` for full-bright) | **Yes, as far as read.** Iris replaces the vanilla entity shaders for exactly these render types (`MixinGameRenderer`: cutout, translucent, solid, eyes, translucent emissive), so the layer is shaded like the mob itself. Sodium draws `ModelPart`s its own way but keeps colour, overlay and light (`ModelPartMixin`, its `EntityRenderer.renderCuboid`) and does not change which layers run. ImmediatelyFast has no mixin on entity renderers (its `MixinVertexConsumerProvider` was **[not read]**). Easy Model Entities and Highlight replace nothing (one adds its own entities, the other is block outlines) | A mob whose model is not a single `EntityModel` laid over the whole body, or whose renderer is a `GeoEntityRenderer` (not reached: see above). The texture must fit the mob's own UV layout, so **each overlay is drawn for one mob type** | [read] |
| **A wash of colour** (a pale cow, a reddish zombie) | The same layer, drawing **the mob's own texture** (`renderer.getTextureLocation(entity)`) again in `entityTranslucent`, with a colour and alpha | As above | The base model's own colour cannot be changed: `LivingEntityRenderer.render` passes a constant white (or the invisible constant) to `renderToBuffer`, and no event or setter changes it. A second translucent pass over the same geometry may show depth artefacts on some models and under some shader packs; **[not read]** whether any pack's mobs do. Riskier than a plain overlay | [read] for the constant; [inferred] for the wash |
| **Glowing** (the outline) | Server only: the glowing tag or effect (synced flag 6) | Yes, it is vanilla's | A client-only glow per entity needs a mixin on `Entity.isCurrentlyGlowing` (no event; `Minecraft.shouldEntityAppearGlowing` reads it). The outline's colour is the scoreboard team's | [read] |
| **Full-bright parts** (eyes that shine in the dark) | An overlay layer in `RenderType.eyes` | Yes: Iris has an override for it | As overlay | [read] for the Iris key; `RenderType.eyes` itself **[not read]** |
| **A size change** | `generic.scale` (effects) | Yes | Nothing found | [read] |
| **A size change for the eye only** | Scaling the pose stack in `RenderLivingEvent.Pre`, undone in `Post` | Probably | Hitbox does not follow; must be undone exactly. No reason to prefer it over the attribute | [read] for the event; [inferred] for the rest |
| **The name tag** (a title, "Silver Cow") | `RenderNameTagEvent.setContent` | Yes | It shows only when the name tag shows | [read] |
| **A marker or item shown above or on the mob** | A render layer drawing an item (as `CustomHeadLayer` does) | Probably | As overlay | [inferred] |

## Particles

- **From the client:** each tick, walk the entities the client is drawing (`ClientTickEvent.Post` over `Minecraft.level.entitiesForRendering()`), and for each whose value calls for it, `ClientLevel.addParticle` with any particle type (`DustParticleOptions` takes a colour and a size). **Free on the network**, and the value is already there. **[read]**
- **EntityCulling** cancels the client tick of entities it culls (`ClientWorldMixin.tickEntity`; this pack has `tickCulling: true`). Particles spawned from an entity's own tick would stop for culled entities; a `ClientTickEvent` loop still runs, so the loop is the sound choice, and it should skip entities far from the camera itself. **[read]**
- **The particle setting** (Decreased, Minimal) drops some client particles (`ParticleEngine`; **[not read]**). Fine for flavour, never for a signal a player must see.
- **From the server:** `ServerLevel.sendParticles` sends a packet to every player in the level within 32 blocks (512 with the long-range form) each time. **[read]** Everyone sees the same burst, at a packet per call. For a steady shimmer on many mobs this is wasteful; for a one-off burst (a mutation at birth) it is right, and a pack can already do it from a script or an outcome.
- **What a pack maker writes:** for the client form, a resource-pack file (the particles are look, and only the client reads them) saying "while this quale is at least X on these entities, these particles at this rate".

## Items

- **A different model by value:** vanilla's item model overrides read a property. `ItemProperties.register(Item, id, fn)` and `ItemProperties.registerGeneric(id, fn)` are public and add to any item without replacing others (call them in client setup's `enqueueWork`). **[read]** But a property's id is fixed when it is registered, and qualia are data that arrive later, from the server. Qualia could register one generic property per quale the client learns about, or a fixed set; either is new client code of medium size. The pack would then override the item's model JSON in a resource pack. **[inferred]**
- **Without Java:** 1.21.1 has the `minecraft:custom_model_data` component and its generic `custom_model_data` predicate, so a carry rule's script could also stamp a number the model switches on. **[read]** It duplicates the value in a second component, so two stacks with the same quale value could differ.
- **A tint:** `RegisterColorHandlersEvent.Item` can register a colour handler for another mod's item, but it likely replaces the item's own (inferred from `IdMapper`), and the order between mods is not fixed. **[inferred]** Risky.
- **A glint:** `minecraft:enchantment_glint_override` exists in 1.21.1. **[read]** A pack script can set it. Qualia need not.
- **A small mark drawn on the slot:** `RegisterItemDecorationsEvent` draws over any item's icon without touching its model. **[read]** A cheap way to show "graded" on an icon, if the author ever wants one.
- **Verdict:** not the same small mechanism as an entity's look. Put on the menu as later, unless the author wants it now.

## What a pack maker writes, for each

| Mechanism | What they write |
|---|---|
| Attribute on an entity or an item | A data file in Qualia's data folder (`data/<namespace>/qualia/...`) |
| A mob effect while a value holds | The same data file, if taken |
| EntityJS creature's look | Their startup script, calling Qualia's client-safe read; their own textures |
| Overlay or colour wash on a vanilla-style mob | A resource-pack file (`assets/<namespace>/qualia/...`) naming the entity, the quale, the test, and a texture; the texture itself |
| Particles from the client | A resource-pack file, as above |
| Name tag text | A resource-pack file, or a script |
| Item model by value | Later |

Putting look files in **assets** keeps them on the client, where look belongs: a server never loads them and a dedicated server needs none of their textures. The test inside them ("silver", "at least 70") would be read with the shape's own reading of written values, which the client already has through the synced definitions (`qualia:definitions`), so no Heddle rule needs to run on a client (Heddle's rules doc leaves rules on the client open).

## Where client code would live

Everything look-related needs Qualia's first client code: a render layer, a tick loop and the resource-pack loader. By the build's rule (`suite/README.md`, rule 4) it goes under `dev/acemagex/qualia/client/`, reached only through `@EventBusSubscriber(value = Dist.CLIENT)` or a client entry point, so `server --bare` still loads Qualia with nothing but NeoForge and Heddle. The attribute half needs none.

---

# The menu

Every mechanism found. Cost: small (a day or less of building and tests), medium (a few days), large (a week or more). The recommended cut is marked **in**.

## Effects

| # | Mechanism | What it gives | Cost | Risk | Recommended |
|---|---|---|---|---|---|
| E1 | **Attribute on an entity by a quale** (an effect file: entities by type or tag, the quale, an attribute, an operation, the amount through `through`; transient modifiers reconciled on change, join and reload, with the health kept aside across a load; ids by file, entry, carrier and slot; health filled at a death's respawn, kept on leaving the End) | Enemy scaling and bred traits in strength, health, speed, armour; every attribute in the pack, Apothic's included | Medium | Low | **in** |
| E2 | **Size**, as E1 with `generic.scale` | Big and small mobs, hitbox included, no client code | none beyond E1 | Low | **in** (a worked example, not a feature) |
| E3 | **Attribute on an item by a quale** (the same file, naming items and a slot group, through `ItemAttributeModifierEvent`) | A blade whose damage follows its edge, armour whose toughness follows its grade, tooltips included | Small on top of E1 | Low | **in** |
| E4 | Fill health when a spawn-time effect raises the maximum | A tough zombie spawns at full health | Small | Low | **in**, as one key or as a documented spawn-rule pattern; the sketch picks |
| E5 | A Heddle quantity as the amount, instead of `through` | Amounts that read more than one quale | Small | Medium: stale between moments | out; later, additive |
| E6 | A mob effect while a value holds (glowing through it) | Regeneration, slowness, glowing by a value | Medium | Medium: effects are saved and milk clears them | out unless the author wants it |
| E7 | Damage taken by kind, experience dropped, fire | Frost resistance and the like | Medium each, as data | Low | out: a script does it today |
| E8 | Curios slots for item effects | A ring whose bonus follows its grade | Medium | Compatibility code naming Curios | out |
| — | Durability, abilities, food, stations | | | | Haft and Helm, Knack, later, Hand and Hearth |

## Look

| # | Mechanism | What it gives | Cost | Risk | Recommended |
|---|---|---|---|---|---|
| L1 | **A client-safe read for scripts** (bound in startup and client scripts as well as server ones; a stored number and a test as written) | **Every look of an EntityJS creature** by its qualia: texture, model, overlay and glow layers, render type, size, particles, all in the pack's script | Small | Low | **in** |
| L2 | **An overlay layer on vanilla-style mobs** (a resource-pack file: entity type or tag, quale, test, texture, render type `cutout`, `translucent` or `emissive`) | Frost crust, patterns, glowing eyes on vanilla and most mod mobs, by value | Medium | Low to medium: one texture per mob type; not on GeckoLib mobs | **in** |
| L3 | **A colour wash** (the same layer, redrawing the mob's own texture tinted) | A pale or reddish mob with no new texture | Small on top of L2 | Medium: depth artefacts possible on some models or shader packs | **in, as a play-stop question:** built with L2, judged by the author's eye on the cow; dropped if it looks wrong |
| L4 | **Particles from the client** (a resource-pack file: entities, quale, test, particle, rate; a client tick loop) | A shimmer or drip on a valued mob, free on the network | Medium | Low | **in** |
| L5 | Name tag text by value | "Silver Cow" | Small | Low | out: a script can name a mob today |
| L6 | GeckoLib mobs in L2 and L3 (through `GeoRenderEvent.Entity.CompileRenderLayers`) | Overlays on Mowzie's Mobs and other GeckoLib mobs (Alex's Mobs is already reached by L2) | Medium | Compatibility code naming GeckoLib (the suite's rule: a compatibility mod) | out; EntityJS creatures are covered by L1 |
| L7 | Glow outline by value, client side | A glow only some players see | Medium | Needs a mixin | out (E6 gives a server-side glow) |
| L8 | Base model tint without a second pass | A true tint | Medium | Needs a mixin per renderer | out |
| L9 | Item model or tint by value | A fine ingot that looks finer | Medium | Property ids fixed at registration; tint handlers replace each other | out; later, perhaps with segment 9's recipe viewer work |
| L10 | Server particles by value | A burst everyone sees | Small | Packets | out: an outcome or a script does it today |

## The recommended cut, in one paragraph

**Effects: E1 to E4,** one effect file for entities and items, attribute modifiers kept true at every change, load and reload (all transient, with the health kept aside across a load so it survives), ids that carry the carrier and the slot, size as an attribute, and health filled at spawn and at a death's respawn, kept on leaving the End. **Look: L1 to L4,** a client-safe read that hands every EntityJS creature's look to the pack's script, and for vanilla-style mobs one resource-pack file kind giving an overlay texture, a colour wash (kept only if the author's eye accepts it) and client particles. It needs nothing from Heddle, no compatibility code and no mixin, and the attribute half needs no client code. The worked examples the brief asks for fit it: the zombie's health and damage by toughness (E1, E4), the blade's damage by edge (E3), the cow's coat as an overlay or wash (L2, L3). Headless tests can read every number in E1 to E4; L1 to L4 go to one play stop.

## Questions for the author with the cut

1. Is the colour wash (L3) worth a try at the play stop, knowing it might look wrong on some mobs and be dropped?
2. Should a mob effect while a value holds (E6) come now, with milk clearing it until the next change or load, or wait?
3. Should overlays reach GeckoLib mobs (L6) through a separate compatibility mod later, or is EntityJS through scripts enough?
