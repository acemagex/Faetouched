---
title: Processing Techniques
summary: Author design rules, Systems Suite capability map, excluded recipe types, and complete catalogue of 43 active material processing techniques.
kind: router
status: draft
updated: 2026-12-31
depends_on:
  - knowledge/decisions/0013-factories-use-mbd2.md
relates_to:
  - knowledge/gameplay/materials/index.md
  - knowledge/gameplay/factories.md
  - knowledge/gameplay/gases/index.md
  - knowledge/technical/scripting/kubejs-events-and-recipes.md
---

# Processing Techniques

Menu of **43 active processing techniques** (author selection, 2026-11-18; updated 2026-12-20) available when designing material chains. Each technique is material-agnostic — which materials use which techniques is decided per chain later. None of these techniques is implemented in live scripts yet.

> **Change log (2026-12-20):** Originally 44 techniques; Technique #38 **Exaltation** (`modestmagic:infusing`) was **dropped** after `Modest Magic` was disabled (2026-12-17). The data-driven recipe generator proposal (`F9`) was archived to [archive/proposals/recipe-pipeline.md](../../archive/proposals/recipe-pipeline.md) (with `tools/pack-data.js` retained in git: it writes recipes, tags and names from one data file, and matched all 105 metal recipes; adopting it waits for a round trip in the game).

| Doc | Kind | Read when you need... |
|---|---|---|
| [Extraction, Binding & Thermal (24)](techniques-extraction-and-thermal.md) | reference | 8 machine-native exceptions, 6 Revealing & Separating, 5 Binding & Amalgams, and 5 Heat & Cold techniques |
| [Shaping, Surfaces, Growth & Attunement (19)](techniques-shaping-growth-and-attunement.md) | reference | 4 Shaping, 4 Surfaces & Coatings, 5 Growth & Slow Change, 6 Charging & Attunement techniques, Shared Machines matrix, and open questions |

## Author Rules (2026-11-18, Reconciled with Waves 1–3)

- **Unique chains:** Recipe types may appear as ordinary steps in many chains; what must differ is the sequence or one **bold** step unique to that technique on that machine. Combine recipe types wherever a process makes sense in several steps, and never drop a type just to look unique. Only techniques that *are* their machine's native process stay single-step.
- **Requirement + Result + World Interaction triad:** Go beyond step count using world-state/structure/kept-tool requirements, byproducts/Qualia/gases/entities as results, and world interactions (block placement, breaking, conversion, lightning).
- **Hand routes & `_manual_only`:** Early-game hand routes may share machines. The Twilight Forest drying rack (Stage 1 only), Amendments' cauldron, brewing, smithing, stonecutting, the Farmer's Delight cutting board and cooking pot, the campfire, the smoker, and the Diesel Generators hammer and wire cutter are **hand routes only**. Hand-only smoking, smelting, and blasting recipes MUST end in `_manual_only` so Create fans skip them (`AllRecipeTypes.CAN_BE_AUTOMATED`).
- **BetterNether & BetterEnd stations are disabled, items open:** the stations of `betterend:infusion`, `bclib:alloying` and `bclib:smithing` and the `cincinnasite_forge` can't be made, are hidden and have no recipes of their own, while **all items, materials, crops, and mobs remain open** for pack chains ([Dimensions](../../world/worldgen/dimensions.md)).
- **EMI discoverability (Pillar 5):** Every scripted or world step must appear in EMI via `RecipeViewerEvents.addInformation` or EMI world-interaction recipes.

## Capability Palette & Excluded Types

- **Engine split (`ADR 0013` + Systems Suite):** Create handles mechanical recipes (`Create Heat JS` provides conditional basin heats checking blocks/sky/time/weather/biome, overriding blaze burners when matched); [Multiblocked2](../factories.md) + KubeJS recipe scripts handle recipe-shaped loaded multiblocks & world effects (replacing retired MMR); planned [Hand and Hearth](../suite-roadmap/hand-and-hearth.md) handles multi-part interactive or unloaded-progression stations; live [Qualia](../../technical/suite-bridges/suite-qualia.md) handles data inheritance and graded outputs (with future Create compat hooks for Create machines); live [Gases](../gases/index.md) handles gas clouds and vents.
- **Unhomed interactions (reserved for future chains):** Explosions converting blocks (blasting charges), redstone detector blocks, and boiler heat as a byproduct.
- **Excluded / non-process recipe types:** BetterEnd/BCLib stations (disabled), Modest Magic enchanting/summoning (mod disabled), Diesel Generators casting (kept only as reusable-mold contrast to Ice Mold Casting), `create:conversion` (hardcoded viewer list only — reads zero datapack recipes), `create:basin` (no machine), Just Enough Breeding (viewer only), `shetiphiancore:rgb16_colorize`, decorative FramedBlocks/MultiBeds, and disabled `twilightforest:uncrafting_table`.

## Sources

- Refactored from archived [processing-techniques.md](../../archive/wave3-v1-systems/processing-techniques.md) (reconciled with `ADR 0013`, `Qualia 0.9.1`, `world/worldgen/dimensions.md`, and 2026-12-20 drop of Exaltation).
