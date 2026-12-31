---
title: Deferred Suite Features, Compat Mods & Parked Work
summary: Ledger of deferred features on the built suite mods, planned Create/AgriCraft compat mods, Pollard (woodcutting), Instinct, and shelved ideas.
kind: proposal
status: draft
updated: 2026-12-31
depends_on:
  - knowledge/gameplay/suite-roadmap/index.md
relates_to:
  - knowledge/gameplay/magic.md
  - knowledge/gameplay/enchanting-and-mining.md
  - knowledge/gameplay/professions/craft-designs.md
  - knowledge/world/creatures/custom-mob-engineering.md
---

# Deferred Suite Features, Compat Mods & Parked Work

Consolidated tracking ledger for remaining work across the already-built suite mods, planned third-party compatibility mods, specialized Stint system mods, mob AI, and explicitly retired Phase 2 concepts.

## 1. Deferred Features on Already-Built Suite Mods

Each item below is intentionally deferred until its first real consumer arrives:

| Mod | Deferred Features & Triggering Consumer |
|---|---|
| **Heddle (`0.36.0`)** | Station hold & station-stint contract (Phase 4); rooms & spatial fields (Phase 4 Iron Shadow / seasoning sheds); Better Combat stand-down switch (first knack on a Better Combat weapon); `H-C7` block placement as player; combat notice (second combat-event mod); rule-watch client sync; chunked `SyncChannel` > 1 MB. |
| **Qualia (`0.11.3`)** | Placed blocks as carriers: no user yet, since stations and machines keep whole stacks, and a block of ours with a block entity keeps an item's qualities by the game's own means (the loot function `minecraft:copy_components` gives them back); Create filter/gauge & Tailor carry hooks (Create compat mod); GeckoLib entity tint/overlay (in a compatibility mod, not in Qualia: the author's call); Curios effect slots; item tinting ([how both would be done](../../../suite/qualia/docs/architecture.md#open--deferred-items)); JEI plugin; time-varying item qualia (Phase 3b/4). |
| **Knack (`0.4.4`)** | Survival knack acquisition loop (Enchanter script/outcomes); Enchantment Ledger & vanilla enchanting retirement ([Enchanting & Mining](../enchanting-and-mining.md)); worn/nested-part knack resolution ([Haft and Helm](haft-and-helm.md)), proposed order: the player's own knacks, the held stack's, worn equipment's, then those of nested parts, while a tool-use trigger looks at the held tool first; balance/feel pass on `Momentum` & `Surge`. *(Retired: `Tempo` archived in `suite/archive/tempo/`; `Sequenced` & `Astral` mining deprecated 2026-12-20.)* |
| **Stint** | Entity-mounted carving (felled logs); dedicated tracing station block & `TraceView` 6-side zoomed camera layer; station target kind (Phase 4); remaining third-party vein block-remover audits. |
| **Cantrip** | Segments 5–7 ([Magic](../magic.md)): real pack Kinds/immunities, the spells' own effects and sounds (the keys are built: `look`), gem veins, once-per-player dungeons, Stint stave carving/tracing, final pack roster (`tools/suite.js staves`), non-staff typed weapon triggers, late-game solo towers. |
| **Lode (`0.2.3`)** | Remaining pack metal veins beyond tin, Cantrip gem veins, cave-biome host-rock ores (Alex's Caves Abyssal Chasm etc.), and final dowsing rod art. |
| **Trellis (`0.6.0`)** | Segments 10–12 (`suite/trellis/docs/architecture.md`): switching modes by sneaking and scrolling, author art, final pack species/crossbreeds/loot, 4-plot author play stop. |
| **Tendon (`0.3.2`)** | Stage 2, pushing off: an arm meets a wall or trunk in passing, on each client alone. Stage 3, reaching and holding: the server says what is reached for, so everyone sees the same. Both wait for the author's word. More of the pack's own creatures beside the Leshy. |

## 2. Planned Compatibility & System Mods (Unbuilt)

Per settled compatibility policy: KubeJS, EMI, Jade, Curios, Photon, GeckoLib, and FTB Teams stay optional hooks inside each suite mod; **separate compatibility mods** exist only where version-pinned mixins or hard hooks touch a large external mod.

**Two exceptions, by the author's choice (2026-12-25). The first: the spell system requires Photon.** "The spell system, breaking initial intention, should use photon as a required dependency." So Cantrip gives up standing without it, on clients and servers alike, from its 0.17.0 ([the design](../../technical/photon-effects.md)). For Heddle, and so for every mod that isn't about spells, Photon stays optional. The second: the planned editor for spell effects is a mod of its own that extends Photon's, so it requires Photon and LDLib2, and has GPL-3.0 as its licence where the suite has MIT.

The compatibility mods:

- **Cotter (`cotter`, Create `6.0.10`, [design](cotter.md)):** Built, and in the game: gas from open pipe ends (`0.1.0`), and grades carried through Create's machines (`0.2.0`), in place of the rejected 3×3 generated recipe variants. Planned: (1) the rest of Effluvia's Create half (fans, nozzles); later (2) an *"at least X"* Qualia attribute for Create's filter and Factory Gauge, and (3) blending where fluids of differing grades meet in tanks and pipes. The kinetic gas vent stays a Multiblocked2 machine.
- **Pollard (`pollard`, [#52](https://github.com/acemagex/Faetouched/issues/52)):** One mod for woodcutting, in place of the two planned before. It requires Heddle, Stint and Dynamic Trees, and brings the tree as a target, its lean, the 4-way branch rule, the felling steps and the log a felled tree leaves, limbed, cut into lengths and carried or dragged away ([Felling by the Lean](../professions/felling-by-the-lean.md)). Later: the Carpenter's reading of timber (`bole`, `crook`, `fork`, `burl`).
- **AgriCraft Compatibility Mod (Conditional):** Whether AgriCraft stays beside Trellis is decided when farming is designed (the author, 2026-12-30). Built only if it stays and needs native `AgriGrowthConditionRegistry` / Qualia / Effluvia bridges.
- **Exception-Only Pack Java Jar (Reserve Only):** Unpublished pack-only jar created *only* if single-profession Java fits no reusable mechanism mod; registers strictly into suite registries.

## 3. Independent Proposals

- **Instinct (In build — [#45](https://github.com/acemagex/Faetouched/issues/45)):** State-tree mob behaviour and terrain way-finding (slopes, 2–3 block ledges, leaps, boss areas, gore and grab) for EntityJS creatures, separate from client-only visual IK in [Tendon](../../technical/suite-bridges/suite-tendon.md). `suite/instinct` drives a creature from its file in a data pack, the Leshy first ([its docs](../../../suite/instinct/docs/index.md)); the author released it on 2026-12-22, and the rest follows the build order in [the design](../../archive/proposals/state-tree.md).
- **Helve, the diegetic UI library (`helve`, [in the game](../../../suite/helve/README.md) — [design](../diegetic-ui/index.md)):** In-world captions, sockets, controls, pages, and choice fans over Heddle `Scenes`/picking, in a library mod of their own (the author, 2026-12-22); the garden, the hand-worked stations and the staff workshop use it.

## 4. Explicitly Retired / Shelved Concepts (Not Planned)

**Turned down by the author.** Don't propose them again:

- **Geis / vow enchanting & happenings history** (rejected 2026-11-30 in favor of skill-expression knacks).
- **Sequenced mining & Astral mining** (deprecated 2026-12-20); **Tempo striking** (archived in `suite/archive/tempo/`): "I'm coming to the conclusion that a rhythm system in Minecraft isn't gonna be particularly enjoyable." The same goes for a step worked to a beat.
- **Market / Stock Demand suite integration** (frozen 2026-12-10; [Economy](../economy.md)).
- **Third-party `Ore Growth` mod** (dropped 2026-12-20; custom system if needed) and **Technique #38 `Exaltation`** (dropped 2026-12-20 with disabled `Modest Magic`).

**Waiting for a first user.** Nobody turned these down:

- **Batch/lot kin tracking & Verdicts.** The market, commissions or a repair diagnosis would use them.
- **A ladder of added ingredients:** a shared system for the author's "start by making x with y, later unlock z" ([signature processes](../professions/reusable-patterns.md#signature-processes--modulators)). Worth building once such processes exist.
- **Pacing / encounter director.** [Claim raids](../../ideas.md) stay KubeJS.
- **Seemings / per-viewer illusions** (held back by the risk with Sodium and Iris shaders).

## Sources

- Extracted from archived [systems-suite-gameplan.md](../../archive/proposals/systems-suite-gameplan.md), [systems-suite-components.md](../../archive/proposals/systems-suite-components.md), [state-tree.md](../../archive/proposals/state-tree.md), `knowledge/now.md`, and `knowledge/ideas.md` (lines 63–76).
