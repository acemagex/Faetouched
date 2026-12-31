---
title: "Heddle Rules: Writing Rules in Data"
summary: "Schema-validated JSON syntax and built-in conditions, quantities, and outcomes for writing Heddle rules in datapacks."
kind: reference
status: active
updated: 2026-12-31
covers:
  - suite/heddle/schemas/rule.schema.json
depends_on:
  - suite/heddle/docs/rules-context.md
---
# Heddle Rules: Writing Rules in Data

## Writing a rule in data

<!-- schema: none: rule syntax template with placeholders -->
```json
{ "type": "<namespace>:<name>", "...": "that type's own settings" }
```

- A type with no namespace is Heddle's own: `"all"` means `"heddle:all"`.
- Where a quantity is expected, a bare number is a constant: `3.5`.
- Where an outcome is expected, a bare list is a sequence: `[ {...}, {...} ]`.
- Any rule may carry `"subject"` (0.4.0): the named subject it is about ([named subjects](rules-context.md#named-subjects-040)).
- Any condition may carry `"reason"`: a translation key (`"mypack.too_dark"`, shown as written when no translation exists) or a text component (`{"text": "Too dark", "color": "red"}`). When the condition says no, this reason replaces its own.
- Any condition or quantity may carry `"heddle_says"` (0.36.0), written like a `reason`: the plain words a tooltip or a recipe page shows for it, in place of the ones it [makes itself](rules-in-machine-recipes.md).
- Data has no variables, loops or functions. Behaviour the vocabulary cannot say belongs in a type of its own (a Java type, or a script callback since 0.3.0: [scripts](scripts-rules.md)).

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
| condition | `predicate` (0.5.0) | `predicate`: a vanilla loot condition (an object) or a predicate file's ID (a string) | vanilla's answer, from a loot context built from the rule's context ([vanilla's predicates](rules-vanilla-bridge.md#vanillas-predicates-and-loot-tables-050)) |
| quantity | `loot_number` (0.5.0) | `provider`: a vanilla number provider | the provider's number, as above |
| quantity | `light` (0.5.0) | optional `kind`: `combined` (default), `sky`, `block` | the light at `position()`, 0 to 15: `combined` is what a player sees (sky light darkened by the time and weather, or block light, whichever is higher); `sky` and `block` are those layers alone. 0 with no position, where the chunk is not loaded (never loaded for it), or outside the world's build height (above the world vanilla's sky light is 15; `light` counts only places in the world). `sky` and `block` answer on a client; `combined` (and no `kind`) is server-only because a client level updates its sky darkening only when it is created, while a server level updates it every tick |
| quantity | `time_of_day` (0.5.0) | none | the ticks into the current day, 0 to 23999 (0 sunrise, 6000 noon, 13000 nightfall, 18000 midnight), as vanilla's `time_check` counts. Answers on a client: a client's clock can differ from the server's by up to a second between time packets (and a mod that smooths the client's clock, such as BetterDays, moves it within that span), so a rule at an exact threshold can flip a moment early or late on a client |
| quantity | `moon_phase` (0.5.0) | none | 0 to 7: 0 the full moon, 4 the new moon. Answers on a client, with the same client clock tolerance as `time_of_day` |
| quantity | `health` (0.5.0) | optional `of`: `share` (default), `points` | the context's entity's health: as a share of its maximum, 0 to 1 (feeds `curve` or `chance` directly), or in points (a heart is 2). 0 with no living entity. Answers on a client from synced entity data and a synced attribute (to see on a client) |
| condition | `fluid_is` (0.5.0) | `fluid`: an ID or `#tag`; optional `amount`: `{ "min": <mB>, "max": <mB> }` (either end, both included) | yes when the context's fluid is that fluid (or in the tag) within the amounts. No: "No fluid here", "<fluid> is not <fluid>", "<n> mB is not within <range>". A fluid ID no fluid has is refused when read; `minecraft:empty` always. Answers on a client |
| condition | `item_is` (0.21.0) | `item`: an ID or `#tag` | yes when the context's item stack is that item (or in the tag). No: "No item here", "<item> is not <item>". An item ID no item has is refused when read; `minecraft:air` always. Answers on a client, and reads the stack alone |
| condition | `tool_can` (0.7.0) | `ability`: an item ability's name, as NeoForge names it (`pickaxe_dig`, `axe_strip`, `shears_dig`) | yes when the context's item stack can perform the ability (NeoForge's `ItemStack.canPerformAction`, asked of the stack, never an item tag). No: "No item here", "<item> cannot do <ability>", "No tool can do <ability>" while no loaded mod has made that ability (looked up each time, logged once per rule; NeoForge's own are there from the start since 0.26.1). Answers on a client |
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
