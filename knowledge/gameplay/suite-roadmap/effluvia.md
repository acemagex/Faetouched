---
title: Effluvia (Planned Phase 3a Gas Mod)
summary: Planned Java port of Faetouched's gas engine behind Heddle Medium, adding gas Qualia, chunk-hold ticking, cloth bleaching, and open host-block gaslogging.
kind: proposal
status: draft
updated: 2026-12-22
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

**Mod ID:** `effluvia` (an empty shell in `suite/effluvia/`; **no content yet**).

## Mandate & Sequencing (Phase 3a)

Although an earlier gas-mod proposal ([archived gas-mod.md](../../archive/proposals/gas-mod.md)) was parked on 2026-11-27 for AgriCraft crops alone, the author reopened and scheduled **Effluvia** on 2026-11-30 specifically to integrate gases cleanly across the Systems Suite:

- **Scheduled before the gas parts of `Hand and Hearth` (Phase 3a):** Author call (2026-11-30): *"Effluvia port prior to Hand and Hearth. Rip the bandaid off."* Building Effluvia first ensures `Hand and Hearth` and the Tailor chain target the real Java gas engine rather than porting twice. Narrowed by the author on 2026-12-22: the parts of `Hand and Hearth` that use no gas may be built beside it.
- **Seamless handoff:** Until Phase 3a ships, the live KubeJS engine ([Gases](../gases/index.md): 17 gases, 40 rules) answers Heddle's `Medium` contract (`faetouched:gases`), then swaps cleanly to Effluvia in one switch commit.

## Core Scope & New Capabilities Beyond KubeJS

1. **Full parity port of live KubeJS gases:** All `17` gases, `40` reaction rules (`R1`–`R40`), density swaps, drift/plumes, pressure BFS, settling condensates, sculk vibrations, Beaked Mask, Safety Lamp, rime intakes, and gas sensors — plus planned **18th gas `thistledown`** (rising, density `-600`) for [Textiles](../textiles.md).
2. **Eliminates KubeJS runtime limits:** Persistent simulation queue across restarts, reloadable datapack JSON with schema validation + KubeJS plugin, no Rhino overload ambiguities, clean cloud side-face meshing without double-drawn equal faces, `/setblock` immediate wakeups, Jade/EMI pages, and JUnit + GameTest suites replacing the 542-mutant stub harness.
3. **Per-cell Gas Qualia (author call, 2026-11-30):** Gases carry [Qualia](../../technical/suite-bridges/suite-qualia.md) in a saved sparse chunk table (never lost in flight), propagated through every cell move, swap, and reaction using each quale's required **combine rule** (amount-weighted average when meeting gases merge; collector blending on intake into fluid tanks).
4. **Bounded chunk-hold ticking (via Heddle):** Gas-coupled process sites in [Hand and Hearth](hand-and-hearth.md) ask for a [chunk hold](../../../suite/heddle/docs/chunk-holds.md) while they run, so live gas goes on flowing with nobody near, up to the server's cap (`live` vs `frozen` site modes).
5. **Textile cloth grass bleaching (settled 2026-12-20):** Dedicated hook for **glimmermist + sky/day** bleaching placed cloth hosts while **preserving Qualia** (separate from `R24` glimmermist+chlorine which skips block entities; see [Textiles](../textiles.md)).
6. **Create half split cleanly:** Create-coupled pieces (encased fans, nozzles, open pipe ends, kinetic Gas Vent) belong in the planned [Create Compatibility Mod](deferred-and-compat.md), keeping `effluvia` free of hard Create bytecode dependencies.

## Three-Plan Architectural Consensus (`2026-11-27-gas-mod-plans/`)

Three independent architectural drafts (`plan-fable.md`, `plan-opus.md`, `plan-gemini.md`, summarized in `compared.md`) agreed on Effluvia's core design:

- **Open gas stays real layered cloud blocks** (`faetouched:` IDs via Effluvia-supplied classes) so native meshing, glimmermist light, explosions, `entityInside`, and third-party visibility work out of the box.
- **Unified cell accessor** hides storage behind one API so every movement/reaction rule is written once (and seamlessly accommodates sparse chunk attachments if host-block gaslogging is added).
- **M0 validation spike before full port:** Confirm cloud/host rendering under **Sodium `0.8.15` + Iris**, chunk attachments under **C2ME**, and `faetouched:` block registration from pack data/KubeJS.
- **Divergences to settle in Phase 3a contract:** Block-change detection (events + read-checks vs block-change mixin), native Create kinetic Gas Vent vs MBD2 `gas_vent`, and running parallel KubeJS comparison tests during the port.

## AgriCraft Crops & Gaslogging Disposition

- **Settled AgriCraft route (live today):** Liquid crops use AgriCraft `4.0.31`'s native `fluidloggable_fluids` with settled condensate fluids (`quicksilver`, `moonwater`, `vitriol`, `vermilion`; `816` blockstates per listed fluid — never list raw gases, which lack fluid blocks and risk flowing as air). Gas-fed crops sense gases from **beneath the soil** (`block_conditions` 2 blocks below crop sticks), with optional future `AgriGrowthConditionRegistry` integration if an [AgriCraft Compatibility Mod](deferred-and-compat.md) is built.
- **General block-in-block logging mod (Option B):** Permanently **parked** (author call, 2026-11-27 — too high maintenance against Lithium/Sodium/C2ME).
- **Host-block gaslogging inside Effluvia (OPEN — author call, 2026-12-20):** Unbuilt in live KubeJS; whether Effluvia adds sparse-chunk gaslogging inside `#pass`/`#hold` host blocks (fences, crop sticks, etc.) stays an **open Phase 3a design question**.

## Open Phase 3a Questions

1. Which planned gas and craft process first uses a readable **gas quale** (`systems-suite-gameplan.md:252`), and how do combine/`min_share` rules behave on mixed clouds?
2. Include host-block gaslogging inside Effluvia, or stay strictly open-cell clouds + permeable pass-through?
3. Native Create kinetic Gas Vent (in Create compat mod) vs keeping MBD2 `gas_vent`?
4. AgriCraft details when crops are authored: exact condensate list in `fluidloggable_fluids`, whether under-soil gas is consumed on growth, and whether gas acts via `block_conditions` or a script rule.

## Sources

- Merged from archived [gas-mod.md](../../archive/proposals/gas-mod.md) and [systems-suite-gameplan.md](../../archive/proposals/systems-suite-gameplan.md) (`reference/research/2026-11-27-gas-mod-plans/compared.md`; updated 2026-12-20 per author rulings on host-block gaslogging and cloth grass bleaching).
