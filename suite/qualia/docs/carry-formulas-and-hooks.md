---
title: "Qualia Carry Rules: Formulas, Machines & Hooks"
summary: "Formula-computed carry outputs, multi-carrier machine examples, and invoking Qualia.carry from crafting, MBD2, scripts, and MadeEvent."
kind: guide
status: active
updated: 2026-12-20
covers:
  - suite/qualia/schemas/carry.schema.json
  - suite/qualia/src/main/java/dev/acemagex/qualia/carry/**
depends_on:
  - suite/qualia/docs/carry-rules.md
---
# Qualia Carry Rules: Formulas, Machines & Hooks

## A formula: `number`

An entry with `number` computes its value from a Heddle quantity ([Heddle's rules](../../heddle/docs/rules-writing.md)) instead of carrying it from inputs:

<!-- schema: carry#/$defs/carryEntry -->
```json
{ "quale": "mypack:purity", "to": ["mypack:silver_salt"],
  "number": { "type": "sum", "terms": [
    { "type": "product", "factors": [ { "type": "qualia:quale", "quale": "mypack:purity", "subject": "ore" }, 0.6 ] },
    { "type": "product", "factors": [ { "type": "qualia:quale", "quale": "mypack:purity", "subject": "brine" }, 0.4 ] } ] } }
```

- It is evaluated **once per entry**, on the carry's context, with the named inputs as subjects (`"subject": "ore"` focuses a rule on that input). Item and fluid stacks are copied once.
- **Landing:** the answer goes through the shape's way back from a number, rounded down and held in the shape's bounds: 12.7 on a number from 0 to 10 with one decimal stores 10.0, and 3.79 stores 3.7. `through` applies after that, if given.
- The value then goes to every output `to` matches, as `from` and `value` do.
- Refused on a quale with no way back from a number (labels). An entry has exactly one of `from`, `value` and `number`, and `number` takes no `aggregate`: the formula reads its inputs by name.
- **Random terms** (`random`, a `chance` inside an `if`) draw from the carry's context's random source: the level's, unless the caller seeds it.

### A named input that matched nothing reads 0

A name that no input matched is a missing subject, so Heddle's stand-ins apply: `qualia:quale` on it answers **0**, not the quale's default. Take `0.6 x ore + 0.4 x brine` with `mypack:purity` defaulting to 20. A run with ore at 70 and no brine gives `0.6 x 70 + 0 = 42`, not `0.6 x 70 + 0.4 x 20 = 50`.

When a missing input should count at the default, wrap its term in an `if` on `qualia:quale_is`. On a missing subject that condition says no, so the `else` runs; on a present one, `at_least: 0` is always yes:

<!-- schema: carry#/$defs/carryEntry -->
```json
{ "quale": "mypack:purity", "to": ["mypack:silver_salt"],
  "number": { "type": "sum", "terms": [
    { "type": "product", "factors": [ { "type": "qualia:quale", "quale": "mypack:purity", "subject": "ore" }, 0.6 ] },
    { "type": "if",
      "condition": { "type": "qualia:quale_is", "subject": "brine", "quale": "mypack:purity", "at_least": 0 },
      "then": { "type": "product", "factors": [ { "type": "qualia:quale", "quale": "mypack:purity", "subject": "brine" }, 0.4 ] },
      "else": 8 } ] } }
```

The `else` is the default's share, 0.4 x 20. A pack can also make the input required in the recipe, so it is never missing.

## A machine with two gases, a fluid and an item

Four inputs, several qualia on the outputs, each from a formula over different inputs. `mypack:purity` (a percentage, default 20) and `mypack:charge` list item and fluid; `mypack:cut` lists item. The tags are the pack's own:

<!-- schema: carry -->
```json
{
  "format": 1,
  "target": "mypack:alembic_run",
  "inputs": {
    "gas_a": { "fluid": "mypack:fae_vapour" },
    "gas_b": { "fluid": "mypack:rime_vapour" },
    "brine": { "fluid": "#mypack:brine" },
    "ore":   "#mypack:raw_silver"
  },
  "carry": [
    { "quale": "mypack:purity", "to": ["mypack:silver_salt"],
      "number": { "type": "sum", "terms": [
        { "type": "product", "factors": [ { "type": "qualia:quale", "quale": "mypack:purity", "subject": "ore" }, 0.6 ] },
        { "type": "if",
          "condition": { "type": "qualia:quale_is", "subject": "brine", "quale": "mypack:purity", "at_least": 0 },
          "then": { "type": "product", "factors": [ { "type": "qualia:quale", "quale": "mypack:purity", "subject": "brine" }, 0.4 ] },
          "else": 8 } ] } },
    { "quale": "mypack:charge", "to": ["mypack:silver_salt", { "fluid": "mypack:spent_brine" }],
      "number": { "type": "max", "values": [
        { "type": "qualia:quale", "quale": "mypack:charge", "subject": "gas_a" },
        { "type": "qualia:quale", "quale": "mypack:charge", "subject": "gas_b" } ] },
      "through": { "offset": -1 } },
    { "quale": "mypack:cut", "from": ["#mypack:raw_silver"], "aggregate": "lowest", "to": ["mypack:silver_salt"] }
  ]
}
```

The salt gets a purity from the formula, the charge of the stronger gas less 1 goes to the salt and to the spent brine, and the salt takes the lowest cut of the ore. **Outputs stay named by selectors in `to`:** a machine's outputs are different things (salt, spent brine), so a selector tells them apart; a caller's named slots are reached with `{ "slot": ... }`.

## Running a rule: from a crafting recipe of your own

KubeJS's crafting callback hands the craft to Qualia ([scripts](scripts.md)):

```js
// kubejs/server_scripts/refine.js
ServerEvents.recipes(event => {
  event.shapeless('minecraft:iron_ingot', ['minecraft:raw_iron', 'minecraft:raw_iron'])
    .id('mypack:refine_ore').modifyResult('mypack:refine_ore')
})
ServerEvents.modifyRecipeResult('mypack:refine_ore', event => {
  if (typeof Qualia === 'undefined') { event.success(event.item); return }
  event.success(Qualia.carry('mypack:refine_ore', event.grid, event.item))
})
```

The callback carries no recipe ID, so the script names the target; by convention it is the recipe's ID. Each non-empty grid slot is one unit, since a crafting recipe takes one item from each. KubeJS calls the callback whenever the result slot is filled (the preview too), so the result shown is the result taken. Always end with `event.success(...)`: a callback that sets no result leaves the craft empty.

## Running a rule: from a Multiblocked2 machine

The machine's script hands Qualia the run's inputs and outputs. A run's inputs are gone when it ends, so the script keeps them when it starts, in the machine's own saved data (`customData`: saved with the block and synced), where they belong to that machine and survive a restart mid-run:

```js
// kubejs/server_scripts/machines.js
var ListTag = Java.loadClass('net.minecraft.nbt.ListTag')
var ItemStack = Java.loadClass('net.minecraft.world.item.ItemStack')
var RUN_INPUTS = 'mypack_run_inputs'
MBDMachineEvents.onBeforeRecipeWorking('mypack:refiner', e => {
  var m = e.event.machine
  if (m.getLevel() == null || m.getLevel().isClientSide()) return       // Multiblocked2 also posts on the client thread
  var input = m.getTraitByName('in_item').storage.getStackInSlot(0)
  var list = new ListTag()
  if (!input.isEmpty()) list.add(input.copyWithCount(1).save(m.getLevel().registryAccess()))   // save() throws on an empty stack
  var data = m.getCustomData().copy()
  data.put(RUN_INPUTS, list)
  m.setCustomData(data)                                                  // through the setter, so it is saved and synced
})
MBDMachineEvents.onRecipeFinish('mypack:refiner', e => {
  var m = e.event.machine
  if (m.getLevel() == null || m.getLevel().isClientSide() || typeof Qualia === 'undefined') return
  var data = m.getCustomData().copy()
  var list = data.getList(RUN_INPUTS, 10)                                // 10: compound tags
  var inputs = []
  for (var i = 0; i < list.size(); i++) inputs.push(ItemStack.parseOptional(m.getLevel().registryAccess(), list.getCompound(i)))
  data.remove(RUN_INPUTS)
  m.setCustomData(data)
  var item = m.getTraitByName('out_item').storage.getStackInSlot(0)      // changed in place
  var tank = m.getTraitByName('out_fluid').storages[0]
  var fluid = tank.getFluid().copy()                                     // a copy, put back
  Qualia.carry(String(e.event.recipe.id), inputs, [item, fluid])
  tank.setFluid(fluid)
})
```

- Record the units the recipe takes (`copyWithCount(1)` for a recipe that takes one).
- **A run whose inputs were not recorded** (the machine was mid-run when the script was added) gives a plain output: nothing matches the rule's `from`, so nothing is written, with the rule's warning in the log.
- **Empty the outputs every run** (a pipe or a hopper pulling every output). The script grades the slot's whole stack and the whole tank: a graded output left in a slot refuses the next run's plain one, so the machine stalls, and plain outputs left from earlier runs would take this run's value.
- The target is the machine recipe's ID, so one machine can run several recipes, each with its own rule. Pass the machine's ID instead for one rule per machine.

## Running a rule: from a script with named inputs

`Qualia.carry(target, inputs, outputs)` ([scripts](scripts.md)) also takes `inputs` as an object of names to stacks. The names become the subjects a `number` formula reads, so the rule needs no `inputs` of its own:

```js
Qualia.carry('mypack:alembic_run', { gas_a: gasA, gas_b: gasB, brine: brine, ore: ore }, [salt, spentBrine])
```

Each stack is an item or fluid stack, and counts with its own count or amount. A name is 1 to 64 of `a-z`, `0-9` and `_`. The names win over the rule's `inputs`, and `from` reads the same stacks as before.

## Running a rule: Heddle's made notice

A mod that turns inputs into outputs posts Heddle's made notice ([Heddle](../../heddle/docs/made-notice.md)); Qualia listens and runs the rule whose target is the notice's process. That mod names no Qualia class. A script can post one too (`Java.loadClass('dev.acemagex.heddle.api.MadeEvent').post(...)`), when other listeners should hear that something was made; `Qualia.carry` posts nothing, which suits a crafting preview.

## In a recipe viewer

Since 0.8.0 the server sends every accepted carry file to the clients (the `qualia:carry_files` channel), and EMI's mark on the rule's target recipe lists what it keeps: "Purity: lowest of Iron Ingot", generated from the rule by the formatter ([Qualia in recipes](recipes.md#emi)). A rule whose `target` is not a recipe (a Multiblocked2 machine, a made-notice process) has no recipe page, so it shows nowhere in EMI. A client only describes a rule; it never runs one.

## Where qualia are lost

Any recipe or machine with no carry rule (every vanilla machine, every Create machine the compatibility mod does not hook); a block placed that is not one of the pack's own; a bucket; a fluid placed in the world. Two fluids of one kind with different values do not share another mod's pipe or tank: the second is refused, not lost.

## Checking

`/qualia carry list` shows the loaded rules, `/qualia carry refused` each refused file with its reason, and `/qualia carry check <name> <json>` runs the checks on a rule given as text ([commands](commands.md)).
