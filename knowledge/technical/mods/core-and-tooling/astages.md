---
title: Astages
summary: A staging mod that gates content behind stages. Its jar describes it only as a better take on staging.
kind: reference
status: active
updated: 2026-12-31
covers:
  - minecraft/config/astages/astages-client.toml
  - minecraft/config/astages/astages-common.toml
---

# Astages

**Mod ID:** `astages` `2.5.3-1.21.1` (`astages-2.5.3-1.21.1.jar`)

## What it adds

- A staging mod. Its own description is "Like any other staging mod, but better!"; what a stage can gate, and how to lock an item, is in the [mechanics reference](../../../gameplay/progression/stage-mechanics-reference.md#locks-astages-253).
- The jar has integration folders named for EMI, JEI, Jade, InControl and KubeJS.

## Role in the pack

The progression gate: [contracts](../../../gameplay/progression/contracts-and-choices.md) are FTB Quests quests that grant AStages stages (the author's choice, 2026-10-24). Its recipe gating covers vanilla recipe types only.

## Config

- [astages/astages-common.toml](../../../../minecraft/config/astages/astages-common.toml) and [astages/astages-client.toml](../../../../minecraft/config/astages/astages-client.toml): the files AStages 2.5.3 reads; its main class registers them as `astages/astages-common.toml` and `astages/astages-client.toml`. The folder also holds a `simple/` subfolder, the store for simple restrictions (the common config's "Read Simple Restrictions").
- `astages-common.toml` and `astages-client.toml` in the config root are stale leftovers from January 2026 that 2.5.3 no longer reads; their keys occur nowhere in the jar. They are still in git; removing them is pack content, left for the author.

## Dependencies

- **Required by:** [AStages FTB Quests](../../../archive/mods-legacy/astages_ftbquests.md).

## Known fault

An error while it goes through EMI's list kept every player out of every world until the game was restarted. Faetouched Fixes mends that from `1.38.0` on ([`astages_stopwatch`](../../../../fixes/docs/start-races.md)).

## Integration points

- [EMI](emi.md): EMI plugin classes for item stages and recipe stages, which by their names hide staged items and recipes.
- [InControl](incontrol.md): a mixin (`AModRuleCompatibilityLayer`) replaces InControl's gamestage layer (`mcjty.incontrol.compat.ModRuleCompatibilityLayer`): `hasGameStages` is true and `hasGameStage` checks an Astages player stage, so InControl's `gamestage` key tests player stages (not team or server stages). Read from the 2.5.3 jar (2026-11-25; the target from the mixin's name and methods), untested in game.
- [Jade](../../../archive/mods-legacy/jade.md): a Jade plugin with ore, mob and item handlers, by their names for hiding staged things in Jade tooltips.
- [JEI](../../../archive/mods-legacy/jei.md): JEI plugin classes for item stages and recipe stages, the JEI side of the EMI plugin.
- [KubeJS](kubejs.md): a KubeJS plugin with wrappers and stage-added and stage-removed events.
- Also has compat for REI and FastWorkbench, which are not in the pack.

## Test pack

`light`: KubeJS plugin; stage gating may use its bindings ([the vision](../../../vision/pack-vision.md)).

## Open questions

- See [contracts](../../../gameplay/progression/contracts-and-choices.md) for what it can gate, its limits and open questions.
- Astages logs errors on `/reload` (seen 2026-10-09). They're taken to be the mod's own problem, not the pack's; the cause isn't checked.

## Sources

- Installed jar `astages-2.5.3-1.21.1.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/astages/astages-client.toml`, `minecraft/config/astages/astages-common.toml`.
