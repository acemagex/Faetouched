# Create textile mods for 1.21.1 NeoForge (2026-11-28)

Question (the author, 2026-11-28): are there good Create mods for textile fabrication, or should the pack make its own? Researched by a `model-router:researcher` from the Modrinth API, filtered to 1.21.1 + NeoForge, with jars downloaded to a scratchpad and their recipe files read. CurseForge and general web search were not run, so an empty result proves nothing outside Modrinth.

## Findings

| Mod (Modrinth slug) | Newest 1.21.1 NeoForge build | What it adds | Recipes | License, deps |
|---|---|---|---|---|
| Create: Cotton (`create-cotton`) | 1.0.4.1, 2026-05-09 | cotton crop, thread machine, knitting machine, dyed clothing | machine recipes hard-coded in Java (no recipe-type classes in the jar); only crafting recipes are JSON | All Rights Reserved, no source; requires Create |
| Create: Odds 'N Ends (`create-odds-n-ends`) | 0.1.2, 2026-11-17 | Jacquard loom that weaves image tapestries from punched cards; copy lathe, barrel organ, CNC mill | own types (`CncRecipe`); no thread-to-cloth step | custom license, source on GitHub; requires Create |
| Create: Lunatic's Additions (`create-lunatics-additions`) | 1.0.2, 2025-10-29 | seed oil, oiled and treated paper, leather | data: `create:mixing`, `create:compacting` plus its own two types | MIT; requires Create |
| Tannery: Better Leather (`tannery-better-leather`) | 1.0.2, 2026-06-26 | hides, tanning rack, barrel and table, tannic powder | mostly JSON | All Rights Reserved; not Create-aware |
| Only Flax (`only-flax`) | 1.0.5, 2026-09-28 | flax crop, string | data | LGPL-3.0; redundant with Supplementaries |
| Whole Cloth (`whole-cloth`) | 2.0.3, 2026-11-08 | cloth scraps from mobs, cloth blocks (work as Create sails) | data | MIT |

Not found on Modrinth for 1.21.1 NeoForge: hemp, linen, spinning wheel, sewing machine, felting or retting mods; "loom" hits were all banner looms.

Already in the pack (confirmed in `reference/dumps/item.txt`): `supplementaries:flax`, `supplementaries:flax_seeds`, `farmersdelight:canvas`, `farmersdelight:rope`.

## Conclusion

No addon covers a full Create textile chain. The one close one, Create: Cotton, is hard-coded and All Rights Reserved, so KubeJS couldn't fit it to the Tailor's tiers ([profession palette](../../knowledge/systems/profession-palette.md), "Tailor"). The pack's own route is Create recipe types through KubeJS, starting from Supplementaries' flax. Lunatic's Additions is the only add-in worth a look, for leather, since it is MIT and data-driven.

Unconfirmed: Create: Cotton in game, CurseForge-only mods, Immersive Engineering's hemp (not installed).
