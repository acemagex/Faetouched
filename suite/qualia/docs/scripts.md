---
title: "Qualia KubeJS Scripting"
summary: "Using the Qualia global, recipe ingredient helpers, Qualia.carry, read-only client Qualia, and QualiaEvents in KubeJS scripts."
kind: guide
status: active
updated: 2026-12-24
covers:
  - suite/qualia/src/main/java/dev/acemagex/qualia/compat/kubejs/**
depends_on:
  - suite/qualia/docs/architecture.md
---
# Qualia in scripts

For a pack maker. With [KubeJS](https://kubejs.com) installed (7, `2101.7` or later; Qualia runs without it), server scripts get one object, **`Qualia`**, to read, set and test values. For editor completion and hover docs in VS Code, see [script typings](typings.md).

```js
// kubejs/server_scripts/grading.js: a crafting recipe of the pack's own carries the ore's purity onto its result,
// less 5. The recipe names the callback: event.shapeless(...).modifyResult('mypack:refine_ore') in ServerEvents.recipes
ServerEvents.modifyRecipeResult('mypack:refine_ore', event => {
  var out = event.item                                 // the recipe's own result, plain
  if (typeof Qualia !== 'undefined') {
    for (var i = 0; i < event.grid.size(); i++) {      // the inputs are in the grid
      var input = event.grid.getItem(i)
      if (input.isEmpty() || input.id != 'minecraft:raw_iron') continue
      var purity = Qualia.read(input, 'mypack:purity') // the default when the ore stores none
      Qualia.set(out, 'mypack:purity', Math.max(0, purity - 5))
      break
    }
  }
  event.success(out)                                   // always set the result: a handler that sets none leaves the craft empty
})
```

(The grid loop is the spike's B1 handler's, `server_scripts/test_world/spike_tier_b.js`; `input.id` is KubeJS's item ID.) A [carry rule](carry-rules.md) as data makes most such scripts unnecessary: the same recipe's callback becomes one line, `event.success(Qualia.carry('mypack:refine_ore', event.grid, event.item))`, and the rule's file says what is carried.

| Call | Gives |
|---|---|
| `Qualia.read(carrier, quale)` | the value as a number (a percentage 0 to 100, a level's position, a number's value); the default when none is stored |
| `Qualia.written(carrier, quale)` | the value as data writes it, as text: `'fair'`, `'70'`, `'2.5'` |
| `Qualia.isStored(carrier, quale)` | `true` when the carrier stores a value for it |
| `Qualia.test(carrier, quale, test, value)` | `true` or `false`; `test` is one the shape offers (`'at_least'`, `'at_most'`, `'exactly'`; on labels `'exactly'`, `'has'` and `'lacks'`), `value` as data writes it |
| `Qualia.qualia(carrier)` | the stored values of declared qualia: `{ 'mypack:cut': 'clean' }` |
| `Qualia.set(carrier, quale, value)` | sets a value written as data writes it (`'clean'`, `70`, `'2.5'`); the default clears it; returns the same stack |
| `Qualia.add(carrier, quale, value)`, `Qualia.remove(carrier, quale, value)` | on labels: adds or takes off labels (`'strong'`, `['a', 'b']`), landed after (a stronger label of a group removes a weaker); returns the stack |
| `Qualia.write(carrier, quale, mode, value)` | writes in any mode the shape offers (`'replace'`, `'add'`, `'remove'`); returns the stack |
| `Qualia.setFromScore(carrier, quale, score)` | sets a value from a score from 0 to 1 (refused on labels); returns the stack |
| `Qualia.clear(carrier, quale)` | takes the value off; returns the stack |
| `Qualia.quale(id)` | the quale's definition (`.shape()`, `.carriers()`, `.colour()` (a Java `Optional`: `.isPresent()`, `.orElse(null)`; empty when the file gives no colour), `.defaultValue()`...), or `null` |
| `Qualia.declared()` | the IDs of every declared quale |
| `Qualia.setFromNumber(carrier, quale, n)` | (since 0.4.0) sets a value from any finite number, landed by the shape: rounded down and held in its bounds (12.7 on a number from 0 to 10 with one decimal stores 10.0); refused on labels; returns the carrier |
| `Qualia.carry(target, inputs, outputs)` | carries a recipe's qualia from these inputs to these outputs: runs the [carry rule](carry-rules.md) whose target is `target`. `inputs`: a crafting grid (`event.grid`: each non-empty slot one unit), a list of item and fluid stacks (each with its own count or amount), one stack, or (since 0.4.0) an object of names to stacks, `{ ore: stack, brine: fluid }`, whose names a rule's `number` formula reads ([named inputs](carry-formulas-and-hooks.md#running-a-rule-from-a-script-with-named-inputs)). `outputs`: one stack or a list, changed in place. Returns `outputs`; with no rule for the target nothing changes |
| `Qualia.breed(parentA, parentB, child[, options])` | (since 0.4.0) runs every [breeding rule](breeding.md) for the child's type, as a birth would; `options`: `player` (the player who caused it), `seed` (a whole number: the run repeats). Returns how many entries and outcomes ran |
| `Qualia.spawned(entity[, options])` | (since 0.4.0) runs every [spawn rule](spawning.md#spawn-files) for the entity's type, as a spawn would; `options`: `player` (the subject `player`; no nearest player is searched for), `seed`, and `type` (the spawn type the rules are matched against, `command` by default). Returns how many outcomes ran |
| `Qualia.refreshEffects(entity)` | (since 0.5.0) reconciles the entity's [effect files](effects-attributes.md) now, for a script that changed something a formula reads that is not a quale (a score, the time); returns how many modifiers and effects it put on, took off or changed (0 on a client) |
| `Qualia.hasEffects(quale)` | (since 0.5.0) `true` when a loaded effect file is driven by the quale |
| `Qualia.hasCarry(target)` | `true` when a carry rule for the target is loaded |
| `Qualia.ingredient(items, require)` | since 0.8.0: a recipe ingredient (`qualia:quale`) taking the items named (an ID, a `'#tag'` or an array) and requiring a grade of each (one requirement, `{quale: 'mypack:purity', at_least: 90}`, or an array); for any recipe a script writes ([Qualia in recipes](recipes.md#in-a-kubejs-script)). Throws on a bad argument |
| `Qualia.fluidIngredient(fluids, require)`, `Qualia.sizedFluid(fluids, require, amount)` | since 0.8.0: the same for fluids (`qualia:fluid_quale`); `sizedFluid` gives what Create's and Multiblocked2's fluid inputs take. KubeJS reads no plain object as a fluid ingredient, so these are the way in |
| `Qualia.lines(carrier)` | the lines Qualia draws for the carrier ([how qualia are shown](display.md)), as a Java list of text components: read it by index (`lines.size()`, `lines.get(i).getString()`) |

- **A carrier** is an item stack or a fluid stack (KubeJS 7's fluid type), an **entity** (since 0.4.0: a mob, an animal, a player), or an item ID as text (one item).
- **Writes change the stack in place** and return it; an entity's values are changed in place too, and the entity is returned. A quale must list the carrier's kind to be written on it ([Qualia on entities](entities.md)).
- **A mistake throws** with Qualia's message: an undeclared quale (in every call but `Qualia.quale(id)`, which answers `null`, and `Qualia.hasEffects(id)`, which answers `false`), a value the shape cannot read (in a write, or in `Qualia.test`), a test the shape does not offer (`Qualia.test`), a write mode it does not offer (`Qualia.add` on a percentage), a score on a shape with no way back from one (`Qualia.setFromScore` on labels), a score outside 0 to 1 (`Qualia.setFromScore`), in a write a quale that does not sit on that kind of carrier, a carrier given as text that is no item's ID, a carrier that is not an item stack, a fluid stack or an entity (in every call that takes one), an entity among `Qualia.carry`'s inputs or outputs (they are item and fluid stacks only), and an ID that is not `namespace:path`. A script that reads a typo stops where the typo is. A read of a quale on a kind it does not list is no mistake: it answers the default (and `isStored` false).
- Every read (`read`, `written`, `isStored`, `test`, `qualia`, `lines`, and `carry`'s reading of its inputs) reads in the overworld, or in the level given as an optional last argument. **An entity is read in its own level** (a level given as the last argument is used instead).
- A labels value written back is a list in text: `Qualia.written(stack, 'mypack:vein')` gives `'["iron","strong"]'`.
- Do not write the `qualia:values` component yourself with `stack.set(...)`: only Qualia keeps it landed (no defaults stored, no empty component).

## Reading in startup and client scripts

Since 0.6.0 startup and client scripts get a smaller, **read-only** `Qualia`: the four reads above, made to run every frame on a client, where a renderer asks for a texture, and one call that makes a recoloured texture.

| Call | Gives |
|---|---|
| `Qualia.read(carrier, quale)` | the value as a number; the default when none is stored |
| `Qualia.written(carrier, quale)` | the value as data writes it (`'silver'`, `'70'`, a labels list as text) |
| `Qualia.isStored(carrier, quale)` | whether a value is stored |
| `Qualia.test(carrier, quale, test, value)` | whether a test the shape offers holds |
| `Qualia.recoloured(texture, mode, colourOrDegrees)` | a recoloured copy of a texture, as its location: `mode` is `'multiply'` (since 0.7.0) or `'colourise'` with `'#RRGGBB'`, or `'hue_shift'` with a whole number of degrees from -360 to 360 ([which mode](look-tints.md#which-mode-do-i-want)); the texture unchanged when it cannot be made |

- **A carrier** is an entity, an item stack or a fluid stack (not an item ID as text, which only the server object reads). An entity is read with the definitions of its own side (a client entity with the definitions the server sent); a stack with those of the thread that asks. No level is taken and no rule is computed: these reads only look at what is stored.
- **They never throw.** Before the definitions have arrived (a startup script runs before any world), or for a quale not declared, one not carried by that kind of carrier, a carrier that is neither, a value the shape cannot read (NaN and infinity among them) or a test it does not offer, or anything else that fails on the way (a shape another mod adds that throws), the answer is 0, an empty string or false, and the log gets one line per quale or problem per session. A script that draws per frame keeps drawing.
- **Parsed tests are kept** (up to 256, cleared when full or when new definitions arrive), so a test called every frame is parsed once.
- Qualia's core is looked up at each call: KubeJS builds startup bindings before Qualia exists, and the early calls answer quietly.
- **`Qualia.recoloured`** works only on a client's render thread, where a renderer asks for a texture; anywhere else (a server, a script's load) it answers the texture unchanged, as it does with `look = false`, `tint = false` or `recolour = false` in `config/qualia-client.toml`, for a texture it cannot read (no resource behind it, or `blur` or `clamp` in its `.mcmeta`) and for a bad argument. There is no stand-in (a creature's renderer is not the game's living renderer, which the colour route needs): it is drawn with the texture it would have had. The recoloured textures share the look files' cache (made at most 4 a frame, kept up to 256), and scripts may ask for at most 1,024 different ones in a run of the game (a reload or a new world does not reset it); past that it answers unchanged. Use a few fixed colours, not one computed from a value.
- Nothing writes: there is no `set`, `add`, `carry` or `lines` here. Server scripts keep the full object above.

An EntityJS creature, which no look file reaches, chooses its texture from the value ([how a quale looks](look-overlays-and-items.md#entityjs-creatures-the-script-reads-the-value)):

```js
// startup_scripts: EntityJS's registry event
builder.textureResource(entity => (typeof Qualia !== 'undefined' && Qualia.test(entity, 'mypack:coat', 'has', 'silver'))
  ? 'mypack:textures/entity/moth_silver.png' : 'mypack:textures/entity/moth.png')
```

Or, with no second texture to draw, its own texture recoloured:

```js
builder.textureResource(entity => {
  let own = 'mypack:textures/entity/moth.png'
  if (typeof Qualia !== 'undefined' && Qualia.test(entity, 'mypack:coat', 'has', 'silver')) return Qualia.recoloured(own, 'colourise', '#C8CCD8')
  return own
})
```

## When a value on an entity changes

```js
// kubejs/server_scripts/attunement.js
QualiaEvents.entityChanged(event => {
  if (event.quale != 'mypack:attunement') return
  console.log(event.entity + ': ' + event.oldValue + ' -> ' + event.newValue)
})
```

`QualiaEvents.entityChanged` (since 0.4.0) is a server-script event, posted on the server once for each quale whose stored value on an entity changed in a write. **Entities only:** no event is posted for item or fluid stacks, and none for a write that changed nothing. A conversion's copy, a respawn's kept values and a breeding or spawn rule's write post it too. It is posted only while a script listens.

| Field | Gives |
|---|---|
| `event.entity` | the entity |
| `event.quale` | the quale's ID, as text |
| `event.oldValue`, `event.newValue` | the stored whole number before and after (a percentage's 0 to 100, a level's position, a number's smallest unit, a labels set as its bits); the quale's default when none is stored |
| `event.wasStored`, `event.isStored` | whether a value was stored before and after; false when it was at the default |

`Qualia.read(event.entity, event.quale)` gives the value as a number after the change. Java mods listen to `QualeChangedEvent` instead ([Qualia on entities](entities.md#for-a-mod-author)).

## Declaring qualia from a script

Qualia reads qualia only from data files ([declaring a quale](qualia-files.md)). A script that wants to make one writes the file through KubeJS's own data generation, which goes through the same checks, `/reload` and sync (read in KubeJS 7's source, `KubeResourceGenerator.json`, which adds the `.json`; the test world's H3 runs it, row `generated`):

```js
ServerEvents.generateData('after_mods', event => {
  event.json('mypack:qualia/quale/purity', { format: 1, shape: 'percentage', default: 0, carriers: ['item'], colour: '#E0C060' })
})
```

## Without KubeJS

Qualia loads and works the same; `Qualia` does not exist in scripts. Guard with `if (typeof Qualia !== 'undefined')`.
