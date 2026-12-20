---
title: "Qualia on Entities"
summary: "Entity carrier storage, sync, death/respawn on_death policies, conversion/dimension survival, and QualeChangedEvent."
kind: spec
status: active
updated: 2026-12-20
covers:
  - suite/qualia/src/main/java/dev/acemagex/qualia/life/**
depends_on:
  - suite/qualia/docs/architecture.md
---
# Qualia on entities

For a pack maker, with a short part for a mod author at the end. Since 0.4.0 a quale can sit on an **entity**: a mob, an animal, a player, any entity. A cow can carry a coat, a zombie a toughness, a player an attunement. Breeding and spawning rules that set them from data: [breeding and spawning](breeding.md).

## Declaring a quale on entities

List `entity` in the quale's `carriers`:

<!-- schema: quale -->
```json
{ "format": 1, "shape": "percentage", "carriers": ["entity"], "colour": "#9FD0FF", "on_death": "keep" }
```

- A quale may list `entity` with the others: `["item", "entity"]`.
- **A quale on entities only needs no `combine`.** Nothing merges two entities' values. A rule that reads several entities (a breeding rule over two parents) names an `aggregate` ([breeding and spawning](breeding.md)).
- Everything else in the file is as for any quale ([declaring a quale](qualia-files.md)). `on_death` is the one key that is only for entities ([below](#players-and-death)).

## How values are kept

- A value sits on the entity in one NeoForge **data attachment**, `qualia:values`. It holds what an item stack's `qualia:values` component holds: quale IDs and stored numbers.
- **Saved with the entity:** in the entity's own data, under NeoForge's `neoforge:attachments` key, as `{format: 1, values: {"mypack:coat": 4}}`. A newer format, or a broken value, loads without its qualia (logged); a value whose quale is not declared stays untouched.
- **Sent to the clients that see the entity, and to a player itself,** each time it changes and when a client starts tracking the entity. That is how Jade draws it ([display](display.md)).
- **A value equal to its quale's default is never stored.** An entity at every default carries nothing: no attachment in memory, on disk or on the wire.
- **Only Qualia writes it.** Do not write the attachment yourself: Qualia lands every value (no default stored, the shape's bounds, a labels group's strongest).
- **Writes happen on the server only.** A write on a client is refused, since the next sync would overwrite it.

## What happens when the entity changes

| Case | What happens to its values |
|---|---|
| A player dies and respawns | each quale's `on_death` decides ([below](#players-and-death)) |
| A player returns from the End | every value is kept, and no `then` runs |
| A mob converts: a zombie drowning, a villager struck by lightning, a piglin zombifying | **every value is kept** on the new mob, then the spawn rules for `conversion` run on it |
| A mob changes dimension | every value is kept |
| Another mod picks the entity up and puts it down | kept if that mod saves the whole entity; lost if it keeps only its own fields. Vanilla's fish buckets keep only bucket fields, so a bucketed fish comes out plain |
| The entity dies (not a player) or is discarded | gone with it |

(Every value of a quale on entities, and the value of a quale that is not declared, kept untouched as on stacks; a declared quale whose file no longer lists `entity` is not carried over.) A conversion keeps every value because the creature continues: a drowned that was a tough zombie stays tough. **The copy happens only on paths that post NeoForge's `LivingConversionEvent.Post`.** Vanilla's conversions do (the test world checks a villager struck by lightning, which becomes a witch). `Mob.convertTo` called alone does not, so a mod that converts a mob that way gives a plain mob.

A pack that wants a conversion to reset or change a value writes a spawn rule for `conversion` ([breeding and spawning](breeding.md#spawn-files)). It runs after the copy: its subject `entity` is the new mob, already carrying the old one's values.

## Players and death

A player is an entity and carries every quale that lists `entity`. What a death does to a value is set per quale, in its file, with `on_death`:

| `on_death` | At respawn |
|---|---|
| `"clear"` (the default) | the value is gone: the new player is at the default |
| `"keep"` | the value is copied onto the new player |
| `{ "keep": true, "then": <outcome> }` | the value is copied, then the Heddle outcome runs once on the new player |
| `{ "keep": false, "then": <outcome> }` | not copied; the outcome runs on the new player (to set a starting value from a formula, say) |

**A quale on players that should survive death must say `"on_death": "keep"`.** The default is `clear`, as it is for effects, experience and the inventory.

"Lose half on death" is the copy plus an outcome that halves what was kept:

<!-- schema: quale#/properties/on_death at /on_death -->
```json
{
  "on_death": { "keep": true, "then": { "type": "qualia:set_quale_from_number", "quale": "mypack:attunement", "carrier": "entity",
    "number": { "type": "product", "factors": [ { "type": "qualia:quale", "quale": "mypack:attunement", "carrier": "entity" }, 0.5 ] } } }
}
```

- **`then` is any Heddle outcome** ([rules over qualia](rules.md)). It is read when the quale files load: an outcome that does not read refuses the quale file, naming it.
- **It runs only after a death,** never on leaving the End.
- **The context:** the new player is the subject `player`, and the context's entity and actor. The position is where the player respawned.
- **Order:** the kept values go on the new player first, then each quale's `then` runs, in quale ID order, so one outcome can read another quale's kept value.
- **The kept values are put on the new player when its respawn finishes** (NeoForge's `PlayerRespawnEvent`), not before. A script that reads a player's values earlier in a respawn sees none.
- **A value of a quale that is not declared** (its file removed or refused) is kept through a death, untouched, as stacks keep undeclared values, so putting the file back restores it.
- **`on_death` is refused on a quale that does not list `entity`** (a value that cannot be on a player cannot be kept). A bad form, or a `then` that does not read, refuses the file ([declaring a quale](qualia-files.md#when-a-file-is-refused)).
- It means nothing to any entity but a player: on a mob, death is the end. A client never runs an outcome.

A headless test server has no player to kill, so the death copy is checked by plain Java tests and once by eye ([testing](testing.md)).

## Reading and writing an entity in rules

Qualia's rule types ([rules over qualia](rules.md)) read and write an entity the way they read and write a stack: through the rule's context.

- **`"carrier": "entity"`** names it.
- **With `carrier` left out,** a quale that lists only `entity` reads the context's entity. A quale that lists several kinds reads the first one the context has among the kinds it lists, in the order item, fluid, entity. The entity is never read for a quale that does not list it, so every quale written for 0.3.0 answers as before.
- **`"subject": "parent_a"`** on any rule focuses it on that entity, with no other key: `{ "type": "qualia:quale", "quale": "mypack:vigour", "subject": "parent_a" }`. Under a focus on an entity the item and the fluid are empty, so a quale on entities reads the entity.
- **An outcome with `carrier` left out** writes the outputs of every stack kind the quale lists, and also the context's entity when there is one and the quale lists `entity`. Focused on an entity, it writes the entity alone. `"carrier": "entity"` writes the entity alone.

**Loot.** In a loot table the context holds whatever entity the table hands over as `this_entity` (a dying mob, a player breaking a block, and so on) as well as the drops. In this example it is a dying mob, and the function grades a drop by the mob's own toughness (Heddle 0.5.0's `heddle:outcome` loot function, [Heddle's rules](../../heddle/docs/rules-writing.md#a-loot-table-uses-a-rule-heddlerule-and-heddleoutcome); `mypack:purity` lists `item` and `entity`, `mypack:toughness` lists `entity`):

<!-- schema: rule#/$defs/outcome at /functions/0/outcome -->
```json
{ "type": "minecraft:item", "name": "minecraft:iron_ingot",
  "functions": [ { "function": "heddle:outcome", "outcome": {
    "type": "qualia:set_quale_from_number", "quale": "mypack:purity", "carrier": "item",
    "number": { "type": "qualia:quale", "quale": "mypack:toughness", "subject": "this_entity" } } } ] }
```

**An outcome with no `carrier` on a quale that lists both items and entities writes both: the drops and the table's `this_entity`, whatever it is.** Name `"carrier": "item"`, as above, to write only the drops.

## In Jade

With Jade installed, an entity's qualia are drawn under its name: the same lines as an item tooltip, from the same formatter ([how qualia are shown](display.md)). An entity at every default shows nothing. Jade's plugin settings list it as `qualia:entity_qualia`, to switch it off.

## For a mod author

Only `dev.acemagex.qualia.api` is public.

```java
Entity cow = ...;
ResourceLocation vigour = ResourceLocation.fromNamespaceAndPath("mypack", "vigour");

// read, through a context, like any carrier
RuleContext ctx = RuleContext.of(cow.level()).entity(cow).build();
Optional<QualeValue> v = QualiaApi.value(ctx, Carrier.ENTITY, vigour);

// write, on the server
QualiaApi.set(cow, vigour, 70);
QualiaApi.setFromNumber(cow, vigour, 69.9);   // landed by the shape: rounded down, held in its bounds
QualiaApi.clear(cow, vigour);
```

- **Writes:** `QualiaApi.set`, `setWritten`, `write`, `setFromScore` and `clear` each take an `Entity` beside the stack forms, and `setFromNumber` takes an item stack, a fluid stack or an entity. A write returns a `DataResult`; a refused write (an undeclared quale, one that does not list `entity`, a value outside the shape, a client level) changes nothing. `clear` on a client does nothing.
- **Reads** take a context and a kind: `QualiaApi.value`, `values`, `unread` and `lines` work with `Carrier.ENTITY` and the context's entity. A context's entity is empty once the entity is dead, unless the caller handed it over as present until removed (Heddle 0.5.0, as its loot bridge does).
- **`Carrier.ENTITY`** is the fourth constant of `Carrier`. A `switch` over `Carrier` with no `default` needs a case for it.
- **`DeathRule`** is a quale's `on_death`: `keep()` (a boolean) and `then()` (an `Optional<JsonElement>`, the outcome as written); `DeathRule.CLEAR` and `DeathRule.KEEP`. `Quale.onDeath()` gives it (`CLEAR` for a quale that gives none).
- **`QualeChangedEvent`** is posted on NeoForge's game bus, on the server, once for each quale whose stored value on an entity changed in a write. Never for item or fluid stacks, nor for a write that changed nothing:

  ```java
  NeoForge.EVENT_BUS.addListener(QualeChangedEvent.class, e -> {
      if (e.wasStored() != e.isStored()) LOG.info("{} {} {} -> {}", e.entity(), e.quale(), e.oldValue(), e.newValue());
  });
  ```

  | Method | Gives |
  |---|---|
  | `entity()` | the entity |
  | `quale()` | the quale's `ResourceLocation` |
  | `oldValue()`, `newValue()` | the stored whole number before and after (a percentage's 0 to 100, a level's position, a number's smallest unit, a labels set as its bits); the quale's default when none is stored |
  | `wasStored()`, `isStored()` | whether a value was stored before and after (false when it was at the default) |

  A conversion's copy, a respawn's kept values and a breeding or spawn rule's write post it too, since each goes through Qualia's writer. Scripts get it as [`QualiaEvents.entityChanged`](scripts.md).
- **`QualiaApi.breed` and `QualiaApi.spawned`** run the breeding and spawn rules by hand, server side, each returning how many entries and outcomes ran ([breeding and spawning](breeding.md#by-hand)). The optional last argument is a built `RuleContext` (copied internally with `toBuilder()`, so the caller's context is never changed; its random source is shared, so pass a fresh context made from the same seed per call for repeatability). A context whose level is not the level given is refused with an `IllegalArgumentException`:

  ```java
  int ran = QualiaApi.breed(level, parentA, parentB, child, player, RuleContext.of(level).seed(42).build());
  int ran2 = QualiaApi.spawned(level, mob, "natural", player, null);
  ```

- **`QualiaApi.Services`** gains matching abstract methods. It exists for Qualia to install itself, and no caller is meant to implement it.
