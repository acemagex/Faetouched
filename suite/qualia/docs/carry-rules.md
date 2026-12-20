# Carry rules

For a pack maker. A recipe or a process that is not designed for Qualia gives its ordinary result with no qualia, though it still accepts graded inputs. A **carry rule** is a data file that makes one recipe or process keep or set qualia: it names what it sits on (its **target**) and, for each quale it writes, where the value comes from and which outputs receive it.

## The file

`data/<namespace>/qualia/carry/<path>.json`, in your pack's own namespace (`minecraft` and `qualia` are refused). Carry files load right after the quale files, in the same data load (`/reload` included), so a rule is checked against the qualia of that load.

<!-- schema: carry -->
```json
{
  "format": 1,
  "target": "mypack:refine_ore",
  "carry": [
    { "quale": "mypack:purity", "from": ["#c:raw_materials/iron"], "aggregate": "lowest", "through": { "offset": -5 }, "to": ["minecraft:iron_ingot"] },
    { "quale": "mypack:cut", "value": "rough", "to": ["minecraft:iron_ingot"] }
  ]
}
```

| Key | Required | Meaning |
|---|---|---|
| `format` | yes | `1` |
| `target` | yes | What the rule sits on: the ID the recipe or process hands Qualia. A crafting recipe of your own: its recipe ID (your script names it, below). A Multiblocked2 machine: its machine recipe's ID. A mod that posts Heddle's made notice: the notice's process ID, which that mod documents |
| `inputs` | no | Names for inputs: an object of names to selectors ([named inputs](#named-inputs)), since 0.4.0. A rule without it works as in 0.3.0 |
| `carry` | yes | One entry per quale written, at least one |

One carry rule per target: a second file with the same target is refused (the one whose ID sorts later), naming the first.

**An entry:**

| Key | Required | Meaning |
|---|---|---|
| `quale` | yes | The quale written; it must be declared |
| `from` | one of `from`, `value`, `number` | Which inputs the value is read from: a list of selectors |
| `aggregate` | no | How several inputs become one reading (below). Left out: the quale's own `combine` |
| `through` | no | A change to the reading: `{ "offset": n }` or `{ "points": [[x, y], ...] }` (below) |
| `value` | one of the three | A fixed value to set instead of carrying one, written as the shape writes values (`"rough"`, `70`) |
| `number` | one of the three | A Heddle quantity over the named inputs, landed on the quale's shape ([a formula](#a-formula-number)), since 0.4.0 |
| `to` | yes | Which outputs receive the value: a list of selectors |

An entry has exactly one of `from`, `value` and `number`. `aggregate` goes with `from` only; `through` goes with `from` and `number`, not with `value`.

**A selector** names inputs or outputs by what they are: `{ "item": "minecraft:raw_iron" }`, `{ "item": "#c:raw_materials/iron" }` (a tag), `{ "fluid": "minecraft:water" }`, `{ "fluid": "#c:water" }`, or `{ "item": "*" }` / `{ "fluid": "*" }` for any. A plain string is short for an item: `"minecraft:raw_iron"`, `"#c:raw_materials/iron"`. Naming by what a stack is works the same for a shapeless grid, a shaped one and a machine's own slots.

**`{ "slot": "product" }`** (since 0.4.0) names an output by the slot name its caller gave it (Heddle's [named output slots](../../heddle/docs/rules.md#outcomes-on-a-named-subject-named-slots)). It goes only in `to`; it is refused in `from` and in `inputs`. **A named slot is reached only by a slot selector:** item and fluid selectors reach the caller's positional outputs only, so a rule written for 0.3.0 writes exactly the outputs it wrote then.

## What a rule does

For each entry, in order:

1. **Every input that matches a `from` selector is one portion:** its value of the quale (the default when it stores none) and its amount (the item count, or the fluid's millibuckets). An input matching two selectors counts once. No matching input: the entry writes nothing, and the log gets one warning per rule and entry until the next reload.
2. **The portions become one reading** by the `aggregate`, in one go, so `weighted` rounds once. (An entry with `number` computes its reading from a formula instead, and one with `value` has none.)
3. **`through` changes the reading,** if it is there.
4. **The value goes onto every output matching a `to` selector,** replacing that quale's value there. A value equal to the quale's default is not stored, so such an output is plain. Other qualia already on that output stay.

**An output no entry names is left as it is,** which for a recipe's result means plain: the rule adds nothing to it.

## Aggregates

| `aggregate` | Gives |
|---|---|
| any rule the shape's `combine` allows: `weighted`, `lowest`, `highest` (ordered shapes), `union`, `shared` (labels) | that rule over every portion, with its amounts, as a quale's `combine` does ([declaring a quale](qualia-files.md#combine-rules)) |
| `{ "rule": "lowest", "min_share": 10 }` | the rule with a minimum share, as on a quale's `combine` (not with `weighted`) |
| `"mean"` | `weighted` with every amount 1: each input stack counts once, whatever its size |
| `"pick"` (since 0.4.0) | **one input's value, taken whole:** each input as likely as its share of the total amount (one raw iron of five: one chance in five) |
| `"pick_each"` (since 0.4.0) | one input's value, taken whole: each input equally likely, whatever its amount (as `mean` is to `weighted`) |

**A quale with no `combine`** (a quale on items, or on items and entities, may leave it out) needs an `aggregate` named on every entry that reads it with `from`: one craft may hand over several units, and with no rule for them there is no reading. The file is refused otherwise. `pick` and `pick_each` need no `combine`.

**`mean` on a labels quale** is refused: `mean` is `weighted` with every amount 1, and a set of labels has no average, so labels take `union` or `shared` (with or without a share), or a pick.

**`pick` and `pick_each`:**

- Each makes **one draw** from the context's random source per entry (the level's, unless the caller seeds it), so a seeded run repeats. With every amount 0, `pick` is `pick_each`.
- They **work on every shape, labels included,** since they take a stored value whole and compute nothing. `through` then applies, on a shape that has a way back from a number.
- They take no `min_share`.
- They are an aggregate only, **never a quale's `combine`** ([why](qualia-files.md#when-a-file-is-refused)).
- **A machine that picks between its inputs at random gives outputs that may not blend.** Each entry draws on its own, so one output can take its purity from one input and its cut from another, and two outputs of one run may take different inputs' values.

## Through

On the reading as a number (a percentage 0 to 100, a level's position, a number's value), landed back on the shape's stored values and rounded down, as everything in Qualia is:

- `{ "offset": -5 }` adds the number: purity 40 becomes 35; a level's position 3 with `-1` becomes 2.
- `{ "points": [[20, 0], [60, 80], [100, 100]] }` maps the reading along straight lines between the points (each `[x, y]`, `x` rising), flat before the first and after the last: 40 becomes 40, 70 becomes 85, 10 becomes 0. Two points at least; a constant is a `value`.

Refused on a labels quale, which has no way back from a number. The result lands in the shape's bounds: an offset past the top gives the top.

## Named inputs

Since 0.4.0 a rule can give its inputs names, so a formula can read them one by one:

<!-- schema: carry#/properties/inputs at /inputs -->
```json
{
  "inputs": {
    "gas_a": { "fluid": "mypack:fae_vapour" },
    "brine": { "fluid": "#mypack:brine" },
    "ore":   "#mypack:raw_silver"
  }
}
```

- **A name** is 1 to 64 of `a-z`, `0-9` and `_`. Its selector is an item or fluid selector; a slot selector is refused, since it names an output.
- **Binding:** each name is bound to the **first input matching its selector that no earlier name took**: names in file order, inputs in the order the caller hands them. Two names on one selector take two inputs, in order. An input left unbound is still read by `from`.
- **A name matching no input** is left unbound: a missing subject ([below](#a-named-input-that-matched-nothing-reads-0)).
- **A caller can name its inputs itself:** a script handing `{ ore: stack, ... }` ([below](#running-a-rule-from-a-script-with-named-inputs)), or a Java caller putting subjects in the context. It needs no `inputs`. **A subject of the same name in the caller's context wins** over the rule's binding, since the caller knows its slots better than a selector can.
- So both routes work: the rule's own selectors for every route that hands an unnamed list (the crafting grid, a Multiblocked2 machine's script, the made notice), and the caller's names for the rest. A rule with no `inputs` and an unnamed list works as in 0.3.0.

## A formula: `number`

An entry with `number` computes its value from a Heddle quantity ([Heddle's rules](../../heddle/docs/rules.md)) instead of carrying it from inputs:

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
