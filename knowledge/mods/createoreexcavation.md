---
type: Mod
title: Create Ore Excavation
description: Hidden infinite ore veins and fluid reservoirs, mined with Create-powered drilling machines.
resource: https://modrinth.com/mod/ResbpANg
tags: [create-addon, technology, worldgen]
mods: { createoreexcavation: "1.6.8" }
integrates: [create, jei, journeymap, kubejs, kubejs_create]
testpack: light
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: f8
    resource: ../../reference/research/2026-11-11-stack-limits.md
    title: Stack limits research report (F8, 2026-11-11), section 3
  - id: jar-gen
    resource: ../../minecraft/mods/createoreexcavation-1.21-1.6.8.jar
    title: Installed jar, RandomSpreadGenerator bytecode
  - id: jar-recipe
    resource: ../../minecraft/mods/createoreexcavation-1.21-1.6.8.jar
    title: Installed jar, recipe serializers, block entities and built-in recipes
  - id: jar
    resource: ../../minecraft/mods/createoreexcavation-1.21-1.6.8.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/create-ore-excavation
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/ResbpANg
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/createoreexcavation-common.toml, ../../minecraft/config/createoreexcavation-server.toml, ../../minecraft/kubejs/server_scripts/faetouched_ore_excavation.js]
---

# What it adds

- Hidden ore veins and fluid reservoirs, at most one vein per chunk.[^page] There is no per-chunk chance, whatever the mod's page suggests: veins are placed like vanilla structures. Each vein type gets one candidate chunk per cell of `spacing` by `spacing` chunks (with `separation` and `salt`), the candidate must pass the vein's biome tag at one sampled point, and a chunk's result is fixed the first time anything queries it.[^f8][^jar-gen] Details and what B-012 needs: the [stack limits report](../../reference/research/2026-11-11-stack-limits.md), section 3.
- Veins are infinite by the config default (`defaultInfinite = true`, the pack's value); a vein recipe or the config can make them finite, counted in drilling cycles.[^f8]
- A Drilling Machine and a Fluid Extractor, powered by rotational force, to harvest them.[^page]
- An Ore Vein Finder item to locate veins and reservoirs.[^page]
- Vein types can be configured with a datapack or KubeJS.[^page]
- 6 blocks, 11 items and 3 recipe types.[^meta]

# Recipe requirements

`createoreexcavation:drilling` (Drilling Machine, item output) and `createoreexcavation:extracting` (Fluid Extractor, fluid output) share one codec for everything but the output, so both accept the same requirements:[^jar-recipe]

| Field | Required | Type | Effect |
|---|---|---|---|
| `veinId` | yes | resource location | The vein the machine must stand on |
| `ticks` | yes | int | Length of one cycle |
| `stress` | yes | int | Stress drawn from the kinetic network while it runs |
| `priority` | yes | int | Which recipe wins when several match a vein |
| `drill` | no (empty ingredient) | item ingredient (`item` or `tag`) | Drill head that must be installed; checked, never damaged or used up |
| `fluid` | no | sized fluid ingredient: `{ "amount": N, "ingredient": { "fluid": ... } }` | Must be in the input tank; `amount` is drained each finished cycle |
| `output` | yes | drilling: list of Create outputs with `chance`; extracting: one fluid stack | The product |

- The drill slot only accepts items in the tag `createoreexcavation:drills`, so an item named in `drill` must also be in that tag.[^jar-recipe]
- An extracting recipe may take a `fluid` too (none of the mod's own do): one fluid turned into another on a vein.[^jar-recipe]
- The mod's own examples: `drilling/netherite.json` takes the netherite drill, 1,000 mB of lava and 2,048 stress over 4,000 ticks; `extractor/water.json` takes any drill from the tag and 256 stress, no fluid.[^jar-recipe]
- KubeJS: the recipe schema has `.drill()`, `.stress()`, `.fluid()` and `.priority()`, with `ticks` and `veinId` as keys.[^jar-recipe]

# Role in the pack

None of the mod's default veins are used (the author's call, 2026-10-29): [faetouched_ore_excavation.js](../../minecraft/kubejs/server_scripts/faetouched_ore_excavation.js) removes every `createoreexcavation:vein` recipe and the `drilling` and `extracting` recipes that read them, so the coal and iron veins no longer reach the overworld. The pack's own veins come with the train outposts (B-012, [factories](/gameplay/factories.md)); the machines keep their crafting recipes.

The removal is `e.remove({ type: ... })` on the mod's three recipe types (`createoreexcavation:vein`, `drilling`, `extracting`), at `faetouched_ore_excavation.js` lines 10 to 12. Removing a whole type also catches recipes another mod adds later, and any vein a datapack adds, `kubejs/data` JSON included, so B-012's own veins need the filter to spare them (or a check that script-added ones survive).

# Dependencies

- **Requires:** [Create](/mods/create.md).[^meta]
- **Optional / integrates with:** [KubeJS](/mods/kubejs.md), [KubeJS Create](/mods/kubejs_create.md).[^meta]

# Config

- [createoreexcavation-common.toml](../../minecraft/config/createoreexcavation-common.toml): shared settings.
- [createoreexcavation-server.toml](../../minecraft/config/createoreexcavation-server.toml): server settings. `maxExtractorsPerVein = 0` (0 means unlimited; range 0-64), so any number of drills may work one vein and a "second drill" modulator would change nothing.

# Integration points

- [Create](/mods/create.md): an addon. Its machines run on rotational force, and seven of its recipes use Create's recipe types (mechanical crafting, cutting, crushing, milling).[^page][^meta]
- [Just Enough Items (JEI)](/archive/mods-legacy/jei.md): a JEI plugin with drilling, excavating, extracting and vein categories.[^jar]
- [JourneyMap](/archive/mods-legacy/journeymap.md): a JourneyMap client plugin (`jm/JMPlugin`, implementing its `IClientPlugin` API).[^jar]
- [KubeJS](/mods/kubejs.md): an optional dependency with a KubeJS plugin for drilling, excavating, extracting and vein recipes.[^jar]
- [KubeJS Create](/mods/kubejs_create.md): an optional dependency; the KubeJS plugin uses KubeJS Create's processing-output recipe component.[^jar]
- Also ships files for ComputerCraft, which is not in the pack.[^jar]

# Test pack

`light`: registers the drilling, extracting and vein recipe types and a KubeJS plugin.

# Open questions

- Infinite veins affect the pack's economy and progression. Whether they stay on is undecided.

[^f8]: `reference/research/2026-11-11-stack-limits.md`, section 3 and its footnotes (upstream source at the 1.6.8 commit, checked in the installed jar). Corrected here 2026-11-11: this page used to say veins had "a random chance to spawn in a chunk".
[^jar-gen]: `com/tom/createores/util/RandomSpreadGenerator` in the installed jar calls `RandomSpreadStructurePlacement.getPotentialStructureChunk` and one `getNoiseBiome` (bytecode, reread 2026-11-11).
[^jar]: `neoforge.mods.toml`, compat code and data files in the installed jar.
[^jar-recipe]: Installed jar, read 2026-11-18: `recipe/ExcavatingRecipe$Serializer` (`fieldOf` for `veinId`, `priority`, `ticks`, `stress`; `optionalFieldOf` for `drill`, defaulting to `Ingredient.EMPTY`, and `fluid`), `DrillingRecipe$Serializer` and `ExtractorRecipe$Serializer` (`output`), `block/entity/ExcavatingBlockEntityImpl` (fluid tested, then drained by `getRequiredAmount` on finish), `block/entity/ExcavatingBlockEntity` (drill tested with `Ingredient.test`, slot gated by `DRILL_TAG`; no damage or shrink call), `kubejs/ExcavatingRecipeJS`, and `data/createoreexcavation/recipe/drilling/netherite.json`, `extractor/water.json`.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
