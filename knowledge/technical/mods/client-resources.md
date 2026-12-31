---
title: Client Resource Warnings & Overrides
summary: Missing models, textures and names in other mods that the pack repairs with small JSON files, and the launch warnings that are harmless.
kind: reference
status: active
updated: 2026-12-31
covers:
  - minecraft/kubejs/assets/create_power_loader/**
  - minecraft/kubejs/assets/oilcanister/**
  - minecraft/kubejs/assets/regions_unexplored/**
  - minecraft/kubejs/assets/bits_n_bobs/**
  - minecraft/kubejs/assets/struts/**
  - minecraft/kubejs/assets/betterend/**
  - minecraft/kubejs/assets/dtbwg/**
  - minecraft/kubejs/assets/framedblocks/**
  - minecraft/kubejs/assets/*/lang/en_us.json
  - reference/dumps/extra-assets.txt
  - tools/missing-assets.js
  - tools/missing-assets.json
relates_to:
  - knowledge/technical/mods/worldgen/dtru.md
---

# Client Resource Warnings & Overrides

A launch writes a warning to `minecraft/logs/latest.log` for each model, blockstate, texture or sound a mod names and doesn't ship. The pack repairs those that a small JSON file can repair, in `minecraft/kubejs/assets/<mod>/`. The files only point at resources the mods already ship: no texture is copied. The bioshroom caps have their own section in [Dynamic Trees for Regions Unexplored](worldgen/dtru.md).

## Repaired

| Mod | What was wrong | The pack's file |
|---|---|---|
| Create: Power Loader 2.0.5 | The andesite and brass chunk loaders' item models name the textures `axis` and `axis_top` without Create's namespace, so the shaft shows the missing texture. | `models/item/{andesite,brass}_chunk_loader.json`: the mod's own model with `create:block/axis` and `create:block/axis_top` |
| Create: Gas canisters (`oilcanister`) | The small, medium and large gas canisters are registered without an item model, so they show as the missing-model cube. | `models/item/<size>_gas_canister.json`: the oil canister of the same size. A gas canister looks the same as an oil canister. |
| Regions Unexplored 0.6.3 | It renamed `mycotoxic_moss` to `mycotoxic_nylium`. dtru's rooty soil still asks for the old block model. | `models/block/mycotoxic_moss.json`: the nylium model |
| Create Bits 'n' Bobs 2.3.5 | Its chain pulley names the model `chain_rope_half_magnet`, which isn't in the jar. The renderer stores it and draws `chain_pulley_magnet_chain_half` instead, so nothing looks wrong. | `models/block/chain_pulley/chain_rope_half_magnet.json`: that same model |
| Better End 21.0.44 | Its eight lit furnaces build on BCLib's `furnace_glow`, which names no texture for the crumbs, so they fly purple and black. | `models/block/<stone>_furnace_lit.json`: the mod's own lines and `particle` with the side's texture |
| Dynamic Trees for BWG 1.1.0-BETA02, Create Bits 'n' Bobs 2.3.5, FramedBlocks 10.6.3 | The same crumbs from the youngest baobab fruit, the throttle lever and the framed tank. | `models/…_crumbs.json`: the mod's model as parent and a `particle`. `blockstates/<block>.json`: the mod's own file, naming that model |
| Struts 1.3.1 | The helper block `girder_strut_structure` has no blockstate (two warnings). It is invisible, so nothing looks wrong. | `blockstates/girder_strut_structure.json`, and an empty model with only a particle texture |

Three more stand on their mod's page: [the bioshrooms' trunks](worldgen/dtru.md#pack-overrides), [a page of Dynamic Trees' guide book](worldgen/dynamictrees.md#pack-overrides) and [the parrot near a Plunderer](content-and-qol/supplementaries.md#role-in-the-pack).

**Owed by the author:** the tab icon in the guide book of Cosmetic Armours, a 16x16 picture at `minecraft/kubejs/assets/cosmeticarmoursmod/textures/gui/entries/guidebook.png`. Until then the tab is purple and black.

### Names

Each mod's folder holds the names it lacks in `lang/en_us.json`, 414 lines for 19 mods. Most are blocks without an item (Dynamic Trees' leaves, caps and fruits, potted plants): EMI's Block Drops page prints the raw key of a block without a name. Leaves have the name of the leaves they stand for, which Jade shows anyway; potted plants are "Potted …", as in the game. The ten info sentences for Farmer's Delight's items, in `extra_mod_integrations`, are drafts in our own words.

### The check

`node tools/id-check.js`, part of `verify.js`, reads all these files. It fails on a name or a blockstate for something that isn't in the dumps, on a folder of a mod that isn't enabled, and on a model or texture that is neither ours nor listed in `reference/dumps/extra-assets.txt`. That list holds what was seen in a jar, under the jar's name.

## What the log doesn't say

The log is silent about a face without a texture, a missing name, an effect's icon and an entity's skin. `node tools/missing-assets.js` finds those too: it reads every installed pack in the game's order and compares with the log (about 20 seconds, needs the installed mods). Of the mods whose [code stays closed](../../guides/reading-mod-jars.md#core-commands) it checks the files, not what their code asks for. A gap that was looked at has its reason in `tools/missing-assets.json`, so only new ones are printed. Its first full run, with what a player really sees and what our own mods still owe in art and sound: [Missing textures, models, sounds and names](../../../reference/research/2026-12-24-missing-assets.md).

A finding is a suspicion until the mod's code is read: two that looked like the worst were pictures and icons the code supplies or never draws.

## Harmless, left alone

| Warning | Why |
|---|---|
| `heddle:test_workpiece` has no blockstate | Heddle's test block: registered only with its test switch on, invisible, and drawn as a body by the carving test. A blockstate belongs in Heddle's own jar. |
| `Missing sound for event: supplementaries:entity.plunderer.cannon_use` | Supplementaries 4.1.7 registers the sound and never plays it. |
| `Missing sound for event` for `minecraft:item.goat_horn.play` and `minecraft:entity.goat.screaming.horn_break` | Vanilla registers both without a sound. |

Three more lines at every launch or world load are normal here, though they aren't about pictures or sounds (all in the log of 2026-12-29):

| Line | Why |
|---|---|
| About 90 times `Just prevented a crash between ...` | Feature Recycler mends an order that Twilight Forest's biomes bring along. That is its job, and the reason it stays. |
| `Error parsing recipe dramaticdoors:tall_bwg_...` and `short_bwg_...`, 12 of them | Dramatic Doors has doors for six woods that Oh The Biomes We've Gone no longer registers. `client_scripts/faetouched_dead_doors.js` hides them in EMI. |
| `Unable to find Paxi repository source` | Paxi says itself what it costs: at worst a pack is listed twice. |

`Error whilst loading type "Species" with name "dtbop:aspen"` comes at every launch too. What it costs in the game hasn't been tried.

## When one of these mods is updated

After any mod is added or updated and the game has started once, run `node tools/missing-assets.js`. It names new gaps, and explanations that fit nothing any more.

Look in the new jar for the file the pack supplies (`node tools/jar.js list <mod> <name>`; for Power Loader, read its `block/<loader>/item.json` for `"axis"`). If the mod ships it, recycle the pack's file and take its row out. For a blockstate or model that repeats the mod's own lines (the furnaces, the fruit, the lever, the tank), look whether those lines changed, and look up the paths of `extra-assets.txt` again. A mod's own new name is hidden by ours: take that line out. For dtru, the same once its `rooty_mycotoxic_moss` blockstate names `mycotoxic_nylium`. After a launch, search `latest.log` for `Unable to load model`, `Missing textures in model`, `Exception loading blockstate` and `Missing sound`.
