---
title: "Qualia Carry Rules: Format & Aggregates"
summary: "Schema-validated JSON format for Qualia carry rules, input/output matching, aggregate modes, through filters, and named inputs."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/qualia/schemas/carry.schema.json
depends_on:
  - suite/qualia/docs/architecture.md
---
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
| `number` | one of the three | A Heddle quantity over the named inputs, landed on the quale's shape ([a formula](carry-formulas-and-hooks.md#a-formula-number)), since 0.4.0 |
| `to` | yes | Which outputs receive the value: a list of selectors |

An entry has exactly one of `from`, `value` and `number`. `aggregate` goes with `from` only; `through` goes with `from` and `number`, not with `value`.

**A selector** names inputs or outputs by what they are: `{ "item": "minecraft:raw_iron" }`, `{ "item": "#c:raw_materials/iron" }` (a tag), `{ "fluid": "minecraft:water" }`, `{ "fluid": "#c:water" }`, or `{ "item": "*" }` / `{ "fluid": "*" }` for any. A plain string is short for an item: `"minecraft:raw_iron"`, `"#c:raw_materials/iron"`. Naming by what a stack is works the same for a shapeless grid, a shaped one and a machine's own slots.

**`{ "slot": "product" }`** (since 0.4.0) names an output by the slot name its caller gave it (Heddle's [named output slots](../../heddle/docs/rules-context.md#outcomes-on-a-named-subject-named-slots)). It goes only in `to`; it is refused in `from` and in `inputs`. **A named slot is reached only by a slot selector:** item and fluid selectors reach the caller's positional outputs only, so a rule written for 0.3.0 writes exactly the outputs it wrote then.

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
- **A name matching no input** is left unbound: a missing subject ([below](carry-formulas-and-hooks.md#a-named-input-that-matched-nothing-reads-0)).
- **A caller can name its inputs itself:** a script handing `{ ore: stack, ... }` ([below](carry-formulas-and-hooks.md#running-a-rule-from-a-script-with-named-inputs)), or a Java caller putting subjects in the context. It needs no `inputs`. **A subject of the same name in the caller's context wins** over the rule's binding, since the caller knows its slots better than a selector can.
- So both routes work: the rule's own selectors for every route that hands an unnamed list (the crafting grid, a Multiblocked2 machine's script, the made notice), and the caller's names for the rest. A rule with no `inputs` and an unnamed list works as in 0.3.0.
