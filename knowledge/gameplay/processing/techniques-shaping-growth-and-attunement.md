---
title: Processing — Shaping, Surfaces, Growth & Attunement (19)
summary: Remaining 19 active processing techniques (Shaping, Surfaces, Growth, Attunement; Exaltation dropped), Shared Machines matrix, and open questions.
kind: reference
status: draft
updated: 2026-12-30
depends_on:
  - knowledge/gameplay/processing/index.md
relates_to:
  - knowledge/gameplay/processing/techniques-extraction-and-thermal.md
  - knowledge/technical/suite-bridges/suite-qualia.md
  - knowledge/gameplay/suite-roadmap/hand-and-hearth.md
---

# Processing — Shaping, Surfaces, Growth & Attunement (19 Techniques)

Part of [Processing Techniques](index.md). Continues from [Extraction, Binding & Thermal](techniques-extraction-and-thermal.md) for **43 active techniques total** (Technique #38 *Exaltation* dropped 2026-12-20 with disabled `Modest Magic`).

## Shaping (4)

25. **Metal Leaf Beating:** Beating material between membranes into translucent leaf. *Chain:* **`create:sequenced_assembly` looping membrane deploy + `create:pressing`**. *Hand:* Diesel Generators hammer.
26. **Wire Drawing:** Pulling metal through successively finer dies. *Chain:* **`create:sequenced_assembly` looping pressing + cutting**. *Requires:* wearing draw-plate. *Hand:* `createdieselgenerators:wire_cutting`.
27. **Pattern Welding:** Alternating sheets stacked, welded, and folded repeatedly. *Chain:* **`create:sequenced_assembly` looping two alternating deployed sheets + pressing** (`loops` sets fold count) → sandpaper reveals pattern. *Yields:* fold count stamped on output (one sequenced recipe per fold count with distinct starter input, since `SequencedAssemblyRecipe` takes first match).
28. **Ice Mold Casting:** Single-use cold mold consumed on cast (contrasting with Diesel Generators' reusable casting mold). *Chain:* compacted mold → **Spout filling (`create:filling`) consuming the mold**. *Requires:* kept cold. *World:* placed mold blocks melt near heat/light on random ticks.

## Surfaces & Coatings (4)

29. **Gilding:** Applying thin leaf onto an object or block. *Chain:* leaf from Leaf Beating → **Deployer applies leaf, consuming it**. *Yields:* gilded item (smithing preserves base item data). *World:* `create:item_application` gilds placed blocks directly. *Hand:* `minecraft:smithing`.
30. **Galvanization:** Protective metallic coat bonded to a core. *Chain:* **`create:sequenced_assembly`: Spout coats → press bonds**. *Hand:* Amendments' boiling cauldron of coating fluid.
31. **Alchemical Etching:** Reagent etches a stenciled pattern into a surface. *Chain:* **`create:sequenced_assembly`: stencil deployed & kept → reagent spouted**. *Requires:* stencil. *Yields:* pattern stamped in data (machine uses one recipe per stencil; hand route reads stencil dynamically). *Hand:* KubeJS crafting (`keepIngredient` stencil, `replaceIngredient` bottle, `modifyResult` pattern) + `minecraft:brewing` reagent.
32. **Vapour Infusion:** Work bathed in a gas plume absorbs its traits. *Chain:* heated mixing makes vapour → **open pipe end / Gas Vent releases plume** ([Gases](../gases/machines-and-gear.md)). *Requires:* enclosed chamber check, else vapour disperses. *World:* plume acts on items, blocks, and entities in front.

## Growth & Slow Change (5 Active; 1 Dropped)

33. **Bacterial Cultivation:** Living fluid culture slowly converts touching host blocks. *Chain:* culture from bulk fermenting → **host block touching culture converts on random ticks** (`BlockEvents.modification` enables ticking if needed). *World:* colony spreads block-to-block through host.
34. **Material Bloom:** Crafted seed block grows harvestable material around itself up to a cap. *Chain:* crafted seed → **script / `Hand and Hearth` host (or MBD2 block-effect script) places surrounding blocks up to cap**. *Requires:* adjacent host blocks. *World:* drops vary by harvesting tool.
35. **Putrefaction:** Controlled cold, dark decay releasing new breakdown compounds. *Chain:* **`createdieselgenerators:basin_fermenting` needing a `"dark and cold"` heat** → milling residue. *World:* vents rot gas ([Gases](../gases/index.md)).
36. **Congelation:** Thickening/setting a fluid into a solid via chill. *Chain:* **compacting fluid needing a `"chill"` heat** (cold blocks or pooled live `rime`). *World:* alternative Spout pouring fluid onto a cold block sets it in place.
37. **Sublimation:** Solid vaporized and re-deposited directly as crystals. *Chain:* heated mixing produces vapour → **Spout deposits onto a cold block, growing a crystal block** → crushing.
- *(Dropped 2026-12-20 — formerly #38 **Exaltation**: depended on `modestmagic:infusing` altar; `Modest Magic` was disabled 2026-12-17 and Exaltation retired by author call, confirmed 2026-12-30.)*

## Charging & Attunement (6)

38. **Magnetization:** Imparting pull to one placed block by contact with an attraction source. *Chain:* **`create:item_application` with `keep_held_item`** onto a placed block (Deployer automates in world; distinct from Catalyst Multiplication's cluster spread). *Hand:* right-clicking source block with item (block right-click script).
39. **Lunar Activation:** Works strictly by clear moonlight. *Chain:* **MBD2 recipe with KubeJS condition checking night time (`getDayTime() % 24000`), clear weather, and `level.moonPhase`** (or `Hand and Hearth` process site). *Yields:* moon phase / full-moon grade stamped via MBD2 output / [Qualia](../../technical/suite-bridges/suite-qualia.md).
40. **Solar Activation:** Works strictly under open daytime sky. *Chain:* **any basin recipe requiring a `"sunlight"` heat** (daytime + open sky via Create Heat JS).
41. **Storm Charging:** Charged by lightning during thunderstorms. *Chain:* **MBD2 recipe requiring thunder weather + lightning rod in structure**, spawning a bolt via KubeJS (`level.spawnLightning`) on completion. *World:* bolt strikes the rod. *Hand:* work placed beside a lightning rod charges on natural lightning (`EntityEvents.spawned`).
42. **Sympathetic Resonance:** Linked twins crafted together act on one another. *Chain:* **KubeJS crafting recipe producing a pair (`replaceIngredient` leaves twin) stamped with a shared link ID (`modifyResult`)**; MBD2 KubeJS recipe script validates matched pairs.
43. **Synthesis Inheritance:** Input qualities propagate and stack across multi-step chains. *Chain:* **[Qualia](../../technical/suite-bridges/suite-qualia.md) carry rules + MBD2 / KubeJS `modifyResult` / `minecraft:crafting_transmute` / smithing table** (plus future [Create Compatibility Mod](../suite-roadmap/deferred-and-compat.md) carry hooks for Create machines). *Hand:* smithing table.

## Shared Machines at a Glance

| Machine / Mechanism | Techniques | Distinguishing Step or Condition |
|---|---|---|
| Create crushing | Crust Formation, Glamour Stripping, Ore Roasting, Ore Bleeding, Cupellation, Bioleaching, Amalgamation, Amalgam Retorting, Cold Metal, Sublimation | Ordinary opener/finisher; uniqueness lives elsewhere in chain |
| Mixing (unheated / plain heat) | Amalgamation; Quenching, Vapour Infusion, Sublimation | Binder fluids only; followed by hot-block spout, pipe plume, or cold-block spout |
| Mixing (named heat) | Ore Roasting, Cupellation, Amalgam Retorting, Graded Heating, Cold Metal, Solar Activation | Open sky; absorbent bed; condenser; exact heat tier; cold/rime; day + sky |
| Compacting & Milling | Metal Felt, Amalgam Pressing, Congelation, Ice Mold, Bioleaching; Cupellation, Flaking, Cementation, Putrefaction | Plain; binder out; chill; mold; recovery; absorbent / gentle / packing / residue |
| Create Fans | Glamour Stripping (wash), Spirit Drawing (haunt), Annealing (smoke + bed), Calcination (blast) | One technique per fan type (`_manual_only` protects hand recipes) |
| Diesel Generators Fermenting | Bioleaching (bulk), Putrefaction (basin), Bacterial Cultivation (culture) | Culture input; dark+cold heat; world-placed culture |
| Spout & Deployer | Ice Mold, Quenching, Sublimation, Congelation, Galvanization, Etching; Gilding, Magnetization, Catalyst Multiplication | Consumed mold / hot block / cold crystal / coat+press / stencil; leaf / kept source / cluster spread |
| Sequenced Assembly | Leaf Beating, Wire Drawing, Pattern Welding, Galvanization, Etching | Membrane+press; press+cut; alternating sheets; coat+press; stencil+reagent |
| Random-Tick & `Hand and Hearth` Hosts | Glamour Stripping, Ore Bleeding, Flaking, Bacterial Cultivation, Ice Mold; Cementation, Material Bloom, Annealing, Spirit Drawing (hand) | Flowing water / weeping / dry flaking / spread / melt; sealed vessel / bloom cap / cooling bed / drawing circle |
| Multiblocked2 (+ KubeJS scripts) | Spirit Drawing (factory), Cupellation (factory), Material Bloom, Lunar Activation, Storm Charging, Sympathetic Resonance | Nearby mob; bed wear; block growth; night+moon; thunder+lightning; matched pairs |
| Qualia & KubeJS Crafting | Synthesis Inheritance, Sympathetic Resonance, Etching (hand), Catalyst Multiplication (hand) | Live Qualia carry rules + MBD2 hooks; stamped twins; stencil read; kept catalyst |

## Open Questions

1. Exact assignment of which techniques belong to which material chains (decided per chain with author).
2. Unverified in-game hook checks from `reference/research/2026-11-18-hook-checks.md`: Create Heat JS blaze-burner override, `level.moonPhase`, and Deployer firing KubeJS block right-click scripts *(KubeJS `modifyResult` via `event.success` and MBD2 component stamping already verified in B1/B2/Qualia H4)*.
3. EMI world-interaction recipe JSON format for displaying scripted steps.
4. Tick-time scaling ceiling for random-tick and `Hand and Hearth` blocks at factory scale.

## Sources

- Refactored from archived [processing-techniques.md](../../archive/wave3-v1-systems/processing-techniques.md) (reconciled with `ADR 0013`, `Qualia 0.9.1`, and 2026-12-20 drop of Exaltation).
