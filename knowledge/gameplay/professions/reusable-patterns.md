---
title: Reusable Profession Structural Patterns
summary: How machines take over handwork (settled), and patterns from the 2026-11-21 design: shared cores and forks, signature processes, modulators, rewards, checks.
kind: reference
status: draft
updated: 2026-12-24
covers:
  - prototypes/professions/palette.js
  - prototypes/professions/v2/check2.js
depends_on:
  - knowledge/gameplay/professions/index.md
relates_to:
  - knowledge/gameplay/processing/index.md
  - knowledge/gameplay/factories.md
  - knowledge/gameplay/progression/contracts-and-choices.md
---

# Reusable Profession Structural Patterns

Evergreen design patterns distilled from the set-aside 2026-11-21 professions design ([archived profession-principles.md](../../archive/professions/profession-principles.md)), stripped of pre-Suite/pre-revamp assumptions (retired MMR, disabled Modest Magic & Critters and Companions, 9-profession forestry coupling, and superseded gas notes). Cite these patterns selectively when designing incremental quests; a pattern applies only once the author has picked it for a questline. The one exception is the next section, which is settled and holds for every craft.

## Machines and Handwork (Settled)

The author, 2026-12-24: *"We will pick how a machine affects replacing a handwork as necessary. I reckon at first, machines can't produce the best grades, leaving the niche for handwork necessary, but as you obtain new upgrades like frames and fillers and modules, eventually a machine should be able to fully replace all handwork processes that are intended for the player to be allowed to automate."*

1. **Chosen for each process.** The author picks whether a machine may take a process over, and how. Some processes may stay handwork for good.
2. **A grade limit at first.** A machine's first form can't make the best grades, so handwork keeps its place.
3. **Upgrades lift the limit.** They are better parts that are built onto the machine, so that one sees in the world what it can do (the author, 2027-01-01). Brass in all four corners of a textile machine is the first. In factories, frames, fillers and modules do it ([Factories](../factories.md#factory-module-design-author-spec)).
4. **Up to full replacement.** With its last upgrades, a machine makes every grade of a process that may be automated.

**The first pick** (the author, 2026-12-24): the first machines make [only stock](grades-by-craft.md#machines), and everything finished stays handmade.

**In a craft's design,** say which of its processes may be automated, the grade limit of the first machine, and which upgrades lift it. Until the author has picked, write "not picked yet" and take neither answer for granted. A [golem](golems.md) that repeats a player's own recording is not such a machine: its work has the recorded quality.

## Core Design Principles

- **What each profession covers** (the set-aside design; the author fixed the roles, the wording is Claude's): Metallurgist: smelting, refining, alloying, heat. Smith: shaping metal into parts and tools. Artificer: parts and materials into machines and structures. Cultivator: plants and fungi. Alchemist: mixing, distilling, dissolving. Enchanter: making and changing things by magic. Prospector: finding and harvesting raw ores. Tailor: textiles and leather. Mason: stone, glass and other building materials.
- **Domain separation with process-level interlacing:** Each profession owns a distinct craft discipline (`Metallurgist`, `Smith`, `Artificer`, `Cultivator`, `Carpenter`, `Alchemist`, `Enchanter`, `Prospector`, `Tailor`, `Mason`), while professions interlock through shared inputs, byproducts, and cross-craft chains.
- **Recombinatorial material reuse:** Avoid single-use throwaway intermediates. Aim for every introduced material to serve at least **2** distinct uses across chains, and cap single-chain-only intermediates strictly (the 2026-11-21 validator capped chain-local intermediates at `12` per pair file and `10` per trio file).
- **Prior-tier cross-profession availability:** A Tier-*n* questline may freely consume raw materials, earlier Merchant imports, its own Tier-*n* shared core, and any profession's products from tiers `< n`. It must **never** require another profession's same-tier core or a rival fork's exclusive machines. **A chain shared by two or three professions** may use the cores and products of all of them up to its own tier, and materials that only this chain makes, since those lock its reward.
- **Generic installed machines stay shared:** Base mechanical backbone machines (Create millstone, mixer, crushing wheels, saw, fans, deployer, spout; Diesel Generators fermenting & distillation tower) remain open across professions; a tier core reserves only the new pack block, named heat, or factory module it introduces.

## Shared Cores, Contrasting Forks & Convergence

If a future questline uses branching tiers:

1. **Shared core first:** Every tier opens with one shared machine/process that every player builds regardless of choice, establishing the tier's baseline capability.
2. **Contrasting A/B forks producing equivalent outputs:** Where a choice splits a tier (via `M1–M7` in [Contracts & Exclusive Choices](../progression/contracts-and-choices.md)), both branches yield the **same downstream products** through **contrasting complications** (e.g., heat vs cold, mechanical vs biological, fast-and-wasteful vs slow-and-clean, day vs night, salvage vs cultivation). Downstream milestones and cross-craft chains therefore stay valid regardless of path.
3. **Optional cross-craft chains:** Cross-profession pair and trio chains remain **optional side content** — never hard-required by main progression milestones, gated solely by being the unique recipe route to their reward.

4. **A shared milestone closes each tier:** one object built from one part of every profession, by either path. It is the only place where every craft is required, and where the professions depend on each other.

### Four-Class Cross-Craft Reward Taxonomy

Every cross-craft chain culminates in its final step producing one of four reward types aligned with Vision Pillar 2 (Factorio scale):

| Reward Type | Function | Gating |
|---|---|---|
| **Filler** | Higher-tier filler block for a [Factory](../factories.md) category | Chain's last step is its only recipe |
| **Frame** | New factory module schematic | Chain's last step produces the schematic |
| **Gear** | Thematic specialty tool or protective equipment (e.g., Beaked Mask, Safety Lamp) | Chain's last step crafts or unlocks it |
| **Modulator** | Upgrades or reshapes an existing signature process (below) | Chain's last step produces the modulator item, tool, vessel, or material |

## Signature Processes & Modulators

The author's principle (2026-11-18, not picked again since): *"Start by making `x` with `y`. Later, unlock `z`. Adding `z` makes `x` produce `y` differently, with new complications to solve."*

- Each profession anchors on **1–3 signature processes** founded early and kept relevant all game (for example, Metallurgy's Bloomery evolving into a cementation vessel for blister steel and a single-run tatara for graded steel).
- Rather than obsoleting early machines with flat tier-2 replacements, later tiers and cross-craft chains attach **modulators** to those standing processes.
- Every modulator specifies three elements:
  1. **Kind (7 types):** `material`, `structure`, `module`, `process`, `place`, `condition`, or `tool`.
  2. **Mechanical change:** New output, better yield ratio, higher [Qualia](../../technical/suite-bridges/suite-qualia.md) band, or altered product form.
  3. **New complication:** A gas byproduct to vent/scrub, a consumed vessel, a strict timing window, an environmental condition, or a secondary reagent supply.

## Automated Graph & Chain Invariants (`prototypes/professions/`)

Read-only validation rules proven useful in `prototypes/professions/v2/check2.js` and `palette.js` (their `--write` doc generators are retired; JSON data remains readable by the visualizer):

- Every non-final item/fluid produced inside a multi-step chain must be consumed by a later step (gases are exempt because a step may emit a gas cloud or pipe fluid directly into world/storage).
- The final step of a chain must consume at least one intermediate produced earlier in that chain (preventing disconnected "bonus step" recipes — caught 58 faults in the 2026-11-19 pair audit).
- Crafting tables and mechanical crafters never accept raw fluid inputs (route fluids through spouts, basins, sequenced assembly, or MBD2 hatches).
- Guard against self-loop material buckets (e.g., lumping gravel and flint under one coarse material tag masks no-op crushing steps); verify real item chains with `tools/recipe-graph.js` once concrete pack recipes exist.

## Reusable Design Questions (For Incremental Quests)

1. Should Tier 1 delay any A/B fork until after players learn the realm's baseline materials?
2. Should profession forks stay independent of the noble court choices in [Cast & Plotline](../story/cast-and-plotline.md), or occasionally align with them?
3. Which signature processes make the strongest first vertical slice (e.g., Metallurgy's Bloom or Silver Parting using live `B-017` metals)?
4. How early should scarce fae gases (`glimmermist`) enter craft chains, and should early sources stay deliberately slow/thin?
5. Note on Dynamic Trees: grafting does not exist in Dynamic Trees `1.7.2` (verified in jar 2026-11-18), so any future grafting mechanic requires a pack block (`Hand and Hearth` or KubeJS).

## Sources

- Distilled from archived [profession-principles.md](../../archive/professions/profession-principles.md) and `prototypes/professions/{palette.js,v2/check2.js}`.
