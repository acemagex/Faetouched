---
title: "Qualia Recipe Ingredients & EMI Integration"
summary: "Schema-validated qualia:quale and qualia:fluid_quale ingredients, demand markers, and optional EMI decorators/info pages."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/qualia/src/main/java/dev/acemagex/qualia/recipe/**
  - suite/qualia/src/main/java/dev/acemagex/qualia/compat/emi/**
depends_on:
  - suite/qualia/docs/architecture.md
---
# Qualia in recipes

Since Qualia 0.8.0, a recipe can demand a grade: an ingot of purity 90 or more, water of purity 80 or more, ore of grit "fine". Qualia adds two kinds of recipe ingredient that any recipe type may use. A recipe viewer (EMI) then shows what a recipe demands, and what it keeps through a [carry rule](carry-rules.md).

A recipe that demands a grade still gives its ordinary result: its output has no qualia unless a carry rule keeps them. A recipe that demands nothing still takes a graded input, as before.

## The item ingredient, `qualia:quale`

<!-- schema: none: Qualia custom item recipe ingredient (no standalone schema) -->
```json
{ "type": "qualia:quale", "items": "minecraft:iron_ingot", "require": [{ "quale": "mypack:purity", "at_least": 90 }] }
```

| Key | Meaning |
|---|---|
| `items` | The items it takes: an ID, a `#tag`, or a list of them. A tag is read when the recipe is matched. An ID that names no item refuses the recipe when it loads. |
| `require` | One requirement, or a list of them. **Every requirement must hold.** |
| `count` | Accepted, so Multiblocked2's flat sized form (which writes `count` beside the other keys) can use the ingredient. Qualia itself does not read it. |

Each requirement names a quale and exactly one test, written as a [`qualia:quale_is` rule](rules.md) writes it:

| Test | On | Holds when |
|---|---|---|
| `at_least`, `at_most` | ordered shapes (levels, percentage, number) | the value is at least, or at most, the one written |
| `exactly` | every shape | the value is the one written |
| `has` | labels | the stack holds the label (a list: every label in it) |
| `lacks` | labels | the stack does not hold the label (one label only) |
| `stored` | every shape | `true`: the stack carries any value for the quale; `false`: it is plain |

- A plain stack reads as the quale's default, as everywhere in Qualia.
- A requirement naming a quale that is not declared fails, with one line in the log.
- Since 0.8.2, a requirement's `quale` written with no namespace, or in the `minecraft` or `qualia` namespace (where no quale is declared), is refused when the recipe loads.
- A requirement on a quale that does not sit on the ingredient's kind (an entity-only quale on an item ingredient) fails, with one log line per load.
- Reserved names (`type`, `reason`, `subject`, `carrier`, `mode`, `value`, `score`, `outputs`, and any `heddle_` key) are refused as a requirement's test; `stored` stays its own test.

For "this or that", write two recipes, or use the game's own list form, `[ingredient, ingredient]`.

## The fluid ingredient, `qualia:fluid_quale`

The same keys, with `fluids` in place of `items`. A recipe takes it in NeoForge's sized form, with `amount` beside the other keys, as Create's recipes write fluids:

<!-- schema: none: Qualia custom fluid recipe ingredient (no standalone schema) -->
```json
{ "type": "qualia:fluid_quale", "fluids": "minecraft:water", "require": [{ "quale": "mypack:purity", "at_least": 80 }], "amount": 250 }
```

## Where they work

A recipe may demand a grade in any of these recipe types:

- **Vanilla:** shaped and shapeless crafting (and the crafter), smelting, blasting, smoking, campfire cooking, smithing, stonecutting.
- **KubeJS:** its `shaped` and `shapeless`, with or without `modifyResult`.
- **Create:** pressing, milling, crushing, cutting, washing, haunting, emptying, sandpaper polishing, the fans' smoking and blasting, deploying and item application, filling, mixing, compacting, mechanical crafting.
- **Create's sequenced assembly:** the first step only. The later steps match the item that is being assembled.
- **Multiblocked2:** item and fluid inputs.
- **Create's conversion:** unknown.

**A station that takes an item before it looks at the recipe keeps a stack the recipe refuses:** a hopper feeding a furnace, Create's basin and saw, a Multiblocked2 input. Create's crushing wheels destroy an item no recipe takes. Route graded and plain stock with filters.

## In a KubeJS script

```js
ServerEvents.recipes(event => {
  event.shaped('minecraft:iron_block', ['III', 'III', 'III'], {
    I: Qualia.ingredient('minecraft:iron_ingot', { quale: 'mypack:purity', at_least: 90 })
  }).id('mypack:pure_iron_block')

  event.recipes.create.mixing('mypack:steel_ingot', [
    'minecraft:coal',
    Qualia.sizedFluid('mypack:molten_iron', { quale: 'mypack:purity', at_least: 80 }, 250)
  ]).id('mypack:fine_steel')
})
```

- **`Qualia.ingredient(items, require)`** gives an ingredient for any recipe. The object form `{type: 'qualia:quale', ...}` works too.
- **`Qualia.fluidIngredient(fluids, require)`** and **`Qualia.sizedFluid(fluids, require, amount)`** give fluid ingredients. KubeJS reads no plain object as a fluid ingredient, so these are the way in for fluids.
- **For a Multiblocked2 recipe,** wrap an item ingredient in NeoForge's `SizedIngredient`. The fluid helpers already give what `inputFluids` takes.
- **A bad argument throws when the script runs:** an unknown item, a requirement with no test, an amount below 1. The quale itself is checked when the recipe is first matched.

A pack that may run without Qualia wraps such a JSON recipe in `"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "qualia"}]`.

## A graded recipe beside an ordinary one

An ordinary ingredient also takes a graded stack, so two recipes with the same items both match a pure ingot, and the station picks one. You cannot rely on which: the game keeps the order of recipes in a hash map.

**Give the plain recipe the opposite test.** No stack then matches both, at any station:

```js
event.remove({ id: 'minecraft:iron_block' })   // vanilla's own takes any ingot
event.shaped('minecraft:iron_block', ['III', 'III', 'III'], { I: Qualia.ingredient('minecraft:iron_ingot', { quale: 'mypack:purity', at_least: 90 }) }).id('mypack:pure_iron_block')
event.shaped('minecraft:iron_block', ['III', 'III', 'III'], { I: Qualia.ingredient('minecraft:iron_ingot', { quale: 'mypack:purity', at_most: 89 }) }).id('mypack:iron_block')
```

The pairs: `at_least 90` with `at_most 89`; `has silver` with `lacks silver`; `stored: true` with `stored: false`.

Two other ways, each with a limit:

- **Multiblocked2's `priority`** orders a machine's recipes (the lowest first). Between equal priorities the order is the load order, which you cannot set.
- **With Polymorph installed,** a player at a crafting table, a smithing table or a furnace can pick between two recipes that both match. Polymorph does not reach machines or automation.

### Mixed grids

**Eight ingots of 95 and one of 70 match neither recipe above.** The graded one needs every ingot at 90 or more; the twin needs every ingot at 89 or less. This is the first thing a player will hit.

The fix is a third recipe: one ingot of 89 or less, and eight of any grade, into a plain block. Write it **shapeless**:

```js
event.shapeless('minecraft:iron_block', [
  Qualia.ingredient('minecraft:iron_ingot', { quale: 'mypack:purity', at_most: 89 }),
  'minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:iron_ingot',
  'minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:iron_ingot'
]).id('mypack:iron_block_mixed')
```

- **It never matches with the graded recipe:** that one needs all nine at 90 or more, this one at least one at 89 or less.
- **The player need not place the low ingot anywhere in particular:** NeoForge tries every arrangement of a shapeless recipe that holds an ingredient like this.
- **It also covers the all-low grid,** so with it the twin is not needed.
- **Do not use a plain shaped recipe of nine ordinary ingots for this.** It matches nine pure ingots too, and then the station may pick it over the graded one.

## What the player sees

- **The item tooltip.** An example stack in a recipe viewer carries a marker, and its tooltip says what the recipe demands: "Purity: 90 or more ▲". The value takes its band's colour and triangle; the words are "or more", "or less", "exactly", "with", "without", "any grade" and "plain".
- **The marker stays in the viewer.** It lives only on a viewer's example stacks, and EMI (1.1.24 in this pack) hands out no stack from a recipe's slots, only from its item list, whose stacks carry no marker (seen in game, 2026-12-04). It is never saved: the game leaves such a component out when it saves a stack. A viewer or mod that did hand out an example stack would give one that shows the line and stands apart from plain stacks until it is next saved; in every rule it is a plain stack. That case has not been seen.
- **Fluids show no such line,** in any viewer. EMI's mark (below) gives a fluid's demand.

### EMI

With EMI installed, Qualia's plugin does two things:

1. **A mark on recipes.** It puts a small `◆` on every recipe that demands a grade, or whose ID is a carry rule's `target`. Hovering the mark lists what the recipe needs, then what it keeps.
   - **Where it goes** (0.8.1): the top-right corner, unless a slot is there. Then the first free one of the other corners (top-left, bottom-right, bottom-left), then the first free spot along the top edge and the bottom edge, then anywhere in the recipe that is clear of slots. A recipe with no free spot keeps it top-right, where a slot's own tooltip wins; the slots still say what they demand.
   - **Which recipes it finds:** item demands in every recipe type, read from the recipe's ingredients; fluid demands from the recipe's saved form. On a client, a recipe built on a shaped pattern (shaped crafting, Create's mechanical crafting, and other mods' shaped kinds) cannot be put back into its saved form, so a fluid demand in one would be missed; the types named take items only. The log line `Qualia: recipe index of ...` counts those recipes by type.
   - The character is the language key `qualia.emi.mark`, which a resource pack may change.
   - **A carry rule aimed at a Multiblocked2 machine or a made-notice process** has no recipe page to mark, so it shows nowhere in EMI.
2. **An info page for each graded item:** every item a demand names, and every item a carry rule writes. For each quale the page gives:
   - its name;
   - its `description`, if its file has one ([quale files](qualia-files.md));
   - its values in words, and its bands;
   - "Kept only by the pack's own recipes", followed by the recipes that keep it.

Two settings decide whether any of this shows:

- **EMI draws recipe marks only with its `show-recipe-decorators` setting on.** That is a developer setting in EMI's `config/emi.css`. Packs must enable it in `config/emi.css`.
- **`recipe_viewer = false` in `config/qualia-client.toml`** turns the plugin off at EMI's next reload. The tooltip lines stay, since they are not EMI's.

**Limits:**

- **The recipe book and EMI's fill button (+) place by item.** They move plain ingots into the grid for a graded recipe; the grid then makes the twin's result, or nothing. Seen in game on 2026-12-03: with both H12 block recipes, EMI's + moved plain ingots in, and they crafted the plain block. Nothing wrong is ever made: the server's match is the ingredient's own test.
- **JEI** (without EMI) shows the example stacks and their tooltip line, but no mark and no info page.
- **A recipe EMI borrows from a JEI plugin** (Create's, through EMI's JEMI) shows under the ID `jei:/<namespace>/<path>`, not its own: `mypack:example_mix` is `jei:/mypack/example_mix`. Find it through its items' recipes and uses, or with `/qualia look recipe <id>`, whose "EMI:" line prints the ID it shows under. The mark finds it by its own ID all the same. (Seen in game on 2026-12-03: both of H12's Create recipes were there with their marks; the first look missed them.)
- **No "keeps" line on an output slot, and no demand line on a fluid slot:** the mark carries both. Example item stacks carry the demand marker; fluids carry none, since no viewer draws a fluid's components.
