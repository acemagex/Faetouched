---
type: Scripting API
title: Create Heat JS API
description: The KubeJS API of Create Heat JS 0.0.6 for custom basin heat levels: the startup event, the heat builder's methods and the heatLevel recipe function (read from the jar, untested).
tags: [kubejs, create, heat]
mods: { create_heat_js: "1.21.1-0.0.6" }
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-28T23:19:57Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/create_heat_js-1.21.1-0.0.6.jar
    title: Installed jar, HeatJSKubeJSPlugin and the heat builder classes, read with javap on 2026-10-28
---

# Where it's used

Not yet. Meant for heat tiers by stage ([materials](/gameplay/materials/index.md)); the mod is described in [Create Heat JS](/archive/mods-legacy/create_heat_js.md).

# API (read from the 0.0.6 jar, untested in game)

- Startup event group `CreateHeatJS`, handler `registerHeatEvent` (`EventGroup.startup`), with `registerHeat(name, builder => ...)` and `modifyHeat(name, heat => ...)`.[^jar]
- Builder methods: `color`, `catalyst`, `heatSourceSlotItem`, `addHeatSource`, `addBlockHeatSource`, `addBlockStateHeatSource`, `addBlockTagHeatSource`, `addFluidHeatSource`, `addFluidTagHeatSource`, `addFunctionalHeatSource`, `addHeatSourceIf`, `satisfies`, `satisfiesIf`, `build`.[^jar]
- Recipe function `.heatLevel('name')` on Create processing recipes: the name is looked up in upper case, and an unknown name throws `IllegalArgumentException`.[^jar]

# Open questions

- Which `processing.json` schema wins at load (see [Create Heat JS](/archive/mods-legacy/create_heat_js.md)).
- Argument types of the builder methods: check with a first script.

[^jar]: The installed jar, read 2026-10-28.
