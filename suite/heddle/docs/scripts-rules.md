---
title: "Heddle KubeJS Scripts: Rule Types & Evaluation"
summary: "Registering custom condition/quantity/outcome types via HeddleEvents.registerTypes and evaluating rules from KubeJS scripts."
kind: guide
status: active
updated: 2026-12-31
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/compat/kubejs/**
  - suite/heddle/typings/heddle.d.ts
depends_on:
  - suite/heddle/docs/rules-context.md
---
# Scripts: rule types and a medium engine from KubeJS

For a pack maker. With [KubeJS](https://kubejs.com) installed (7, `2101.7` or later; Heddle runs without it), a pack's **server scripts** can register condition, quantity and outcome types, and can answer Heddle's [medium interface](medium.md). A rule written in data cannot tell a script type from a Java one. For editor completion and hover docs in VS Code, see [script typings](typings.md).

## Registering types

```js
// kubejs/server_scripts/my_types.js
HeddleEvents.registerTypes(event => {
  // a condition: (context, settings) => true or false
  event.condition('mypack:roofed', (ctx, settings) => {
    var pos = ctx.position().orElse(null)
    return pos != null && !ctx.level().canSeeSky(pos.above())
  })

  // a quantity: (context, settings) => a finite number
  event.quantity('mypack:depth', (ctx, settings) => ctx.position().map(p => (settings.sea || 64) - p.y).orElse(0))

  // an outcome: (context, outputs, settings) => nothing; it changes the outputs in place
  event.outcome('mypack:double', (ctx, outputs, settings) => {
    var items = outputs.items()
    for (var i = 0; i < items.size(); i++) items.set(i, items.get(i).copyWithCount(items.get(i).count * 2))
  })
})
```

Data then writes them as any rule ([rules](rules-writing.md)):

<!-- schema: rule -->
```json
{ "type": "all", "conditions": [
  { "type": "mypack:roofed", "reason": "mypack.needs_a_roof" },
  { "type": "compare", "left": { "type": "mypack:depth", "sea": 63 }, "op": ">=", "right": 20 }
] }
```

Try one with `/heddle eval condition {"type":"mypack:roofed"}` ([commands](commands.md)). Script types are always server-only (`answersOnClient()` is always false: a client joined to a dedicated server runs no server scripts, so there is no client option).

### What a function is handed

- **`ctx`**, the rule's context (`RuleContext`): `ctx.level()`, and each optional field as a Java `Optional`: `ctx.position()`, `ctx.part()`, `ctx.actor()`, `ctx.item()`, `ctx.fluid()`, `ctx.entity()` (0.4.0) (so `.orElse(null)`, `.map(...)`, `.isPresent()`). `ctx.score()` is an `OptionalDouble`: `.orElse(0)`, `.isPresent()`, no `.map`. `ctx.toBuilder()` gives a builder holding the context's fields, for a changed copy. Since 0.4.0 also `ctx.subject('gas_a')` (an `Optional` of a subject: `.item()`, `.fluid()`, `.entity()`, each an `Optional`), `ctx.subjectNames()`, `ctx.random()` (draw with `.nextDouble()`, so a seeded context repeats), and `ctx.focus(name)` (an `Optional` of the context focused on that subject, as a `"subject"` rule sees it); since 0.5.0 `ctx.block()` (an `Optional` of the block state: the context's own, or a focused block subject's). A rule written with `"subject"` reaches your function already focused: `ctx.item()` (or `fluid()`, `entity()`, `block()`) is that subject ([named subjects](rules-context.md#named-subjects-040)).
- **A subject** (0.4.0) answers `.kind()`, `.present()` (false for a gone entity or an unloaded live block), `.item()`, `.fluid()`, `.entity()`, and since 0.5.0 `.blockPosition()`, `.blockState()` and `.level()` (each an `Optional`) and `.untilRemoved()`. `.kind()` is a Java enum (`ITEM`, `FLUID`, `ENTITY`, `BLOCK`), which KubeJS compares equal to its name: `s.kind() == 'BLOCK'` works, as does `s.kind().name()`.
- **`settings`**, the rule's own JSON settings as plain values you read with dots: an object is a map (`settings.sea`), an array a list, a number a double, text a string, `true`/`false`, `null`. It holds none of Heddle's own keys (`type`, `reason`, `subject`, or any `heddle_` key: `RuleReader.reserved`). It is read once, when the rule is read, and cannot be changed.
- **`outputs`** (outcomes only), the stacks about to be handed over ([made notice](made-notice.md)): change a stack or replace one at its place (`items.set(i, ...)`); never add or remove one (that throws). Fluids are `outputs.fluids()`, the same way. Since 0.4.0 outputs may hold named slots: `outputs.item('offspring')` and `outputs.fluid('brine')` (each an `Optional`), `outputs.setItem('offspring', stack)` and `outputs.setFluid('brine', stack)` (the slot must exist), `outputs.names()`, and `outputs.focus(name)` (that one slot as a positional list, as a `"subject"` focus hands it on). Under a `"subject"` focus, `outputs.items()` is that one slot.

## Evaluating rules from a script (0.4.0)

The `Heddle` object lets a script build a context with named subjects and evaluate a rule written as data, so a machine's script can hand its inputs over by name:

```js
// read once, at the top of the file
var PURITY = Heddle.quantity({ type: 'product', factors: [
  { type: 'qualia:quale', subject: 'gas_a', quale: 'mypack:pressure' },
  { type: 'qualia:quale', subject: 'ore', quale: 'mypack:purity' } ] })
var MUTATE = Heddle.outcome({ type: 'if', condition: { type: 'chance', probability: 0.1 },
  then: { type: 'qualia:set_quale', subject: 'offspring', quale: 'mypack:coat', mode: 'add', value: 'moonlit' } })

// later, when the machine runs
var ctx = Heddle.context(level).position(pos).fluidSubject('gas_a', gas).itemSubject('ore', ore).build()
var value = Heddle.value(PURITY, ctx)
var out = Heddle.outputs().item('offspring', baby).build()
Heddle.apply(MUTATE, Heddle.context(level).seed(42).build(), out)
var changed = out.item('offspring').get()
```

| Call | Gives |
|---|---|
| `Heddle.context(level)` | a context builder: `.position(pos)`, `.part(name)`, `.actor(player)`, `.item(stack)`, `.fluid(stack)`, `.entity(e)`, `.score(0.5)` (and `.noScore()`), `.itemSubject(name, stack)`, `.fluidSubject(name, stack)`, `.entitySubject(name, entity)`, `.subject(name, subject)` (a subject taken from another context), `.noSubject(name)`, `.seed(n)`, `.random(source)`, then `.build()`; since 0.5.0 also `.blockSubject(name, pos)` (live), `.blockSubject(name, pos, state)` (fixed), `.block(state)` (the context's own block, at its position) and `.entityUntilRemoved(e)`. `.position`, `.part`, `.actor`, `.item`, `.fluid`, `.entity`, `.entityUntilRemoved` and `.block` take `null` to clear. A position is a `BlockPos` or `[x, y, z]`, a state a `BlockState` or text such as `'minecraft:furnace[lit=true]'`; a stack may be an ID as text (KubeJS reads all of these) |
| `Heddle.outputs()` | an outputs builder: `.item(stack)`, `.fluid(stack)` (positional), `.item(name, stack)`, `.fluid(name, stack)` (named slots), then `.build()` |
| `Heddle.condition(rule)`, `Heddle.quantity(rule)`, `Heddle.outcome(rule)` | the rule, from a script object (or a JSON string); throws with Heddle's path and message when it does not read |
| `Heddle.test(rule, ctx)` | `true` or `false` |
| `Heddle.reason(rule, ctx)` | the no's reason as text, or `null` for a yes |
| `Heddle.value(rule, ctx)` | the number |
| `Heddle.apply(rule, ctx, outputs)` | runs the outcome; returns `outputs` |
| `Heddle.says(rule)` (0.36.0) | what a condition or a quantity asks for, in [plain words](rules-in-machine-recipes.md) |
| `Heddle.recipeCondition(rule)` (0.36.0) | a condition for a Multiblocked2 recipe that [asks this rule](rules-in-machine-recipes.md#a-machine-recipe-that-asks-a-rule-0360); throws without Multiblocked2 |
| `Heddle.isReady()` | `true` when a rule would be read at once (below) |

- **When a rule may be read.** Read rules once, at the top of a file, and keep them: they follow the registered types as they change, like any rule. The first load of the scripts comes before the server exists, on a dedicated server and in single-player alike (NeoForge sets the current server only when it is about to start), so then a reader hands back a rule that reads itself at its first use (seen on a dedicated server in the test world's runs: `Heddle.isReady()` was false at the top of the file; H6's "read at load" row logs which path a single-player run took; such a deferred rule always answers `answersOnClient()` false). A rule that does not read throws at that first use, and at every use after, with its path and message. Only a later load, on `/reload` or `/kubejs reload server-scripts`, finds a server running, and then a reader reads at once and a bad rule throws there. Call `Heddle.isReady()` if you want to know which.
- The rules these calls give are Heddle's own Java rules, and answer for themselves too: a condition's `.test(ctx)` gives a verdict (`.passed()`, and `.reason()`, an `Optional` of a text component), a quantity's `.value(ctx)` its number, an outcome's `.apply(ctx, outputs)` changes the outputs; each has `.source()`, the JSON it was read from. Their `.answersOnClient()` and `.answersOn(level)` (0.6.0) serve Heddle's client side and tell a server script nothing.
- Names of subjects and slots are 1 to 64 characters of `a-z`, `0-9` and `_`.
- A context is for one evaluation: build a new one each time, and with `.seed(n)` the same rules give the same answers.

### What a function must return

| Kind | Return | Anything else |
|---|---|---|
| condition | `true` or `false` | treated as a failure (below). In JavaScript `a && b` gives `a` or `b`, not a boolean: write `!!(a && b)` |
| quantity | a finite number | a failure (`NaN`, infinity, text, `undefined`) |
| outcome | nothing (ignored) | |

A condition's **no** carries the rule's own `reason` when it has one, else "<type> says no" (`heddle.script.no`).

### When a function fails

A function that throws, or returns the wrong kind of value, never breaks whatever asked: the rule answers with the stand-in, a condition **no** (reason `heddle.script.failed`, "The script type ... failed (see the log)"), a quantity **0**, and an outcome stops where it was. **An outcome that throws partway keeps whatever it changed before it threw**: nothing is rolled back, so change the outputs last, after every check. In a rule that carries its own `reason`, that reason is shown instead of "failed", as for any no; the log still has the failure. The log gets one error line naming the kind, the type and what went wrong, once per type until the scripts load again, so a function that fails every tick does not flood it.

### The namespace rule

A script type's ID is `namespace:path`, in lower case, in **the pack's own namespace**. Refused, with a warning in the log, and left out (the rest load): `minecraft:`, an ID with no namespace (which would be `minecraft:`), and the ID of any loaded mod (`heddle:`, `kubejs:`, `qualia:`, ...): those belong to Java code, so a mod that adds a type later can never be shadowed by a pack script. A type registered twice in one load keeps the first.

### Reloading

The types are replaced whole every time KubeJS loads the server scripts: at startup, on `/reload`, and on `/kubejs reload server-scripts`. A type the scripts no longer register is gone (rules naming it answer as stand-ins, with one warning). **Rules already read from data follow at once:** each rule looks its type up again when the set of types changes, so a mod holding rules read an hour ago answers with the new function with nobody reading a file again. Some routes load the scripts twice (creating a world, `/reload`); the last load wins, and nothing should count loads.

The types and the engine below are taken out when the server stops, so in single-player nothing of a closed world's scripts outlives it.
