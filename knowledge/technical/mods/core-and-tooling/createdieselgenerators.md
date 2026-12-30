---
title: Create Diesel Generators
summary: "Diesel engines, oil processing and a crude oil refinery for Create."
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/createdieselgenerators-client.toml
  - minecraft/config/createdieselgenerators-common.toml
  - minecraft/config/createdieselgenerators-server.toml
---

# Create Diesel Generators

**Mod ID:** `createdieselgenerators` `1.21.1-1.3.16` (`createdieselgenerators-1.21.1-1.3.16.jar`)

## What it adds

- Compact diesel engines and engine upgrades, plus a crude oil refinery.
- Oil handling: pumpjacks, bulk fermenters, oil barrels, canisters and burners.
- Fuels (gasoline, diesel and others), compression molding and casting, cement, asphalt and sheet metal panels.
- About 65 blocks, 60 items, 44 fluids, 1 entity type and 7 recipe types.
- 1.3.16 (2026-11-21): the engine throttle now changes stress capacity, the burner's boiler heating is capped, the turbocharging burn-rate multiplier is applied, and the oil barrel's maximum length is configurable.
- The page points to a GitHub wiki for customisation.

## Role in the pack

No pack-specific role decided yet. The pack changes none of its fuels or recipes yet: no script or data file in `minecraft/kubejs/` or `datapacks/` names `createdieselgenerators` or uses `dg_js` (checked 2026-11-25), and the KubeJS addon `dg_js` 1.21.1-1.2.8 is installed but unused. Revisit when the gas, heat or Rock Oil work uses them.

## Dependencies

- **Requires:** [Create](create.md).
- **Required by:** [KubeJS Diesel Generators](../../../archive/mods-legacy/dg_js.md).
- **Optional / integrates with:** [Struts](../../../archive/mods-legacy/struts.md).
- **Bundled in the jar:** Sable Companion (`sablecompanion`).

## Config

- [createdieselgenerators-client.toml](../../../../minecraft/config/createdieselgenerators-client.toml): client settings.
- [createdieselgenerators-common.toml](../../../../minecraft/config/createdieselgenerators-common.toml): shared settings.
- [createdieselgenerators-server.toml](../../../../minecraft/config/createdieselgenerators-server.toml): server settings.

## Integration points

- [Create](create.md): an addon. Its engines supply rotational power, 49 of its recipes use Create's recipe types (crushing, mixing, cutting, mechanical crafting, compacting, deploying), and its blocks are in Create's `safe_nbt`, `copycat_allow` and `contraption_controlled` tags.
- [Farmer's Delight](../../../archive/mods-legacy/farmersdelight.md): its burner is in Farmer's Delight's `heat_sources` block tag, so it can heat a cooking pot or skillet.
- [Just Enough Items (JEI)](../../../archive/mods-legacy/jei.md): a JEI plugin for its recipes.
- [KubeJS](kubejs.md): a KubeJS plugin with events and builders for fuel types, molds, lighter skins and chunk oil amounts.
- [Strut Your Stuff (Struts)](../../../archive/mods-legacy/struts.md): an optional dependency; adds an andesite girder strut, whose recipe loads only when Struts is present.
- Also has compat for ComputerCraft, plus recipes or tags for Create Crafts & Additions, Electro Energetics and Immersive Engineering, which are not in the pack.

## Test pack

`light`: registers recipe types (fermenting, distillation, molding and more) and a KubeJS plugin.

## Open questions

- **Wood chips multiply without end:** 4 chips make a block, the block counts as planks, planks cut into 4 sticks, and 4 sticks crush into 6 chips (read in the 1.3.16 jar). Nothing in the pack closes it yet. Which recipe goes belongs to the later task on recipes; the chip block that counts as planks is the simplest place.

## Sources

- Installed jar `createdieselgenerators-1.21.1-1.3.16.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/createdieselgenerators-client.toml`, `minecraft/config/createdieselgenerators-common.toml`, `minecraft/config/createdieselgenerators-server.toml`.
