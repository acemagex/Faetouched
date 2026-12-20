# Qualia 0.5.0: what a quale does (segment 8a, effects), on paper

Backlog B-102 (phase 1, segment 8, first half). The sketch the brief asks for before any implementation, for the effects half of the author's cut: an attribute driven by a quale on an entity and on an item (E1 to E4), a mob effect while a value holds (E6), and particles everyone sees (L10). The look half (L1, L2, L4, L5, L7, L8, L9: Qualia's first client code and its first invasive code) is segment 8b, sketched after 8a is merged, as Qualia 0.6.0. **Status:** agreed by the plan's session (f6861012) on 2026-12-02, with three changes folded in (the share at a first join, players, the new channel's size; section 11). **Built** as Qualia 0.5.0 (B-102, 2026-12-02): the pack maker's page is [effects.md](effects.md), and this page is now the record of segment 8a's choices, as `api-sketch-0.4.md` is of segment 7. Where the build departs from it, section 12 says so; the rest stands as written.

Sources: the brief (`.claude/handoffs/2026-12-02-phase1-qualia-effects-look-brief.md`); the research note and its menu (`reference/research/2026-12-02-phase1-quale-effects-and-look.md`, as corrected after four reviews, last in `14e51d7b`); the author's cut as relayed by the plan's session on 2026-12-02 (E1 to E4 with the corrections, E6, L10 in 8a; E7, E8 later), and the author's call on E5 relayed the same day (a formula as the amount, recalculated whenever any quale on the carrier changes, no refresh interval); [Qualia's contract](../../../knowledge/apis/suite-qualia.md) ("As built in 0.4.0"); this folder's pages and `api-sketch-0.4.md`; Heddle 0.5.0 as built (`suite/heddle/docs/rules.md`, `sync.md`). NeoForge 21.1.265's and the game's classes read with Prism's `javap` on `neoforge-21.1.265-client.jar`, `-universal.jar` and `client-1.21.1-20240808.144430-srg.jar` for this sketch: `Entity.load`, `LivingEntity.readAdditionalSaveData`, `AttributeInstance.load`, `IAttachmentSerializer`, `MobEffectInstance` and `MobEffectInstance$Details`, `EffectCures`, `MobEffectEvent$Remove`, and `LivingEntity.removeAllEffects`, `removeEffectsCuredBy` and `removeEffect`. The research note's reads are cited from it.

**Installed versions** (`reference/modlist.csv`): NeoForge 21.1.265, KubeJS 2101.7.2-build.381, Apothic Attributes 2.11.0, AttributeFix 21.1.3; Heddle 0.5.0, Qualia 0.4.0 (main).

**Marks.** **(choice)** is a decision this sketch makes that the brief, the cut or the contract left open; each is listed again under "Choices". **(check)** is a fact about the game the build confirms first (`javap` or a first headless run) before relying on it. **(author)** is a point for the plan's session to take to the author. **[bc]** was read in bytecode for this sketch; **[note]** is cited from the research note.

## The shape in one paragraph

A new kind of data file, an **effect file** (`data/<namespace>/qualia/effect/<path>.json`), says what one quale does to the entities or items that carry it: **attribute modifiers** whose amount follows the quale's reading through a curve, or a Heddle formula over any of the carrier's qualia, **mob effects** that hold while the value passes a test, and **particles** sent while it does. Qualia keeps every one of them true at every moment a value or a rule can change: when a value is written (it already posts `QualeChangedEvent`), when an entity joins a level (spawned or loaded), when the rules reload, and for items whenever the game asks a stack for its modifiers. Each modifier Qualia puts on carries an id of its own, made from the file, the entry, the carrier and the slot, so Qualia can find it again and take it off. Attribute modifiers are transient (never saved, so nothing is left behind if Qualia is removed); **an entity that carries one of Qualia's maximum-health modifiers keeps its real health aside** in a small attachment saved with it, put back after the modifiers return at a load, so a tough zombie's health survives a chunk reload; and a change of maximum health keeps the entity's share of its health, which also gives a full-health spawn and a full-health respawn after a death. Mob effects Qualia applies are infinite, recorded as Qualia's own, and not cured by milk unless the file says so. Particles go from the server to everyone within 32 blocks. No client code, nothing new in Heddle, and every number is readable on a headless server.

## 1. The effect file

### Its form

```json
{
  "format": 1,
  "quale": "mypack:toughness",
  "on": { "entities": ["minecraft:zombie", "minecraft:husk"] },
  "attributes": [
    { "attribute": "minecraft:generic.max_health", "operation": "add_multiplied_base", "through": { "points": [[0, 0], [100, 1.0]] } },
    { "attribute": "minecraft:generic.attack_damage", "operation": "add_value", "through": { "points": [[0, 0], [100, 4]] } }
  ],
  "effects": [
    { "effect": "minecraft:glowing", "when": { "at_least": 90 }, "particles": false, "icon": false }
  ],
  "particles": [
    { "particle": { "type": "minecraft:dust", "color": [0.6, 0.1, 0.1], "scale": 1.0 }, "when": { "at_least": 50 }, "every": 20, "count": 3 }
  ]
}
```

| Key | Meaning |
|---|---|
| `format` | 1 (`DataFormat` `qualia:effect`), with the loader's usual rule: the current number and the one before it, an older one refused naming what changed |
| `quale` | The quale whose value drives every entry of the file. Must be declared, and must list the carrier `on` names (`entity` for `entities`, `item` for `items`); checked against the definitions late, as rules are (below) |
| `on` | What the file applies to: **either** `entities` (entity types and `#tags`, as breeding and spawn files name them), **or** `items` (item IDs and `#tags`) with `slots` (below). Not both: a quale that drives entities and items has two files **(choice)** |
| `attributes` | Optional. Attribute entries (section 2) |
| `effects` | Optional. Mob effect entries (section 4). Only with `entities` |
| `particles` | Optional. Particle entries (section 5). Only with `entities` |

At least one of `attributes`, `effects` and `particles`. An unknown key is refused; every refusal names the file, as for every Qualia file. Only the namespaces `minecraft` and `qualia` are refused for the file's own ID, as for quale files.

**Several files may drive one quale or one entity type.** Each adds its own modifiers under its own ids, so they add up the way vanilla adds modifiers. Order between files never matters for attributes **(choice)**; for two files giving the same mob effect, see section 4.

**One quale per file (choice),** for its `when` tests and its carrier check. An amount driven by two qualia ("health from toughness and vigour") is either two entries in two files, which add up, or one entry whose `number` reads both (E5, below).

### `when`: the test, as a quale condition writes it

Any entry may carry `when`, the quale's test written exactly as `qualia:quale_is` takes it: one of `at_least`, `at_most`, `exactly`, or `has` on a labels quale, with the value written the way the shape reads data (`"fine"`, `70`, `"silver"`). It is read by the same code, so it is refused in the same cases (`at_least` on an unordered shape, `has` on levels) **(choice: no new test vocabulary)**. With no `when`, an attribute entry always applies, and an effect or particle entry applies whenever the entity **stores** a value of the quale, that is whenever it is not at the default **(choice)**.

**An amount of 0** puts nothing on an entity, since the reconciler compares by id and takes off what it no longer wants. **On an item, which modifiers a stack names must depend only on the stack:** the game takes an old stack's modifiers off by asking the stack for them again and removing what it gets back (`LivingEntity.collectEquipmentChanges` calls `AttributeInstance.removeModifier(AttributeModifier)`) [the sketch's review, bc]. A `through` amount reads only the stack, so a `through` entry still puts nothing on at 0. **A `number` entry is given whenever it applies, even at 0** (adding 0 changes nothing) **(choice)**: its formula may read the time, and if its modifier came and went with its amount, a bonus put on at night would not be named by day and would stay on the wearer after the sword was put away. The cost: with Apothic Attributes' merged tooltips, NeoForge draws any modifier on attack damage, attack speed or entity reach as part of the item's base line, a 0 included, so such a line turns gold [the second sketch review, bc]. In 8a a client leaves `number` entries out of the tooltip, so this shows first in 8b, whose sketch weighs it.

### `through`: the amount

An attribute entry's amount is the quale's **reading as a number** (a level's position, a percentage's 0 to 100, a number's value, a label set's count) passed through `through`, the same `{"offset": n}` or `{"points": [[x, y], ...]}` a carry rule uses (`carry/Through.java`), **not landed** on any shape: the result is a plain double. With no `through` the amount is the reading itself. A value at the default reads as the default, so a curve that is not 0 at the default gives every matching entity a modifier, carrying values or not; that is intended (a "frail" quale whose default is the frailest still weakens), and it is why the join step looks at every matching entity, not only those that carry values.

### `number`: a formula as the amount (E5, the author's call, 2026-12-02)

An attribute entry may give `number`, any Heddle quantity, **instead of** `through`; the two together are refused **(choice: Heddle's `curve` already shapes a quantity, so `through` over a formula adds nothing)**. The amount is the quantity's answer, through Heddle's guard (never infinity or NaN: 0, with Heddle's one log line). An effect entry's `amplifier` may be `{ "number": <quantity> }` the same way, rounded down and held at 0 to 255. The file's `quale` still names the quale its `when` tests and its carrier is checked against; `number` may read any quale.

```json
{ "attribute": "minecraft:generic.max_health", "operation": "add_value",
  "number": { "type": "sum", "terms": [
    { "type": "product", "factors": [ { "type": "qualia:quale", "quale": "mypack:toughness" }, 0.2 ] },
    { "type": "product", "factors": [ { "type": "qualia:quale", "quale": "mypack:vigour" }, 0.1 ] } ] } }
```

**What it is asked with.**
- **On an entity:** `RuleContext.of(entity.level()).entity(entity).position(entity.blockPosition())`, so `qualia:quale` with no `subject` reads the entity's own value (`docs/rules.md`), `health` reads its health, and `light` and `time_of_day` read where it stands.
- **On an item:** the stack as the context's `item()`, with no entity and no position (the game's `ItemAttributeModifierEvent` hands over only the stack [note]), and on the server the overworld as the level **(choice: the event names no level; the overworld is always loaded)**. So `qualia:quale` reads the stack's own value; anything about a wearer reads Heddle's stand-ins (`health` 0, a predicate about `this` no). On a client the entry is left out of the tooltip in 8a (the client has no level to ask with until 8b's client code hands it one), and the server's number still applies **(choice; settled by the plan's session: the missing line is acceptable in 8a, and 8b's sketch closes the gap)**.

**When it is recalculated.**
- **On an entity, whenever any quale on that entity changes,** as well as at a join and a reload, and by hand. A file with a `number` entry is reconciled on every `QualeChangedEvent` of an entity it applies to, whichever quale changed (a file without one, only on its own quale's). So a formula over several qualia of the same mob is always right.
- **On an item, there is no change event, and none is needed:** the game asks the stack for its modifiers whenever it needs them, and Qualia computes the formula then. A change of any quale on the stack changes its components; the server's equipment check compares each slot's stack by components every tick [note], so it asks again in that tick and the worn or held modifier is replaced. So a formula over several qualia of the same stack is always right too.
- **Anything else a formula reads** (the time of day, the light, the entity's health, a score) **is sampled only at those moments**, never in between. On an entity: when a quale changes, at a join, at a reload, by hand. On a worn or held item: when the stack last changed or was put on. (A tooltip, by contrast, will be computed each time it is drawn once 8b gives the client a level; in 8a a client leaves `number` entries out of the tooltip.)
- **What goes wrong, in the pack maker's page:** "stronger at night", a damage bonus of `{ "type": "curve", "input": { "type": "time_of_day" }, "points": [[12999, 0], [13000, 4], [23000, 4], [23001, 0]] }`, does **not** make a zombie stronger at night. It gets the bonus its spawn time gave, and keeps it until one of its qualia changes or its chunk reloads. A sword with that formula keeps the bonus of the moment it was picked up or last changed (and, from 8b, its tooltip shows the hour's, which can differ). For a value that follows the world, have a pack script write a quale on a schedule (the write reconciles), or wait for a later refresh setting.
- **No refresh interval (the author's call).** A later key on the entry (`refresh`, ticks between recalculations) can be added beside `number` with no change to anything else. Until then `refresh` is refused as an unknown key, so a file written for the later version fails loudly, not quietly.
- **A formula on maximum health that reads health** asks once per recalculation, so it cannot loop. It reads the health as it stands before the share rule (section 2) adjusts it.

### Late checks against the definitions

As rules do (`api-sketch.md`, "Rules resolve their quale late"), an effect file is read when the data loads but checked against the quale definitions of the same load once both are in: the quale declared, listing the carrier, the `when` readable by its shape. A file that fails is refused with one line naming it, and applies nowhere until the next reload. A file naming an attribute, a mob effect or a particle type no registry holds is refused when it is read **(check: attributes, mob effects and particle types are fixed registries, so a datapack cannot add one; read against `BuiltInRegistries` at load)**.

## 2. Attributes on an entity (E1, E2, E4)

### An attribute entry

| Key | Meaning |
|---|---|
| `attribute` | A registered attribute's ID (`minecraft:generic.max_health`, `apothic_attributes:crit_chance`, the full list in the research note) |
| `operation` | `add_value`, `add_multiplied_base` or `add_multiplied_total`: vanilla's three, by their 1.21.1 names **(check: `AttributeModifier$Operation`'s serialized names)** |
| `through` | Optional, as above |
| `number` | Optional, instead of `through`: a Heddle quantity (E5, above) |
| `when` | Optional, as above: when it does not hold, the entry puts nothing on |

**Size (E2)** is an attribute entry on `minecraft:generic.scale`: drawn size and hitbox follow with no client code [note]. AttributeFix leaves its range at 0.0625 to 16 [note].

**An entity type that lacks the attribute** (a cow has no `generic.attack_damage` instance) is skipped for that entry, with one log line per entity type and attribute per load **(choice: not a refusal, since `on` may name a tag holding both kinds)**.

### Which modifiers, under which ids

Each entry that applies puts one modifier on its attribute, under the id

    qualia:effect/<file namespace>/<file path>/<entry index>/entity

(the entry's index in its file's `attributes` list, from 0). So two files never collide, an entity effect and an item effect from different files never collide (the carrier is in the id), and a file removed from the pack leaves ids Qualia can still recognise by their `qualia:effect/` prefix **(choice: an index rather than a name the pack writes; reordering a file's entries changes its ids, which costs nothing, since every modifier is transient and the reload step replaces them all)**.

### Every modifier transient, and the health kept aside across a load

From the research note as corrected after its second review (option (c); (a), a saved maximum-health modifier, is the fallback if (c) shows a fault in the build):

- **Every attribute modifier is transient** (`addOrUpdateTransientModifier`): never saved, put back when the entity joins a level. Nothing is left behind if Qualia is removed.
- **Why health needs more.** The game sets a loaded entity's health from its saved value and clamps it to the maximum during the load, before the entity joins a level (`Entity.load`: attachments at offset 554, `readAdditionalSaveData` at 637; inside it `AttributeMap.load` at 53, then `setHealth` at 150) [bc]. With the modifier gone at that moment, a zombie at 40 of 40 would come back at 20 of 20.
- **The kept health:** a second attachment, `qualia:health`, built from its entity (`AttachmentType.serializable(Function<IAttachmentHolder, T>)`, which hands the holder to the constructor when the attachment is created and when it is loaded) [bc, the second review]. Qualia puts it on an entity when it first gives it a maximum-health modifier, and takes it off when the last one goes; it stays in between. At a load it holds the loaded health as a pending value. When the entity joins a level, the reconcile puts the modifiers back, then sets the health to the lesser of the pending value and the new maximum, and clears the pending value. At a save it writes the pending value while one is held, and otherwise the entity's health at that moment (`serializeNBT` on the object, which holds the entity). So a mob loaded and saved again before it joins (a structure template's mob placed during world generation) keeps its health [the third review]. A load into an entity already in a level (`/data merge`) keeps no pending value, since nothing was clamped: NeoForge's `Entity.isAddedToLevel()` tells the two loads apart [the fourth review, bc]. An entity with no such modifier carries no `qualia:health` at all.
- **Not synced, not copied on death** (`copyOnDeath` not set): a death is handled below. Nothing else is clamped during a load: absorption is set before `AttributeMap.load` and lowered only at a tick, after the join step has run [bc].
- **What an uninstall leaves:** nothing. A world opened without Qualia drops both of Qualia's entity attachments with a log line, and the health is the game's clamped one **(check: NeoForge's handling of an attachment type no longer registered)**.

### When Qualia reconciles an entity

Reconciling one living entity: work out every modifier the current files want on it (from its type, its values and the files' `when` and `through`), compare with every modifier on its attributes whose id starts `qualia:effect/` and ends `/entity`, then remove what is no longer wanted, add what is missing and update what changed. It runs:

| Moment | Hook | What it covers |
|---|---|---|
| A value is written | `QualeChangedEvent`, posted by Qualia's one writer, on the server, once per quale that changed | Every write: commands, scripts, rules, breeding and spawn rules, a conversion's copy, a respawn's kept values. Reconciles the files driving that quale, and every file with a `number` entry that applies to the entity |
| An entity joins a level | `EntityJoinLevelEvent`, server side, spawned or loaded (`loadedFromDisk()` is not needed) | Transient modifiers put back after a load, then the kept health put back if a pending value is held, else the share kept (section 2, "Health keeps its share"); an entity at every default getting a non-zero-at-default curve |
| The rules reload | on `TagsUpdatedEvent` (server side), which the game posts after every reload listener has run and the new tags are bound (`ReloadableServerResources.updateRegistryTags`) [the sketch's review, bc], so the definitions, the effect files and the tags of the new load are all in **(check: the late checks have run by then, as rules' late binding uses)** | Every loaded living entity in every level, once. A reload while many entities are loaded costs one pass over them. The first `TagsUpdatedEvent` at world start comes before any level exists, so the pass finds nothing then [the second sketch review] |
| By hand | `QualiaApi.refreshEffects(entity)`, `Qualia.refreshEffects(entity)`, `/qualia effects refresh <targets>` | A script that changed something a formula reads that is not a quale (a score, the time) and wants the amounts brought up to date now |

**Which attributes it looks at** for stray modifiers: every attribute named by any effect file loaded since the server started **(choice: the game has no public way to list an entity's attribute instances; this set is enough, since transient modifiers never outlive a restart)** **(check: `AttributeMap` has no public iteration over its instances in 1.21.1)**.

**A conversion** needs nothing extra: `Mob.convertTo` copies no modifiers [note], and Qualia 0.4.0 copies the values onto the new mob through its writer, which posts the change events, which reconcile. **A dimension change** keeps the same entity for a player [note]; a mob is rebuilt by a save and a load, so the join step covers it.

### Health keeps its share (E4)

**When a maximum-health modifier Qualia owns changes on an entity that is alive, Qualia keeps the entity's share of its health:** `health / max` before the change is the share after it (choice; the brief's E4 asked for health filled at spawn, the corrected note added a fill at respawn, and keeping the share gives both):

- **At spawn:** a zombie spawns at 20 of 20; its spawn rule sets toughness; the change event reconciles; its maximum becomes 40 and it stands at 40 of 40. (A mob placed during world generation runs no spawn rule, as in 0.4.0: `Life.onFinalizeSpawn` skips it, since its level is not a `ServerLevel` then. Its first join is a load with no kept health, so the join step applies the share to whatever maximum-health modifier it puts on, and it stands at full (below, "At a first join with no stored value") [the third review, the sketch's agreed-changes review].)
- **At respawn after a death:** the game sets the new player's health to the base maximum (`ServerPlayer.restoreFrom`) before Qualia's kept values land in `PlayerRespawnEvent` [note]; the kept values post change events; the maximum rises with the share kept, so the player respawns full.
- **Leaving the End is not a death:** the game copies the old player's health, clamped to the base maximum (`ServerPlayer.restoreFrom(old, true)`, reached from `PlayerList.respawn(player, true, ...)`) [the second review]. Keeping the share there would heal a hurt player. Nothing extra is needed: on a clone that is not a death, NeoForge copies every serializable attachment itself, inside `restoreFrom` and so before the new player joins. Qualia's values and `qualia:health` (holding the old player's health as its pending value) are therefore both on the new player at the join, and the ordinary join step puts the modifiers back and then the health, up to the new maximum, as at a load [the third and fourth reviews]. Qualia 0.4.0's respawn code already leaves this case alone (`Life.onRespawn` returns when `isEndConquered()` is true).
- **Mid-fight:** a zombie at 10 of 20 whose toughness rises to the top stands at 20 of 40, not 10 of 40.
- **Lowering:** 30 of 40 becomes 15 of 20 rather than vanilla's clamp to 20 of 20.
- **At a load with kept health** (a pending value in `qualia:health`), the share rule is off: the join step puts the modifiers back and then the kept health, so a zombie saved at 33 of 40 comes back at 33 of 40.
- **At a first join with no stored value** (the plan's session's change 1): a zombie spawns with no value under a curve giving +10 maximum health at the default. No change event fires, so its modifier arrives at its first join, and it stands at **30 of 30**, not 20 of 30.
- **What tells the two joins apart is the pending value, not `loadedFromDisk()`** **(choice)**. When `qualia:health` holds a pending value, the join step restores it after the modifiers. When it holds none, the join step applies the share rule to whatever maximum-health change it makes, as a write would.
  - This covers a freshly spawned mob: it stands at full.
  - It covers a mob placed during world generation: its first join is a load with no `qualia:health`, so it stands at full too, where `loadedFromDisk()` would have called it a reload.
  - It covers a mob saved before any effect file gave it a health modifier and loaded after one was added: it keeps its share, 15 of 20 becoming 22.5 of 30.

The share is applied with `setHealth` straight after the modifier changes, before the next tick, and never on a dead entity. Other mods' and vanilla's modifiers on maximum health keep vanilla's behaviour **(choice)**.

### Players (the plan's session's change 2)

An entity file may name `minecraft:player`; nothing else is needed, since a player is a living entity, carries values as any entity does (0.4.0), and joins a level on login and respawn. The pack maker's page walks the two cases through, for a player quale driving maximum health and a mob effect:

- **`keep`** (the quale's `on_death`, 0.4.0): the player dies; the old player's mob effects end when it is removed, about a second after death (`LivingEntity.tickDeath` at 20 ticks, `remove(KILLED)`), or at the respawn if that comes first. The new player is a new entity: Qualia's record, `qualia:effects`, is not copied on death, so it starts empty. The new player starts at the base maximum (`restoreFrom`) with no Qualia modifier and no `qualia:health` (not copied on death). It joins the level first, holding no values yet: the join step gives it what the files give at the default (nothing for a curve that is 0 there; for one that is not, the modifier with the share kept, so still full health). The kept value lands at the respawn (`PlayerRespawnEvent`, 0.4.0) through the writer, whose change event reconciles: the modifier comes back with the share kept, so the player stands at full health, and the effect is applied again.
- **`clear`**: the value does not come back, so after the respawn the player is at the default and gets what the files give there (for a curve that is 0 at the default and an effect whose `when` needs a stored value: no modifier, no effect, the base maximum), at full health.

No headless row can show it (no player on a headless server); it is the step 8b's play stop adds, beside the kept and cleared values H9 already checks.

## 3. Attributes on an item (E3)

### The file

```json
{
  "format": 1,
  "quale": "mypack:edge",
  "on": { "items": ["#minecraft:swords"], "slots": "mainhand" },
  "attributes": [
    { "attribute": "minecraft:generic.attack_damage", "operation": "add_value", "through": { "points": [[0, 0], [100, 6]] } }
  ]
}
```

`#minecraft:swords` is in the pack's tag dump (`reference/dumps/full/tags.txt`, with vanilla's six swords and others).

`slots` is **required** on an item file **(choice)**: one of vanilla's slot groups by name, `mainhand`, `offhand`, `hand`, `head`, `chest`, `legs`, `feet`, `armor`, `body`, `any` (`EquipmentSlotGroup`'s serialized names **(check)**). The `effects` and `particles` lists are refused on an item file (a mob effect while holding a graded item is not on the menu; it would be Knack's, later).

### How it applies

- **Through NeoForge's `ItemAttributeModifierEvent`,** which the game posts with the stack every time it asks a stack for its modifiers, on both sides, uncached [note]. Qualia's listener looks up the files for the stack's item (a map by item, filled lazily and cleared on `TagsUpdatedEvent` as 0.4.0's `LifeRules` cache is, and on a client also when the `qualia:effect_files` channel's value changes (`SyncChannel.onClientUpdate`), since tags are bound only after every reload listener has run: built at load, `#minecraft:swords` would match the previous load's tags, or none on a fresh start [the sketch's review]), reads the stack's value of each file's quale, and adds a modifier for each entry that applies.
- **One modifier per concrete slot,** each with its own slot group and an id ending in that slot: `qualia:effect/<ns>/<path>/<entry>/mainhand`, `.../head` and so on. Vanilla's equipment code takes an old stack's modifiers off by id (`LivingEntity.collectEquipmentChanges`: `removeModifier(id)`, then `addTransientModifier`), so ids shared across slots would make four armour pieces share one modifier [note, corrected]. For `armor` and `any`, an item that can be worn in only one slot (an `Equipable` item, `Equipable.get(stack)`) gets modifiers for that slot alone, so a helmet's tooltip shows only "When on Head" **(check: `Equipable.get` in 1.21.1)**.
- **Held and worn, applied and taken off by the game:** the server's equipment check compares each slot's stack by components every tick [note], so when a sword's value changes its modifiers are replaced in the same tick, with no work of Qualia's.
- **The tooltip follows by itself**, from the same event (merged per slot by NeoForge, as Apothic Attributes switches on) [note]. For the tooltip on a client, the client needs the item files: **they go to clients on a second Heddle sync channel, `qualia:effect_files`**, beside `qualia:definitions`, carrying the item files' sources as the definitions channel carries quale files'. On the client side the listener uses the channel's value; on the server, the server's load. Which side a call is on is told by the thread **(check: `EffectiveSide` in FML, common code; or `Thread` against the server's thread)**. Entity files are not sent: the client never computes entity modifiers, it receives their results with the attributes [note].
- **The channel's size** (the plan's session's change 3), as for `qualia:definitions`:
  - Past Heddle's guidance of 64 KiB, Qualia logs one warning at the load with the size. A typical item file is about 300 to 500 bytes as sent, so roughly 130 to 220 item files fit under the guidance (section 3's one-entry sword file is about 240 bytes, so about 270 such files).
  - Past 1,000,000 bytes Heddle refuses to send the value, with one error line (`docs/sync.md` in Heddle), and the client keeps its old value.
  - The docs say plainly what that looks like, in both cases. **A client joining then has no item files, so its tooltips lose their bonus lines; a client already connected when a `/reload` crosses the limit keeps the previous load's files, so its tooltips show the previous load's bonuses.** Either way the server applies the current bonuses: the tooltip looks wrong; the game is not.
- **After a reload,** the game would keep worn items' old modifiers until each slot changes, since the stack is the same. So the reload step also reapplies the item modifiers of every loaded living entity's equipment: it takes off every modifier whose id starts `qualia:effect/` and does not end `/entity`, and puts on what the current files give for each slot's stack.
- **Curios slots are not reached** (Curios fires its own event [note]); E8, later.
- **Never saved:** the game applies item modifiers as transient ones itself. A health-raising armour piece therefore has vanilla's own behaviour at a load (health clamped to the base maximum until it is worn again), the same as any armour in the game; stated in the docs, not changed **(choice)**.

## 4. A mob effect while a value holds (E6)

### An effect entry

| Key | Meaning |
|---|---|
| `effect` | A mob effect's ID (`minecraft:regeneration`, `minecraft:glowing`, any mod's) |
| `amplifier` | Optional, default 0: a whole number, `{ "through": ... }` over the reading, or `{ "number": <quantity> }` (E5, section 1), rounded down and held at 0 to 255 |
| `when` | Optional, as in section 1 |
| `particles`, `icon` | Optional, default `true`: the effect's own swirl and its icon in a player's inventory. `false` for a glow that should not swirl |
| `cures` | Optional, default `[]`: which cures remove it, from NeoForge's `milk`, `honey` and `protected_by_totem` (`EffectCures`) [bc] **(check: how a cure is named in data)** |

It works on any living entity, a vanilla mob, Alex's Mobs' or a player, since a mob effect sits on `LivingEntity` itself; it needs nothing for Alex's Mobs or any other mod. **Glowing comes through it**, as the author asked: `minecraft:glowing` with `particles` and `icon` false draws the server's outline around the mob for every player, in the colour of its scoreboard team (white with none) [note].

### Which effects Qualia owns, and how it puts them back

Mob effects are saved with the entity, and the game itself merges, hides and removes them. So Qualia keeps a record of what it applied:

- **A second attachment, `qualia:effects`,** saved with the entity and not synced: for each mob effect Qualia applied, the amplifier it applied **(choice)**. It is internal, written only by the reconciler, never holds a quale value, and is not copied on death (a respawned player starts with an empty record; the game ends the old player's effects).
- **Applying:** an infinite effect (`MobEffectInstance.INFINITE_DURATION`, -1) with the entry's amplifier, flags and cures, through `addEffect`, so vanilla's own merging applies: a stronger potion drunk over it takes over and Qualia's effect comes back when the potion ends (vanilla keeps the weaker, longer one as the hidden effect) **(check: `MobEffectInstance.update`'s hidden-effect branch for an infinite weaker effect)**.
- **Taking off:** when the instance the entity holds now is the one Qualia applied (infinite, at the recorded amplifier), Qualia removes it and its record. When a potion is on top and Qualia's own instance is hidden under it (vanilla keeps the infinite one as the hidden effect, since a timed potion is shorter: `MobEffectInstance.update`, `isShorterDurationThan` [the sketch's review, bc]), Qualia **keeps its record** and leaves the potion alone. When the potion ends, Qualia's instance resurfaces, still matching the record, and the next reconcile removes it. Until then it lasts (a change of the file's quale on that entity, or of any quale if the file has a `number` entry, a load, a reload or a refresh by hand brings that reconcile) **(choice: reaching into the hidden chain to take Qualia's instance out from under a potion is not worth the risk of breaking vanilla's merging)**. Only when neither the instance on top nor anything in its hidden chain matches the record (a command or another mod replaced it) does Qualia drop the record. The hidden chain is read through the public `MobEffectInstance.save()`, whose saved details carry `hidden_effect`, since the field itself is private with no getter [the second sketch review, bc]. The saved form is one compound: `id` at the top only, and each hidden instance as a compound under the one above's `hidden_effect` key, with no `id` of its own; an amplifier of 0 is left out (DFU drops a value equal to its default), so a missing `amplifier` reads as 0, while a duration of -1 is written [the third sketch review, bc]. No access transformer and no reflection in 8a.
- **Reconciled** at the same moments as attributes (section 2): a write, a join, a reload, by hand. So a deleted effect file's effect is removed at the entity's next load.
- **Two files giving the same effect:** the higher amplifier wins, and Qualia's record holds it once **(choice)**.
- **What an uninstall leaves:** unlike the attributes (which leave nothing, section 2), mob effects are saved by the game itself, so an entity loaded after Qualia is removed keeps its infinite effects. Stated in the docs.

### What milk means

- **Milk does not remove an effect a quale drives,** by default: Qualia gives the instance an empty cure set, and the game's milk, honey and totem only remove effects whose cures include theirs (`LivingEntity.removeEffectsCuredBy` reads `getCures()`) [bc]. It holds after a load: `MobEffectInstance$Details` writes `neoforge:cures` only when the set is not empty, and the loading constructor clears the default cures before adding any saved ones, so an empty set loads back empty [bc, the sketch's review]. A trait is not a potion **(choice)**.
- **A file that wants milk to work** lists `"cures": ["milk"]`: then milk removes it, and it comes back at the entity's next reconcile (a change of the value, a load, a reload) **(choice: not on a timer)**.
- **`/effect clear` and anything else that removes effects** (they all go through the cancellable `MobEffectEvent.Remove` [bc]) win: Qualia does not cancel removals. The effect comes back at the next reconcile, and the record is corrected then **(choice: a command should do what it says)**.

## 5. Particles everyone sees (L10)

### A particle entry

| Key | Meaning |
|---|---|
| `particle` | A particle, as the game writes one in data: `"minecraft:flame"` or an object with its options (`{"type": "minecraft:dust", "color": [r, g, b], "scale": s}`) **(check: `ParticleTypes.CODEC` reads both forms in 1.21.1)** |
| `when` | Optional, as in section 1 |
| `every` | Ticks between bursts while it holds, 1 or more (20 is once a second) |
| `count`, `spread`, `speed` | Optional: how many per burst (1), the box they scatter in around the mob's middle (`[0.3, 0.5, 0.3]` by default, scaled by the mob's size), their speed (0) |
| `on_gain` | Optional, default `false`: also one burst at the moment a write makes the entry start to hold (a mutation at birth, a level gained); never at a load or a reload |

### How it runs

- **On the server, in the effect file (choice).** The cut asked whether this belongs in the effect file or in something a rule runs. A one-off burst run by any rule is a Heddle outcome by nature ("send particles here"), and Heddle is not changed here; `on_gain` covers the one-off case a quale drives, and a pack script can send any other burst today. A steady shimmer while a value holds is what an effect file says, so it lives there.
- **Reconciling keeps a set of entities with live particle entries,** per level; a server tick walks only that set, sending each entry's burst when `(game time + entity id) % every == 0`, so bursts spread over ticks instead of landing together. An entity that leaves its level leaves the set.
- **Sent with `ServerLevel.sendParticles`,** to every player in the level within 32 blocks [note]. Each burst is one packet per nearby player: stated in the docs as the cost, with the advice to keep `every` high for common mobs. The client's own Particles setting (Minimal) may drop some [note]; flavour, never a signal.
- For particles each player sees from its own client at no network cost, segment 8b's L4 is the way.

## 6. Worked examples

### A zombie whose health and damage follow its toughness

The quale (`data/mypack/qualia/quale/toughness.json`), a percentage on entities, and a spawn rule that sets it from the nearest player's progress (0.4.0's spawn rules; the progress number is the pack's own Heddle quantity, here a scoreboard read through Heddle 0.5.0's `loot_number`):

```json
{ "format": 1, "shape": "percentage", "carriers": ["entity"], "name": "mypack.quale.toughness", "colour": "#C05050" }
```

```json
{ "format": 1, "entities": ["minecraft:zombie"],
  "outcome": { "type": "qualia:set_quale_from_number", "quale": "mypack:toughness",
    "number": { "type": "loot_number", "subject": "player",
      "provider": { "type": "minecraft:score", "target": { "type": "minecraft:context", "target": "this" }, "score": "progress" } } } }
```

(A spawn file as 0.4.0 reads it (`docs/breeding-spawning.md`, "Spawn files"): one `outcome`, with the subjects `entity` (the mob) and `player` (the nearest player). The score read is focused on `player`, so vanilla's `this` is that player, as worked example 4 there focuses its quantity; with no player near it reads 0. The scoreboard is illustrative: how quest progress becomes a number is the gameplan's "with the first enemy-scaling content".)

The effect file is the one in section 1, without the glow and the particles. A zombie that spawns with toughness 100: maximum health 20 + 20 × 1.0 = 40, standing at 40 of 40 (its share kept); attack damage 3 + 4 = 7 (the zombie's base attack damage, 3, before difficulty scaling **(check)**). Toughness 50: 30 of 30, damage 5. Hurt to 33 of 40 and then unloaded with its chunk, it comes back at 33 of 40: both modifiers are put back when it joins, then its kept health.

### A blade whose damage follows its edge

The quale, a percentage on items, and the file in section 3. A diamond sword with edge 100: its tooltip says "When in Main Hand: 13 Attack Damage" (7 + 6); edge 0 stores nothing and shows the plain 7. Held by a player or by a zombie, the damage is applied by the game's own equipment check. A carry rule (0.3.0) is what puts the edge on the sword when it is made.

### A strong cow: regeneration, a glow and a shimmer

`mypack:vigour`, a percentage on entities, with the file:

```json
{ "format": 1, "quale": "mypack:vigour", "on": { "entities": ["minecraft:cow"] },
  "effects": [ { "effect": "minecraft:regeneration", "when": { "at_least": 80 }, "particles": false },
               { "effect": "minecraft:glowing", "when": { "at_least": 95 }, "particles": false, "icon": false } ],
  "particles": [ { "particle": "minecraft:happy_villager", "when": { "at_least": 80 }, "every": 40, "count": 2, "on_gain": true } ] }
```

A calf born with vigour 85 gets one burst at birth (the breeding rule's write), then regeneration that milk does not clear and a burst every two seconds; one born at 95 or more also glows. The shimmer is what 8a can show of the brief's third example, a cow told apart by its look, without client code. The cow's coat itself (an overlay layer by value, L2, or the true tint, L8) is segment 8b's (settled by the plan's session: the shimmer and the glow in 8a, the coat in 8b).

## 7. Scripts, commands and the public surface

- **`QualiaApi.refreshEffects(Entity)`**, returning how many modifiers and effects it added, removed or changed; server only (0 on a client). **`QualiaApi.hasEffects(ResourceLocation quale)`**, whether any loaded effect file drives a quale.
- **`Qualia.refreshEffects(entity)`** in server scripts, the same.
- **Commands, each returning a number:** `/qualia effect list` (files accepted), `/qualia effect refused` (files refused, each named in the output), `/qualia effect check <name> <json>` (an effect file given as text, read and checked as if loaded under that name, nothing applied), as every other file kind names them (`docs/commands.md`), `/qualia effects <target>` (how many modifiers, effects and particle entries Qualia holds on that entity), `/qualia effects refresh <targets>` (how many changed). Attribute values are read with vanilla's `/attribute <target> <attribute> get`, which the tests use.
- **The public surface gains** `QualiaApi.refreshEffects` and `hasEffects`. Nothing in `dev.acemagex.qualia.api` changes signature. The effect file's reader, the reconciler and the item listener are internal (`dev.acemagex.qualia.effect`).
- **No client code in 8a.** Everything above runs on the logical server, except the item listener, which runs wherever the game asks a stack for its modifiers and reads the synced channel there; it names no client class, so `server --bare` loads Qualia as before.

## 8. Nothing in 0.4.0 changes

Every 0.4.0 file loads and means the same; an effect file is a new kind in a new folder. Every 0.4.0 public signature stays; the additions are new methods. Values, their saved form and their sync are untouched: the two new attachments, `qualia:health` and `qualia:effects`, are separate and server-only, and a world opened by 0.4.0 after 0.5.0 drops them with one log line per entity (NeoForge's unknown-attachment handling) **(check)**. The network version goes to "3" because the new sync channel would otherwise be skipped silently by a 0.4.0 client, leaving its tooltips without the item modifiers that the server applies **(choice)**. It depends on Heddle 0.5 (already the case) and adds no other dependency.

## 9. Tests

### Plain Java (no game)

- **`EffectReaderTest`:** each part of the file read (both `on` forms, each entry kind, every optional key's default); every refusal, each naming the file: the format, `on` with both or neither, `effects` or `particles` on an item file, `slots` missing on an item file, an unknown key (`refresh` among them), `number` and `through` together, a bad quantity under `number` (with its path), an `operation` or a slot group no one has, an amplifier out of range, `every` below 1.
- **`EffectPlanTest`:** the reconciler's plan as a pure function (wanted modifiers and effects against present ones, giving removals, additions and updates), with no game: a stray `qualia:effect/` id removed, another mod's modifier untouched, an unchanged modifier left alone, the health share before and after, the higher amplifier of two files, a potion on top left alone with the record kept, a record dropped only when nothing in the hidden chain matches; an item's `number` entry given at amount 0 whenever its `when` holds and a `through` entry not (so the stack, not the time, decides which modifiers it names); which files a change of one quale reconciles (its own, plus every file with a `number` entry). Ids built from file, entry, carrier and slot, one per concrete slot, an `Equipable`'s single slot.

### In the game: H10, headless

`tests/h10_qualia_effects.js`, module H, one fact a row, through commands and read through Brigadier. Test data on the pack's side: `minecraft/kubejs/data/faetouched/qualia/quale/h10_*.json` and `.../effect/h10_*.json`.

| Row | The fact |
|---|---|
| files | the effect files load (`/qualia effect list`), and a bad one is refused (`refused`); `check` reads a file given as text |
| health follows | a zombie given toughness 100 has maximum health 40 (`/attribute ... get`) |
| share kept | and stands at 40 of 40 (its health read through `/data get entity ... Health`) |
| damage follows | its attack damage is 7 |
| cleared | toughness cleared: maximum 20, health 20, damage 3 |
| saved | a zombie with toughness 100 hurt to 33: its saved data holds `qualia:health` at 33 and no `qualia:effect/` modifier |
| loaded | a zombie summoned **with saved data** holding the toughness attachment, `qualia:health` at 33 and `Health: 33` (this goes through `Entity.load`, which clamps it to 20) stands at 33 of 40 with damage 7 after joining |
| stray removed | a zombie summoned with a saved `qualia:effect/` modifier in its attributes (as a 0.5 world saved under fallback (a) would hold) loses it at join |
| conversion | a villager with toughness struck by lightning becomes a witch carrying the witch file's modifier (H8's conversion case, reused) |
| default curve at spawn | a husk (H10's toughness file names zombies only, so no other `h10_` file applies to husks) summoned with no stored value, under an `h10_` file whose maximum-health curve gives +10 at the quale's default: maximum 30 and health 30 after its first join (the share kept, no pending value) |
| merged live | a live zombie with toughness 100 at 40 of 40 is changed with `/data merge` (a load into an entity already in a level), then hurt to 25: its saved data then holds `qualia:health` at 25 (no stale pending value from the merge) |
| formula | a skeleton (no other `h10_` file applies to skeletons) under an `h10_` file whose maximum-health `number` is toughness × 0.2 + vigour × 0.1: toughness 100 and vigour 0 give 40; then vigour set to 100 (a change of the other quale) gives 50 |
| formula, item | an iron sword under an item file whose damage `number` reads two of the stack's qualia: a zombie holding it has the sum; changing the second quale on the held stack changes the zombie's damage in the next tick |
| item | a zombie holding an iron sword with edge 100 has attack damage raised by the sword's modifier |
| two pieces | a zombie wearing a helmet and chestplate each with a toughness-driven armour bonus has both (ids by slot); taking one off leaves the other |
| effect on | a cow with vigour 85 has regeneration, infinite, with no `neoforge:cures` key in its saved effect |
| milk | `removeEffectsCuredBy(milk)` from a script leaves it on |
| effect off | vigour cleared: regeneration gone, Qualia's record empty |
| potion on top | a stronger regeneration for 2 seconds given by `/effect` over it, then vigour cleared: the potion stays and Qualia's record stays |
| potion ends | after the potion runs out (the test waits about 3 seconds), Qualia's infinite regeneration has resurfaced; a reconcile by hand (`/qualia effects refresh`) removes it and empties the record |
| particles | the cow with vigour 85 holds one live particle entry (`/qualia effects`) |
| reload | after `/reload`, the zombie's modifiers are the same in number and value (no duplicates, nothing lost) |

Not headless, and why: a player's respawn at full health (no player on a headless server; the path is the change event that the "share kept" row exercises; it is a step of segment 8b's play stop, as the plan's session decided); the item tooltip's text on a client (vanilla draws it from the same event; 8b's play stop can glance at it); whether particles reach a client (vanilla's `sendParticles`).

H1 to H9 keep passing; `node tools/suite.js check`, `mutants` and `server` (and `server --bare`) keep passing.

**Test files to take out before a release:** the `h10_` quales and effect files, and the test world's H10.

## 10. Choices

1. Two files for a quale that drives entities and items, not one file with both.
2. One quale per file for `when` and the carrier check; a `number` (E5) may read any quale.
3. `when` reuses `qualia:quale_is`'s test keys; no `when` means "applies" for attributes and "stores a value" for effects and particles.
4. The amount is the reading through `through`, not landed, or a `number` (E5) instead, never both; a `number` entry is recalculated on a change of any quale on its carrier (on an item, whenever the game asks); `refresh` refused until a later version adds it.
5. A `number` on an item is asked with the stack and the overworld, and is left out of the client's tooltip until 8b gives the client a level.
6. Ids by file, entry index, carrier and slot.
7. An entity type lacking the attribute is skipped with one log line, not refused.
8. The stray-modifier sweep looks at attributes named by any file this run.
9. Every modifier transient; the health kept aside in `qualia:health` across a load and put back after the join (research note option (c); (a) the fallback).
10. A change of Qualia's maximum-health modifier keeps the health share (gives E4's full spawn and the full respawn after a death); leaving the End keeps the old health through the ordinary join step.
11. Item files require `slots`; an `Equipable` gets only its own slot under `armor` and `any`.
12. Item files reach clients on a new Heddle sync channel, `qualia:effect_files` (not `qualia:effects`, the name of the record attachment).
13. Health-raising items keep vanilla's behaviour at a load.
14. Mob effects Qualia applies are recorded in a server-only attachment, `qualia:effects`.
15. Two files giving one effect: the higher amplifier wins. A potion on top keeps Qualia's record; Qualia's hidden instance lasts until the next reconcile after the potion ends.
16. Milk, honey and the totem do not remove a quale's effect unless the file lists the cure; removals by commands win until the next reconcile.
17. Particles live in the effect file, server side, spread over ticks, with `on_gain` for the one-off burst; no Heddle outcome.
18. The network version goes to "3".
19. Order between files never matters for attributes.
20. Other mods' and vanilla's modifiers on maximum health keep vanilla's behaviour; only Qualia's keep the share.
21. On an item, a `number` entry's modifier is given whenever the entry applies, even at amount 0 (a `through` entry's is not, since it reads only the stack).
22. Effect files' items are matched against tags lazily, the cache cleared on `TagsUpdatedEvent`, and the reload pass runs on that event.
23. Effect commands follow the other kinds' names: `list`, `refused`, `check <name> <json>`.
24. At a join, a pending value in `qualia:health` means a load to restore; none means the share rule applies (not `loadedFromDisk()`).
25. Entity files may name `minecraft:player`, with no special case.

## 11. For the plan's session

- **Agreed by the plan's session** (2026-12-02) with three changes, folded in above: the share at a first join with no pending value, players, and the new channel's size. Its answers to section 11's questions: an item formula's line may be missing from a client's tooltip in 8a (`number` stays on item files; 8b's sketch closes the gap and weighs the gold base line); the cow shows a shimmer and a glow in 8a and its coat in 8b; a player's respawn at full health is one step of 8b's play stop, beside H9's kept and cleared values.
- **Nothing is needed from Heddle.**

## 12. As built: where the build departs from this page

- **A write reconciles the whole entity** (section 2, "When Qualia reconciles an entity"): when any of the entity's files is driven by the quale that changed or has a `number` entry, every file on the entity is reconciled, not only those. The reconcile is complete and gives the same result when repeated, so the end state is the same; it can also bring back, at that write, an effect a command removed, which any reconcile already may.
- **`/qualia effects <target>` takes an optional word**, `modifiers`, `effects` or `particles`, to return that count alone (section 7); without it, the three added up.
- **A new debug command, `/qualia effects reload`,** runs the reload pass by hand with no data reloaded, returning how many living entities it passed over (section 7). H10's reload row needs it: a real `/reload` cuts the test world's runner off, and posting the reload's `TagsUpdatedEvent` from the test ran every other mod's listener too, one of which threw before Qualia's in a headless run.
- **A bare particle ID is wrapped as `{type: id}`** before `ParticleTypes.CODEC` reads it (section 5's check): the codec dispatches on `type` and does not read a bare string. So a bare ID works only for a particle type with no options.
- **Mob effects merged into a weaker instance** (section 4, "What milk means"): when the entity already holds the effect at an amplifier at or below the wanted one (a potion), `addEffect` merges through `MobEffectInstance.update`, which changes amplifier, duration and flags but never the cures, so the instance kept the potion's milk and totem cures. Qualia now sets the cures of the instance on top to the entry's when it is Qualia's (a review of the build, 2026-12-02; H10's row "merged cures"). **A known limit:** with a stronger potion on top and a weaker one hidden under it, Qualia's instance merges into the hidden potion, which keeps that potion's cures; when the top potion ends, they are copied up (`setDetailsFrom`), so milk can remove the quale's effect until the next reconcile. Reaching the hidden instance needs reflection, which 8a rules out.
- **The hidden chain's amplifier is read unsigned** (section 4): the game saves it as an unsigned byte in a signed tag, so 128 to 255 read back negative until the review caught it.
- **The particle tick drops an entity not added to its level** (section 5): an entity written before it joins whose join is then cancelled never joins or leaves, so it would have stayed in the set.
- **H10, as built** (section 9): the "files" row checks a bad file through `check` (refused) and expects no file refused at load, rather than shipping a bad file in the pack; "share kept" reads the health from the entity, not `/data get`; "loaded" and "stray removed" make the zombie from saved data with `EntityType.create`, as a chunk load does, rather than `/summon`; "formula, item" uses a golden sword, so it does not share the iron sword's file; "conversion" checks the witch's armour; the reload row runs `/qualia effects reload` (above); and the row "merged cures" is added.
- **Segment 8b** (look) is sketched after 8a merges, with the plan's session's six points (where invasive code lives and how it fails soft, L8's reach, L7 beside the server's glow, L9's route, the colour wash only as L8's fallback) and an Alex's Mobs mob in its play stop.
