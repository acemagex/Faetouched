# Heddle 0.4.0: named subjects, a chance and a conditional outcome, on paper

Backlog B-099 (phase 1, segment 6). The sketch the brief asks for before any implementation, beside the design records of 0.2.0 ([api-sketch.md](api-sketch.md)) and 0.3.0 ([api-sketch-2b.md](api-sketch-2b.md)), whose shapes it keeps: nothing in 0.3.0's `api` changes, and everything below is added. Since built (the status line below says what and where). Once agreed, the pack maker's and the mod author's pages in this folder are written from it, and this page becomes the record of the segment's choices.

Sources: the brief (`.claude/handoffs/2026-12-02-phase1-heddle-subjects-chance-brief.md`); [Heddle's contract](../../../knowledge/apis/suite-heddle.md) and [Qualia's](../../../knowledge/apis/suite-qualia.md), "Entities as carriers"; Heddle 0.3.0's code (`RuleContext`, `Outputs`, `rule/Reader`, `rule/BoundRules`, `rule/Bound`, `script/ScriptTypes`, `command/HeddleCommands`, `compat/kubejs/HeddleKubePlugin`); Qualia 0.3.0's four rule types (`qualia/rule/`: `QualeIs`, `QualeQuantity`, `SetQuale`, `RuleSupport`) and `QualiaCore.stackOf`, its first user. Minecraft names used below (`RandomSource.create(long)`, `Level.getRandom()`, `Entity.isRemoved()`, `EntityArgument.entity()`) are rechecked against the installed client jar with `javap` before they are built on.

**Status.** Sections 1 to 9 agreed by the plan's session (f6861012) on 2026-12-02, with three changes folded in (an input subject's empty view, when a script may read a rule, what a focus costs; each marked "agreed change"). Section 3b agreed as written; the author confirmed its place, and with it section 3c (a conditional quantity, a weighted choice, the guard against infinity), 2026-12-02: both built, in commits of their own after the core.

**Revision 2** (after the first review of `0be6cd77`, and while building): an entity is gone when it is not alive (`isAlive()`, so a dead mob in its death animation counts); a focused outcome's view keeps every named slot reachable; the command's options are parsed by hand (and a bare-number rule still works); `chance`'s reason key is `heddle.condition.chance` and its draw is `nextDouble()`; `seed(long)` is Xoroshiro; the binary control's procedure is written down; facts with a present subject are tested in the test world, since plain Java tests cannot make a stack; three more choices are listed. Each place is marked "revision 2".

**Revision 3** (after the second to fifth reviews, while building sections 3b and 3c): a focus on an outer outcome does not see a write made inside it (only a subject on the `if` itself does); an input's view keeps the named slots; a whole `random` with no whole number between its bounds answers `min` rounded; `pick` scales its weights so their sum cannot overflow; `round`'s nearest is exact (not `floor(x + 0.5)`); `quotient` evaluates its dividend first, always; a non-whole `random` cannot overflow between huge bounds. Each place is marked "revision 3" where the text changed.

**Marks.** A line ending **(choice)** is a decision the brief left open; each is listed again under "Choices" at the end.

## The shape in one paragraph

A context gains **named subjects**: an item stack, a fluid stack or an entity under a name the asker picks (`parent_a`, `gas_a`, `offspring`). A rule never asks for a subject by name in its own code: **any rule object in data may carry `"subject": "<name>"`**, a key Heddle reads (as it reads `"reason"`) and takes off before the type sees the settings, and that rule (and everything inside it) is then evaluated with the subject as the context's own item, fluid or entity. So `qualia:quale` with `"subject": "parent_a"` reads parent A's value with no change to Qualia, and a script type does the same. For outcomes, `Outputs` gains **named slots** beside its positional lists, fixed in their names as the lists are in size; an outcome focused on a subject sees only that subject's slot. A **random source** rides on the context (the level's by default, or one seeded by the caller), and two new types use it and the subjects: the condition **`chance`** (a quantity as its probability) and the outcome **`if`** (`condition`, `then`, optional `else`). Six quantities join them at the plan's session's request: **`min`, `max`, `difference`, `quotient`, `round`** and **`random`**. A small KubeJS binding, `Heddle`, lets a pack's script build such a context and evaluate a rule read from data; `/heddle eval` gains `subject` and `seed` options.

## 1. Named subjects

### In the context: every public addition to `dev.acemagex.heddle.api`

```java
/** One thing a rule can be about: an item stack, a fluid stack or an entity. Immutable; stacks are copied in. */
public final class Subject {
    public enum Kind { ITEM, FLUID, ENTITY }

    public static Subject item(ItemStack stack);        // copies the stack; refuses null (an empty stack is allowed)
    public static Subject fluid(FluidStack stack);      // copies the stack; refuses null
    public static Subject entity(Entity entity);        // holds the reference, stores nothing on the entity; refuses null

    public Kind kind();
    public Optional<ItemStack> item();                  // present for ITEM: the subject's own copy, which a rule must not change
    public Optional<FluidStack> fluid();                // present for FLUID
    public Optional<Entity> entity();                   // present for ENTITY while the entity is there: empty once it is removed or unloaded
    public boolean present();                           // false only for an entity that is gone (see below)
}
```

`RuleContext` gains (all optional, as every field but the level):

```java
public Optional<Entity> entity();                       // the entity the question is about: the context's own, beside item() and fluid();
                                                        //   empty once the entity is removed or unloaded
public Optional<Subject> subject(String name);          // a named subject, or empty when there is none by that name
public Set<String> subjectNames();                      // the names, in the order they were given
public Optional<RuleContext> focus(String name);        // a copy whose item, fluid and entity are this subject's (the other two empty),
                                                        //   every other field and every subject kept; empty when the name is missing
                                                        //   or names an entity that is gone
public Optional<RuleContext> focus(String name, Outputs outputs); // for an outcome (revision 2, as built): a named slot's current
                                                        //   stack stands in for the subject; otherwise focus(name)
public RandomSource random();                           // section 2

// RuleContext.Builder
public Builder entity(@Nullable Entity entity);
public Builder subject(String name, Subject subject);   // a second subject under a name replaces the first
public Builder itemSubject(String name, ItemStack stack);    // = subject(name, Subject.item(stack))
public Builder fluidSubject(String name, FluidStack stack);  // = subject(name, Subject.fluid(stack))
public Builder entitySubject(String name, Entity entity);    // = subject(name, Subject.entity(entity))
public Builder noSubject(String name);                  // takes one off (for toBuilder() copies)
public Builder random(RandomSource random);             // section 2
public Builder seed(long seed);                         // section 2
```

- **Names** are 1 to 64 characters of `a-z`, `0-9` and `_`, chosen by the asker; the builder refuses anything else (`IllegalArgumentException`), and the reader refuses it in data. No name is reserved: the context's own item, fluid, entity and actor are not subjects (choice).
- The shortcut setters have distinct names (`itemSubject`, not an overloaded `subject`) so a script calling them through Rhino never meets an ambiguous overload (choice).
- `toBuilder()` carries the subjects, the entity and the random source.

### In data: `"subject"` on any rule

```json
{ "type": "qualia:quale", "quale": "mypack:purity", "subject": "parent_a" }
```

- **Any rule object of any kind may carry `"subject"`**: a condition, a quantity or an outcome, a Java type, a script type or Heddle's own. Heddle reads it, checks the name, and **takes it off the settings the type is handed** (a copy; `source()` still gives back the JSON as written). The type never learns that names exist. A bare number or a bare list cannot carry it (wrap the list in `{ "type": "sequence", "outcomes": [...], "subject": ... }`).
- The key is taken off because a type may treat unknown keys as its own: Qualia's `quale_is` reads its one non-own key as its test, so a `subject` left in would read as a second test (checked in `QualeIs.type`). Taking it off is what lets Qualia 0.3.0 work unchanged.
- **What it does**: the rule (and every rule nested inside it) is evaluated with `ctx.focus(name)`. So `{ "type": "all", "subject": "ore", "conditions": [...] }` focuses a whole subtree; a nested rule with its own `subject` focuses again, from the same subjects (the subjects stay in a focused context, so focusing is never a dead end).
- Focus changes only the context's item, fluid and entity. The level, position, part, actor, score and random source stay as the asker gave them (choice: an entity subject does not move the position to the entity).
- **The key is reserved from 0.4.0 on**: a type registered against 0.3.0 that read a setting called `subject` would no longer see it. No type in the suite does (Qualia's settings are `quale`, `carrier`, `outputs`, `score`, `value`, `mode` and a test key); the reservation is written into `rules.md` beside `reason` (choice: the key's name; `"on"` was the other candidate).

**A missing subject, and an entity that is gone.** A rule focused on a name the context does not hold, or on an entity subject whose entity has been removed or has unloaded with its chunk, answers as Heddle's stand-ins answer an unknown type (choice):

| Kind | Answer |
|---|---|
| condition | no, reason `heddle.rule.no_subject` ("No subject named %s") or, with the rule's own `reason`, that reason |
| quantity | 0 |
| outcome | does nothing |

No log line: a missing subject is a normal answer (a machine with an empty input slot), not a mistake in data (choice). Heddle holds an entity subject as a plain reference and asks `isAlive()` at each read (revision 2, from the first review: `isRemoved()` stays false for the 20 ticks of a mob's death animation, while NeoForge's patched `LivingEntity.isAlive()` is `!isRemoved() && getHealth() > 0`, read with `javap`): a dead mob, a discarded entity and an entity unloaded with its chunk (removed, `RemovalReason.UNLOADED_TO_CHUNK`) are one case, "gone", and a context is not meant to be kept past the tick it was made in (written on `RuleContext`). Heddle never looks an entity up by UUID and never loads a chunk.

### What a focus costs (agreed change 3)

The builder copies each stack once, when it is given. **A focus copies no stack**: `focus(name)` makes a context that shares the parent's own copies, its subjects map (immutable, shared) and its random source. And it is made **once per context and name**: the context keeps the focused copies it has made (a small map, filled on first use, benignly racy since a focused context is immutable and equal to any other made from the same parent), so a rule tree evaluated against one context, however many of its rules carry `"subject"`, pays one map lookup per focused rule after the first. Segment 8's every-tick trees, built once per tick with a fresh context, pay one small object per subject actually focused, and nothing per stack. A focused rule reading the name costs nothing extra: the name is read and checked once, when the rule is read. Inside an outcome, a focus on a name with a named slot makes a new context each time (the slot's current stack must stand in), still without copying a stack: the slot's stack is shared, which is safe because only outcomes see slots, and outcomes may change outputs anyway. A JUnit row holds this: a focused context's `item()` is the same object as the parent's subject's, and two focuses of one name give the same context.

### How each kind of rule reaches a subject

| Kind | In data | In a Java type | In a script type |
|---|---|---|---|
| condition | `{ "type": "qualia:quale_is", "subject": "parent_a", "quale": "mypack:coat", "has": "silver" }` | reads `ctx.item()` as always; or `ctx.subject("parent_a")` directly, for a type that compares two subjects | `ctx.item()` under a focus, or `ctx.subject('parent_a').orElse(null)` |
| quantity | `{ "type": "qualia:quale", "subject": "gas_a", "quale": "mypack:pressure" }` | the same | the same |
| outcome | `{ "type": "qualia:set_quale", "subject": "offspring", "quale": "mypack:coat", "mode": "add", "value": "moonlit" }` | writes onto `outputs` as always (it sees the subject's slot only, below) | the same |

### Outcomes acting on a named subject: named slots in `Outputs`

`Outputs` keeps its two positional lists, fixed in size, and gains **named slots**, fixed in their names: a holder may replace the stack in a named slot but never add or remove a name.

```java
// Outputs
public static Builder builder();
public Optional<ItemStack> item(String name);           // the stack in a named item slot
public Optional<FluidStack> fluid(String name);         // the stack in a named fluid slot
public void setItem(String name, ItemStack stack);      // replaces it; IllegalArgumentException for a name that is no item slot
public void setFluid(String name, FluidStack stack);    // the same for fluids
public Set<String> names();                             // every named slot, items and fluids
public Outputs focus(String name);                      // revision 2, as built: what an outcome focused on name is handed
public static boolean Subject.isValidName(String name); // revision 2, as built: the name rule, for slots and subjects alike

// Outputs.Builder: positional stacks in order, named slots by name; a name is one slot (item or fluid, not both)
public Builder item(ItemStack stack);
public Builder fluid(FluidStack stack);
public Builder item(String name, ItemStack stack);
public Builder fluid(String name, FluidStack stack);
public Outputs build();
```

When an outcome is focused on `name`:

- **The context** is `ctx.focus(name)`, except that when `outputs` has a named slot `name`, its *current* stack stands in for the subject (in the focused context's item or fluid and in its subject of that name), so a condition inside an `if` reads what earlier steps of a `sequence` already wrote. A name in the slots but not in the context's subjects works too: a new offspring stack can be an output only.
- **The outputs** the focused outcome is handed are `outputs.focus(name)`: outputs whose positional `items()` (or `fluids()`) is that one named slot, written through to it (no write-back step), so `SetQuale`, which writes over every non-empty positional output, writes the offspring alone. **Every named slot stays reachable by name** in that view, shared with the outer outputs (revision 2, from the first review), so an outcome nested inside (`slag` under an `if` focused on `product`) can focus on another slot. For an entity subject, or an input, the positional lists are empty: an outcome acts on a live entity directly (Qualia's entity carrier is segment 7's), never through stacks.
- **What a condition reads.** A condition sees no outputs, only its context: a condition focused on `product` inside an *unfocused* `if` reads the context's subject `product` as the asker gave it, not the slot's current stack. To read what earlier steps wrote, put the `subject` on the `if` itself, whose focus carries the slot's current stack into the context its condition gets. A focus on an *outer* outcome is not enough (revision 3, from the second review): its stack is taken when that outer outcome starts, so an unfocused `if` inside a focused `sequence` reads the stack from before the sequence's earlier steps replaced it.
- **A subject with no slot** (an item or fluid in the context's subjects but not among the named slots: an input): the focused outcome is handed an **empty view** (empty positional lists, every named slot still reachable by name, and `Outputs.none()` when there are no named slots at all: revision 3), so an input is never written; the context is focused on it as usual, so the outcome can still read it (agreed change 1).
- **No slot and no subject by that name**: the outcome does nothing (the table above).
- `Outputs.of`, `ofItems`, `none` give no named slots, so every 0.3.0 caller and every 0.3.0 outcome sees exactly what it saw. `MadeEvent` carries the same `Outputs`, so a made notice can carry named slots too; its "change, never add or remove" rule covers names as it covers positions.

## 2. A chance, and the random source

```java
// RuleContext
public RandomSource random();   // the source every random rule draws from: the one given to the builder; else the level's own,
                                // level().getRandom()

// RuleContext.Builder
public Builder random(RandomSource random);   // a caller's own source (shared, not copied: draws advance it)
public Builder seed(long seed);               // = random(new XoroshiroRandomSource(seed)): a fresh source for this context
                                              //   (revision 2: RandomSource.create(seed), Java's LCG, gave first draws for
                                              //   seeds 0 to 39 all on one side of 0.5; Xoroshiro mixes the seed first)
```

- **One source per context, shared by its focused copies and `toBuilder()` copies**, so one evaluation of one rule tree draws from one stream, in the order the rules ask.
- **What "repeatable" promises**: two contexts built with the same seed, asked the same rules in the same order, give the same answers, with the same versions of Heddle and Minecraft. No more: a context reused for a second evaluation goes on along its stream (build a new one with the seed again), and a rule that asks in a different order (an `any` that stops at its first yes) draws a different number of times.
- The level's own source, the default, is the level's main-thread generator: evaluate on the level's thread, as every caller already does.
- **Seeds from each side**: Java `RuleContext.of(level).seed(42L)`; a script `Heddle.context(level).seed(42).build()`; a command `/heddle eval condition seed 42 {...}`.
- **Other random rules need nothing new**: the `random` quantity (section 3b) reads `ctx.random()` as `chance` does, and so would a later weighted choice.

### The type: `chance`

| Kind | Type | Settings | Answer |
|---|---|---|---|
| condition | `chance` | `probability` (a quantity) | draws one number with `ctx.random().nextDouble()` (in [0, 1)), before the probability is evaluated, and says yes when it is below the probability; the probability is held between 0 and 1 (NaN counts as 0). No: reason `heddle.condition.chance` ("Not this time (a %s chance)"), named as the built-in conditions' reasons are |

- **It always draws exactly one number**, even at 0 and 1, so the draws a tree makes do not depend on the values its probabilities take (choice).
- `"probability": 0.1`, or a formula: `{ "type": "curve", "input": { "type": "qualia:quale", "subject": "parent_a", "quale": "mypack:vigour" }, "points": [[0, 0.02], [100, 0.2]] }`.
- Read errors: `probability: missing`, and a bad quantity under it with its path.

## 3. The conditional outcome: `if`

| Kind | Type | Settings | Answer |
|---|---|---|---|
| outcome | `if` | `condition`, `then` (an outcome), optional `else` (an outcome) | tests the condition with the outcome's context; runs `then` when it is yes, else `else` (or nothing), with the same context and outputs |

- `then` and `else` may be bare lists (sequences), as anywhere an outcome is expected.
- With a `subject` on the `if`, the condition and both branches are focused on it; each of them may focus elsewhere with its own `subject`.
- Read errors: `condition: missing`, `then: missing`, and nested errors with their paths (`then[1]: qualia:set_quale: ...`).
- The name `if` (choice; `when` was the other candidate).

## 3b. More arithmetic, and a random number (added at the plan's session's request, 2026-12-02)

Two mechanisms from the gameplan's "Phase 1 extended" list, moved into this segment by the plan's session. In the style of Heddle's own quantities, each one line of settings; any quantity setting takes a bare number:

| Kind | Type | Settings | Answer |
|---|---|---|---|
| quantity | `min` | `values: [...]` (one or more quantities) | the smallest |
| quantity | `max` | `values: [...]` (one or more) | the largest |
| quantity | `difference` | `left`, `right` | `left` minus `right` |
| quantity | `quotient` | `dividend`, `divisor`, optional `fallback` (a quantity, 0 by default) | `dividend` divided by `divisor`; the `fallback` when the divisor is 0 or the result is not a finite number |
| quantity | `round` | `value`, optional `mode`: `down` `up` `nearest` (default `nearest`), optional `step` (a number above 0, default 1) | the value rounded to a whole multiple of `step`: down and up towards minus and plus infinity, nearest with halves going up (2.5 gives 3, -2.5 gives -2) |
| quantity | `random` | optional `min`, `max` (quantities, 0 and 1 by default), optional `whole` (`true`/`false`, default `false`) | a number drawn from `ctx.random()`: not whole, uniform from `min` up to but not including `max`; whole, a uniform whole number from `min` to `max`, both included |

- **The smallest set:** five types cover the four asks. Subtracting and dividing could be written today with `sum`, `product` and a constant -1, but dividing by a quantity could not, and `difference` reads as the author writes it. `min` and `max` stay two types, like `sum` and `product`, rather than one with an `op` (choice).
- **Dividing by zero never throws and never hands a caller infinity or NaN:** `quotient` answers its `fallback`. The same guard covers 0/0 and an overflow (1e308 / 1e-10). Other quantities were to gain no guard in this segment; the author then asked for one on every quantity (section 3c, from the author's confirmation), and `quotient`'s fallback still applies first.
- **`min`, `max` with an empty list** is a read error (`values: needs one quantity or more`): there is no honest answer to "the smallest of nothing" (choice: `sum` and `product` answer 0 and 1 for an empty list because those are their identities; `min` and `max` have none).
- **`round`'s step** is a plain number, not a quantity, checked when the rule is read (`step: a number above 0`) (choice: a step that changes per context is a formula nobody has asked for, and a step of 0 at run time would need a fallback of its own). Steps that are not whole numbers inherit floating point: `round` of 0.3 to `step` 0.1 can give 0.30000000000000004. Write percentages as whole numbers (70, not 0.7) to stay exact.
- **`random` always draws exactly one number**, as `chance` does, whatever its bounds (choice). Bounds that cross (`min` above `max`) answer `min`, as `clamp` does; `whole` with no whole number between the bounds (0.2 to 0.8) answers `min` rounded to the nearest whole number (choice; revision 3, section 3c: it said "as written"). Whole bounds are read as the whole numbers inside them: `min` 0.5, `max` 3.5 draws from 1, 2, 3.
- **A seed makes it repeatable** exactly as it does `chance`: one source per context, shared by every random rule in the tree in the order they ask.
- **Each evaluation draws again.** The author's vein richness, "random whole value from 0-100%", is `{ "type": "random", "min": 0, "max": 100, "whole": true }`, drawn once where the vein is made and then kept by whoever stores it (in a quale, from segment 7's "set a quale from a number"): Heddle remembers nothing between evaluations.
- Read errors name the setting: `mode: down, up or nearest`, `whole: true or false`, nested quantities with their paths.

### What these mean for the planned bridge to vanilla's predicates and loot tables

Nothing here makes that bridge harder, and two things were shaped for it. A loot context carries its own random source, and `RuleContext.Builder.random(RandomSource)` takes any source and shares it rather than copying it. So a Heddle rule evaluated from a loot table draws from the loot table's random source, and a seeded loot table stays repeatable. A loot context's parameters map onto what a context holds: `origin` to the position; `this_entity` to the context's own entity and also a subject; `attacking_entity`, `direct_attacking_entity` and `last_damage_player` to subjects of those names (the last also the actor); `tool` to an item subject; `block_state` waits for a block subject (a gap below). Vanilla's parameter names already fit Heddle's subject names (`[a-z0-9_]`). A loot function that runs a Heddle outcome on its one stack is the one-slot `Outputs` view the outcomes already use. Two notes for that segment: a loot table may be evaluated where the level's thread rule matters less (the default random source is never used there, since the loot context always gives one); and the subject names the bridge picks become a public promise, so they should be written down once in its own sketch.

## 3c. A conditional quantity, a weighted choice, and the guard against infinity (the author's confirmation, 2026-12-02)

The author confirmed section 3b's place in this segment, two types from section 8, and the guard ("I confirm the assignments of the thirteen mechanisms, and the recommendations regarding all of the found gaps and changes"; "Add the guard against infinity"). Built without a further check, as the plan's session said.

| Kind | Type | Settings | Answer |
|---|---|---|---|
| quantity | `if` | `condition`, `then` (a quantity), optional `else` (a quantity, 0 by default) | `then` when the condition holds, else `else`. **Only the branch taken is evaluated**, so a `random` (or a `chance` in a nested `if`) in the other branch draws nothing |
| outcome | `pick` | `options: [{ "weight": <quantity>, "outcome": <outcome> }, ...]` (one or more) | runs exactly one option's outcome, chosen by weight with one draw from `ctx.random()` |

- **`if` as a quantity shares its ID with the outcome `if`**: the registries are per kind, so `{ "type": "if", ... }` is a quantity where a quantity is read and an outcome where an outcome is (choice: one name for one idea; `if_value` was the other candidate). Its condition is evaluated once, before either branch.
- **`pick`, one draw** (as built, the weights are scaled by the largest before they are added, so weights whose sum would overflow still choose exactly one: the fourth review): it draws one number with `ctx.random().nextDouble()` first, before any weight is evaluated, whatever the weights turn out to be (as `chance` does), then evaluates every weight in order and runs the option whose share of the total holds the draw. A weight of 0 or below, or not a number, counts as 0: that option is never chosen. When every weight is 0 nothing runs (the draw has still been made). Only the chosen outcome runs; the others are not evaluated. An empty `options` list is a read error (choice: as `min` and `max`, nothing to choose from has no honest answer).
- "From one parent or the other" is `{ "type": "pick", "options": [ { "weight": 1, "outcome": <copy from parent_a> }, { "weight": 1, "outcome": <copy from parent_b> } ] }`; the copying outcome itself is Qualia's (segment 7's computed carry entry). Weights may be formulas (a parent's dominance as a quale).

### The guard against infinity

- **No quantity read through Heddle ever hands a caller infinity or NaN**, whatever type answered (Heddle's own, a mod's Java type, a script type). The guard sits in the one place every rule read from data passes when it answers: the bound quantity (`BoundQuantity.value`, and the focused quantity, which wraps it). A non-finite answer becomes **0**, the quantity stand-in, the same answer a script type's bad number already gives.
- **Logged once per rule**, not per evaluation: one warning the first time that rule's answer is replaced, naming the rule's type and its JSON, then nothing more for that rule (a rule answering infinity every tick logs once).
- Because every nested quantity is itself a bound rule, the guard acts at each level: in `{ "type": "sum", "terms": [ <a product that overflows>, 5 ] }` the product answers 0 and the sum 5.
- **`quotient`'s own `fallback` applies first**, inside the type, so a pack maker's chosen fallback wins over the guard; the guard sees only what the fallback leaves (a fallback that is itself infinite is replaced by 0).
- A bare number is checked finite when read, as in 0.3.0, so it needs no guard.
- **It changes what 0.3.0 answers in one corner**: a quantity that answered infinity or NaN in 0.3.0 (a `product` that overflows, a mod type returning NaN) now answers 0, with one warning. Said in the README's change list and in `rules.md`. A large finite number (1e300) is left alone.
- A Java caller that evaluates a `Quantity` it made itself, not read through `RuleReader`, is not guarded (Heddle never sees that answer).

### Section 3b, one choice revisited

- `random` with `whole` and no whole number between the bounds (0.2 to 0.8), or crossed bounds, answers `min` **rounded to the nearest whole number** (revision 3, from the first review of section 3b, on 1666a900: answering 0.2 from a whole random would hand a stack count a fraction). Without `whole`, crossed bounds answer `min` as written.

## 4. The script-facing surface

Script types need nothing new: they are handed the `RuleContext`, so `ctx.subject('gas_a')`, `ctx.entity()` and `ctx.random()` are there, and a rule with `"subject"` focuses them as it focuses a Java type. `subject` is taken off their `settings` as `type` and `reason` are; a script outcome's `outputs` has the named slots (`outputs.item('offspring')`, `outputs.setItem(...)`).

New: a server binding, **`Heddle`**, added by the KubeJS plugin (`registerBindings`, as Qualia adds `Qualia`), so a pack's script (segment 7's machine handing over its inputs by name) can build a context and evaluate a rule read from data:

| Call | Gives |
|---|---|
| `Heddle.context(level)` | a `RuleContext.Builder` (the Java builder: `.position(pos)`, `.itemSubject('ore', stack)`, `.fluidSubject('gas_a', fluid)`, `.entitySubject('target', entity)`, `.seed(42)`, `.build()`) |
| `Heddle.outputs()` | an `Outputs.Builder` (`.item(stack)`, `.item('offspring', stack)`, `.build()`) |
| `Heddle.condition(json)`, `Heddle.quantity(json)`, `Heddle.outcome(json)` | the rule read from a plain script object (or a JSON string), against the running server's registries; **throws** with Heddle's path and message when it does not read. Read it once (at load) and keep it: it binds late like any rule |
| `Heddle.test(rule, ctx)` | `true` or `false` |
| `Heddle.reason(rule, ctx)` | the no's reason as text, or `null` for a yes |
| `Heddle.value(rule, ctx)` | the number |
| `Heddle.apply(rule, ctx, outputs)` | runs the outcome; returns `outputs` |

**When a script may read a rule (agreed change 2).** A pack maker writes `var rule = Heddle.condition({...})` at the top of a file. On a dedicated server the first load of the scripts runs on the `main` thread before the server exists (segment 2b's finding, and `HeddleApi.rules()` throws with no server: `Heddle.Impl.rules()` reads `ServerLifecycleHooks.getCurrentServer()`). So the three readers never need a server: **with a server running they read at once** (a bad rule throws there, with its path); **with none they hand back a rule that reads itself at its first use**, against the server then running, and binds late from there like any rule. A deferred rule that turns out not to read throws its path and message at its first use, and at every use after (it never answers as a silent stand-in, since the script asked for that rule). `Heddle.isReady()` says whether a reader would read at once, for a script that wants its errors at load. Test-world row: a rule read at the top of H6's file, on the dedicated server's first load, answers when the test runs.

The rule objects' own Java methods (`rule.test(ctx)`, `rule.value(ctx)`) stay callable too; the four calls exist so a script never handles a `Verdict` or an `Optional` (choice: four helpers, not only the raw objects).

## 5. The commands

`/heddle eval` takes four options before the JSON, in any order. **Parsed by hand** from one greedy argument with vanilla's own item, entity and resource-location parsers (revision 2): Brigadier's redirect loop would hand the command only the last context of the chain, losing the options before it. The JSON is whatever follows the last option (an object, a list, or a bare number as in 0.3.0). `subject` repeats (one per name; a name given twice keeps the last); `with`, `score` and `seed` given twice keep the last. A fluid's amount is read only when more input follows it: in `eval quantity subject g fluid minecraft:water 5`, the 5 is the rule.

| Option | Adds |
|---|---|
| `with <item>` | as in 0.3.0: the context's item |
| `score <0-1>` | as in 0.3.0 |
| `subject <name> item <item>` / `subject <name> fluid <fluid> [<amount>]` (1000 mB by default) / `subject <name> entity <entity>` | a named subject; `<entity>` is vanilla's single-entity selector (`@e[tag=h6_parent,limit=1]`) |
| `seed <long>` | the context's random source |

- For `eval outcome`, every item and fluid subject is also a named output slot of the same name, and the answer prints the named slots after the positional ones: `ran; outputs [...]; named {offspring: 1 minecraft:stone}`. It returns 1 + the item count of every item output, positional and named (named fluid slots do not count; 0.3.0's number when there are no subjects).
- Nothing else changes; no new subcommand.

## 6. Worked examples

### The author's mutation rule

"Parent A has quale x, parent B quale y; if so, the offspring has a modulatable chance to get outcome z". With Qualia's types and a labels quale `mypack:coat`, and the chance rising with parent A's `mypack:vigour` (a percentage) from 2% to 20%:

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

The asker (a breeding hook, segment 7) builds `RuleContext.of(level).position(pos).entitySubject("parent_a", a).entitySubject("parent_b", b).entitySubject("offspring", baby).build()` and applies the rule. **Today** (Qualia 0.3.0) this runs end to end with the parents and the offspring as item stacks (a test, or a spawn-egg recipe): an entity subject reads as no carrier to Qualia's types (their `stackOf` finds no item or fluid) until segment 7 makes entities a carrier. Heddle's part (the names, the focus, the chance, the branch) is the same either way.

### The machine: one quale of `gas_a` times one of `ore`

A machine takes two gases, a fluid and an item, and hands over its inputs by name (`gas_a`, `gas_b`, `brine`, `ore`) and its outputs as named slots (`product`, `slag`). The quantity "gas A's pressure times the ore's purity":

```json
{ "type": "product", "factors": [
  { "type": "qualia:quale", "subject": "gas_a", "quale": "mypack:pressure" },
  { "type": "qualia:quale", "subject": "ore", "quale": "mypack:purity" }
] }
```

And setting the product's purity from it, with today's outcome (a score held between 0 and 1; segment 7's "set a quale from a number" makes the division unnecessary):

```json
{ "type": "qualia:set_quale_from_score", "subject": "product", "quale": "mypack:purity",
  "score": { "type": "product", "factors": [
    { "type": "qualia:quale", "subject": "gas_a", "quale": "mypack:pressure" },
    { "type": "qualia:quale", "subject": "ore", "quale": "mypack:purity" },
    0.0001 ] } }
```

From a script: `Heddle.apply(rule, Heddle.context(level).fluidSubject('gas_a', gasA).fluidSubject('gas_b', gasB).fluidSubject('brine', brine).itemSubject('ore', ore).build(), Heddle.outputs().item('product', product).item('slag', slag).build())`. Gas inputs read at their defaults until the gas engine stores values (phase 3a), as the contract says.

## 7. Nothing in 0.3.0 changes

Every 0.3.0 type, method and signature stays as it is: `RuleContext`'s seven fields and its builder, `Outputs.of`/`ofItems`/`none` and its two lists, the three rule interfaces and their types, `RuleReader`, `RegisterHeddleEvent`, `MadeEvent`, the script events and the commands' 0.3.0 forms. Everything above is two new classes (`Subject`, and `Outputs.Builder`, nested: 0.3.0's `Outputs` had no builder), new methods on two final classes (`RuleContext` and its builder, `Outputs`), ten new built-in registrations under nine IDs (`chance`, `if`, `min`, `max`, `difference`, `quotient`, `round`, `random`, `pick`; `if` is both an outcome and a quantity), a new binding and new command options. A context built as in 0.3.0 has no subjects, no entity and the level's random source; outputs made as in 0.3.0 have no named slots; a rule without `subject` is read and evaluated exactly as before. Two behaviours change. The reserved key (`subject` is taken off a type's settings), which no type in the suite reads. And the guard against infinity (section 3c): a quantity that answered infinity or NaN in 0.3.0 (a `product` that overflowed, a mod's type returning NaN) answers 0 from 0.4.0, with one warning per rule. Qualia's dependency range is `[0.3,)`, which takes 0.4.0: it does not change. The control: Qualia 0.3.0's source untouched, its unit tests in `node tools/suite.js check`, and the test world's H3 and H4 run against Heddle 0.4.0 with the Qualia jar built before this segment (a binary check, not only a source one). **How** (revision 2: the suite tools would hand the run a rebuilt Qualia, since `install` replaces both jars, `suite.js server` refuses unstamped or differing jars, and `headless-test.js --extra-mod` refuses a name the mods folder holds): the installed `qualia-0.3.0.jar` (stamp `15717dcc...`, sha-256 `fc6012c6...`) was copied aside before anything was installed; the headless run gets a `--mods` folder of hard links to the pack's jars without either suite jar, plus the new `heddle-0.4.0.jar` and that saved Qualia jar.

## 8. Gaps in Heddle's vocabulary (for the author's menu)

None built without word from the plan's session. Each with what it would take:

Random numbers, `min`, `max`, subtracting, dividing and rounding moved into this segment (section 3b). Still open:

- **A random number that is not uniform** (a bell curve with a mean and a spread, or weighted towards one end): one option on `random`, or a `curve` over a uniform `random` (which works once 3b is built).
- **More arithmetic**: `power`, `abs`, `log`: one type each, or one `math` type with an `op`.
- (Built in section 3c, the author's call.) **A guard against infinity on every quantity** (a `product` of huge numbers): one check where Heddle hands a quantity's answer back, turning a non-finite number into 0 with one log line; it changes what 0.3.0's types answer in that corner, so it is a choice for the author.
- (Built in section 3c.) **A conditional quantity** (`if` for quantities: a condition, a `then` and an `else` quantity): one type; the machine case will want "this value, unless the ore is poor".
- (Built in section 3c.) **Weighted choice** (`pick`: run one of several outcomes by weight, a weight being a quantity): one outcome type on `ctx.random()`; inheritance ("from parent A or parent B, 50:50") wants it.
- **Copy a subject's value to another** without writing a carry rule: this is Qualia's (segment 7's computed carry entry), noted so the menu is whole.
- **Conditions on the world**: time of day, moon phase, weather, biome (and biome tags), dimension, light, height, "can see the sky": one type each, all reading `level` and `position`; a biome condition needs the registries (read against `RuleReader.registries()`).
- **Conditions on an entity**: its type (and entity type tags), health, whether it is a baby, its effects, its tags; one type each reading `ctx.entity()`. Segment 8 will want several.
- **Conditions on an item or fluid without Qualia**: the item or fluid (and its tags), count or amount, a component present: one type each.
- **A bridge to vanilla's predicates** (loot conditions as Heddle conditions, and Heddle conditions as a loot condition): two adapters; the second is how a loot table would test a rule, which Qualia's segment 7 plans to do for qualia alone.
- **The actor as a subject** (`"subject": "actor"` reading the acting player as an entity): a reserved name; left out so no name is reserved (choice above).
- **A block as a subject** (a block position and its state, for a machine's neighbour): a fourth `Subject` kind; `Subject` is a final class with a `Kind` enum so it can grow.
- **Quest progress** (the author's scaling enemies): a quantity reading a player's quest progress, in whichever mod owns quests; Heddle would only define the question if more than one mod answers it.

## 9. Tests

- **As built (revision 2): no stack or entity can be made in a plain Java test.** Even `ItemStack.EMPTY` fails without the game's bootstrap ("Not bootstrapped", registry `game_event`), and bootstrapping needs FML (`LoadingModList.get()` null in `FeatureFlags`), which only ModDevGradle's FML unit-test mode (a `junit-fml` download) would give. So every fact with a *present* subject moved to the test world's H6, through real stacks and entities; the plain Java tests keep everything else.
- **Plain Java** (`SubjectsChanceIfTest`, `ScriptRulesTest`): `subject` taken off a type's settings and kept in `source()` (all three kinds); every bad name refused, nested with its path; an unknown type with a subject still reads; a missing subject's three stand-ins (and the rule's own reason winning), with unfocused controls; a context without subjects as in 0.3.0; outputs without named slots (an empty view, names never grow); the same seed giving the same draws, a context and its copies sharing one source, a given source shared; `chance` at 0, at 1, beyond both, at 0.5 against `new XoroshiroRandomSource(seed)`'s draws, one draw always, the same seeds giving the same answers twice (with both answers occurring), a quantity as its probability, NaN as 0; `if`'s branches, a missing `else`, bare lists, a seeded chance in its condition repeating, an `if` on a missing subject; every refusal with its path; the binding's script values to JSON, reading at once with a server, late without one (read once, at first use), a late rule that does not read throwing at every use.
- **Planned before revision 2, kept for the record:** a named item, fluid and entity subject reached by each kind of rule; nested focus; an entity gone; named slots' write-through, an input's empty view, a focus copying no stack, a sequence's later step reading the earlier step's write (now H6 rows); `if`'s two branches and a missing `else`; `min` and `max`; `difference`; `quotient` by a number, by 0 (the fallback, given and default), 0/0 and an overflow; `round` down, up and nearest (halves up, negative halves too) to steps of 1 and 5; `random` with a fixed seed against `new XoroshiroRandomSource(seed)`'s values, not whole and whole (both ends reachable over enough draws), crossed bounds and a range with no whole number answering `min`, one draw each always; every read refusal of section 3b's types (an empty `values`, a step of 0, a bad `mode`); section 3c's (as built, `QuantitiesPickGuardTest`): `if` as a quantity asking only the branch taken, `pick` by weight draw for draw, weights of 0, below 0 and NaN never chosen, all zero running nothing with one draw, weights so large their sum overflows still choosing one (the fourth review), its refusals, and the guard (an overflowing product, a mod type's NaN and infinity, a large finite number kept, an infinite fallback).
- **The test world, module H, a new test H6** (`tests/h6_heddle_subjects.js`), one fact per row, through `/heddle eval` and Brigadier, and through the `Heddle` binding where one command cannot show the fact (revision 2, from the first review: the `@e` selector skips dead entities, and one command builds and asks its context in one call, so "the entity is gone" is a binding row that discards a pig between building the context and asking it). Rows: a rule focused on a named item subject (and unfocused, the control); a named fluid subject; a script type reading a subject by name; Qualia's `qualia:quale`, unchanged, reading parent A and parent B apart; a summoned entity; an entity gone; an outcome focused on a named slot (and unfocused, the control); an input not written; nested slots; a focus copying no stack; a seeded chance repeating, and 20 seeds answering both ways; `if`'s then, else and no else; a rule read at the top of the file on the first script load; the author's mutation example with items for parents and offspring. Sections 3b and 3c add one row for the lot ("new types"): a seeded `if` over `round` over a whole `random` from 0 to 100 gives the same answer twice, within 0 to 100 and in tens; `pick` never runs a zero weight; an overflowing `product` counts as 0 inside a sum. The exact seeded values are the JUnit tests' (as built: the row checks agreement and range, not a pinned number; the fifth review). Test data under `faetouched:h6_...`; any ID no registry holds goes into `tools/headless-test.json`'s `ignoreIds`.
- **The control**: H3 and H4 unchanged and passing against Heddle 0.4.0; `node tools/suite.js check`, `mutants` and `server`.

## Choices

1. Subjects are named in data by a `"subject"` key on any rule object, read and removed by Heddle, rather than a wrapper type; one form, and it focuses a whole subtree when put on a joining rule.
2. The key's name is `subject` (`on` was the other candidate); it is reserved from 0.4.0 on.
3. Focus changes only the item, fluid and entity; position, part, actor, score and random source stay the asker's (an entity subject does not move the position).
4. A missing subject, or an entity that is gone, answers as a stand-in (no with `heddle.rule.no_subject`, 0, nothing), with no log line.
5. An entity subject is a plain reference checked with `isAlive()` at each read (revision 2; was `isRemoved()`); dead, discarded and unloaded are one case, "gone"; no UUID lookup.
6. No reserved subject names (not even `actor`).
7. Names: `[a-z0-9_]`, 1 to 64 characters.
8. The builder's shortcut setters have distinct names (`itemSubject`, `fluidSubject`, `entitySubject`) for Rhino.
9. A context gains its own `entity()` field beside `item()` and `fluid()`, which a focus on an entity subject fills.
10. Outcomes act on a named subject through named slots in `Outputs`, fixed in their names; a focused outcome is handed `outputs.focus(name)`, whose positional list is that slot, written through, with every named slot still reachable (revision 2; empty positional lists for an entity or an input).
11. Inside a focused outcome, a named slot's current stack stands in for the subject of that name, so later steps read earlier writes.
12. The random source: one per context, shared by its copies; the level's by default; `seed(long)` uses `new XoroshiroRandomSource(seed)` (revision 2; `RandomSource.create(seed)` correlates neighbouring seeds); "repeatable" means same seed, same order, same versions.
13. `chance` always draws exactly one number, and holds its probability between 0 and 1 (NaN as 0).
14. The conditional outcome is named `if` (`when` was the other candidate), with `condition`, `then`, optional `else`.
15. A `Heddle` script binding with `context`, `outputs`, three readers and four helpers (`test`, `reason`, `value`, `apply`).
16. `/heddle eval` gains `subject` and `seed` options, parsed by hand; any option given twice keeps the last (one per name for `subject`); a fluid's amount only when more input follows; for an outcome, item and fluid subjects are also named slots, and the return counts named item slots (not fluid ones).
17. Qualia's dependency range stays `[0.3,)`.
18. None of the vocabulary gaps in section 8 is built in this segment.
19. Five arithmetic types (`min`, `max`, `difference`, `quotient`, `round`), `min` and `max` as two types rather than one with an `op`.
20. `quotient`'s `fallback` (0 by default) for a divisor of 0 and any non-finite result; the guard on every quantity came later (choice 32) and acts after it.
21. `min` and `max` refuse an empty list when read.
22. `round`'s `step` is a plain number above 0, checked when read; halves round up (towards plus infinity).
23. `random`: `min`, `max` default 0 and 1; not whole is from `min` up to but not including `max`, whole includes both ends; crossed bounds or no whole number between them answer `min` (rounded to the nearest whole number when `whole`: revision 3); always one draw.
24. A focused outcome on an input (a subject with no named slot) gets an empty view: empty positional lists, the named slots still reachable (agreed change 1; revision 3).
25. Script readers read at once with a server, else defer to first use; a deferred rule that does not read throws at each use, rather than returning the error; `Heddle.isReady()` (agreed change 2).
26. A focus copies no stack and is kept per context and name (agreed change 3).
27. A fluid subject given on the command has 1000 mB unless an amount follows.
28. A name in `Outputs` is one slot, an item or a fluid, not both.
29. `chance` draws with `nextDouble()`, before its probability is evaluated (revision 2, named because the seed promise and the tests depend on it).
30. The conditional quantity is `if`, sharing the outcome's ID (the registries are per kind); `else` defaults to 0; only the branch taken is evaluated.
31. `pick`: `options` of `{weight, outcome}`; one `nextDouble()` draw before the weights are evaluated; a weight of 0 or below, or NaN, is never chosen; all zero runs nothing; an empty list is a read error.
32. The guard against infinity sits in the bound quantity, answers 0, and logs once per rule; `quotient`'s fallback applies first.
33. A whole `random` with no whole number between its bounds answers `min` rounded to the nearest whole number (revision 3).
