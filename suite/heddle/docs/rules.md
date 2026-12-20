# Rules: the three registries, the context, and writing a rule

Heddle holds three registries of **rule types**. A mod registers a type under an ID in its own namespace; a pack (or another mod's data) then writes rules naming that type, and any suite mod can evaluate them without knowing which mod answers.

| Registry | A rule answers | Java interface | Example types |
|---|---|---|---|
| Conditions | yes, or no with a translatable reason | `Condition` → `Verdict` | "gas in this cell", "roofed", "this quale is at least fine" |
| Quantities | a plain number, no unit | `Quantity` → `double` | a quale on a stack, a station's heat |
| Outcomes | something done | `Outcome` | give graded items, set a quale from a score |

All three take the same **`RuleContext`**.

## The context

| Field | Holds | Accessor |
|---|---|---|
| level | the dimension (always present) | `level()` |
| position | a block position | `position()` |
| part | a named slot or part at that position | `part()` |
| actor | the player acting | `actor()` |
| item | the item stack the question is about | `item()` |
| fluid | the fluid stack the question is about | `fluid()` |
| score | a number from 0 to 1, after a scored step | `score()` |
| entity | the entity the question is about (0.4.0); empty once it is not alive | `entity()` |
| block | the block the question is about (0.5.0): the context's own, at `position()`, or a focused block subject's | `block()` |
| subjects | named things the question is about (0.4.0): item stacks, fluid stacks, entities, and (0.5.0) blocks | `subject(name)`, `subjectNames()` |
| random source | what random rules draw from (0.4.0): the caller's, a seeded one, else the level's own | `random()` |
| target | the target the question is about (0.9.0): a stint's vein, plot or log, as a `TargetView` with its identity and named numbers ([targets](targets.md)); kept by a focus and a copy | `target()` |

```java
RuleContext ctx = RuleContext.of(level).position(pos).actor(player).item(stack).score(0.8).build();
```

- The asker makes it; nobody changes it. The builder **copies** the stacks it is given, so a rule can never change the asker's stacks.
- **A rule reads only from its context.** That is the promise that lets a value that changes over time arrive later (as a new optional field) without changing any caller.
- More optional fields may be added in later versions (a stint's target arrives with Stint).
- A context is for one evaluation, or one tick: it holds entities by reference, and its random source moves on with every draw.

## Named subjects (0.4.0)

A context can hold several things under names the asker picks: two parents and an offspring, a machine's `gas_a`, `brine` and `ore`, a `target`. Each is a `Subject`: an item stack, a fluid stack or an entity.

```java
RuleContext ctx = RuleContext.of(level).position(pos)
        .entitySubject("parent_a", a).entitySubject("parent_b", b)
        .itemSubject("ore", oreStack).fluidSubject("gas_a", gas)
        .build();
```

- **Names** are 1 to 64 characters of `a-z`, `0-9` and `_` (`Subject.isValidName`). No name is reserved. A second subject under a name replaces the first.
- Stacks are copied once, when given. Entities are held by reference; Heddle stores nothing on them.

**Any rule in data may carry `"subject"`:**

<!-- schema: rule -->
```json
{ "type": "qualia:quale", "quale": "mypack:purity", "subject": "parent_a" }
```

That rule, and every rule inside it, is evaluated on `ctx.focus("parent_a")`: a context whose `item()`, `fluid()` or `entity()` is that subject (the other two empty), with everything else (level, position, part, actor, score, random source, and every subject) kept. So a type that reads `ctx.item()` (every type written before 0.4.0, Java or script) reads a named subject without learning about names. Heddle reads the key, checks the name when the rule is read, and **takes it off the settings the type is handed** (`source()` still gives the JSON as written). Since 0.6.0 Heddle owns `type`, `reason`, `subject` and every key starting with `heddle_` (`RuleReader.reserved`), taking every one of them but `type` off a copy of the rule's settings before any type's `parse` sees it.

- On a joining rule it focuses the whole subtree: `{ "type": "all", "subject": "ore", "conditions": [...] }`. A rule inside may focus again, on any subject.
- A type that compares two subjects reads them by name: `ctx.subject("parent_a")`.
- **A missing subject**, or an entity subject that is **gone** (not alive: dead, discarded, or unloaded with its chunk), makes the focused rule answer as a stand-in: a condition says no (`heddle.rule.no_subject`, or the rule's own `reason`), a quantity is 0, an outcome does nothing. Nothing is logged: a machine with an empty input is normal.
- **What a focus costs:** no stack is copied (the focused context shares the parent's copies), and a context keeps each focus it makes, so asking again is one map lookup.

### Outcomes on a named subject: named slots

`Outputs` can hold named slots beside its positional lists, fixed in their names as the lists are in size:

```java
Outputs out = Outputs.builder().item(byproduct).item("offspring", babyStack).fluid("brine_out", brine).build();
rule.apply(ctx, out);
ItemStack baby = out.item("offspring").orElseThrow();
```

An outcome focused on a name is handed `out.focus(name)`: outputs whose positional `items()` (or `fluids()`) is that one slot, written straight through to it, so an outcome that writes "every output" writes that slot alone. Every named slot stays reachable by name inside, so an outcome nested in it may focus on another slot. Inside a focused outcome the slot's **current** stack stands in for the subject, so a condition in an `if` on that subject reads what earlier steps wrote (a condition sees no outputs: put the `subject` on the `if` itself, not only on its condition, and not only on an outer `sequence`: a focus takes the slot's stack when its outcome starts, so an unfocused `if` inside a focused sequence reads the stack from before the sequence's earlier steps). A subject that has no slot (an input) and an entity give empty positional lists: an input is never written; an entity is acted on directly. Outputs made with `Outputs.of`, `ofItems` or `none` have no named slots, as in 0.3.0.

## The random source and repeatable answers (0.4.0)

`ctx.random()` is what every random rule draws from. One source per context, shared by its focused and `toBuilder()` copies, so one evaluation is one stream.

- By default it is the level's own (`level().getRandom()`): evaluate on the level's thread.
- `RuleContext.Builder.random(source)` hands over a caller's own source (a loot table's, say), shared, not copied.
- `RuleContext.Builder.seed(long)` makes a fresh one (`new XoroshiroRandomSource(seed)`, which mixes the seed, so neighbouring seeds such as tick counts give unrelated draws).
- **Repeatable** means: the same seed, the same rules asked in the same order, the same versions of Heddle and Minecraft give the same answers. No more: a context reused goes on along its stream (build a new one with the seed), and a rule that asks in another order (an `any` that stops at its first yes) draws a different number of times.

## A block as a subject (0.5.0)

A block subject is a position in a level and the block there:

```java
RuleContext ctx = RuleContext.of(level).entity(mob)
        .blockSubject("below", mob.blockPosition().below())      // live: read from the level at each read
        .blockSubject("broken", pos, stateBeforeItBroke)          // fixed: this state, whatever the level holds now
        .build();
```

- **Live** (`Subject.block(level, pos)`, the builder's `blockSubject(name, pos)`): the state is read when a rule reads it. **A chunk is never loaded for it**: while its chunk is not loaded (or the position is outside the build height) the subject is not present, and a rule focused on it answers as a missing subject (no with `heddle.rule.no_subject`, 0, nothing), with no log line.
- **Fixed** (`Subject.block(level, pos, state)`, `blockSubject(name, pos, state)`): that state at that position, always present. A loot table hands its `block_state` over this way, since the block is already broken.
- **A focus on a block moves the context's position and level to the block's.** A block *is* a position, so every type that reads `position()` reads the block's place under the focus (a `location_check` through `predicate`, a mod's `roofed`). An entity subject does not move the position (an entity has a position of its own to read); a block subject does. The focused context's `block()` is the block; its item, fluid and entity are empty.
- `Builder.block(state)` gives a context its own block, at its `position()` (a context with an own block needs a position). `toBuilder()` places it again at the copy's position.
- A block subject is read, never written: an outcome focused on it gets an empty view, as an input does. No block entity is exposed.

## An entity that is dying (0.5.0)

An entity subject reads as gone once it is not alive, and a mob's loot is rolled in its death, at no health. For a question asked while an entity dies, make it **present until removed**: `Subject.entityUntilRemoved(entity)`, `Builder.entityUntilRemoved(entity)`. It is gone only once removed (discarded, or unloaded with its chunk). The loot bridge hands every entity over this way.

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

**A tag belongs in a predicate file, never in an inline predicate** that is read as the server starts. The game's tags are not there yet at that moment, so vanilla answers `Missing tag: 'mypack:ground' in 'minecraft:block'` and the file holding the rule is refused (Trellis's plot, a target file's `ground`, B-211, 2026-12-16, on a bare server). Put the condition in `data/mypack/predicate/ground.json` and name it, `"predicate": "mypack:ground"`: predicate files are loaded the way loot tables are, which take a tag's name before its blocks are known.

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

**What a predicate cannot say** has types of Heddle's own (0.5.0, the author's call): numbers about the world (`light`, `time_of_day`, `moon_phase`, `health`, in the table of [Heddle's own types](#heddles-own-types)), which feed `curve`, `compare` and `chance` where a predicate only says yes or no, and `fluid_is`, since vanilla's predicates have no fluid to read. "The chance rises with the darkness": `{ "type": "chance", "probability": { "type": "curve", "input": { "type": "light" }, "points": [[0, 0.5], [15, 0]] } }`.

A drop graded by chance, a purity from 30 to 80, with Qualia's `set_quale_from_score` (a score from 0 to 1, put through the quale's shape):

<!-- schema: rule#/$defs/outcome at /outcome -->
```json
{ "function": "heddle:outcome",
  "outcome": { "type": "qualia:set_quale_from_score", "quale": "mypack:purity", "score": { "type": "random", "min": 0.3, "max": 0.8 } } }
```

Since Qualia 0.4.0, `qualia:set_quale_from_number` writes a number directly: see [Qualia's rules](../../qualia/docs/rules.md).

A rule about the block under an entity, two ways: hand the block over (`blockSubject("below", ...)`) and ask `{ "type": "predicate", "subject": "below", "predicate": { "condition": "minecraft:block_state_property", "block": "minecraft:farmland" } }`; or let vanilla offset from the entity: `{ "type": "predicate", "predicate": { "condition": "minecraft:location_check", "offsetY": -1, "predicate": { "block": { "blocks": "#minecraft:dirt" } } } }`.

## Writing a rule in data

<!-- schema: none: rule syntax template with placeholders -->
```json
{ "type": "<namespace>:<name>", "...": "that type's own settings" }
```

- A type with no namespace is Heddle's own: `"all"` means `"heddle:all"`.
- Where a quantity is expected, a bare number is a constant: `3.5`.
- Where an outcome is expected, a bare list is a sequence: `[ {...}, {...} ]`.
- Any rule may carry `"subject"` (0.4.0): the named subject it is about ([named subjects](#named-subjects-040)).
- Any condition may carry `"reason"`: a translation key (`"mypack.too_dark"`, shown as written when no translation exists) or a text component (`{"text": "Too dark", "color": "red"}`). When the condition says no, this reason replaces its own.
- Data has no variables, loops or functions. Behaviour the vocabulary cannot say belongs in a type of its own (a Java type, or a script callback since 0.3.0: [scripts](scripts.md)).

### Heddle's own types

| Kind | Type | Settings | Answer |
|---|---|---|---|
| condition | `all` | `conditions: [...]` | yes when every one is yes (an empty list: yes); else the first no, with its reason |
| condition | `any` | `conditions: [...]` | yes when one is yes; else the first no's reason (an empty list: no) |
| condition | `not` | `condition` | the opposite |
| condition | `compare` | `left`, `right` (quantities), `op`: `<` `<=` `=` `>=` `>` `!=` | the comparison. `=` and `!=` compare the two doubles **exactly** (`0.1 + 0.2 = 0.3` is no): use `<=` and `>=` for a range |
| quantity | `constant` | `value` | the value |
| quantity | `sum` | `terms: [...]` | their sum (empty: 0) |
| quantity | `product` | `factors: [...]` | their product (empty: 1) |
| quantity | `clamp` | `value`, optional `min`, `max` | the value held between the bounds; if the bounds cross, `min` wins |
| quantity | `curve` | `input`, `points: [[x, y], ...]` (x strictly rising, one point or more) | straight lines between the points, flat beyond the ends |
| quantity | `score` | optional `default` (0) | the context's score, or the default when it has none |
| quantity | `target_number` (0.9.0) | `name` (1 to 64 of `a-z`, `0-9`, `_`), optional `default` (0) | the context's target's number by that name (a blob's `size`, a vein's drawn `richness`), or the default when there is no target or it has no such number. Answers on a client |
| outcome | `sequence` | `outcomes: [...]` | each in order, with the same context and outputs |
| condition | `chance` (0.4.0) | `probability` (a quantity) | draws one number from `ctx.random()` (`nextDouble()`, before the probability is evaluated, so always exactly one draw) and says yes when it is below the probability, held between 0 and 1 (NaN as 0). No: "Not this time (a 10% chance)" |
| outcome | `if` (0.4.0) | `condition`, `then`, optional `else` (outcomes; bare lists are sequences) | runs `then` when the condition holds, else `else` or nothing, with the same context and outputs |
| quantity | `min`, `max` (0.4.0) | `values: [...]` (one or more) | the smallest, the largest; an empty list is refused when read |
| quantity | `difference` (0.4.0) | `left`, `right` | `left` minus `right` |
| quantity | `quotient` (0.4.0) | `dividend`, `divisor`, optional `fallback` (a quantity, 0) | the division; the `fallback` when the divisor is 0 or the result is not a finite number (never a throw, never infinity). The dividend is evaluated first, then the divisor, always; the fallback only when it is needed |
| quantity | `round` (0.4.0) | `value`, optional `mode` (`down`, `up`, `nearest`: the default), optional `step` (a number above 0, 1) | the value rounded to a whole multiple of `step`; in `nearest` halves go up (2.5 gives 3, -2.5 gives -2). Steps that are not whole carry floating point (0.3 to step 0.1 can give 0.30000000000000004): write percentages as whole numbers |
| quantity | `random` (0.4.0) | optional `min`, `max` (quantities, 0 and 1), optional `whole` (`false`) | one draw from `ctx.random()`: not whole, from `min` up to but not including `max`; whole, a whole number from `min` to `max`, both included. Crossed bounds answer `min` (rounded to the nearest whole number when `whole`, as is a whole range holding no whole number). Each evaluation draws again: what must stay (a vein's richness) is stored by whoever asked |
| quantity | `if` (0.4.0) | `condition`, `then`, optional `else` (quantities; `else` 0) | `then` when the condition holds, else `else`. Only the branch taken is evaluated, so a `random` in the other draws nothing. Shares its name with the outcome `if`: which one is read depends on where it stands |
| condition | `predicate` (0.5.0) | `predicate`: a vanilla loot condition (an object) or a predicate file's ID (a string) | vanilla's answer, from a loot context built from the rule's context ([vanilla's predicates](#vanillas-predicates-and-loot-tables-050)) |
| quantity | `loot_number` (0.5.0) | `provider`: a vanilla number provider | the provider's number, as above |
| quantity | `light` (0.5.0) | optional `kind`: `combined` (default), `sky`, `block` | the light at `position()`, 0 to 15: `combined` is what a player sees (sky light darkened by the time and weather, or block light, whichever is higher); `sky` and `block` are those layers alone. 0 with no position, where the chunk is not loaded (never loaded for it), or outside the world's build height (above the world vanilla's sky light is 15; `light` counts only places in the world). `sky` and `block` answer on a client; `combined` (and no `kind`) is server-only because a client level updates its sky darkening only when it is created, while a server level updates it every tick |
| quantity | `time_of_day` (0.5.0) | none | the ticks into the current day, 0 to 23999 (0 sunrise, 6000 noon, 13000 nightfall, 18000 midnight), as vanilla's `time_check` counts. Answers on a client: a client's clock can differ from the server's by up to a second between time packets (and a mod that smooths the client's clock, such as BetterDays, moves it within that span), so a rule at an exact threshold can flip a moment early or late on a client |
| quantity | `moon_phase` (0.5.0) | none | 0 to 7: 0 the full moon, 4 the new moon. Answers on a client, with the same client clock tolerance as `time_of_day` |
| quantity | `health` (0.5.0) | optional `of`: `share` (default), `points` | the context's entity's health: as a share of its maximum, 0 to 1 (feeds `curve` or `chance` directly), or in points (a heart is 2). 0 with no living entity. Answers on a client from synced entity data and a synced attribute (to see on a client) |
| condition | `fluid_is` (0.5.0) | `fluid`: an ID or `#tag`; optional `amount`: `{ "min": <mB>, "max": <mB> }` (either end, both included) | yes when the context's fluid is that fluid (or in the tag) within the amounts. No: "No fluid here", "<fluid> is not <fluid>", "<n> mB is not within <range>". A fluid ID no fluid has is refused when read; `minecraft:empty` always. Answers on a client |
| condition | `tool_can` (0.7.0) | `ability`: an item ability's name, as NeoForge names it (`pickaxe_dig`, `axe_strip`, `shears_dig`) | yes when the context's item stack can perform the ability (NeoForge's `ItemStack.canPerformAction`, asked of the stack, never an item tag). No: "No item here", "<item> cannot do <ability>", "No tool can do <ability>" while no loaded mod has made that ability (looked up each time, logged once per rule). Answers on a client |
| outcome | `pick` (0.4.0) | `options: [{ "weight": <quantity>, "outcome": <outcome> }, ...]` (one or more) | runs exactly one option's outcome, by weight: one draw first (whatever the weights), then each weight in order; a weight of 0 or below, or not a number, is never chosen; when every weight is 0 nothing runs |

"From one parent or the other", half and half: `{ "type": "pick", "options": [ { "weight": 1, "outcome": <from parent_a> }, { "weight": 1, "outcome": <from parent_b> } ] }`. A vein's richness, a whole percentage: `{ "type": "random", "min": 0, "max": 100, "whole": true }`.

### No quantity answers infinity or NaN (0.4.0)

Whatever type answered (Heddle's, a mod's, a script's), a quantity read through Heddle never hands its caller infinity or NaN: such an answer becomes **0**, the quantity stand-in, and the log gets one warning for that rule (once, however often it is asked). The guard acts at every level, since every nested quantity is a rule of its own: in `{ "type": "sum", "terms": [ <a product that overflows>, 5 ] }` the product answers 0 and the sum 5. `quotient`'s `fallback` applies first, so a fallback the pack maker chose wins. **This changes what 0.3.0 answered in that one corner**: a `product` that overflowed, or a mod's type returning NaN, gave infinity or NaN to the caller in 0.3.0, and gives 0 from 0.4.0. A large finite number (1e300) is left alone. (A quantity a mod makes itself and evaluates without `RuleReader` never passes Heddle, so it is not guarded.)

A rule with a chance that rises with a value, and a branch: the author's mutation rule, with Qualia's types.

<!-- schema: rule -->
```json
{
  "type": "if",
  "condition": { "type": "all", "conditions": [
    { "type": "qualia:quale_is", "subject": "parent_a", "quale": "mypack:coat", "has": "silver" },
    { "type": "qualia:quale_is", "subject": "parent_b", "quale": "mypack:coat", "has": "dusk" },
    { "type": "chance", "probability": { "type": "curve",
        "input": { "type": "qualia:quale", "subject": "parent_a", "quale": "mypack:vigour" },
        "points": [[0, 0.02], [100, 0.2]] } }
  ] },
  "then": { "type": "qualia:set_quale", "subject": "offspring", "quale": "mypack:coat", "mode": "add", "value": "moonlit" }
}
```

(Since Qualia 0.4.0 an entity can carry qualia, so its types find a carrier on an entity parent: [Qualia on entities](../../qualia/docs/entities.md).)

An example: "the score, through a curve, at least 40, and roofed":

<!-- schema: rule -->
```json
{
  "type": "all",
  "conditions": [
    { "type": "compare", "op": ">=", "right": 40,
      "left": { "type": "curve", "input": { "type": "score" }, "points": [[0, 0], [0.5, 30], [1, 100]] } },
    { "type": "mymod:roofed", "reason": "mypack.needs_a_roof" }
  ]
}
```

## Unknown types and late binding

- **A type nobody registered is not an error.** The rule reads, and answers as a stand-in: a condition says no (reason `heddle.rule.unknown_type`), a quantity is 0, an outcome does nothing. One warning per type and kind is logged, at the first read, and again only after the registered types change. So a pack's data that names a mod which is not installed still loads.
- **Every rule binds late.** What the reader returns holds the type's ID and settings and resolves them against the registered types; when those change (a script reload, for one), it resolves again at its next evaluation, which costs one integer compare when nothing changed. So a type that arrives after the data was read starts answering by itself, a replaced type answers with its new code, and nobody holding parsed rules has to do anything.
- **Bad settings** for a known type are an error at the first read, with the path (`conditions[2]: heddle:compare: right: missing`): the owning mod decides whether that refuses its file. Bad settings found at a later re-resolve (a type replaced by one that reads its settings differently) log one warning, and the rule answers as a stand-in until the types change again.
- **Rules on a client (0.6.0).** Every rule type is server-only by default. A rule read through Heddle answers `answersOnClient()` true only when its type declared yes for its settings and every nested rule its `parse` read through Heddle's reader says yes (`answersOn(level)` is always true on a server level, and follows `answersOnClient()` on a client); bare numbers answer yes, focused rules follow their inner rule, and outcomes, script types and late script rules always answer no. It is worked out again at every re-parse and never kept across a reload. Among Heddle's own types, `all`, `any`, `not`, `compare`, `if` (as a quantity), `constant` (and bare numbers), `sum`, `product`, `clamp`, `curve`, `score`, `min`, `max`, `difference`, `quotient`, `round`, `fluid_is`, `tool_can` (0.7.0), `health` (to see on a client), `time_of_day`, `moon_phase`, and `light` with `kind: "sky"` or `"block"` answer on a client; `light` with `kind: "combined"` or no `kind`, `chance`, `random`, `pick`, `predicate`, `loot_number` and every outcome are server-only. A rule evaluated anyway on a client where it cannot answer gives the stand-in (no with `heddle.rule.server_only`, "This needs the server", or the rule's own `reason`; 0; nothing) and logs once per rule. The exception is a condition or quantity that resolves to no rule at all (its type is not registered, or its settings stopped reading at a re-resolve): it answers on a client as on a server (no with `heddle.rule.unknown_type`, or its own `reason`; 0) and logs no server-only line, though `answersOnClient()` stays false for it.

## Reading rules in your mod

```java
// inside a reload listener, with the registries it was handed:
RuleReader reader = HeddleApi.rules(registries);
DataResult<Condition> rule = reader.condition(json.get("when"));
rule.ifError(e -> LOG.error("{}: {}", fileId, e.message()));

// a rule inside your own Codec:
Codec<MyRecipe> CODEC = RecordCodecBuilder.create(i -> i.group(
        HeddleApi.rules(registries).conditionCodec().fieldOf("when").forGetter(MyRecipe::when)
) .apply(i, MyRecipe::new));
```

`HeddleApi.rules()` with no argument binds to the running server's registries, and throws `IllegalStateException` when no server is running. Encoding a rule through the Codecs gives back the JSON it was read from (`source()`).

## Registering a type

```java
@Mod("mymod")
public final class MyMod {
    public MyMod(IEventBus modBus) {
        modBus.addListener(RegisterHeddleEvent.class, e -> {
            e.condition(ResourceLocation.fromNamespaceAndPath("mymod", "roofed"), Roofed::parse);
        });
    }
}

record Roofed(JsonElement source) implements Condition {
    static DataResult<Condition> parse(JsonObject settings, RuleReader reader) {
        return DataResult.success(new Roofed(settings));
    }

    @Override
    public Verdict test(RuleContext ctx) {
        return ctx.position()
                .map(pos -> Verdict.of(!ctx.level().canSeeSky(pos.above()), Component.translatable("mymod.not_roofed")))
                .orElseGet(() -> Verdict.no(Component.translatable("mymod.no_position")));
    }
}
```

- `RegisterHeddleEvent` is a mod-bus event, posted once on the main thread during common setup, to each mod in turn with its container active.
- A type's ID must be in your mod's namespace; a second registration of an ID throws. After the event, the Java types are fixed.
- Read nested rules with the `reader` you are handed, and prefix their errors with where they sit, so the path reaches the pack maker.
- Never throw for a missing context field: answer no with a reason (a condition) or a documented fallback (a quantity).
- `Verdict.no` always needs a reason; the record refuses a no without one.
- **Reserved setting names** (since 0.6.0). Heddle owns `type`, `reason`, `subject` (`RuleReader.RESERVED`) and every name starting with `heddle_` (`RuleReader.RESERVED_PREFIX`; check both with `RuleReader.reserved(key)`). Heddle reads `reason` and `subject` itself and takes `reason`, `subject` and every `heddle_` key off a copy of the rule's settings before any type's `parse` sees them (`type` stays in the settings, and `source()` keeps the caller's JSON untouched). Never read one of Heddle's names as your own; every setting Heddle adds to rules later starts with `heddle_`.
- **Answering on a client** (since 0.6.0). A type is server-only unless its author declares otherwise: override `answersOnClient(JsonObject settings)` to return `true` only when a rule with those settings reads only what a client holds (the context's level, position, entity, stacks, synced data), draws no random number and needs no server state. Heddle calls it after a successful `parse`, with the same settings, and combines it with every nested rule `parse` read through the handed `RuleReader` (an outcome type's answer is ignored, since outcomes never run on a client). **The declaration is the author's promise for everything the rule evaluates.** A rule `parse` reads through the handed reader is folded in for you. A rule it does not read through that reader (JSON kept and read later, a rule built in code, a rule looked up by ID) is not, and `answersOnClient` is given only the settings, never the parsed rule: so declare `false` unless the settings alone show that every such rule can answer on a client.
- **Which threads call your type.** `parse` may run on any thread, several at once. A rule inside a loot table, a predicate file or an item modifier is read on vanilla's loot-loading worker threads, in parallel, and before that reload's reload listeners have run, so your mod's own data from the same reload is not loaded yet. Every rule is also read again, on whichever thread next evaluates it, after the registered types change (each script load, so twice per `/reload`). So `parse` must be safe on any thread, change nothing outside the rule it returns (nor the settings it is handed), and not depend on data your mod loads in a reload listener: check such data when the rule answers, as Qualia's own types do.
- **Where rules are evaluated.** On the level's own thread: the server thread for a server level. A type may assume it, and must, for the level's random source (the default for `chance`, `random` and `pick`) throws when two threads use it at once.

## What is left for later

- Script-registered types joined the same registries as a second source of types in 0.3.0 ([scripts](scripts.md)); nothing above changed.
- Every type declares whether it can answer on a client since 0.6.0 (server-only by default); a watch service by which the server evaluates a server-only rule and sends its answer to a client comes later (phase 2a, with Knack).
