---
title: "BCLib: New Dawn"
summary: "Library for the BetterX mods (BetterEnd, BetterNether), with the alloying and anvil recipe types they use."
kind: reference
status: active
updated: 2026-12-30
covers:
  - minecraft/config/bclib/client.json
  - minecraft/config/bclib/main.json
---

# BCLib: New Dawn

**Mod ID:** `bclib` `21.0.35` (`bclib-21.0.35.jar`)

## What it adds

- A library for BetterX team mods. Modrinth describes it as an unofficially maintained continuation of BCLib for Fabric and NeoForge, providing core utilities and shared functionality for BetterX mods.
- Two recipe types: `bclib:alloying` (two ingredients into one result; [BetterEnd](betterend.md)'s End Stone Smelter runs them) and `bclib:smithing` (anvil recipes that need an anvil of a given level and a hammer of a given tier; EMI shows them as "Anvil (Level 0)" to "Anvil (Level V)").
- One entity type, `bclib:chair`.
- Bonemeal block tags for netherrack, end stone and obsidian, and a recipe config file in its data.
- Bundles MixinExtras.

## Role in the pack

A library required by [BetterEnd](betterend.md) and [BetterNether](betternether.md) (worldgen retained; processing stations to be disabled, not applied yet, while items/materials/crops/mobs remain open).

## Dependencies

- **Requires:** [WorldWeaver: New Dawn](../../../archive/mods-legacy/wover.md), [WunderLib: New Dawn](../../../archive/mods-legacy/wunderlib.md).
- **Required by:** [BetterEnd: New Dawn](betterend.md), [BetterNether: New Dawn](betternether.md).
- **Optional / integrates with:** [EMI](../core-and-tooling/emi.md).
- **Bundled in the jar** (plain text): MixinExtras.

## Config

- [client.json](../../../../minecraft/config/bclib/client.json): custom fog rendering, thick Nether fog, fog density, and the "survives on" hint in tooltips. `fog_density` is 0.3, down from 1.0 (the author's call, 2026-10-30): the Nether's fog hid most of the view in the biome shots ([decision 0010](../../../decisions/0010-pack-visualizer.md)). It applies in normal play too. BCLib's custom fog replaces the vanilla setup, so NeoForge's fog event doesn't fire where it applies. It applies on land everywhere except where all nearby biomes carry WorldWeaver biome data (only BetterEnd's and BetterNether's do here), so in the overworld and Twilight's dimension too: B-035's spooky-forest fog script and Twilight's own fog never run, and the author keeps it so (2026-11-18; read in the jar by a reviewer, see the "Fog" bullet in [Twilight biomes in the overworld](../../../archive/proposals/twilight-biomes-overworld.md), "Build, slice 1").
- [main.json](../../../../minecraft/config/bclib/main.json): `apply_patches`.

## Integration points

- [EMI](../core-and-tooling/emi.md): an EMI plugin with alloying and anvil recipe categories.
- Outside the pack: Mod Menu, and an `obe` integration folder.

## Test pack

`test`: adds 1 entity type; its 2 recipe types (`bclib:alloying`, `bclib:smithing`) are not on the closed light list, and neither is BetterEnd's `betterend:infusion`, and they stay off it since the author's call (2026-11-18) is to disable and hide those machines (not done yet), so these recipe types won't feed pack chains; also required by BetterEnd and BetterNether, which are in the test pack.

## Open questions

- Confirm which biomes still get vanilla fog with BCLib's custom fog enabled (`fog_density = 0.3` in `client.json`) via an in-game KubeJS fog event check in the Overworld vs. Nether.

## Sources

- Read in `21.0.28`, not reread since; installed version: `reference/modlist.csv`.
- Tracked pack files: `minecraft/config/bclib/client.json`, `minecraft/config/bclib/main.json`.
