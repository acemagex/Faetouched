---
title: Create Ore Excavation
summary: "Hidden infinite ore veins and fluid reservoirs, mined with Create-powered drilling machines."
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/createoreexcavation-common.toml
  - minecraft/config/createoreexcavation-server.toml
  - minecraft/kubejs/server_scripts/faetouched_ore_excavation.js
---

# Create Ore Excavation

**Mod ID:** `createoreexcavation` `1.6.8` (`createoreexcavation-1.21-1.6.8.jar`)

## What it adds

- Hidden ore veins and fluid reservoirs, at most one vein per chunk. There is no per-chunk chance, whatever the mod's page suggests: veins are placed like vanilla structures. Each vein type gets one candidate chunk per cell of `spacing` by `spacing` chunks (with `separation` and `salt`), the candidate must pass the vein's biome tag at one sampled point, and a chunk's result is fixed the first time anything queries it. Details and what B-012 needs: the [stack limits report](../../../../reference/research/2026-11-11-stack-limits.md), section 3.
- Veins are infinite by the config default (`defaultInfinite = true`, the pack's value); a vein recipe or the config can make them finite, counted in drilling cycles.
- A Drilling Machine and a Fluid Extractor, powered by rotational force, to harvest them.
- An Ore Vein Finder item to locate veins and reservoirs.
- Vein types can be configured with a datapack or KubeJS.
- 6 blocks, 11 items and 3 recipe types.

## Recipe requirements

`createoreexcavation:drilling` (Drilling Machine, item output) and `createoreexcavation:extracting` (Fluid Extractor, fluid output) share one codec for everything but the output, so both accept the same requirements:

| Field | Required | Type | Effect |
|---|---|---|---|
| `veinId` | yes | resource location | The vein the machine must stand on |
| `ticks` | yes | int | Length of one cycle |
| `stress` | yes | int | Stress drawn from the kinetic network while it runs |
| `priority` | yes | int | Which recipe wins when several match a vein |
| `drill` | no (empty ingredient) | item ingredient (`item` or `tag`) | Drill head that must be installed; checked, never damaged or used up |
| `fluid` | no | sized fluid ingredient: `{ "amount": N, "ingredient": { "fluid": ... } }` | Must be in the input tank; `amount` is drained each finished cycle |
| `output` | yes | drilling: list of Create outputs with `chance`; extracting: one fluid stack | The product |

- The drill slot only accepts items in the tag `createoreexcavation:drills`, so an item named in `drill` must also be in that tag.
- An extracting recipe may take a `fluid` too (none of the mod's own do): one fluid turned into another on a vein.
- The mod's own examples: `drilling/netherite.json` takes the netherite drill, 1,000 mB of lava and 2,048 stress over 4,000 ticks; `extractor/water.json` takes any drill from the tag and 256 stress, no fluid.
- KubeJS: the recipe schema has `.drill()`, `.stress()`, `.fluid()` and `.priority()`, with `ticks` and `veinId` as keys.

## Role in the pack

None of the mod's default veins are used (the author's call, 2026-10-29): [faetouched_ore_excavation.js](../../../../minecraft/kubejs/server_scripts/faetouched_ore_excavation.js) removes every `createoreexcavation:vein` recipe and the `drilling` and `extracting` recipes that read them, so the coal and iron veins no longer reach the overworld. The pack's own veins come with the train outposts (B-012, [factories](../../../gameplay/factories.md)); the machines keep their crafting recipes.

The removal is `e.remove({ type: ... })` on the mod's three recipe types (`createoreexcavation:vein`, `drilling`, `extracting`), at `faetouched_ore_excavation.js` lines 10 to 12. Removing a whole type also catches recipes another mod adds later, and any vein a datapack adds, `kubejs/data` JSON included, so B-012's own veins need the filter to spare them (or a check that script-added ones survive).

## Dependencies

- **Requires:** [Create](create.md).
- **Optional / integrates with:** [KubeJS](kubejs.md), [KubeJS Create](kubejs_create.md).

## Config

NeoForge 21.1 reads server configs from `minecraft/config/` for every world, and a copy in a world's `serverconfig/` folder overrides them. The comment in the common file that says "PER WORLD" is out of date.

- [createoreexcavation-common.toml](../../../../minecraft/config/createoreexcavation-common.toml): shared settings.
- [createoreexcavation-server.toml](../../../../minecraft/config/createoreexcavation-server.toml): server settings. `maxExtractorsPerVein = 0` (0 means unlimited; range 0-64), so any number of drills may work one vein and a "second drill" modulator would change nothing.

## Integration points

- [Create](create.md): an addon. Its machines run on rotational force, and seven of its recipes use Create's recipe types (mechanical crafting, cutting, crushing, milling).
- [Just Enough Items (JEI)](../../../archive/mods-legacy/jei.md): a JEI plugin with drilling, excavating, extracting and vein categories.
- [JourneyMap](../../../archive/mods-legacy/journeymap.md): a JourneyMap client plugin (`jm/JMPlugin`, implementing its `IClientPlugin` API).
- [KubeJS](kubejs.md): an optional dependency with a KubeJS plugin for drilling, excavating, extracting and vein recipes.
- [KubeJS Create](kubejs_create.md): an optional dependency; the KubeJS plugin uses KubeJS Create's processing-output recipe component.
- Also ships files for ComputerCraft, which is not in the pack.

## Test pack

`light`: registers the drilling, extracting and vein recipe types and a KubeJS plugin.

## Open questions

- Infinite veins affect the pack's economy and progression. Whether they stay on is undecided.

## Sources

- Installed jar `createoreexcavation-1.21-1.6.8.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/createoreexcavation-common.toml`, `minecraft/config/createoreexcavation-server.toml`, `minecraft/kubejs/server_scripts/faetouched_ore_excavation.js`.
