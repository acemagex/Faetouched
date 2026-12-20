---
title: "Heddle Rules: Context, Subjects & Randomness"
summary: "Heddle rule evaluation context, named subjects, deterministic random seeds, block subjects, and dying entities."
kind: spec
status: active
updated: 2026-12-20
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/rule/**
depends_on:
  - suite/heddle/docs/architecture.md
---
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
