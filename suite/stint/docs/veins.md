---
title: "Stint Tiered Ore Vein Mechanics"
summary: "Outer-shell recall, wireframe reveal outlines, sphere spikes, stint:chisel spread/grain, manual hammering, clocks, and lit-web finish."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/stint/src/main/java/dev/acemagex/stint/step/**
depends_on:
  - suite/stint/docs/architecture.md
---
# Tiered Ore Veins & Vein Mechanics

Ore mining in Stint requires zero custom Java per ore: a pack defines unbreakable vein blocks and composes target and sequence files from Stint's built-in step types (`stint:set_props`, `stint:chisel`, `stint:trace`, `stint:hammer`, `stint:beat`, `stint:drive`) plus progressive `finish` harvesting.

## Outer-Shell & Buried-Face Rules

A vein target is a `heddle:block_blob` (up to `64` connected members). Starting in Stint `0.8.0`, vein steps distinguish between a vein's **outer shell** and **enclosed interior pockets**:

- **Outer shell:** Stint computes the exterior boundary by flood-filling non-member blocks inside the vein's bounding box expanded by one block. Any air pocket completely sealed inside the vein is excluded.
- **No unreachable targets:** Nothing flashes, spawns a spike spot, lays a web segment, or draws wireframe edges inside enclosed pockets.
- **Buried outer-shell faces:** Faces on the outer shell that are still covered by surrounding rock are valid layout surfaces for spikes and webs, encouraging players to dig around a vein to expose and score more of it. Heddle's picker skips faces occluded by solid blocks until uncovered.
- **Wireframe reveal outline:** Target files support `reveal` in wireframe mode (via Heddle `FaceOutline`). Only currently exposed faces of the outer shell are outlined, seen through blocks (`outline_through`), dynamically expanding as rock is dug away until the entire outer shell is framed. By default (`flat_joins: false`), lines render only where the vein's surface turns; setting `flat_joins: true` draws every open face edge as a block grid.

## Standard Tiered Vein Flow

Packs can define distinct sequences per ore or tier. The established two-tier reference structure uses:

- **Tier 1 (simple vein):** Mark (right-click) → one short step of the pack's choice → harvest yield. With the mark alone, that click harvests the vein.
- **Tier 2 (chiselled & hammered vein, Stint `0.8.0`–`0.13.0`):**
  1. **Mark:** Right-click any vein block to claim the blob, draw persistent target numbers (such as Richness), and display the wireframe outline.
  2. **Face recall (`stint:recall`, deprecated since 0.14.0 and best left out):** Flashes a sequence of exposed outer-shell faces, looping with a configurable pause (`loop`, `loop_gap_ticks >= 2`) until the player answers the first face. Supports spectrum colours (`spectrum`), exponential fade-in (`fade_in`), see-through flash outlines (`outline`, `outline_through`), rising-pitch server audio (`answer_sound`, `step`), and right-answer highlights (`highlight`). Never fails a stint; partial or zero accuracy still advances.
  3. **Spike placement (`stint:set_props`):** Places spike props on outer-shell faces using `layout: "sphere"` (ideal spots distributed over the whole outer shell, buried faces included). Supports `draw: "each"` (consuming one spike item per placement), `min_count` (e.g., at least 3 spikes), `placement: "lenient"` (imperfect placements are accepted and scored by distance within `accuracy_radius`), and optional `take_back`.
  4. **Web chiselling (`stint:chisel`, `0.11.0`–`0.13.0`):** Wraps a connecting web (`stint:web`) across the outer shell between spikes. Each click cuts `reach` blocks of line, half to each side:
     - Each cut darkens the underlying rock (`look.cut_colour`, `Blend.DARKEN` at twice line width) and takes the pale guide line away there, so no two see-through strips lie over each other (`0.12.1`): the game sorts them by distance, and they changed places as the viewer moved. An offset would not help.
     - With `spread` and `look.cut_grain` enabled (`0.13.0`), each click's cut spreads outward chunk by chunk with rock-chip effects and sound, leaving uneven darkening; the cut still counts immediately at the click, and the step resolves when the final spread finishes or when the player strikes the first hammer blow (`StepType.finished`).
     - Score is the fraction of the web cut. (Packs may alternatively use `stint:trace` with `stint:web` for continuous held-use tracing across up to 512 faces via `PickShape.Faces`.)
  5. **Manual hammering (`stint:hammer`, `0.8.0`):** Each placed spike is driven flush into the vein by hand in animated blows (for example, 3 strikes per spike). Configuring `ended_by` on the prior step lets players start hammering early, closing the prior step with its current score after one warning.
  6. **Lit-web progressive `finish` (`0.11.0`):** On the final hammer blow a light runs along the web and stays; then the vein's blocks go one by one, in the order the light reached them, each paying its yield. If the server stops or a chunk unloads midway, the blocks left stay whole and nothing is lost or paid twice ([but for a crash](architecture.md#props-yields--hand-offs)).

- **By ear (Stint `0.15.0`):** the same vein with its ideal places hidden. The player taps the rock and goes by its sound to set the spikes, then drives them evenly by their ring ([data-formats-veins-ear.md](data-formats-veins-ear.md)).
- **One flaw, one blow (`stint:sound`, `0.18.0`):** a vein with no spikes, whose single flaw is found by tapping and struck once.

Two older step types, `stint:beat` (timed-input streaks) and `stint:drive` (automatic staggered choreography), remain supported for alternate ore designs. `stint:recall` is [deprecated](data-formats-veins-core.md).

## Higher-Tier Sequence Clocks

A sequence may declare a `clock` spanning several steps (for example, from spikes through chiselling). In this pack a clock is for the tiers above 2, once they are written; tier 2 has none (the author):

- The holder sees remaining time on the HUD.
- Running out of time **never destroys or locks the vein** (preserving the builder's floor on ore). Instead, expiration sets to zero the scores of the steps named in `zero` (such as `spikes` and `trace`), and so the Cut worked out from them, and leaves the vein ready to hammer and harvest at base count.

## Scores, Qualia & Harvest Rules

- **Richness (target number):** Drawn once when the vein is first marked and stored in the record's `numbers` map. Persists across `/stint reset` so a vein cannot be rerolled.
- **Cut & step scores:** Each step resolves to a score in `[0, 1]`. Yield rules combine named step scores as a weighted mean and pass them into Heddle outcomes (for example, Qualia setters for Cut and memory bonuses).
- **Enchantment-proof harvesting:** Vein blocks break through Heddle's no-tool break path (`H3`), running the block's loot table with no tool so Fortune, Silk Touch, and durability never alter vein drops. Overflow drops into the world.

## Vein Block Protection

Because vein stints rely on targets surviving until harvested through Stint, packs implementing vein blocks should apply all of the following layers:

- **Block properties:** Destroy speed `-1` (unbreakable in survival), full solid collision shape, and bedrock-level blast resistance. This blocks survival hand-mining, pistons, contraptions, drills/saws/deployers, falling blocks, ordinary explosions, and standard mob griefing.
- **Creative handling:** Creative players may break vein blocks directly; survival mining is blocked.
- **Required immunities via tags:** Add vein blocks to `#minecraft:wither_immune`, `#minecraft:dragon_immune`, and any mod-specific breaker exclusion tags (such as `#create:non_breakable`). Avoid tagging vein blocks as generic `#c:ores` or `#c:stones` if world-manipulating mods target those tags.
- **Runtime guard:** Heddle's event guards (`H2`) block break events and explosion detonation lists targeting protected stint members. If a vein block is deleted externally (commands or world editors), Stint's still-there check on touch or chunk load cleanly retires the record with reason `TARGET_GONE`.
