---
title: Factories
summary: Factorio-scale schematic multiblock frames with tiered fillers and real core machines, MBD2 architecture, ADR 0013 Hand and Hearth boundary, and open questions.
kind: spec
status: draft
updated: 2026-12-24
covers:
  - mbd2/README.md
  - mbd2/machines/*.json
  - tools/mbd2-gen.js
depends_on:
  - knowledge/decisions/0013-factories-use-mbd2.md
relates_to:
  - knowledge/vision/pack-vision.md
  - knowledge/gameplay/suite-roadmap/hand-and-hearth.md
  - knowledge/technical/mbd2/mbd2-machine-design.md
  - knowledge/technical/mbd2/mbd2-file-format.md
---

# Factories

## Goal

Make bases feel like sprawling, growing Factorio-style plants without the tick cost of hundreds of active machines: a factory looks like a large industrial structure, while only a few core and port blocks do real processing ([Vision Pillar 2](../vision/pack-vision.md#design-pillars)).

## Factory Module Design (Author Spec)

Settled by the author (2026-10-22 & 2026-10-23):

1. **Skeleton from a schematic:** Each factory is a premade frame placed from a Create schematic. Schematics never include filler blocks.
2. **Tiered filler blocks:** The frame defines slots the player fills with valid blocks from that factory's filler category. Higher filler tiers improve factory performance, not just aesthetics.
3. **Real core machine & visible logistics:** One real core machine sits at the heart (e.g., a millstone in a milling factory), surrounded by frame blocks that only form when paired with valid fillers. Where possible, the core machine really runs and real logistics blocks (hoppers, chutes) form part of the structure so material flow is visible.
4. **Ports & factory-only intermediates:** Real input/output ports convert inputs into a factory-only intermediate item, feed it to the core machine, collect the result, and output the product.
5. **No bypass:** Because the intermediate item exists only inside the factory loop, factory recipes cannot be bypassed outside the structure.
6. **Non-linear growth:** More modules, larger frames, and higher-tier fillers interleave so players make real scaling tradeoffs rather than climbing one linear upgrade tree.
7. **Clear build previews:** Players must be able to inspect finished structures including filler slots (author ideal: Ponder scene or in-world preview per factory).
8. **Blueprint distribution:** Players craft or receive schematics; a Factorio-style blueprint library (or Patchouli index) is desirable.

### Design Rules

- Every factory recipe must beat its standalone-machine equivalent on **ratio** or **merge several steps into one** — speed alone is never enough justification.
- Standalone machines teach the early game with intuitive recipes; factories take over as scale matters.
- Frames, fillers and modules also raise the best grade a machine can make of a process that players do by hand ([Machines and Handwork](professions/reusable-patterns.md#machines-and-handwork-settled)).
- Each factory gets its own distinct casing look (author-owned art).

## MBD2 vs. `Hand and Hearth` Capability Boundary (`ADR 0013`)

Per [ADR 0013](../decisions/0013-factories-use-mbd2.md) (amended 2026-11-30 & 2026-12-19):

- **Use [Multiblocked2](../technical/mods/core-and-tooling/mbd2.md) (`21.1.3` + LDLib2 `2.2.52` + Photon `2.2.14`)** for any machine that is **recipe-shaped and only needs to run while chunk-loaded** — including both large factory modules and smaller animated kinetic machines (such as textile scutchers, hacklers, fulling mills, and Jacquard looms).
- **Use planned [Hand and Hearth](suite-roadmap/hand-and-hearth.md)** for interactive or world-process blocks needing **multiple clickable parts, player-read physical states, or progression while unloaded**.

## Implementation Architecture (`Multiblocked2` + `Create`)

> **Build status:** `mbd2/machines/` holds one live single-block machine (`gas_vent.json`), three single-block test machines and one test multiblock (`multiblock_test.json`), all four off in normal play. **No multiblock factory module has been built yet** (`B-004` vertical slice unbuilt); `tools/mbd2-gen.js` writes `.cm`, `.sm` and `.mb` files and GeckoLib renderers ([how to draw a structure](../../mbd2/README.md)).

- **Text-generated specs:** Machine definitions live as JSON specs in git compiled to MBD2 plain-NBT files by `tools/mbd2-gen.js`, never hand-edited in the in-game GUI ([MBD2 file format](../technical/mbd2/mbd2-file-format.md), [MBD2 kinetic machines](../technical/mbd2/mbd2-kinetic.md)).
- **Fillers & tier modifiers:** Filler slots match tags (any block state counts). Tier thresholds use block-count recipe modifiers with explicit block lists generated ahead of time from tag dumps (since MBD2 loads before tags). Fixed thresholds (e.g., *"8 tier-2 fillers: +20% speed"*) need no runtime script; continuous per-slot bonuses need a KubeJS recipe-modify script.
- **Core machines, layers & power:** Real logistics blocks and the core machine match by block alone (so running millstones and full hoppers stay formed). Bigger frames use repeatable layers; throughput scales via `max_parallel`; power runs natively on Create stress and RPM.
- **Block requirements & world effects:** Unlike retired MMR, MBD2 has no built-in structure block edits, XP outputs, or command/loot outputs — a shared data-driven KubeJS recipe-event script handles them ([MBD2 machines](../technical/mbd2/mbd2-machine-design.md)).
- **Data-component & Qualia outputs (verified):** Default MBD2 recipe builders strip item components unless copied, but **KubeJS MBD2 hooks and live [Qualia](../technical/suite-bridges/suite-qualia.md) (`0.9.1`) MBD2 carry rules reliably write components onto both item and fluid outputs** (verified in `b2_machine_stamps_output.js` and `h4_machine.json`).
- **Additive frame + filler looks:** While formed, filler slots swap to proxies rendering each filler's formed model synchronized to controller state (GeckoLib animations + Photon VFX supported), so required models add (`frames + fillers × roles`) instead of multiplying. Cross-filler connected textures are not possible this way.
- **Create schematics & previews:** Create `6.0.10` loads server schematics from `schematics/uploaded/` and client files from `schematics/`. Previews can use MBD2's LDLib2 in-world preview + EMI plugin, Patchouli multiblock ghosts (`StringStateMatcher$TagMatcher`), or PonderJS `structureName` scenes.

## Open Questions

1. Which specific processes receive factory modules, at which progression stage, and do standalone recipes remain afterward?
2. Does the port → core machine → port auto-IO loop work cleanly in MBD2, and which sides of target Create machines accept/push items? The millstone is read (Create 6.0.10): every side is the same, it takes only what it can mill and gives only its output. Chutes have an item handler, funnels have none. The other machines are unread.
3. Is multiblock structure recheck cost acceptable when busy hoppers/chutes update inside formed factories? (Measure on vertical slice `B-004`.)
4. Does a pack-handed `create:schematic` item work cleanly in Create `6.0.10` (owner path, upload limits, `schematic_bounds`)?
5. Do filler tags display clearly in MBD2's in-world preview, and which preview method (MBD2, Patchouli, Ponder, marker schematic) best teaches filler slots?
6. Per factory, does casing variation use repeatable layers alone or controller-state rules?
7. Blueprint library solution for 1.21.1 NeoForge (Patchouli index vs future mod).

## Sources

- Refactored from archived [factories.md](../archive/wave3-v1-systems/factories.md) (Create `6.0.10`, Patchouli `93`, PonderJS `2.4.0` jar audits; reconciled with `ADR 0013` and `Qualia 0.9.1` B2/H4 verification).
