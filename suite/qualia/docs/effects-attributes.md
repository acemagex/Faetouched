---
title: "Qualia Effects: File Format & Attribute Modifiers"
summary: "Schema-validated JSON format for Qualia effect files and curve/formula attribute modifiers on entities and items."
kind: reference
status: active
updated: 2026-12-24
covers:
  - suite/qualia/schemas/effect.schema.json
depends_on:
  - suite/qualia/docs/architecture.md
---
# What a quale does: effect files

For a pack maker. Since 0.5.0 a quale can *do* something to the entities and items that carry it. An **effect file** says what: attribute modifiers whose amount follows the value (health, damage, armour, size, any attribute a mod registers), mob effects that hold while the value passes a test, and particles every nearby player sees. Qualia keeps them true by itself whenever a value or a rule can change.

Nothing here changes how a mob or an item *looks* beyond what the game already draws from an attribute (a bigger mob from `generic.scale`), a mob effect (a glow, a swirl) or a particle: tints, overlays and the like are the work of look files ([tints](look-tints.md)).

## The file

`data/<namespace>/qualia/effect/<path>.json`; its ID is `<namespace>:<path>`. The namespaces `minecraft` and `qualia` are refused for the file's own ID.

<!-- schema: effect -->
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
| `format` | 1 |
| `quale` | The quale every entry's `when` tests. It must be declared and must list the carrier `on` names (`entity` for `entities`, `item` for `items`) |
| `on` | **Either** `entities` (entity types and `#tags`, as breeding and spawn files name them; `minecraft:player` included), **or** `items` (item IDs and `#tags`) with `slots`. Not both: a quale that drives entities and items has two files |
| `attributes` | Optional: attribute entries (below) |
| `effects` | Optional, entity files only: mob effect entries |
| `particles` | Optional, entity files only: particle entries |

At least one of the three lists. An unknown key anywhere is refused (`refresh` too: see "Formulas"), and every refusal names the file. A file naming an attribute, a mob effect or a particle type no registry holds is refused when it loads. The quale is checked once the quale files of the same load are in: a file whose quale is undeclared, does not list the carrier, or cannot read a `when` is refused and applies nowhere until the next reload. `/qualia effect refused` lists the refusals.

**Several files may drive one quale or one entity type.** Each adds its own modifiers, which add up the way vanilla adds modifiers, whatever the order of the files. Two files giving the same mob effect: the higher amplifier wins.

### `when`: the test

Any entry may carry `when`, written exactly as the rule type `qualia:quale_is` takes its test ([rules](rules.md)): one of `at_least`, `at_most`, `exactly`, `has` or `lacks` on a labels quale, with the value as data writes it (`"fine"`, `70`, `"silver"`). It is refused where `quale_is` would be (`at_least` on an unordered shape, `has` on levels).

With no `when`, an attribute entry always applies, and an effect or particle entry applies whenever the carrier **stores** a value of the quale (whenever it is not at the default).

### `through`: the amount

An attribute entry's amount is the quale's **reading as a number** (a level's position, a percentage's 0 to 100, a number's value, a label set's count), put through `through`: `{"offset": n}` or `{"points": [[x, y], ...]}`, the same curve a [carry rule](carry-rules.md) uses, but **not landed** on any shape (the result is a plain number). With no `through` the amount is the reading itself.

A value at the default reads as the default, so a curve that is not 0 at the default gives every matching entity its modifier, whether it carries values or not: a "frailty" quale whose default is the frailest weakens every mob of the type until a value is written.

### Formulas: `number`

An attribute entry may give `number`, any Heddle quantity, **instead of** `through` (both together are refused). Its answer is the amount, through Heddle's guard (never infinity or NaN: 0, with one log line). An effect entry's `amplifier` may be `{ "number": <quantity> }` the same way. `number` may read any quale, not only the file's:

<!-- schema: effect#/$defs/attributeEntry -->
```json
{ "attribute": "minecraft:generic.max_health", "operation": "add_value",
  "number": { "type": "sum", "terms": [
    { "type": "product", "factors": [ { "type": "qualia:quale", "quale": "mypack:toughness" }, 0.2 ] },
    { "type": "product", "factors": [ { "type": "qualia:quale", "quale": "mypack:vigour" }, 0.1 ] } ] } }
```

- **On an entity** the formula is asked with the entity, its level and its position: `qualia:quale` with no `subject` reads the entity's own value, `health` its health, `light` and `time_of_day` where it stands.
- **On an item** it is asked with the stack alone (the game hands over nothing else), in the overworld: `qualia:quale` reads the stack's own value, and anything about a wearer reads Heddle's stand-ins (`health` 0).
- **When it is worked out again.** On an entity: whenever **any** quale on it changes, at its join, at a reload and by hand. On an item: whenever the game asks the stack for its modifiers, which it does in the tick a stack's components change, so a change of any quale on a held or worn stack is applied in the next tick.
- **Anything else a formula reads is sampled only at those moments.** A damage bonus that is high at night does *not* make a zombie stronger at night: it keeps the bonus its spawn time gave until one of its qualia changes or its chunk reloads. For a value that follows the world, have a script write a quale on a schedule (the write brings the amounts up to date), or call `Qualia.refreshEffects(entity)`.
- **No refresh interval.** A later version may add a `refresh` key; until then it is refused as an unknown key, so a file written for that version fails loudly.
- **On an item, a `number` entry's modifier is given whenever the entry applies, even at amount 0** (a `through` entry's is not). Which modifiers a stack names must depend only on the stack, since the game takes a stack's modifiers off by asking it for them again. In 0.5.0 a client left `number` entries out of the item tooltip. Since 0.6.0 a client reads the formula with its own registries and computes it with the level its player stands in, for the tooltip only; since 0.9.0 it does so **only when every type in the formula answers on a client**. A formula that names a server-only type adds no modifier on the client, so the tooltip shows no bonus line for it (until Heddle has a service that asks the server), while the server still applies the real bonus; Qualia logs once per file saying so, and `/qualia effect list` and `/qualia effect check` report whether each item file's formula answers on a client.
- **Which types answer on a client** (every rule type is server-only by default): Qualia's `qualia:quale` and `qualia:quale_is` (its three outcomes never run on a client), and Heddle's client-safe built-ins — constants and bare numbers, `sum`, `product`, `clamp`, `curve`, `score`, `min`, `max`, `difference`, `quotient`, `round`, `if` (as a quantity), `all`, `any`, `not`, `compare`, `fluid_is`, `item_is`, `tool_can`, `health`, `time_of_day`, `moon_phase`, and `light` with `"kind": "sky"` or `"block"`. Server-only types include `light` with `"kind": "combined"` or no `kind`, `random`, `chance`, `predicate`, `loot_number`, and every script-registered type ([Heddle's rules](../../heddle/docs/rules-custom-types.md#unknown-types-and-late-binding)).
- **The overworld limit.** The server evaluates an item file's `number` with the overworld and the client with the player's own level, so a formula reading `time_of_day` or `moon_phase` can disagree in the Nether and the End.
- **Zero bonuses stay off the tooltip.** A client also leaves every Qualia item modifier at exactly 0 out of the tooltip, so NeoForge's merged base line (Apothic Attributes) stays green until there is a real bonus; the server still gives and takes off the zero modifier.

## Attributes on an entity

| Key | Meaning |
|---|---|
| `attribute` | A registered attribute's ID (`minecraft:generic.max_health`, `minecraft:generic.scale`, any mod's) |
| `operation` | `add_value`, `add_multiplied_base` or `add_multiplied_total` (vanilla's three) |
| `through` or `number` | The amount, as above; neither means the reading itself |
| `when` | Optional: when it does not hold, the entry puts nothing on |

- **Size** is an entry on `minecraft:generic.scale`: the drawn size and the hitbox follow.
- **An entity type that lacks the attribute** (a cow has no attack damage) is skipped for that entry, with one log line per type and attribute per load.
- **An amount of 0 puts nothing on.**
- **Every modifier is transient:** never saved, put back when the entity joins a level, so removing Qualia leaves no modifier behind. Each has an id of its own, `qualia:effect/<file namespace>/<file path>/<entry index>/entity`; a stray one (from a file since removed, or saved by hand) is taken off at the entity's next reconcile, on any attribute an effect file has named since the server started (the game offers no list of an entity's attributes; a transient modifier never outlives a restart).

### Health

- **A change of a Qualia maximum-health modifier keeps the entity's share of its health:** a zombie at 20 of 20 whose toughness reaches the top stands at 40 of 40; at 10 of 20, at 20 of 40; lowered, 30 of 40 becomes 15 of 20 (vanilla would clamp to 20 of 20). Other mods' and vanilla's modifiers on maximum health keep vanilla's behaviour.
- **So mobs spawn at full health,** whether their spawn rule writes the value or a curve not 0 at the default gives them the modifier at their first join (a husk under +10 at the default spawns at 30 of 30).
- **Health survives a load.** The game clamps a loaded entity's health to its maximum before Qualia's modifiers are back, so Qualia keeps the real health aside in a small attachment, `qualia:health`, saved with any entity that carries one of its maximum-health modifiers (and with no other). At the join the modifiers come back first, then the kept health: a zombie saved at 33 of 40 comes back at 33 of 40. A load into an entity already in a level (`/data merge`) clamps nothing and keeps nothing aside.
- **Players** are entities like any other; name `minecraft:player`. After a death the new player starts at the base maximum with no modifier; its kept values (the quale's `on_death`, [entities](entities.md)) land at the respawn, the modifier comes back with the share kept, and the player respawns at full health. With `clear`, the value does not come back, and the player is at whatever the files give at the default, at full health. Leaving the End is not a death: the player keeps its health, as at a load.

## Attributes on an item

<!-- schema: effect -->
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

- **`slots` is required:** one of vanilla's slot groups, `mainhand`, `offhand`, `hand`, `head`, `chest`, `legs`, `feet`, `armor`, `body`, `any`. Note that vanilla's `armor` group includes `body` (a horse's or a wolf's armour slot).
- **One modifier per slot,** with an id ending in that slot (`.../0/mainhand`, `.../0/head`), so four armour pieces under one file each add their own. Under `armor` and `any`, an item worn in one slot only (a helmet) gets that slot alone.
- **The game applies and takes off item modifiers itself,** when a stack is held or worn and in the tick a held stack's values change. The tooltip shows them, from the same source.
- **Clients need the item files for the tooltip,** so they are sent on a sync channel, `qualia:effect_files` (entity files are not sent: the client receives entity attributes from the server). A typical item file is a few hundred bytes. Past 64 KiB, Heddle's guidance, Qualia logs one warning with the size; past 1,000,000 bytes Heddle refuses to send the value. **Then a client joining has no item files and its tooltips lose their bonus lines, and a client already connected when a `/reload` crosses the limit keeps the previous load's files and shows the previous bonuses.** Either way the server applies the current bonuses: the tooltip looks wrong; the game is not.
- **After a reload** Qualia puts every worn and held item's modifiers back from the new files, on every loaded living entity.
- **Never saved:** a health-raising armour piece behaves as any armour does at a load (health clamped to the base maximum until it is worn again).
- **Curios slots are not reached.**
