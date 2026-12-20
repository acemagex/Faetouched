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

Data then writes them as any rule ([rules](rules.md)):

<!-- schema: rule -->
```json
{ "type": "all", "conditions": [
  { "type": "mypack:roofed", "reason": "mypack.needs_a_roof" },
  { "type": "compare", "left": { "type": "mypack:depth", "sea": 63 }, "op": ">=", "right": 20 }
] }
```

Try one with `/heddle eval condition {"type":"mypack:roofed"}` ([commands](commands.md)). Script types are always server-only (`answersOnClient()` is always false: a client joined to a dedicated server runs no server scripts, so there is no client option).

### What a function is handed

- **`ctx`**, the rule's context (`RuleContext`): `ctx.level()`, and each optional field as a Java `Optional`: `ctx.position()`, `ctx.part()`, `ctx.actor()`, `ctx.item()`, `ctx.fluid()`, `ctx.entity()` (0.4.0) (so `.orElse(null)`, `.map(...)`, `.isPresent()`). `ctx.score()` is an `OptionalDouble`: `.orElse(0)`, `.isPresent()`, no `.map`. `ctx.toBuilder()` gives a builder holding the context's fields, for a changed copy. Since 0.4.0 also `ctx.subject('gas_a')` (an `Optional` of a subject: `.item()`, `.fluid()`, `.entity()`, each an `Optional`), `ctx.subjectNames()`, `ctx.random()` (draw with `.nextDouble()`, so a seeded context repeats), and `ctx.focus(name)` (an `Optional` of the context focused on that subject, as a `"subject"` rule sees it); since 0.5.0 `ctx.block()` (an `Optional` of the block state: the context's own, or a focused block subject's). A rule written with `"subject"` reaches your function already focused: `ctx.item()` (or `fluid()`, `entity()`, `block()`) is that subject ([named subjects](rules.md#named-subjects-040)).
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

## Answering the medium interface

One script engine may answer [the medium interface](medium.md), so a gas engine written in scripts takes and holds what suite mods emit, until a Java engine replaces it:

```js
HeddleEvents.medium(event => {
  event.engine('mypack:gases')
    // offered a fluid stack at a cell: return how much you took, a whole number from 0 to stack.amount
    .emit((level, pos, stack, simulate) => simulate ? roomFor(level, pos, stack) : place(level, pos, stack))
    // what is at the cell: a FluidStack, a list of them, or null
    .read((level, pos) => contentsOf(level, pos))
    // is the medium here being stepped now? true or false
    .simulating((level, pos) => level.shouldTickBlocksAt(pos))
})
```

- **One engine at a time.** A second `engine(...)` in the same load is refused with a warning. A Java engine (a mod's) always answers instead of a script engine. A load of the scripts with no engine empties the slot.
- With `simulate` true, change nothing: say what you would take.
- **Each function is optional:** with no `emit` nothing is taken; with no `read` nothing is read; with no `simulating` the answer is false.
- `emit`'s whole answer is taken as stored (none vented); a reading from a script engine is always reported as holding default data, since a script engine stores none.
- A wrong answer (2.5, more than offered, a negative number, a string where a stack belongs, a non-boolean) or a throw counts as the engine failing: the caller gets "nothing taken" (so nothing is lost), an empty reading, or "not simulating", and the log one line per function until the scripts load again.
- The engine's ID follows the namespace rule above.

## Acting as a player, and reading what a player does (0.7.0)

Three members of the `Heddle` binding, in server scripts. A behaviour that draws or keeps time is Java only, so nothing here draws, times or begins anything (the design: `api-sketch-0.7.md`, section 11).

```js
// may this player break here, by every guard? (kinds: 'break', 'extract', 'insert', 'interact')
var may = Heddle.actions.mayTouch(player, [10, 64, 3], 'break', 'mypack:quarry')
if (!may.passed()) console.log(may.reason().map(function (c) { return c.getString() }).orElse(''))

// break it as the player, with the tool in the main hand: refused for what the player could not break
var result = Heddle.actions.breakBlock(player, [10, 64, 3], 'mypack:quarry', { collectDrops: true, maxHardness: 5 })
if (String(result).indexOf('Broken[') == 0) {
  // the typings cannot tell the case from the text: cast once you know it
  /** @type {HeddleBroken} */ (result).drops().forEach(function (stack) { player.give(stack) })
}

// take a cost from the tool, refusing one that would break it (true: only ask)
var cost = Heddle.actions.charge(player, 'main_hand', 2, [10, 64, 3], true)   // Taken[...], WouldBreak[...] or Free[]
var left = String(cost).indexOf('WouldBreak[') == 0 ? /** @type {HeddleChargeWouldBreak} */ (cost).remaining() : -1

// the arbiter, read only: what runs, and the player's own clock (ticks counted while they are in the world)
Heddle.activities.list(player).forEach(function (a) { console.log(a.kind() + ' ' + a.key() + (a.paused() ? ' (paused)' : '')) })
var now = Heddle.activities.clock(player)

// a mod's PlayerData by its ID, as plain values through its saved form
var charges = Heddle.playerData(player, 'mypack:charges')
```

- **`Heddle.actions`** does what Java's `HeddleApi.actions()` does, with the same checks and the same events: `breakBlock`'s options are `anyTool`, `anyDistance`, `collectDrops` (each `true` to turn on, `false` or left out for off; any other value throws) and `maxHardness` (a number); any other key throws. Tell the results apart by their text: `Broken[`, `Refused[`, and `Taken[`, `WouldBreak[`, `Free[`; with the [typings](typings.md), cast to the case once you know it (`/** @type {HeddleBroken} */ (result)`), since the type checker cannot read the text. The cause or asker is the ID your pack answers to in a mod's `TouchGuard`.
- **`Heddle.activities`** reads only: kinds of activity are startup Java with a listener, so a script cannot begin, pause or end one.
- **`Heddle.playerData(player, id)`** reads only, and throws for an ID no mod registered a PlayerData under. Writing would skip the owning mod's own rules, so it has no setter.
- `UnusedUseEvent` (a fresh right-click the game did nothing with, [acting as a player](actions.md)) is a NeoForge event: listen with `NativeEvents.onEvent('dev.acemagex.heddle.api.UnusedUseEvent', e => ...)`, read it, and call `e.setHandled()` once your script used it. A mod's note, `e.note(id)`, is an `OptionalLong` since 0.9.0 (it was a tag): compare it with a value your script also gets from Java, since a script number is a double and a long past 2^53 loses its low bits in one.
- Timed input, HUD pieces, cues and touch guards are not reachable from scripts.

## Without KubeJS

Heddle loads and works the same; `HeddleEvents` and `Heddle` do not exist. A script meant to run in packs with and without Heddle guards with `if (typeof HeddleEvents !== 'undefined') { ... }`.
