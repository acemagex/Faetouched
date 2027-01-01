---
title: Haft and Helm (Phase 5 Equipment Mod)
summary: "Equipment that wears by part (haftandhelm). Built: tools, armour, wear, symptoms, mending bench, assembly from nested pieces, cloth linings and dyes."
kind: proposal
status: draft
updated: 2027-01-01
depends_on:
  - knowledge/gameplay/suite-roadmap/index.md
relates_to:
  - knowledge/gameplay/professions/craft-designs.md
  - knowledge/gameplay/enchanting-and-mining.md
  - knowledge/gameplay/magic.md
  - knowledge/gameplay/textiles.md
---

# Haft and Helm (Phase 5 Equipment Mod)

**Mod ID:** `haftandhelm`, in [`suite/haftandhelm/`](../../../suite/haftandhelm/docs/index.md). It holds the item class, wear by part, its symptoms, mending by hand and at a bench, [tools put together from pieces](../../../suite/haftandhelm/docs/making.md), and [armour](../../../suite/haftandhelm/docs/armour.md) of the same kind; **only three test tools and two test garments use it** ([in the pack](../../technical/suite-bridges/suite-haftandhelm.md)).

## Goal & Scope

Replaces shallow vanilla anvil repair and stat-inflation gear with **assembled, physically wearing equipment** that feels as novel as early Tinkers' Construct without a part-builder/stat-matrix GUI ([Pack Craft Designs](../professions/craft-designs.md)). Vanilla tools remain available as crude 1-click tools, and decorative items stay exempt.

## Core Mechanics

1. **Nested real item stacks (read through Heddle):** An assembled tool or armor piece stores its constituent real item stacks (working metal head + wooden haft or Tailor cloth lining + binding) in its own components and names them to Heddle's [stack parts](../../../suite/heddle/docs/stack-parts.md) (*"this stack contains these named stacks"*), so [Qualia](../../technical/suite-bridges/suite-qualia.md) tooltips, [Knack](../../technical/suite-bridges/suite-knack.md) and Jade can each ask for every part. None of the three asks yet ([deferred](deferred-and-compat.md)).
2. **Verb-based pack items & per-stack rules:** Pack KubeJS registers ~10 generic verb items backed by Haft and Helm's item class; which pieces make which tool is data ([making](../../../suite/haftandhelm/docs/making.md)). That the shape of the haft decides the tool is the researchers' idea of 2026-11-30, which the author has not chosen.
   - Mining speed, correct-tool checks, and tool actions answer per stack from NeoForge's tool component.
   - **Hidden durability:** Because NeoForge routes damage callbacks only to stacks carrying durability components, assembled items keep a hidden durability component that never displays a vanilla bar and **never deletes the item at zero**. [The item class](../../../suite/haftandhelm/docs/item-class.md) says how, and what each installed mod that reads durability makes of it. Create Deployers hold and wear such a tool.
   - **Better Combat (`2.4.0`):** Jar-verified to check a per-stack weapon preset component before item registry ID, so weapon movesets follow how a tool is assembled (fallback if an edge case appears: 12–15 geometry-registered items).
   - **A Create Deployer may hold these tools,** as it can today (the author, 2026-12-30: "Yes, as it is").
   - **Knack wear integration:** Knack damage flows through Heddle's `PlayerActions` (*acting on the world as a player* with the real tool stack), so wear tracks automatically without separate hand listeners.
3. **Named per-part wear states & physical symptoms:** Each part wears independently and manifests tangible symptoms (e.g., dull edge, loose head that rattles then flies off; regrinding spends metal; repairs can leave visible marks such as gold-filled cracks).
4. **Mending bench & gentle care:** Replaces `Easy Anvils` once enchanting is retired ([Enchanting & Mining](../enchanting-and-mining.md)), paired with field maintenance (rag + whetstone) and the EntityJS brownie gentle repair path.
5. **Tier-2 cross-craft data vocabularies:**
   - **Tailor cloth linings & magical woad dyes:** Fibre determines armor protection trait (wool = blunt, sea silk = dry, moon silk = magic), cloth Qualia governs damage absorbed before metal wears, and magical woad dyes confer equipment effects ([Textiles](../textiles.md)). Fibres are [piece files](../../../suite/haftandhelm/docs/making.md), quality is a rule in the cause files, dyes are [trait files](../../../suite/haftandhelm/docs/traits.md).
   - **Carpenter wood joints & Alchemy treatments:** Joinery, quench media, fluxes, and alchemical coatings modify wear, balance, and resilience strictly through data rules.
6. **Non-staff typed weapons (author call, 2026-12-14):** Assembled weapons interface with [Cantrip](../magic.md)'s weapon-hit hooks so smithing, enchanting, and engraving can impart typed elemental damage and effect triggers against Cantrip resistances and Break Meters.

7. **A smith's grades count in use:** how well a blade or a head was forged and tempered decides how long its edge lasts and how it hits or digs ([Grades by Craft](../professions/grades-by-craft.md#blade-and-head-what-is-built)), by trait files of the pack.

## Phased Rollout (Wear Slice First)

Composite item rendering is the highest-cost piece (4–6 weeks, mostly rendering/art) and must **not** gate gameplay validation:

1. **Wear slice (built, [three test tools and the bench](../../technical/suite-bridges/suite-haftandhelm.md)):** physical wear states, symptoms, and the mending bench on fixed tools first: new pack items that borrow vanilla looks, so no live tool or recipe changes. **Author play stop:** *"Is physical upkeep a pleasure or a nag?"*
2. **Phase 5 full assembly & composite drawing:** Built: the pieces' storage in the tool's own components (read through Heddle's stack parts), the in-world loop on the mending bench (pieces are laid down one by one, and the right item knocks one out again), and a made tool drawn from its pieces' own pictures. To come: tinting one picture by material (reference: installed `Create: Extended Wrenches` draws multi-part items from one data file per material).
3. **Armour that wears and is cared for:** Built: garments whose pieces and wear decide what a blow does, linings by cloth, how fine they are, and dyes ([the pack's placeholders](../../technical/suite-bridges/suite-haftandhelm.md#how-fine-a-lining-is-and-its-dye), with what stands in for each armour enchantment). To come: the author's play test, the real cloths and dyes with [Textiles](../textiles.md), and garments for the legs and feet. The switch-off of enchanting waits for this step.
4. **Armour drawn on the body, part by part:** chosen by the author on 2026-12-30 ("Down to each part"), in place of "last or never". [How it is drawn and what it costs](../professions/armour-making-worked-out.md#each-part-shows-when-worn). After it, putting together, taking apart and mending armour move from the mending bench to a [fitting form](../professions/armour-making.md).

## Settled by the Author (2026-12-24)

- **A blow wears every garment that is worn,** as in the game, not only the one it lands on.
- **A tool's name and enchantments stay with the first piece of its build** when it comes apart, and are the next tool's with that piece.
- **A garment is taken apart at a bench only,** not by hand in the field.
- **An anvil may use up a second tool, pieces and all,** until anvils go with enchanting.

## Pending Spikes & Open Questions

- **Open craft calls:** plain item renaming's new home once anvil screens retire.

## Sources

- Extracted from archived [systems-suite.md](../../archive/proposals/systems-suite.md), [systems-suite-components.md](../../archive/proposals/systems-suite-components.md), and [systems-suite-gameplan.md](../../archive/proposals/systems-suite-gameplan.md).
