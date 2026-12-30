---
title: "Heddle Rules: Vanilla Predicates & Loot Bridge"
summary: "Using vanilla predicates and number providers inside Heddle rules, plus heddle:rule and heddle:outcome in loot tables."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/rule/**
depends_on:
  - suite/heddle/docs/rules-context.md
---
# Heddle Rules: Vanilla Predicates & Loot Bridge

## Vanilla's predicates and loot tables (0.5.0)

Two bridges, both ways, built on vanilla's own loot machinery: a rule can use a vanilla predicate, and a loot table can use a rule.

### A rule uses a vanilla predicate: `predicate` and `loot_number`

<!-- schema: rule -->
```json
{ "type": "predicate", "predicate": { "condition": "minecraft:weather_check", "raining": true } }
{ "type": "predicate", "predicate": "mypack:night" }
{ "type": "loot_number", "provider": { "type": "minecraft:score", "target": "this", "score": "kills" } }
```

`predicate`'s one setting is a vanilla loot condition written inline (read when the rule is read; a bad one is a read error with vanilla's message under the path), or a string naming a predicate file (`data/mypack/predicate/night.json`), looked up at each test so `/reload` is followed. `loot_number`'s is a vanilla number provider (a number, `minecraft:uniform`, `binomial`, `score`, `storage`, `enchantment_level`, or a mod's). Heddle builds a vanilla loot context from the rule's context, as `/execute if predicate` does, and asks. **The answer is always vanilla's.** What the context hands over:

| Vanilla's parameter | From the rule's context |
|---|---|
| `this_entity` | `entity()`; else a subject named `this_entity`; else the acting player (`actor()`) |
| `origin` | the centre of `position()`; else that entity's own position |
| `tool` | `item()`; else an item subject named `tool` |
| `block_state` | `block()`; else a block subject named `block_state` |
| `attacking_entity`, `direct_attacking_entity` | entity subjects of those names |
| `last_damage_player` | an entity subject of that name, when it is a player |
| the random source | `random()`, shared: a seeded context stays repeatable through `random_chance` |
| `damage_source`, `explosion_radius`, `enchantment_level`, `enchantment_active`, `block_entity` | never: a Heddle context has no place for them |

**`this_entity` falls back to the acting player.** With no entity in the context and no subject named `this_entity`, a predicate about `this` is asked about the player who acts, if there is one: `entity_properties` on `this` in a rule a player's action triggers answers about that player. To ask about another entity, focus the rule on it (`"subject": "target"`); to ask about no entity at all, leave the actor out of the context.

**A vanilla condition that reads one of the five parameters that never cross** (`damage_source_properties`, `survives_explosion`, `enchantment_active_check`, the number provider `enchantment_level`, a mod's condition on `block_entity`) **goes beside `heddle:rule` in a loot table, never inside a `predicate` rule**: inside, it is tested without that parameter and answers as vanilla does when it is missing, which differs by condition: `damage_source_properties` answers no; `survives_explosion` answers **yes** (with no explosion, everything survives); `enchantment_active_check` and the number provider `enchantment_level` read it with `getParam`, which throws, so the rule answers as the "vanilla throws" row below says (no, or 0, and an error in the log).

**A tag in an inline predicate depends on the mod that reads the file.** Data is read before the game fills its tags, so at a server's first start the lookup the mod gives Heddle decides:

- **`HeddleApi.rules(event.getServerResources().getRegistryLookup())`** (in `AddReloadListenerEvent`) works. It is the lookup the game reads its recipes with: during a load it takes a tag's name, and the tag is filled afterwards. Qualia (since 0.11.1), Knack (since 0.4.4), Stint (since 0.24.1), Haft and Helm (since 0.5.1), Anneal (since 0.1.1), Cantrip, Hand and Hearth and Instinct read this way.
- **`HeddleApi.rules(event.getRegistryAccess())`** does not: vanilla answers `Missing tag: 'mypack:ground' in 'minecraft:block'`, and the file holding the rule is refused, at every start of the server and not only in a new world. A new tag that comes with a `/reload` is refused the same way. It can look like chance: once a recipe, a loot table or another file of the same load has named the tag, this lookup finds it too.
- **With the first lookup a misspelled tag is not refused:** it counts as an empty tag, so a test for it is never true (and inside `minecraft:inverted` always true). The game names it in a warning in its log (`Not all defined tags for registry ... are present in data pack`).

**In a pack, a predicate file works with every mod:** put the condition in `data/mypack/predicate/ground.json` and name it, `"predicate": "mypack:ground"`. The game loads those the way it loads loot tables.

How each case answers:

| Case | `predicate` | `loot_number` |
|---|---|---|
| vanilla says yes / gives a number | yes | that number (a float: a score above 16,777,216 loses its last digits) |
| vanilla says no | no, `heddle.condition.predicate` ("The predicate does not hold"), or the rule's own `reason` | |
| vanilla says no, and it refers to a parameter the context did not hand over | no, `heddle.condition.predicate.needs` ("This needs this_entity, which is not here"): a hint, found by vanilla's own validator once per predicate per load | vanilla's answer for the missing parameter (`score` with no entity: 0) |
| a predicate ID nobody wrote | no, `heddle.condition.predicate.unknown`, and one warning per ID per load | |
| the level is not a server level | no, `heddle.rule.server_only` on a client (logged once), else `heddle.condition.predicate.client` | 0 (logged once on a client) |
| vanilla throws | no, `heddle.condition.predicate.failed`, and one error per rule | 0, and one error per rule |
| rules and predicates call each other more than 16 deep (a predicate file whose `heddle:rule` names itself) | no, `heddle.condition.predicate.loop`, and one error | 0 |

A predicate is always tested, so `{ "condition": "minecraft:inverted", "term": { "condition": "minecraft:killed_by_player" } }` with no player answers yes, as in vanilla.

### A loot table uses a rule: `heddle:rule` and `heddle:outcome`

<!-- schema: none: loot condition/function syntax template with placeholders -->
```json
{ "condition": "heddle:rule", "rule": <a Heddle condition> }
{ "function": "heddle:outcome", "outcome": <a Heddle outcome>, "conditions": [ ... ] }
```

- The loot condition answers the rule's yes or no.
- The loot function hands the outcome **the stack it is making as its one positional output**, and returns what stands there afterwards: `{ "type": "qualia:set_quale", "quale": "mypack:purity", "value": 70 }` grades the drop. The context's own `item()` is that stack as it came in.
- They work wherever vanilla reads a loot condition or function: loot tables (a pool's, an entry's or a function's `conditions`; `functions`), predicate files and `/execute if predicate`, item modifier files and `/item modify`, an advancement criterion's `player` and `entity` conditions, an enchantment effect's `requirements`, NeoForge's global loot modifiers, and `/loot`.
- **The rule is read with the loot file**, so a rule that does not read refuses its loot table file, as any bad function does (the log names Heddle's path). A loot file read by a mod without registries keeps the rule's JSON and reads it at first use; if it then does not read, it answers as a stand-in and logs once. The rule binds late like any: a type from a mod that is absent, or from a script (scripts load after loot tables at server start), answers as a stand-in until it is registered.

What the rule's context holds, from the loot context:

| From the loot context | In the rule's context |
|---|---|
| its level, its random source | `level()`, `random()` (shared) |
| `origin` | `position()` (the block it is in) |
| `this_entity` | the subject `this_entity`, and the context's own `entity()` |
| `attacking_entity`, `direct_attacking_entity` | subjects of those names |
| `last_damage_player` | the subject `last_damage_player`, and the actor (else `this_entity` when it is a player) |
| `tool` | the item subject `tool`; in the loot condition also the context's own `item()` |
| `block_state` | the fixed block subject `block_state` at `origin`, and the context's own `block()` |

Every entity arrives present until removed, so a mob's own loot can ask about the mob. **The subject names are vanilla's parameter names**, a promise: `this_entity`, `attacking_entity`, `direct_attacking_entity`, `last_damage_player`, `tool`, `block_state`. A `predicate` rule inside `heddle:rule` gets them back on the way into vanilla, so `killed_by_player` works there; the five parameters above do not cross. `origin` comes back as its block's centre, so a `distance` check from it is off by less than a block.

A mob's loot that drops an iron ingot graded higher when a player killed it at night:

<!-- schema: rule#/$defs/outcome at /functions/0/outcome -->
```json
{ "type": "minecraft:item", "name": "minecraft:iron_ingot",
  "functions": [ { "function": "heddle:outcome", "outcome": {
    "type": "if",
    "condition": { "type": "all", "conditions": [
      { "type": "predicate", "predicate": { "condition": "minecraft:killed_by_player" } },
      { "type": "predicate", "predicate": "mypack:night" } ] },
    "then": { "type": "qualia:set_quale", "quale": "mypack:purity", "value": 90 },
    "else": { "type": "qualia:set_quale", "quale": "mypack:purity", "value": 40 } } } ] }
```

**What a predicate cannot say** has types of Heddle's own (0.5.0, the author's call): numbers about the world (`light`, `time_of_day`, `moon_phase`, `health`, in the table of [Heddle's own types](rules-writing.md#heddles-own-types)), which feed `curve`, `compare` and `chance` where a predicate only says yes or no, and `fluid_is`, since vanilla's predicates have no fluid to read. "The chance rises with the darkness": `{ "type": "chance", "probability": { "type": "curve", "input": { "type": "light" }, "points": [[0, 0.5], [15, 0]] } }`.

A drop graded by chance, a purity from 30 to 80, with Qualia's `set_quale_from_score` (a score from 0 to 1, put through the quale's shape):

<!-- schema: rule#/$defs/outcome at /outcome -->
```json
{ "function": "heddle:outcome",
  "outcome": { "type": "qualia:set_quale_from_score", "quale": "mypack:purity", "score": { "type": "random", "min": 0.3, "max": 0.8 } } }
```

Since Qualia 0.4.0, `qualia:set_quale_from_number` writes a number directly: see [Qualia's rules](../../qualia/docs/rules.md).

A rule about the block under an entity, two ways: hand the block over (`blockSubject("below", ...)`) and ask `{ "type": "predicate", "subject": "below", "predicate": { "condition": "minecraft:block_state_property", "block": "minecraft:farmland" } }`; or let vanilla offset from the entity: `{ "type": "predicate", "predicate": { "condition": "minecraft:location_check", "offsetY": -1, "predicate": { "block": { "blocks": "#minecraft:dirt" } } } }`.
