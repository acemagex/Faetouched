---
title: Processing — Extraction, Binding & Thermal (24)
summary: First 24 processing techniques: 8 machine-native exceptions, 6 Revealing & Separating, 5 Binding & Amalgams, and 5 Heat & Cold techniques.
kind: reference
status: draft
updated: 2026-12-20
depends_on:
  - knowledge/gameplay/processing/index.md
relates_to:
  - knowledge/gameplay/gases/index.md
  - knowledge/gameplay/suite-roadmap/hand-and-hearth.md
  - knowledge/technical/scripting/create-and-mod-hooks.md
  - knowledge/technical/scripting/kubejs-events-and-recipes.md
---

# Processing — Extraction, Binding & Thermal (24 Techniques)

Part of [Processing Techniques](index.md). Each entry lists what the process does, its **Chain** (defining step in **bold**), **Requires**, **Yields**, **World** interaction, and optional **Hand** route. All former MMR steps are mapped to [Multiblocked2](../factories.md) + KubeJS scripts or planned [Hand and Hearth](../suite-roadmap/hand-and-hearth.md) per [ADR 0013](../../decisions/0013-factories-use-mbd2.md).

## Machine-Native Exceptions (8)

Processes that *are* their machine's native function and may remain plain recipes:

1. **Compression Molding:** Powder pressed in a mold without melting. *Chain:* `createdieselgenerators:compression_molding`.
2. **Distillation Separation:** Mixed fluid fractionated by volatility. *Chain:* Diesel Generators distillation tower (`createdieselgenerators:distillation`).
3. **Regional / Fluid Drilling:** Deep biome-restricted veins drilled with consumed working fluid, or pumped underground fluids. *Chain:* Create Ore Excavation (`createoreexcavation:drilling` / `extracting`); fluid drains each cycle while drill head is checked without consumption.
4. **Crust Formation:** New material solidifies where two fluids (or fluid + surface) meet. *Chain:* Mechanical Extruder (`create_mechanical_extruder:extruding_type`) → `create:crushing` the crust.
5. **Wafer Cutting:** Sliced along grain into thin wafers instead of crushed. *Chain:* Mechanical Saw (`create:cutting`). *Hand:* `minecraft:stonecutting`, `farmersdelight:cutting`.
6. **Metal Felt Compacting:** Loose flakes or fibres compressed into felt. *Chain:* `create:compacting` a stack of fibres.
7. **Calcination:** Roasting/burning a material to ash or calx. *Chain:* fan blasting, `minecraft:smelting`, or `minecraft:blasting`.
8. **Metal Weaving:** Strands woven into cloth or mesh. *Chain:* `create:mechanical_crafting` in a lattice pattern. *Hand:* crafting table for small pieces.

## Revealing & Separating (6)

9. **Glamour Stripping:** Material hides behind a disguise undone by running water. *Chain:* crushing (glamour persists as glamoured grit) → **fan washing** (`create:splashing`). *Yields:* true material + chance glamour residue. *World:* placed glamoured ore under flowing water reveals on random ticks; mining before stripping drops worthless rubble. *Hand:* `create:sandpaper_polishing`.
10. **Spirit Drawing:** Essence drawn out leaving a spent husk. *Chain:* **fan haunting** (`create:haunting`) with two outputs. *Requires:* factory form (MBD2 + KubeJS recipe script) needs a living creature nearby. *Yields:* husk + loot-table essence roll. *World:* hand form — creature dying inside a drawing circle (script / `Hand and Hearth` block) drops essence.
11. **Ore Roasting:** Heating ore in open air drives off impurities. *Chain:* crushing → **heated mixing needing an `"open air"` heat** (basin sees sky via Create Heat JS). *Yields:* roasted ore + fume gas fluid. *World:* vents live sinking `sulfur_dioxide` gas ([Gases](../gases/index.md): blindness/hunger; scrubbed in water to sulfuric acid). *Hand:* `minecraft:smoking` (`_manual_only`), low yield.
12. **Ore Bleeding:** Ore holds internal fluid drained before processing. *Chain:* **Item Drain** (`create:emptying`) → crushing the dried ore. *World:* placed bleeding-ore block weeps fluid into a drain or basin below on random ticks.
13. **Cupellation:** Molten mixture heated over an absorbent bed soaking away base metal. *Chain:* crushing & `create:milling` absorbent → **heated mixing over the absorbent bed** → refined metal + soaked bed → crushing recovers partial bed. *Requires:* absorbent bed block under basin. *World:* factory form (MBD2 + KubeJS block-effect script) wears/consumes the bed block every few runs. *Hand:* Amendments' boiling cauldron (`require_boiling`).
14. **Bioleaching:** Living culture dissolves ore into metal-bearing broth. *Chain:* crushing → **bulk fermenting with a culture** (`createdieselgenerators:bulk_fermenting`) → broth → compacting recovers product. *Requires:* warm tank heat. *Yields:* broth + spent culture. *Hand:* `farmersdelight:cooking` pot.

## Binding & Amalgams (5)

15. **Amalgamation:** A binder fluid wets and binds a solid into a soft amalgam (works for real or fictional pairs). *Chain:* crushing → **unheated mixing with a `#faetouched:` binder fluid** → amalgam fluid. *Hand:* Amendments' cauldron.
16. **Amalgam Pressing:** Squeezing an amalgam expels excess binder. *Chain:* **compacting amalgam → solid + binder fluid out**. *World:* hand form — dropping a heavy falling block onto a placed amalgam block squeezes it.
17. **Amalgam Retorting:** Heating an amalgam drives off binder vapour for condensation, leaving a metal sponge. *Chain:* **heated mixing needing a `"retort"` heat** (condenser block beside basin) → sponge + recovered binder → crushing sponge. *World:* without a condenser, binder escapes as a gas cloud ([Gases](../gases/index.md)) and is lost.
18. **Amalgam Flaking:** Brittle amalgam spontaneously sheds flakes. *Chain:* placed amalgam block **sheds flakes on random ticks** while shrinking; gentle machine form uses `create:milling`. *Requires:* no touching water (stops flaking). *Hand:* Stage 1 `twilightforest:drying` rack.
19. **Catalyst Multiplication:** A small reusable catalyst converts a cluster of base blocks. *Chain:* base material placed as blocks → **Deployer touches one with catalyst; block right-click script converts and chains through adjacent base blocks**. *Requires:* cluster of base blocks; catalyst strength decrements in data until spent. *World:* chain reaction across cluster. *Hand:* player right-click or crafting grid (`damageIngredient`).

## Heat & Cold (5)

20. **Graded Heating:** Material steps through several exact temperature bands in sequence. *Chain:* **multiple basin steps, each requiring one exact heat level** (Create Heat JS exact-match heats) with transitional intermediates. *Yields:* skipped steps yield slag; each step outputs its fixed grade data (or [Qualia](../../technical/suite-bridges/suite-qualia.md) band).
21. **Cold Metal Processing:** Material worked cold where heat ruins it. *Chain:* crushing → **mixing needing a `"cold"` heat** (cold blocks or pooled live `rime` gas; smelting/blasting gives slag). *Hand:* Diesel Generators cold-hammering (`createdieselgenerators:hammering`).
22. **Annealing:** Slow heating and controlled cooling softens hard material. *Chain:* bulk fan smoking → **warm piece rests on an annealing bed (`Hand and Hearth` / script block releasing annealed work after cooldown)**. *Requires:* bed kept dry; early removal yields brittle work. *Hand:* `minecraft:campfire_cooking` → annealing bed.
23. **Cementation:** Material packed in reagent inside a sealed heated vessel absorbs it through the surface. *Chain:* milling packing → **sealed heated vessel (`Hand and Hearth` / script host) converting slowly**. *Requires:* heat below; opening early resets timer.
24. **Quenching:** Plunging hot work into a liquid locks in hardness based on fluid choice. *Chain:* heated mixing makes hot billet placed as a glowing block → **Spout pours quench fluid onto block** (spout handler), one outcome per fluid. *Requires:* quench within seconds before cooling soft. *World:* bursts a `scalding_steam` cloud ([Gases](../gases/index.md)).

## Sources

- Refactored from archived [processing-techniques.md](../../archive/wave3-v1-systems/processing-techniques.md) (2026-11-18 catalogue; MMR reconciled to MBD2 / `Hand and Hearth`, `sulfur_dioxide`/`rime` linked to live `gameplay/gases/`).
