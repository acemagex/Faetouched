---
type: Proposal
title: A data-driven recipe pipeline
description: One data file that generates the pack's recipes, tags and names with faetouched IDs (F9), proven on the metal chain. A 108-line file and a generator in tools/ reproduce all 105 metal recipes exactly as the game exported them, the 243 tag entries and the 69 names of the current scripts, and the recipe graph is unchanged with the generated recipes swapped in. Nothing was run in game. Recommends generated datapack files, adopted only after one in-game round trip.
tags: [tooling, recipes, kubejs, datapack]
status: draft
mods: { kubejs: "2101.7.2-build.381", kubejs_create: "2101.3.1-build.18", create: "6.0.10" }
files: [../../prototypes/recipe-pipeline/pack-data.json, ../../tools/pack-data.js, ../../tools/test-pack-data.js, ../../tools/recipe-graph.js, ../../reference/research/2026-11-13-recipe-pipeline-comparison.md, ../../minecraft/kubejs/server_scripts/faetouched_metals.js, ../../minecraft/kubejs/startup_scripts/faetouched_metals.js]
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
sources:
  - id: comparison
    resource: ../../reference/research/2026-11-13-recipe-pipeline-comparison.md
    title: The comparison report, written by `node tools/pack-data.js compare` on 2026-11-13 against the game's export of 2026-11-10
  - id: scripts
    resource: ../../minecraft/kubejs/server_scripts/faetouched_metals.js
    title: The current metal scripts (this one and startup_scripts/faetouched_metals.js), unchanged since 2026-10-28
  - id: kjs-jar
    resource: ../../minecraft/mods/kubejs-neoforge-2101.7.2-build.381.jar
    title: Installed KubeJS jar (registry.BuilderBase, fluid.FluidBuilder), read 2026-11-13
  - id: graph
    resource: ../../reference/research/2026-11-12-recipe-graph.md
    title: The recipe graph report (F1)
---

> **Engine change (2026-11-20):** where this proposal names MMR or MMR Create, read Multiblocked2: [decision 0013](/decisions/0013-factories-use-mbd2.md) replaced them. Multiblocked2 has no built-in structure actions or experience, loot table and command outputs, which MMR had; those need scripts ([MBD2 machines](/apis/mbd2-machines.md)).

# What this answers

Today a metal is described in two scripts that must agree: `startup_scripts/faetouched_metals.js` lists the metals, sheets and ores to register them, and `server_scripts/faetouched_metals.js` lists them again to tag them and write their recipes.[^scripts] Every ID is put together from pieces of text while the game loads, so a mistake shows up only in game, and the visualizer and the recipe graph see a new recipe only after the game has run and exported it.

This proposal is a design for one data file that says what exists and how it is made, and a generator that turns it into recipes, tags and names. The metal chain was converted as the proof. The live scripts are untouched: the data file and its output sit in `prototypes/`, where nothing loads.

# What was built and what it shows

- **The data file**, [`prototypes/recipe-pipeline/pack-data.json`](../../prototypes/recipe-pipeline/pack-data.json): 108 lines for the whole metal chain, against 219 lines in the two scripts. (The scripts also set hardness, sounds and the fluid's tint, which the data file does not carry.)
- **The generator**, [`tools/pack-data.js`](../../tools/pack-data.js), with four commands: `build` writes the files, `check` says whether a folder is what `build` would write, `lint` checks every ID, `compare` runs the comparison below. 18 tests on made-up data (`node tools/test-pack-data.js`).
- **The comparison**, [`reference/research/2026-11-13-recipe-pipeline-comparison.md`](../../reference/research/2026-11-13-recipe-pipeline-comparison.md): an exact match in every part.[^comparison]

| Part | Compared with | Result |
|---|---|---|
| 105 recipes | The game's own export of the pack's recipes (2026-11-10), field by field | No differences |
| 243 tag entries in 97 tags | What the current server script adds, collected by running it against a stand-in for KubeJS's tag event | No differences |
| 69 names | What the current startup script registers, collected the same way | No differences |
| Tags, things, recipe IDs | The game's registry and tag dumps: every generated thing is registered, every generated tag entry is in the game's tag, every ID a recipe uses exists | No differences |
| The recipe graph (F1) | The graph built from the export, and again with the 105 exported recipes taken out and the generated ones put in: every one of 51,339 nodes has the same depth | No differences |

Two things make the result worth trusting. The recipes are compared with what the game wrote after loading them, not with a rereading of the script, so the generator had to reproduce the game's own defaults (a cooking time of 200 or 100 ticks, `category: misc`, a count of 1 written out for crafting and left out for Create). And the comparison was shown to bite: with three mistakes planted in a copy of the data file (a count, a name, a tag's parent) it reported each one, and the graph step carries a control (taking the 105 recipes out and putting nothing in changes 47 nodes, so an unchanged graph after the swap means the generated recipes do the same work).

What it does not show: **nothing was run in game.** That the game reads these files and writes the same recipes back is expected, since each file is the JSON the game itself wrote, but it is untested. The test plan below closes that with the same `compare` command.

# The design

## The data file

One JSON file with three parts.

**Classes** describe things that come in families. A class has *forms* (how each member is named, registered and tagged), *entries* (the members, each with its own fields) and *recipes* written once for all entries:

```json
"metal": {
  "forms": {
    "ingot": { "kind": "item", "id": "{key}_ingot", "name": "{name} Ingot", "tags": ["+c:ingots/{key}"] },
    "sheet": { "kind": "item", "id": "{key}_sheet", "name": "{name} Sheet", "tags": ["+c:plates/{key}"] }
  },
  "defaultForms": ["ingot", "nugget", "block"],
  "recipes": [
    { "needs": ["sheet", "ingot"], "id": "metals/{key}/{key}_sheet_pressing", "kind": "pressing", "out": "{key}_sheet", "in": "{key}_ingot" }
  ],
  "entries": {
    "tin": { "name": "Tin", "forms": ["ingot", "nugget", "block", "sheet"] },
    "nickel": { "name": "Nickel" }
  }
}
```

Adding a metal is one line under `entries`: its items, names, tags and recipes follow. `needs` keeps a recipe to the entries that have those forms (only metals with a sheet get a pressing recipe); `if` keeps it to the entries that have a field (cinnabar has no `metal` field, so no smelting recipe).

**Things** are single items, blocks and fluids outside any family (the steel rod, bog ore, quicksilver). **Recipes** are single recipes (the alloys, the crushing recipes with their by-products).

The rules that keep it safe:

- **Every recipe has a written `id`, and it always becomes `faetouched:<id>`.** A recipe without one, with another namespace, or with an ID used twice stops the build. This is the pack's explicit-ID rule made structural.
- **An ID without a colon is the pack's own**: `tin_ingot` is `faetouched:tin_ingot`, `minecraft:iron_ingot` is written in full.
- **A typo stops the build; nothing is skipped quietly.** An unknown key, an unknown recipe kind, a `{field}` an entry does not have, a form that does not exist: each is an error naming the entry.
- **`+c:ingots/tin` files a new tag under its parent** (`c:ingots` gets `#c:ingots/tin`), which is what the script's `addCommon` does. A tag without the `+` is only added to (bog ore joins `c:ores/iron`, which already has its parent).
- **Stacks read as they are said**: `9x tin_nugget`, `75% create:experience_nugget` (a chance), `250mb quicksilver` (a fluid), `#c:ores/tin` (a tag, inputs only).

Recipe kinds so far: `cook` (a smelting and a blasting recipe, `<id>_smelting` and `<id>_blasting`), `smelting`, `blasting`, `shaped`, `shapeless`, and Create's `pressing`, `cutting`, `crushing` and `mixing`. Each kind is a few lines in the generator that write the JSON the game writes for that type. `raw` takes any recipe as plain JSON, for a type with no kind yet (MMR machines, sequenced assembly); a kind is worth adding when a pattern has been written three times.

## What the generator writes

- `data/faetouched/recipe/<id>.json`, one file per recipe. The file's path *is* the recipe's ID.
- `data/<namespace>/tags/<item or block>/<tag>.json`, one per tag, with `"replace": false` so they add to other mods' tags.
- `assets/faetouched/lang/en_us.json`, the names.
- `manifest.json`, a plain list of everything generated.

`check` compares a folder with what `build` would write and reports every changed, missing or left-over file, so generated output that has been edited by hand or has fallen behind the data file is caught by a command (and could be caught by the pre-commit hook).

## The checks, in order

1. **`build` itself** refuses a malformed data file (the rules above).
2. **`lint --data <main folder>`**: every item, fluid and tag a recipe uses is declared in the data file or registered in the game's dumps, and no input tag is empty. This is CLAUDE.md's confirmed-ID rule as a command, for recipes.
3. **The recipe graph (F1)**: `tools/recipe-graph.js` gained a `swap` option, so generated recipes can stand in for exported ones *before the game has loaded them*. `compare` uses it to show the graph is unchanged; the same option answers "what does the graph say if I add this recipe" for new content, including F1's questions (is the output reachable, did a loop appear that gives back more than it takes).

The graph step also repeats one of F1's findings for the author: the six rare-metal items (sidhe-silver, argetlam and starfall iron, ingots and nuggets) are not reachable, with the generated recipes just as with the current ones.[^graph] The data file makes that easy to see: none of the three has an ore entry or a recipe that makes its ingot from something obtainable.

# Options: how the output reaches the game

**A. Generated datapack files (recommended).** `build` writes into `minecraft/kubejs/data/` and `minecraft/kubejs/assets/`, which KubeJS already loads as a datapack and a resource pack (the pack's loot tables and models are there today). The tag and recipe parts of the server script are deleted.
- For: no script runs for recipes or tags; a `git diff` shows every effect of a data change, file by file; the files can be read by the graph tool, the visualizer and a reviewer without the game; recipe IDs cannot drift from their files.
- Against: many small files (204 for the metals), so the commit gate needs the generated folders on its ignore list, or it will ask for a review at every build; the generated files share `kubejs/data/faetouched/` with hand-written ones (loot tables, worldgen), so `build` and `check` must be pointed at folders the generator owns (`recipe/`, and the tag folders) and never the whole tree. That scoping is not built yet.

**B. One generated KubeJS script.** The generator writes one server script that registers each recipe with `e.custom(<json>).id(<id>)` and each tag with `e.add`.
- For: one file instead of 204; it loads exactly where the current script does, so the order against other scripts (removals, replacements) stays as it is.
- Against: a generated script is harder to read than data; it relies on `e.custom` passing JSON through unchanged, which is not checked in the jar; the path-is-ID guarantee is lost.

**C. No generator: the scripts read the data file.** The startup and server scripts load the data file when the game starts and expand it themselves.
- For: no build step, so nothing can be stale; one source for registration as well.
- Against: the expansion logic then runs inside the game's script engine, where the tests cannot reach it, unless it is one shared file loaded by both the game and the tools (the way the market prototype shares `market_core.js`); the outside tools would still need the expanded form before the game runs.

**Recommendation: A**, for recipes, tags and names, adopted only after the in-game round trip below. Removing or changing *other mods'* recipes (such as the Ore Excavation removals in `faetouched_ore_excavation.js`) stays in KubeJS scripts: that is what scripts are good at, and the data file is for what the pack adds.

# What stays open

- **Registration is not in the pipeline.** Items, blocks and the fluid are still registered by the startup script, with their hardness, tool rules, sounds and tint. So the list of things exists twice, in the data file and in that script. The comparison's names part is the guard for now: it fails when the two disagree. Moving registration into the data file (the generator would write a list the startup script reads) is the natural second step, and a decision for the author.
- **Names: the lang file against `.displayName()`.** The startup script names things with `.displayName()`, a name KubeJS keeps on each thing's builder.[^kjs] If the generated lang file is used, those calls should go, and which of the two wins when both are present is not known. In the jar, a fluid's `.displayName()` also names its block and its bucket (the name with a suffix added);[^kjs] the generator writes only one entry for a fluid, under `fluid_type.faetouched.quicksilver`, and **that key is unconfirmed**. Until this is tested the lang output should not be used for the fluid.
- **The crafting serializer.** The current recipes are `kubejs:shaped` and `kubejs:shapeless` (KubeJS's own types), and the data file's `"crafting": "kubejs"` reproduces them. `"crafting": "minecraft"` writes the vanilla types instead; that form was not compared with anything, since no pack recipe uses it today.
- **Recipes with components, conditions or fluid inputs** have no kind yet. `raw` covers them; fluid inputs in `mixing` are refused with a clear error, not guessed.
- **The recipe export is from 2026-11-10; the scripts last changed on 2026-10-28**, so the export does reflect them. A comparison after a script change needs a fresh export (a world load or `/reload`).

# The in-game test (one short session)

1. Copy the data file to its real place and `build` into `minecraft/kubejs/` (recipes and tags only). Comment out the tag and recipe events in `server_scripts/faetouched_metals.js`.
2. Load a world. The visualizer's export is rewritten.
3. Run `node tools/pack-data.js compare <data file> --data .` again. It must still say "exact match": now the export holds what the game made of the *generated files*, so the same command that proved the conversion proves the round trip. (Only the script parts of the comparison need the old script; they read the file whether or not its events are commented out.)
4. Look at one metal in EMI: ingot, nugget, block, sheet, the alloy.
5. Names: remove one `.displayName()` call, load, and see whether the lang file's name shows; then the fluid, its bucket and its block.

If step 3 fails, the difference it prints is the finding, and option B is the fallback.

# Cost

- The in-game test: one short session with the author at the game.
- Adopting A after it: about one session. Move the data file (a folder such as `pack-data/`), scope `build` and `check` to the folders the generator owns, add those folders to `.claude/commit-gate.json`'s ignore list, delete the script's tag and recipe events, add `check` to the pre-commit hook, write the playbook.
- Each later subsystem: its entries in the data file, a recipe kind where a pattern repeats, and a `compare` run.
- Running cost: the tests take a tenth of a second; `compare` took 4.5 seconds here (it loads the recipe graph three times).

# How it serves the pillars

- **Every recipe is discoverable (pillar 5).** Every generated recipe has a `faetouched:` ID by construction, which is what [decision 0010](/decisions/0010-pack-visualizer.md) asks for so the visualizer always includes pack recipes; and the graph can check a recipe before it is ever loaded.
- **A living economy (pillar 4).** The market needs goods whose chains are known and free of loops ([the market proposal](/proposals/stock-demand-market.md)). A data file is something the graph and the market's goods ranking can read directly; a script is not.
- **One shared mechanical backbone (pillar 3) and the two tracks (pillar 1)** are served only indirectly: families written once (every metal gets the same forms and recipes) keep the backbone's materials consistent as they grow.

It is mostly a tooling proposal: its value is fewer mistakes per added material, and it grows with the number of materials.

# Questions for the author

1. **How should the output reach the game: A (datapack files), B (one generated script) or C (scripts read the data file)?** Recommended: A, after the in-game test.
2. **Should generated files be committed?** Recommended: yes, so every data change shows its effect in the diff, with the generated folders on the commit gate's ignore list. On this branch they are not committed (the gate counted 204 files); `build` recreates them.
3. **One data file for the pack, or one per subsystem (metals, crops, factories)?** Recommended: one per subsystem in one folder, built together, so two sessions rarely edit the same file. The generator reads one file today.
4. **Should registration move into the data file next** (the startup script reading a generated list), ending the second copy of the lists? Recommended: yes, as its own step with its own in-game test, since hardness, sounds and tints must come along.
5. **Keep KubeJS's crafting types or switch to vanilla's?** Recommended: keep them until there is a reason; the match was proven on them.
6. **Should `lint` also write the pack's own IDs to `reference/dumps/extra-ids.txt`** until the dumps are refreshed? It knows every ID the data file declares.

[^scripts]: The two scripts as they are on this branch, identical to the main folder's: 64 and 155 lines; the metal list appears in each.
[^comparison]: The comparison report. Counts: 105 recipes in the export and 105 generated; 243 tag entries; 69 named things; 324 memberships and registrations checked against the dumps; 51,339 graph nodes, 47,575 reachable.
[^graph]: Recipe graph report, "three pack metals with no origin"; repeated at the end of the comparison report.
[^kjs]: KubeJS jar: `BuilderBase` holds `displayName` and `translationKey`; `FluidBuilder.displayName` calls `displayName` on its `FluidBlockBuilder` and, with text appended, on its `FluidBucketItemBuilder`. The appended text and the fluid's own translation key were not read.
