---
title: "Heddle Rules: In Plain Words and in Machine Recipes"
summary: "What a rule says of itself for tooltips, and the Multiblocked2 recipe condition that lets a recipe run only while a Heddle rule holds."
kind: spec
status: active
updated: 2026-12-31
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/RuleWords.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/rule/MachineRule.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/compat/mbd2/**
depends_on:
  - suite/heddle/docs/rules-writing.md
relates_to:
  - suite/heddle/docs/scripts-rules.md
---
# Heddle Rules: In Plain Words and in Machine Recipes

## What a rule says of itself (0.36.0)

Every condition and every quantity has `says()`: what it asks for, as a clause with no capital and no full stop, that reads after "Needs: ".

| Rule | Says |
|---|---|
| `compare` of `light` with `>=` and 8 | the light is at least 8 |
| `compare` of `time_of_day` with `>=` and 13000 | the time of day is at least 19:00 |
| `compare` of `moon_phase` with `=` and 0 | the moon is full |
| `all` of an `any` and a third | (the light is below 8 or a 10% chance) and the score is at least 80% |
| `item_is` with `"subject": "tool"` | the item is Stick (tool) |
| `predicate` with a `weather_check` | it is not raining |

- **Your own words.** Any condition or quantity may carry `"heddle_says"`, a translation key or a text component, as `reason` is: `{"type": "all", "conditions": [...], "heddle_says": "mypack.at_night"}`. They replace what the rule would say, the subject included. Use them wherever the built words are clumsy: a night is two comparisons, but reads best as "at night".
- **A number beside a quantity is said in that quantity's units:** a clock's time, a moon, a percentage (`health` as a share, `score`).
- **A type that brings no words** (a script's, or another mod's that says nothing) is named by the translation `<namespace>.condition.<path>.says` or `<namespace>.quantity.<path>.says`, and without one by its ID: `mypack:rites/near_fire` says "near fire". A predicate file is named the same way, by `<namespace>.predicate.<path>.says`. So one line in a pack's language file words a script's type, on a client that has never heard of it too.
- **In Java** a rule overrides `says()`, and a quantity `saysValue(double)` for how one of its values reads. `RuleWords` helps with numbers and names. If a mod's words throw, the type's name stands in, and the log says so once for that rule.
- **Cost:** the words are built when somebody asks for them, never while a rule is read or tested.
- **Outcomes say nothing:** no tooltip shows one.
- `/heddle eval` shows the words beside the answer ([commands](commands.md)), and a script reads them with `Heddle.says(rule)`.

## A machine recipe that asks a rule (0.36.0)

With Multiblocked2 (21.1.3 or later) installed, a recipe of one of its machines can carry the condition `heddle_rule`: the recipe runs only while a Heddle condition holds. From a KubeJS server script:

```js
event.recipes.mypack.moon_press().id('mypack:moon_silver').duration(200)
  .inputItems('minecraft:iron_ingot')
  .outputItems('mypack:moon_silver')
  .addCondition(Heddle.recipeCondition({
    type: 'compare', left: { type: 'moon_phase' }, op: '=', right: 0
  }))
```

- **What the rule sees:** the level, the machine's position and the machine's own block (for a multiblock, the controller's). There is no player, item or fluid: what lies in the machine is the recipe's own business.
- **When it is asked:** before the recipe begins, and once on every tick that it works. When the rule stops holding, the machine waits, and goes on when it holds again (what waiting costs is Multiblocked2's setting). So never put a `chance` or a `random` in one: it would be drawn anew every tick.
- **Several in one recipe must all hold.** Multiblocked2's own conditions of one type are alternatives; for that, write one rule of type `any`.
- **`.setReverse(true)`** on the condition turns it round. A `not` in the rule does the same and reads better.
- **What players see:** the clause after "Needs: ", or after "Must not be: " when reversed. EMI and JEI list it where the machine's recipe page has Multiblocked2's `@condition` element, and Jade shows it as the reason of a machine that stopped in the middle of a recipe. **A machine that has not begun gives no reason in Jade;** that is Multiblocked2's own limit, for every condition.
- **A rule that does not read** never lets the recipe run, reversed or not. `Heddle.recipeCondition` throws with Heddle's path and message when a server is running (a `/reload`); at the first load, before there is one, the log says so when a machine first asks.
- **In a recipe file** the condition is `{"type": "heddle_rule", "rule": "<the rule as JSON text>"}` in `recipeConditions`. It is text because a recipe reaches the client through NBT, which has no null and no list of mixed numbers. The machine editor shows it as the same text.
- **Cost:** one rule tested per tick for a machine at work, nothing for any other. The rule is read once for the server and once for the words a client shows, never again until the recipes are loaded anew. Nothing is stored on the machine.

## How it is built

`compat/mbd2/HeddleRuleCondition` is the only class that names Multiblocked2. LDLib2 finds it by its annotation in the mods' scan data and registers it only when Multiblocked2 is there, so Heddle needs no mixin and no event for it. `rule/MachineRule` holds the work and is plain Java. In single-player the client and the server share one recipe object, so the two keep a rule each: one read against the client's registries would never match the server's biomes or tags.
