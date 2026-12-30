---
title: Pack Craft Designs (Suite-Backed)
summary: Pack gameplay designs at Textiles' complexity baseline: Metallurgy & Iron Shadow, Equipment Care & Cloth Lining, Carpenter, and Alchemy Great Work.
kind: proposal
status: draft
updated: 2026-12-24
relates_to:
  - knowledge/gameplay/professions/index.md
  - knowledge/gameplay/textiles.md
  - knowledge/gameplay/suite-roadmap/hand-and-hearth.md
  - knowledge/gameplay/suite-roadmap/haft-and-helm.md
  - knowledge/gameplay/suite-roadmap/effluvia.md
---

# Pack Craft Designs (Suite-Backed)

**A menu for the author to cut from:** two researchers' recommendations of 2026-11-30. Only what names the author and a date is chosen. The metal axes, the Iron Shadow, seasoning, the scribe's cuts, the brownie and all of Alchemy are not.

Faetouched-specific gameplay designs for Metallurgy/Smithing, Equipment Care & Cloth Lining, The Carpenter, and Alchemy — extracted from the archived Systems Suite design proposals ([systems-suite.md](../../archive/proposals/systems-suite.md), [systems-suite-components.md](../../archive/proposals/systems-suite-components.md)) and recent author stint designs (`knowledge/ideas.md`, 2026-12-18). All four branches are held to the complexity baseline of [Textiles](../textiles.md) and implemented as pack data/scripts over the [Systems Suite](../suite-roadmap/index.md) rather than craft-named Java jars.

## 1. Metallurgy & Smithing

- **Metal Qualia (no artificial 2-axis cap):** Metal stock and forged parts carry variable [Qualia](../../technical/suite-bridges/suite-qualia.md) modeled on Textiles' depth:
  - **Stock axes:** `Purity` and `Origin` (with mixing collapsing to the lowest grade via Qualia combine rules).
  - **Forged-part axes:** `Temper` (visually read from oxide surface colour, with text accessibility parity), `Work` (`cast` / `wrought` / `folded`), and `Infusion`.
- **The Iron Shadow (spatial factory puzzle):** Cold-iron blocks radiate a spatial field (via planned Heddle rooms/fields in Phase 4) that **stills nearby fae processes**, splitting late-game bases into a hard cold-iron side and a soft fae side.
- **Hand stations & sensory instruments:** Grindstone and sensory probes (ring, spark, streak tests with non-colour/text accessibility parity) built on planned [Hand and Hearth](../suite-roadmap/hand-and-hearth.md).
- **Blacksmithing stint chain (author selection, 2026-12-18 — `B-238`, thread = reading heat by colour):**
  - **Chosen targets:** bloomery, anvil, quench and tempering, designed in [Smithing by Colour](smithing-by-colour.md) as a suite mod of its own. Its hands-on stations do not wait for `Hand and Hearth`.
  - **Deferred seeds (`ideas.md`):** Hammering slag out of a bloom, two-player striker role, narrow weld window, grinding an edge, wedge hafting, carved casting moulds.
- **Non-staff typed weapons (author call, 2026-12-14):** Smithing, enchanting, and engraving will grant non-staff weapons typed damage and effect triggers interfacing with [Cantrip](../magic.md)'s 8 elements, resistances, and Break Meter.

## 2. Equipment Care, Wear & Tailor Cloth Lining

Implemented on [Haft and Helm](../suite-roadmap/haft-and-helm.md) (Phase 5; built, with placeholder tools, garments, cloths and dyes):

- **In-world assembly (no Tinkers stat matrix):** Forged working metal heads assemble onto wooden hafts or Tailor cloth linings + bindings in the world; the researchers' idea is that the haft's shape decides the tool (the same head on a short, long, or curved haft makes three). Vanilla tools stay available as crude 1-click tools, and decorative blocks never require assembly.
- **Named per-part wear symptoms (no durability bar):** Each component wears independently with physical symptoms (a loose head rattles, then flies off; regrinding spends metal). Items **never delete at zero** — they come apart or cease functioning until mended, and repairs can leave visible marks (such as gold-filled cracks).
- **Tailor cloth lining in armour (marrying Tailor & Smith):**
  - Fibre determines functional trait: **wool** absorbs blunt force, **sea silk** never soaks, **moon silk** carries magic.
  - Cloth quality governs how much punishment the lining absorbs before metal plates wear.
  - **Magical woad dyes** ([Textiles](../textiles.md)) confer equipment effects via Tier-2 data rules.
- **Gentle / builder-friendly care path:** Field maintenance with a rag and whetstone, plus a **brownie** (EntityJS creature) that mends one small fault per night in exchange for cream.

## 3. The Carpenter (10th Profession)

Added by author call on 2026-11-30. The split is the researchers' recommendation, not decided: **Cultivator** owns living trees and crops; **Carpenter** owns felled timber, woodworking, and **charcoal** (making the coal-less overworld's Metallurgist rely on Carpenter from the first furnace).

- **Reading real tree geometry:** Uses [Pollard](../suite-roadmap/deferred-and-compat.md) (`BranchDestructionData` radius/connections) with a **timber scribe** to preview and harvest distinct wood cuts from felled trees (`bole`, `crook`, `fork`, `burl`).
- **Seasoning, bending & vessels:** Layered seasoning stacks on `Hand and Hearth` (requiring *"roofed and airy"* room/place checks); steam bending via [Gases](../gases/index.md) / [Effluvia](../suite-roadmap/effluvia.md); wooden casks and vats serving as vessels for other crafts; precision wood joints feeding [Haft and Helm](../suite-roadmap/haft-and-helm.md).
- **Woodcutting stint chain (author selection, 2026-12-18 — `B-237`):** Because pack trees rarely lean naturally (`1%` of `12,197` measured in `prototypes/woodcutting/README.md`), trees receive a system-drawn synthetic lean; players cut an aimed **notch** (`stint:carve`), stop the **back cut** on the tree's creak, and drive **felling wedges**. The design is [Felling by the Lean](felling-by-the-lean.md). *(Seeds held in `ideas.md`: limbing under tension, pinched-log bucking, bark peeling via `stint:trace`, riving stave blanks, Leshy answering for its trees.)*
- **Bow-making & fletching stints (author selection, 2026-12-18 — `B-240`, thread = reading bend by eye):** Roughing out, tillering and stringing, designed in [Bows by the Bend](bows-by-the-bend.md), and one unified **sheaf arrow-assembly** stint combining head, shaft, and feathers. *(Seeds held in `ideas.md`: tracing one growth ring on a riven stave, steam-bent tips, sinew/hide backing, twisted fibre bowstrings, sighting/spine-sorting shafts.)*

## 4. Alchemy (Great Work & Hub Reagents)

Held to Textiles' complexity baseline (`2026-11-30`):

- **The Great Work vessel:** A watched `Hand and Hearth` process vessel stepping through the four classical colour stages (**black → white → yellow → red**) with real failure states (fouling or bursting when neglected or mis-heated).
- **Core mechanisms:** Layered **salt pans** harvested by tool (mirroring Textiles' layer blocks), volatile **spirits and vapours** routed through [Effluvia](../suite-roadmap/effluvia.md), **sublimation columns**, **cold enfleurage on wool lanolin** (tying into Tailor wool washing), and **living cultures** that starve or blight if untended.
- **Hub role for other crafts:** Produces fixed preparations first — **quench media, mordants, alchemical inks, fluxes, and glues** — applying cross-craft effects through Tier-2 data rules (full 3-principle property recombination deferred until fixed preparations are proven).

## Open Pack Craft Choices (Unanswered Since `systems-suite.md`)

1. Does the Carpenter get its own dedicated Easy NPC, where is its border with the Cultivator, and does it take charcoal?
2. Confirm the **Iron Shadow** rule (cold iron stills nearby fae processes and cannot hold fae infusions).
3. May regrinding permanently shrink a tool over many repairs (e.g., a sword wearing down into a long knife)?
4. Does a decorated home grant mechanical comfort/hospitality buffs (drying gear, buff, guest commissions)?
5. May automated machines (Create Deployers) hold assembled `Haft and Helm` tools?
6. May a future fae calendar ever gate specific rites (never blocking ordinary craft work)?

## Sources

- Extracted from archived [systems-suite.md](../../archive/proposals/systems-suite.md), [systems-suite-components.md](../../archive/proposals/systems-suite-components.md), `knowledge/ideas.md` (lines 74–76), and `prototypes/woodcutting/README.md`.
