---
title: Effluvia (Planned Phase 3a Gas Mod)
summary: Planned Java port of Faetouched's gas engine behind Heddle Medium, adding gas Qualia, chunk-hold ticking and cloth bleaching.
kind: proposal
status: draft
updated: 2026-12-30
covers:
  - reference/research/2026-11-27-gas-mod-plans/compared.md
depends_on:
  - knowledge/gameplay/gases/index.md
  - knowledge/decisions/0013-factories-use-mbd2.md
relates_to:
  - knowledge/gameplay/suite-roadmap/hand-and-hearth.md
  - knowledge/gameplay/textiles.md
  - knowledge/technical/mods/content-and-qol/agricraft.md
---

# Effluvia (Planned Phase 3a Gas Mod)

**Mod ID:** `effluvia` (in `suite/effluvia/`). It is in the game and runs the pack's [gases](../gases/index.md); what it does now is in [its docs](../../../suite/effluvia/docs/index.md).

## Mandate & Sequencing (Phase 3a)

Although an earlier gas-mod proposal ([archived gas-mod.md](../../archive/proposals/gas-mod.md)) was parked on 2026-11-27 for AgriCraft crops alone, the author reopened and scheduled **Effluvia** on 2026-11-30 "to get around the limitations that come with KubeJS. This lets us more reasonably link it to all of our proposed systems":

- **Scheduled before the gas parts of `Hand and Hearth` (Phase 3a):** Author call (2026-11-30): *"Effluvia port prior to Hand and Hearth. Rip the bandaid off."* Building Effluvia first ensures `Hand and Hearth` and the Tailor chain target the real Java gas engine rather than porting twice. Narrowed by the author on 2026-12-22: the parts of `Hand and Hearth` that use no gas may be built beside it.
- **Seamless handoff:** Effluvia runs the 18 gases and 40 rules ([Gases](../gases/index.md)) in place of the KubeJS engine, and answers Heddle's `Medium` contract as `effluvia:gas`.

## Core Scope & New Capabilities Beyond KubeJS

1. **Full parity port of live KubeJS gases:** The `17` gases of the script engine, `40` reaction rules (`R1`–`R40`), density swaps, drift/plumes, pressure BFS, settling condensates, sculk vibrations, Beaked Mask, Safety Lamp, rime intakes, and gas sensors — plus the **18th, `thistledown`** (rising, density `-600`), of [Textiles](../textiles.md#thistledown-built).
2. **Eliminates KubeJS runtime limits:** KubeJS plugin, no Rhino overload ambiguities, [Jade and EMI pages](../../../suite/effluvia/docs/viewers.md) made from the data, and JUnit + GameTest suites replacing the 542-mutant stub harness.
3. **Per-cell Gas Qualia (author call, 2026-11-30):** Gases carry [Qualia](../../technical/suite-bridges/suite-qualia.md) in a saved sparse chunk table (never lost in flight), propagated through every cell move, swap, and reaction using each quale's required **combine rule** (amount-weighted average when meeting gases merge; collector blending on intake into fluid tanks). What is built is on [Effluvia's own page](../../../suite/effluvia/docs/values.md).
4. **Bounded chunk-hold ticking (via Heddle), only where work needs it:** a process that must go on in live gas with nobody near may ask for a [chunk hold](../../../suite/heddle/docs/chunk-holds.md), up to the server's cap. No station of [Hand and Hearth](hand-and-hearth.md) does: flax that rets stands still until somebody comes back.
5. **Textile cloth grass bleaching (settled 2026-12-20):** Dedicated hook for **glimmermist + sky/day** bleaching placed cloth hosts while **preserving Qualia** (separate from `R24` glimmermist+chlorine which skips block entities; see [Textiles](../textiles.md)).
6. **Create half split cleanly:** Create-coupled pieces (encased fans, nozzles, open pipe ends, kinetic Gas Vent) belong in the planned [Create Compatibility Mod](deferred-and-compat.md), keeping `effluvia` free of hard Create bytecode dependencies.

## Three-Plan Architectural Consensus (`2026-11-27-gas-mod-plans/`)

Three independent architectural drafts (`plan-fable.md`, `plan-opus.md`, `plan-gemini.md`, summarized in `compared.md`) agreed on Effluvia's core design:

- **Open gas stays real layered cloud blocks** (`faetouched:` IDs via Effluvia-supplied classes) so native meshing, glimmermist light, explosions, `entityInside`, and third-party visibility work out of the box.
- **Unified cell accessor** hides storage behind one API so every movement/reaction rule is written once (and seamlessly accommodates sparse chunk attachments if host-block gaslogging is added).
- **Divergences to settle in Phase 3a contract:** native Create kinetic Gas Vent vs MBD2 `gas_vent`, and running parallel KubeJS comparison tests during the port.

## AgriCraft Crops & Gaslogging Disposition

- **AgriCraft route (chosen, nothing of it built):** Liquid crops use AgriCraft `4.0.31`'s native `fluidloggable_fluids` with settled condensate fluids (`quicksilver`, `moonwater`, `sulfuric_acid`, `vermilion`; `816` blockstates per listed fluid — never list raw gases, which lack fluid blocks and risk flowing as air). Gas-fed crops sense gases from **beneath the soil** as an unseen effect, with optional future `AgriGrowthConditionRegistry` integration if an [AgriCraft Compatibility Mod](deferred-and-compat.md) is built.
- **General block-in-block logging mod (Option B):** **Parked** (the author, 2026-11-27: not worth a new mod of that scope). It is kept in case that changes; upkeep against Lithium, Sodium and C2ME is the planners' reason against it.
- **Host-block gaslogging inside Effluvia:** left out of the port. The cell interface keeps the door open (default taken 2026-12-22; the author can reopen it).

## Open Phase 3a Questions

The port takes these defaults; the author can change any of them.

1. **First gas quale:** none yet. Gas Qualia is tested with a throwaway quale until the author names a real one. Meeting gases average by amount, and `min_share` applies once per merge.
2. **Noticing block changes near gas:** events and checks on reading, no mixin.
3. **Gas Vent:** the MBD2 `gas_vent` stays; a native Create kinetic vent waits for the Create compatibility mod.
4. **AgriCraft details** wait until crops are written: the condensate list in `fluidloggable_fluids`, whether gas under the soil is used up by growth, and whether gas acts through `block_conditions` or a script rule.

## Sources

- Merged from archived [gas-mod.md](../../archive/proposals/gas-mod.md) and [systems-suite-gameplan.md](../../archive/proposals/systems-suite-gameplan.md) (`reference/research/2026-11-27-gas-mod-plans/compared.md`; updated 2026-12-20 per author rulings on host-block gaslogging and cloth grass bleaching).
