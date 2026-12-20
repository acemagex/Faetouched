---
type: Mod
title: Create Diesel Generators
description: Diesel engines, oil processing and a crude oil refinery for Create.
resource: https://modrinth.com/mod/ZM3tt6p1
tags: [create-addon, technology]
mods: { createdieselgenerators: "1.21.1-1.3.16" }
integrates: [create, farmersdelight, jei, kubejs, struts]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/createdieselgenerators-1.21.1-1.3.16.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/create-diesel-generators
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/ZM3tt6p1
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: cl
    resource: https://modrinth.com/mod/ZM3tt6p1/changelog
    title: Create Diesel Generators 1.3.16 (Modrinth) changelog, read 2026-11-26
files: [../../minecraft/config/createdieselgenerators-client.toml, ../../minecraft/config/createdieselgenerators-common.toml, ../../minecraft/config/createdieselgenerators-server.toml]
---

# What it adds

- Compact diesel engines and engine upgrades, plus a crude oil refinery.[^modrinth]
- Oil handling: pumpjacks, bulk fermenters, oil barrels, canisters and burners.[^page]
- Fuels (gasoline, diesel and others), compression molding and casting, cement, asphalt and sheet metal panels.[^page]
- About 65 blocks, 60 items, 44 fluids, 1 entity type and 7 recipe types.[^meta]
- 1.3.16 (2026-11-21): the engine throttle now changes stress capacity, the burner's boiler heating is capped, the turbocharging burn-rate multiplier is applied, and the oil barrel's maximum length is configurable.[^cl]
- The page points to a GitHub wiki for customisation.[^page]

# Role in the pack

No pack-specific role decided yet. The pack changes none of its fuels or recipes yet: no script or data file in `minecraft/kubejs/` or `datapacks/` names `createdieselgenerators` or uses `dg_js` (checked 2026-11-25), and the KubeJS addon `dg_js` 1.21.1-1.2.8 is installed but unused. Revisit when the gas, heat or Rock Oil work uses them.

# Dependencies

- **Requires:** [Create](/mods/create.md).[^meta]
- **Required by:** [KubeJS Diesel Generators](/archive/mods-legacy/dg_js.md).[^meta]
- **Optional / integrates with:** [Struts](/archive/mods-legacy/struts.md).[^meta]
- **Bundled in the jar:** Sable Companion (`sablecompanion`).[^meta]

# Config

- [createdieselgenerators-client.toml](../../minecraft/config/createdieselgenerators-client.toml): client settings.
- [createdieselgenerators-common.toml](../../minecraft/config/createdieselgenerators-common.toml): shared settings.
- [createdieselgenerators-server.toml](../../minecraft/config/createdieselgenerators-server.toml): server settings.

# Integration points

- [Create](/mods/create.md): an addon. Its engines supply rotational power, 49 of its recipes use Create's recipe types (crushing, mixing, cutting, mechanical crafting, compacting, deploying), and its blocks are in Create's `safe_nbt`, `copycat_allow` and `contraption_controlled` tags.[^modrinth][^meta][^jar]
- [Every Compat](/archive/mods-legacy/everycomp.md): `compat/EveryCompatCompat` registers a wood-type finder through Moonlight's block set API for Every Compat; the jar also ships textures under `assets/everycomp/`.[^jar]
- [Farmer's Delight](/mods/farmersdelight.md): its burner is in Farmer's Delight's `heat_sources` block tag, so it can heat a cooking pot or skillet.[^jar]
- [Just Enough Items (JEI)](/archive/mods-legacy/jei.md): a JEI plugin for its recipes.[^meta]
- [KubeJS](/mods/kubejs.md): a KubeJS plugin with events and builders for fuel types, molds, lighter skins and chunk oil amounts.[^jar]
- [Strut Your Stuff (Struts)](/archive/mods-legacy/struts.md): an optional dependency; adds an andesite girder strut, whose recipe loads only when Struts is present.[^jar][^meta]
- Also has compat for ComputerCraft, plus recipes or tags for Create Crafts & Additions, Electro Energetics and Immersive Engineering, which are not in the pack.[^jar]

# Test pack

`light`: registers recipe types (fermenting, distillation, molding and more) and a KubeJS plugin.

# Open questions

- None open.

[^jar]: `neoforge.mods.toml`, compat code, data files and assets in the installed jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
[^cl]: Create Diesel Generators 1.3.16 (Modrinth) changelog, read 2026-11-26.
