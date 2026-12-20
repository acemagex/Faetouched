---
type: Pack System
title: Processing techniques
description: The author's catalogue of 44 processing techniques for material chains: each a chain of recipe types and scripted steps with its own requirements, results and world interactions, unique among techniques on the same machine, plus hand routes; no technique is tied to a particular material.
tags: [materials, recipes, design]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-25T21:21:26Z }
sources:
  - id: types
    resource: /apis/recipe-types.md
    title: Recipe types concept (every recipe type and its machine)
  - id: hooks
    resource: /apis/kubejs-hooks.md
    title: Scripting hooks for processes (KubeJS events and machines, Create handlers, Heat JS functional heat, MMR phases, outputs and structure actions)
  - id: heat
    resource: /apis/create-heat-js.md
    title: Create Heat JS API
  - id: mmr
    resource: /apis/mmr-structures.md
    title: MMR structures
  - id: gases
    resource: /systems/gases.md
    title: Gases (B-034), cloud blocks that rise or sink and vent; still changing
  - id: coe
    resource: /mods/createoreexcavation.md
    title: Create Ore Excavation concept (veins; drilling and extracting requirements)
  - id: jars
    resource: ../../minecraft/mods/
    title: Create 6.0.10 (ItemApplicationRecipe, MysteriousItemConversionCategory, CreateJEI), Modest Magic 1.4.2 (AltarBlockEntity, SummoningRecipe), Twilight Forest 4.8.3345 (DryingRackBlock), read 2026-11-18
  - id: checks2
    resource: ../../reference/research/2026-11-18-hook-checks.md
    title: Hook checks settled from the jars (a separate session, 2026-11-18, commit 27ac10e)
  - id: mmrsrc
    resource: ../../reference/source/mmr-src
    title: Modular Machinery Reborn source (3.0.23), RequirementTime
---

# Purpose and rules

The techniques the author wants available when material chains are designed (chosen 2026-11-18). Each is written for **any material**: amalgamation means one material binding another, magnetization means giving a material a pull. Which materials use which techniques is decided per chain, later. Nothing here is built, and the [gases](/systems/gases.md) these lean on are still changing.[^gases]

The author's rules (2026-11-18):

- **Each technique is a unique chain.** Recipe types may appear as ordinary steps in many chains; what must differ is the sequence, or one step (marked **bold**) that no other technique on that machine has. Only a technique that *is* its machine's own process may be a plain recipe of that type. Combine recipe types wherever a process makes sense in several steps; never drop a type just to look unique.
- **Beyond step count**, each technique should use what a plain recipe can't: a **requirement** (world state, structure, a kept or wearing tool), a **result** (byproduct, data on the item, gas, effect, entity) and a **world interaction** (blocks placed, broken, converted or struck).
- **Hand routes** are a second way to the same result for the early game and may share machines. The Twilight Forest drying rack and Amendments' cauldron are **hand routes only**; brewing and the smithing table serve as hand routes where useful.
- **No BetterEnd or BetterNether content**: both will be disabled and hidden (the author's call, 2026-11-18).
- **Hand recipes stay by hand:** Create's fans run every smoking, smelting and blasting recipe unless its ID ends in `_manual_only`, so a hand-route recipe of those types gets such an ID.[^manual]
- **Every scripted step shows in EMI:** an information page (`RecipeViewerEvents.addInformation`) or an EMI world-interaction recipe, since Create's conversion page can't carry them (pillar 5).[^hooks]

The hooks are in [scripting hooks](/apis/kubejs-hooks.md) (settled from the jars on 2026-11-18, not yet run in game) and the recipe types in [recipe types](/apis/recipe-types.md).[^hooks][^types]

# The palette

What chains draw on, beyond their recipes:[^hooks]

- **Requirements:** a named Create Heat JS heat that is really a script check of the block under the basin (which must not be air) and anything reachable from it: neighbours, open sky, light, time, weather, biome, height; it can be one exact level.[^heat] A check that matches overrides the blaze burner, so each must also test the block under the basin. MMR's world requirements (biome, dimension, weather, time, height, redstone, nearby entities, effects) and function checks;[^mmr] a deployer's held item kept or worn; crafting-grid ingredients kept, worn or swapped; Ore Excavation's drill fluid and drill head.[^coe]
- **Results:** chance byproducts; fluids; data written onto the result (purity, grade, provenance); gas clouds;[^gases] effects on nearby players, XP, loot-table rolls and entities through MMR or Modest Magic. A Create recipe can give its output **fixed** data (each output holds a components patch, sequenced assembly's results too), so a grade or a fold count can be part of the recipe.[^manual] What Create's machines can't do is compute data from the inputs (Diesel Generators' result rewriting never reaches them); data carried over from the inputs goes on at a crafting step, the smithing table (which keeps the base item's data), a deployer right-click script (deployers fire it) or an MMR output (which keeps components).[^checks2]
- **World interactions:** a Spout pouring onto a block in the world; an open pipe end acting on the area in front of it; random-tick conversion (also on blocks that don't normally tick); script blocks that place, break or move blocks; MMR recipes that build, use up or demolish blocks; a falling block pressing what it lands on; an explosion converting blocks; drops that depend on the tool; right-clicking placed blocks with tools.
- **Not yet given a home:** explosions converting blocks (a blasting charge), redstone detector blocks, and boiler heat as a byproduct; kept for chains still to be designed.

How each entry reads: what the process is; **Chain**; **Requires**, **Yields**, **World** where the technique has them; **Hand** route if any.

# Exceptions: techniques that are their machine's process

- **Compression Molding**: powder pressed in a mold into a solid shape without melting. *Chain:* `createdieselgenerators:compression_molding`.
- **Distillation Separation**: one mixed fluid split into several by how readily each part vaporizes. *Chain:* the Diesel Generators distillation tower (`createdieselgenerators:distillation`).
- **Regional/Fluid Drilling**: material from deep veins found only in some regions, drilled with a working fluid used up as it runs, or pumped where it exists only as an underground fluid. *Chain:* Create Ore Excavation veins placed by biome, `createoreexcavation:drilling` or `extracting`; the fluid is drained each cycle, the drill head checked but never used up.[^coe]
- **Crust Formation**: new material forms where two fluids, or a fluid and a surface, meet. *Chain:* the Mechanical Extruder (`create_mechanical_extruder:extruding_type`), then crushing (`create:crushing`) the crust.
- **Wafer Cutting**: a material cut along its grain into thin wafers instead of crushed. *Chain:* the Mechanical Saw (`create:cutting`). *Hand:* `minecraft:stonecutting`, the Farmer's Delight cutting board (`farmersdelight:cutting`).
- **Metal Felt Compacting**: many loose flakes or fibres pressed into one felt. *Chain:* compacting (`create:compacting`) a stack of fibres.
- **Calcination**: burning a material to an ash or calx. *Chain:* fan blasting, `minecraft:smelting` or `minecraft:blasting`.
- **Metal Weaving**: strands woven into cloth or mesh. *Chain:* mechanical crafting (`create:mechanical_crafting`) with a lattice pattern. *Hand:* the crafting table for small pieces.

# Revealing and separating

- **Glamour Stripping**: a material hides behind a disguise that running water undoes. *Chain:* crushing (the glamour survives as glamoured grit) → **fan washing** (`create:splashing`) strips it. *Yields:* the true material and a chance glamour residue. *World:* a placed glamoured ore under flowing water reveals itself on random ticks; one broken before stripping drops worthless rubble (block drops). *Hand:* sandpaper (`create:sandpaper_polishing`).
- **Spirit Drawing**: a material's essence drawn out, leaving a spent husk. *Chain:* **fan haunting** (`create:haunting`) with two outputs. *Requires:* the factory form, an MMR machine, needs a living creature nearby. *Yields:* husk and essence, the essence rolled from a loot table. *World:* hand form: a creature dying inside a drawing circle (a script block) drops essence.
- **Ore Roasting**: heating an ore in open air drives off unwanted parts. *Chain:* crushing → **heated mixing needing an "open air" heat** (the basin sees the sky). *Yields:* roasted ore and fumes as a gas fluid. *World:* the fumes vent as reek, a sinking gas proposed by the [professions](/systems/profession-principles.md) design (blindness and hunger inside; scrubbed in water into vitriol), which pools in low ground unless it is vented or caught.[^gases] *Hand:* the smoker (`minecraft:smoking`, an `_manual_only` recipe so fans can't run it), at low yield.
- **Ore Bleeding**: an ore holds a fluid that is drained out of it. *Chain:* **the Item Drain** (`create:emptying`) → crushing the dry ore. *World:* a placed bleeding-ore block weeps its fluid into a drain or basin below on random ticks.
- **Cupellation**: a molten mixture on an absorbent bed that soaks up the base part. *Chain:* crushing and milling (`create:milling`) the absorbent → **heated mixing on the absorbent bed** → refined product and soaked bed → crushing recovers part of the bed. *Requires:* the bed block under the basin. *World:* the factory form (MMR) uses up the bed block every few runs. *Hand:* Amendments' boiling cauldron (`require_boiling`).
- **Bioleaching**: a living culture eats through ore and leaves the material dissolved in a broth. *Chain:* crushing → **bulk fermenting with a culture** (`createdieselgenerators:bulk_fermenting`) → broth → compacting recovers the product. *Requires:* a warm heat for the tank. *Yields:* broth and spent culture. *Hand:* the cooking pot (`farmersdelight:cooking`).

# Binding and amalgams

- **Amalgamation**: one material, often a fluid, wets and binds another into a soft amalgam; works between any pair, fictional ones included. *Chain:* crushing → **unheated mixing with a binder fluid**, giving an amalgam fluid. *Requires:* only fluids in a pack binder tag. *Hand:* Amendments' cauldron.
- **Amalgam Pressing**: squeezing an amalgam drives the excess binder out. *Chain:* **compacting the amalgam, binder fluid out**. *World:* hand form: a heavy block dropped onto a placed amalgam block squeezes it (falling block).
- **Amalgam Retorting**: heating an amalgam drives off the binder as vapour, condensed for reuse, leaving a sponge. *Chain:* **heated mixing needing a "retort" heat** (a condenser block beside the basin) → sponge and binder → crushing the sponge. *World:* without the condenser the binder escapes as a gas cloud and is lost.[^gases]
- **Amalgam Flaking**: two materials react into an amalgam so brittle it flakes apart by itself. *Chain:* the amalgam set into a placed block that **sheds flakes on random ticks** as it shrinks; milling as the gentle machine form. *Requires:* no water touching it, or the flaking stops. *Hand:* the drying rack (`twilightforest:drying`).
- **Catalyst Multiplication**: a little catalyst turns a lot of base material into something else and is returned. *Chain:* base material placed as blocks → **a deployer touches one with the catalyst, and a right-click script converts that block and spreads the change through the touching base blocks** (deployers fire block right-click scripts).[^checks2] *Requires:* a cluster of base blocks; the catalyst kept, its strength counted down in its data until it's spent. *World:* a chain reaction through the cluster. *Hand:* a player does the same, or a crafting grid wears the catalyst down a step per craft (`damageIngredient`).

# Heat and cold

- **Graded Heating**: a material passes through several heat levels in order. *Chain:* **several basin steps, each needing one exact heat** (levels that satisfy only themselves), a transitional item between them.[^heat] *Yields:* a skipped step gives slag; each step's output carries its grade as fixed data in the recipe.
- **Cold Metal Processing**: a material worked cold, which heat ruins. *Chain:* crushing → **mixing needing a "cold" heat** from cold blocks or pooled rime (a gas proposed by the [professions](/systems/profession-principles.md) design); the furnace and blasting give slag. *Hand:* the Diesel Generators hammer (`createdieselgenerators:hammering`), cold-hammering.
- **Annealing**: slow heating and cooling softens a material. *Chain:* fan smoking (smoking recipes, in bulk) → **the warm work rests on an annealing bed, a script block that releases it annealed after a cooldown**. *Requires:* the bed away from water; taken off early, the work comes out brittle. *Hand:* the campfire (`minecraft:campfire_cooking`), then the bed.
- **Cementation**: a material packed in another for a long soak takes it in through its surface. *Chain:* milling the packing → **a sealed vessel block over heat that converts slowly** (a script machine). *Requires:* heat below; the vessel left shut, since opening it resets the timer.
- **Quenching**: plunging hot work into a liquid fixes its hardness, and the liquid decides the result. *Chain:* heated mixing makes a hot billet, placed as a glowing block → **a Spout pours the quench onto it** (a spout handler), one result per fluid. *Requires:* quench within seconds of placing, or it cools soft. *World:* a steam cloud bursts out.[^gases]

# Shaping

- **Metal Leaf Beating**: beating a material between layers until it's a translucent leaf. *Chain:* **sequenced assembly (`create:sequenced_assembly`) looping deploying a membrane and pressing** (`create:pressing`). *Hand:* the Diesel Generators hammer.
- **Wire Drawing**: pulling a material through smaller and smaller dies. *Chain:* **sequenced assembly looping pressing and cutting**. *Requires:* a draw-plate that wears out. *Hand:* the Diesel Generators wire cutter (`createdieselgenerators:wire_cutting`).
- **Pattern Welding**: layers of different materials stacked, welded and folded again and again. *Chain:* **sequenced assembly looping two alternating deployed sheets and pressing**, `loops` setting the folds → sandpaper reveals the pattern. *Yields:* the fold count as fixed data on the result, one sequenced recipe per fold count; each needs its own input or first step, since Create runs only the first sequenced recipe that matches.[^manual]
- **Ice Mold Casting**: casting into a mold that the cast uses up. *Chain:* a mold made by compacting → **Spout filling (`create:filling`) onto the mold, using it up**. *Requires:* the mold kept cold. *World:* placed mold blocks melt near heat or light (random tick). Diesel Generators' casting never uses its mold up: the reusable contrast.

# Surfaces and coatings

- **Gilding**: covering an object with a thin layer of another material. *Chain:* leaf from Leaf Beating → **a deployer applies it, using it up**. *Yields:* a gilded item (the smithing route keeps the item's own data and adds the gilding). *World:* leaf applied to a placed block gilds it in the world (`create:item_application`). *Hand:* the smithing table (`minecraft:smithing`).
- **Galvanization**: a protective coat of one material over another. *Chain:* **sequenced assembly: a Spout coats, a press bonds**. *Hand:* Amendments' boiling cauldron of the coating fluid.
- **Alchemical Etching**: a reagent eats into a surface to reveal structure or write a pattern. *Chain:* **sequenced assembly: a stencil deployed and kept, then the reagent spouted**. *Requires:* the stencil. *Yields:* the pattern as fixed data, one recipe per stencil (the machine can't read it from the stencil; the hand route does). *Hand:* a KubeJS crafting recipe keeping the stencil (`keepIngredient`), returning the bottle (`replaceIngredient`) and writing the pattern (`modifyResult`); the reagent brewed (`minecraft:brewing`).
- **Vapour Infusion**: work held in a vapour takes on its properties. *Chain:* heated mixing makes the vapour → **an open pipe end sprays it** (a pipe-effect script). *Requires:* an enclosed chamber (a script check of the walls), or the vapour disperses. *World:* the plume acts on items, blocks and creatures in front of the pipe.

# Growth and slow change

- **Bacterial Cultivation**: a slow reaction between a fluid and a block converts the block over time. *Chain:* culture from bulk fermenting → **a host block touching the culture converts on random ticks** (`BlockEvents.modification` turns ticking on if needed). *World:* the colony spreads block to block through the host.
- **Material Bloom**: a seed block grows more material around itself up to a set size, then stops. *Chain:* a crafted seed → **a script block that places blocks around it up to a cap**; or an MMR recipe whose structure action places them.[^mmr] *Requires:* host blocks around it. *World:* what a bloom block drops depends on the tool.
- **Putrefaction**: a material left to rot breaks down and releases something new. *Chain:* **basin fermenting (`createdieselgenerators:basin_fermenting`) needing a "dark and cold" heat** → milling the residue. *World:* rot gas escapes.[^gases]
- **Congelation**: a fluid thickened or set into a solid. *Chain:* **compacting the fluid needing a "chill" heat** (cold blocks or pooled rime, a gas proposed by the [professions](/systems/profession-principles.md) design). *World:* alternatively a Spout pours the fluid onto a cold block, which sets in place.
- **Sublimation**: a material goes straight from solid to vapour and condenses as crystals. *Chain:* heated mixing makes the vapour → **a Spout deposits it on a cold block, which grows a crystal block** → crushing.
- **Exaltation**: raising a material's potency in steps. *Chain:* the previous grade (each made by the grade before) → **Modest Magic infusing (`modestmagic:infusing`): the grade on the altar, offerings on the pedestals, one result**. Infusing uses up the centre and pedestal items and picks one of its results at random, so each recipe has a single result.[^jars] *Requires:* the altar has no conditions of its own, so a block right-click script on the altar could allow the rite only at night or under a full moon. The altar starts on a right-click, but also on a rising redstone signal, which a right-click gate can't stop; the gate holds only for hand-started rites.[^jars] *World:* the altar and pedestals are a structure in the world.

# Charging and attunement

- **Magnetization**: giving a material a pull by contact with a source of attraction. *Chain:* **item application with the source held and kept** (`create:item_application`, `keep_held_item`), onto the material as a placed block; a deployer does it on blocks in the world.[^jars] *Apart from:* Catalyst Multiplication (a script that spreads through a cluster): here one placed block takes the charge, by recipe. *Hand:* right-clicking a source block with the item (a block right-click script, which a deployer also fires).[^checks2]
- **Lunar Activation**: works only by moonlight. *Chain:* **an MMR recipe with `time` (night) and `weather` (clear), plus a function checking `level.moonPhase`**; `time` reads only the time of day (`getDayTime() % 24000`) in a dimension with a day cycle.[^mmr][^mmrsrc] *Yields:* the moon phase written on the result (a full-moon grade), through MMR's output, which keeps components.[^checks2]
- **Solar Activation**: works only in daylight under open sky. *Chain:* **any basin recipe needing a "sunlight" heat** (daytime and open sky).
- **Storm Charging**: work charged by a storm, only during one. *Chain:* **an MMR recipe with a thunder `weather` requirement and a lightning rod in its structure**, which calls a bolt down onto the rod at its end (`level.spawnLightning` from a function, or a command from a Command Executioner block in the structure). *World:* the bolt strikes. *Hand:* work left on or beside a lightning rod is charged when natural lightning strikes it (a script catches the bolt as it spawns).[^checks2]
- **Sympathetic Resonance**: things made together stay linked and act on each other. *Chain:* **a KubeJS crafting recipe that makes a pair** (`replaceIngredient` leaves the twin) **and stamps both with one shared mark** (`modifyResult`); an MMR function accepts only matched pairs.
- **Synthesis Inheritance**: qualities of the inputs carry into the product and stack through a chain. *Chain:* **crafting, smithing and MMR steps that carry data from one to the next** (`minecraft:crafting_transmute`, KubeJS `modifyResult`, the smithing table, which keeps the base item's data, and MMR outputs, which keep components); Create's machines can't carry data over from their inputs.[^checks2] *Hand:* the smithing table.

# Shared machines at a glance

| Machine or type | Techniques | The step or condition that sets each apart |
|---|---|---|
| Create crushing (`create:crushing`) | Crust Formation, Glamour Stripping, Ore Roasting, Ore Bleeding, Cupellation, Bioleaching, Amalgamation, Amalgam Retorting, Cold Metal Processing, Sublimation | An ordinary first or last step; each chain is set apart elsewhere |
| Mixing, unheated | Amalgamation | Binder fluids only, amalgam fluid out |
| Mixing, named heat | Ore Roasting, Cupellation, Amalgam Retorting, Graded Heating, Cold Metal Processing, Solar Activation | Open sky; absorbent bed; condenser; one exact heat per step; cold blocks; day and sky |
| Mixing, plainly heated (a first step) | Quenching, Vapour Infusion, Sublimation | Set apart by what follows: a spout on the hot block; a pipe end; a spout on a cold block |
| Compacting | Metal Felt Compacting (base), Amalgam Pressing, Congelation, Ice Mold Casting (mold), Bioleaching (recovery) | Plain; binder fluid out; chill heat; makes the mold; recovery step |
| Milling | Cupellation, Amalgam Flaking, Cementation, Putrefaction | Absorbent; gentle flaking; packing; residue |
| Fan types | Glamour Stripping (washing), Spirit Drawing (haunting), Annealing (smoking, then the bed), Calcination (blasting) | One technique each; hand-route smoking and furnace recipes get `_manual_only` IDs so fans skip them |
| Diesel Generators fermenting | Bioleaching (bulk tank), Putrefaction (basin), Bacterial Cultivation (culture source) | Culture input; dark and cold heat; the culture leaves for the world |
| Spout | Ice Mold Casting (filling), Quenching, Sublimation, Congelation alternative (spout handlers), Galvanization, Alchemical Etching (in sequences) | Mold used up; hot block; cold block grows crystal; cold block sets; coat then press; stencil then reagent |
| Deploying and item application | Gilding, Magnetization, Alchemical Etching, Catalyst Multiplication (the deployer as a script's hand) | Leaf used up; source kept, onto one block by recipe; stencil kept in a sequence; a right-click script spreading through a cluster |
| Block right-click scripts | Catalyst Multiplication, Magnetization (hand), Exaltation (a gate on the altar, untested) | Spreads through a cluster; one block, one charge; allows a hand-started rite only at the right time (a redstone signal gets past it) |
| Sequenced assembly | Metal Leaf Beating, Wire Drawing, Pattern Welding, Galvanization, Alchemical Etching | Membrane and press; press and cut; alternating sheets; coat and press; stencil and reagent |
| Random-tick blocks | Glamour Stripping, Ore Bleeding, Amalgam Flaking, Bacterial Cultivation, Ice Mold Casting | Flowing water reveals; weeps into a drain; sheds flakes; converts on contact and spreads; melts |
| Script blocks | Cementation, Material Bloom, Annealing, Spirit Drawing (hand) | Sealed and heated; places blocks; a cooling bed; a drawing circle |
| MMR | Spirit Drawing (factory), Cupellation (factory), Material Bloom (alternative), Lunar Activation, Storm Charging, Sympathetic Resonance | Creature nearby; uses up the bed; places blocks; night and moon; thunder and lightning; matched pairs |
| KubeJS crafting functions | Alchemical Etching (hand), Sympathetic Resonance, Synthesis Inheritance, Catalyst Multiplication (hand) | Stencil writes a pattern; a stamped pair; carried data; kept catalyst |

# Recipe types and this catalogue

- **Hand routes only:** the Twilight Forest drying rack, Amendments' cauldron, `minecraft:brewing`, `minecraft:smithing`, `minecraft:stonecutting`, the Farmer's Delight cutting board and cooking pot, the campfire, the smoker, the Diesel Generators hammer and wire cutter.
- **Not used:** BetterEnd and BCLib types (`betterend:infusion`, `bclib:alloying`, `bclib:smithing`; to be disabled), Modest Magic's enchanting and summoning, Diesel Generators' casting (the reusable-mold contrast only).
- **Not processes:** `create:conversion` is a viewer page ("mystery conversion") filled from a list written into Create's code (an empty blaze burner to a blaze burner, a peculiar bell to a haunted bell); no machine runs the type and the page never reads datapack recipes, so it can't document these techniques.[^jars] `create:basin` has no machine; Just Enough Breeding's types are viewer pages; `shetiphiancore:rgb16_colorize` recolours items; Framed Blocks, Chipped (disabled) and Multibeds are decoration; the Uncrafting Table is disabled.

# Open questions

- Which techniques go into which chains: decided per chain with the author.
- The hooks were settled from the jars on 2026-11-18 (`reference/research/2026-11-18-hook-checks.md`), not in game: test the heat override, components through MMR outputs, `level.moonPhase`, and the deployer firing the right-click scripts before building on them.[^checks2]
- The file format of EMI's world-interaction recipes, for showing scripted steps.
- Does Modest Magic's altar start its rite on a right-click a script can cancel (Exaltation's gate)?
- How many random-tick and script blocks can run at factory scale.
- The gases these chains vent or use will change as [gases](/systems/gases.md) grows.

[^hooks]: [Scripting hooks for processes](/apis/kubejs-hooks.md): KubeJS block, item and recipe events, block-entity machines, Create's spout and pipe handlers, MMR outputs and structure actions, Amendments' boiling cauldron.
[^heat]: [Create Heat JS API](/apis/create-heat-js.md) and the functional heat section of [scripting hooks](/apis/kubejs-hooks.md).
[^mmr]: [MMR structures](/apis/mmr-structures.md): requirement types, function phases and structure actions.
[^gases]: [Gases](/systems/gases.md) (B-034): gas fluids and cloud blocks that rise or sink and vent.
[^coe]: [Create Ore Excavation](/mods/createoreexcavation.md): veins by biome; drilling and extracting with an optional fluid drained each cycle.
[^jars]: Read 2026-11-18: Create 6.0.10's `ItemApplicationRecipe.keepHeldItem`, `MysteriousItemConversionCategory.RECIPES` and `CreateJEI` (the mystery-conversion category is filled from that static list, not from recipes of the type); Modest Magic 1.4.2's `AltarBlockEntity.tryCraft`, which `AltarBlock` calls from `useItemOn`, `useWithoutItem` and `neighborChanged` (a rising redstone signal).
[^types]: [Recipe types](/apis/recipe-types.md): every recipe type, its machine, and the five added on 2026-11-18.
[^checks2]: `reference/research/2026-11-18-hook-checks.md` (2026-11-18, commit 27ac10e), from the bytecode: deployers fire KubeJS block right-click scripts; Create Heat JS checks the block under the basin and a match overrides the blaze burner; Diesel Generators' result rewriting never reaches Create's machines; MMR outputs keep components and roll loot tables, its commands need a Command Executioner block; the smithing table keeps the base item's components; `level.moonPhase`, `level.spawnLightning`, lightning caught through `EntityEvents.spawned`.
[^manual]: Create 6.0.10, read by this concept's reviews (2026-11-18): `AllRecipeTypes.CAN_BE_AUTOMATED` is `r -> !r.id().getPath().endsWith("_manual_only")`, and the smoking and blasting fans filter smoking, smelting and blasting recipes through it; `ProcessingOutput`'s codec has `id`, `count`, `components` and `chance`, and `getStack` applies the components patch (sequenced assembly's results are `ProcessingOutput` too); `SequencedAssemblyRecipe.getRecipe` takes the first matching recipe.
[^mmrsrc]: `RequirementTime.test` in MMR's source, `reference/source/mmr-src` (3.0.23; the 3.0.25 jar has the same check).
