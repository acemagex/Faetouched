---
title: Deferred Suite Features, Compat Mods & Parked Work
summary: Ledger of deferred features on the 8 built suite mods, planned Create/Dynamic Trees/AgriCraft compat mods, Woodcutting, Instinct, and shelved ideas.
kind: proposal
status: draft
updated: 2026-12-22
depends_on:
  - knowledge/gameplay/suite-roadmap/index.md
relates_to:
  - knowledge/gameplay/magic.md
  - knowledge/gameplay/enchanting-and-mining.md
  - knowledge/gameplay/professions/craft-designs.md
  - knowledge/world/creatures/custom-mob-engineering.md
---

# Deferred Suite Features, Compat Mods & Parked Work

Consolidated tracking ledger for remaining work across the 8 already-built suite mods, planned third-party compatibility mods, specialized Stint system mods, mob AI, and explicitly retired Phase 2 concepts.

## 1. Deferred Features on Already-Built Suite Mods

Each item below is intentionally deferred until its first real consumer arrives:

| Mod | Deferred Features & Triggering Consumer |
|---|---|
| **Heddle (`0.21.0`)** | Chunk-hold ticking tickets ([Effluvia](effluvia.md)); two clocks (game vs BetterDays) & synced time curves ([Hand and Hearth](hand-and-hearth.md)); station hold & station-stint contract (Phase 4); rooms & spatial fields (Phase 4 Iron Shadow / seasoning sheds); nested stacks ([Haft and Helm](haft-and-helm.md)); Better Combat stand-down switch (first knack on a Better Combat weapon); `H-C7` block placement as player; combat notice (second combat-event mod); rule-watch client sync; chunked `SyncChannel` > 1 MB. |
| **Qualia (`0.9.2`)** | Registering `QualiaApi.lines` on Heddle `Describers`; real `MergeKind.GAS` mark & hot gas-tick optimization ([Effluvia](effluvia.md)); placed non-suite blocks as carriers (Phase 3a/3b); MBD2 recipe condition running arbitrary Heddle rules; Create filter/gauge & Tailor carry hooks (Create compat mod); GeckoLib entity tint/overlay compat; Curios effect slots; item tinting; JEI plugin; time-varying item qualia (Phase 3b/4). |
| **Knack (`0.4.1`)** | Survival knack acquisition loop (Enchanter script/outcomes); Enchantment Ledger & vanilla enchanting retirement ([Enchanting & Mining](../enchanting-and-mining.md)); worn/nested-part knack resolution ([Haft and Helm](haft-and-helm.md)); balance/feel pass on `Momentum` & `Surge`. *(Retired: `Tempo` archived in `suite/archive/tempo/`; `Sequenced` & `Astral` mining deprecated 2026-12-20.)* |
| **Stint (`0.13.1`)** | Entity-mounted carving (felled logs); dedicated tracing station block & `TraceView` 6-side zoomed camera layer; station target kind (Phase 4); `B-236` vein sounding + plug-and-feather wedges; `B-238` blacksmithing & `B-240` bow-making/fletching stints; remaining third-party vein block-remover audits. |
| **Cantrip (`0.5.1`)** | Segments 5–7 ([Magic](../magic.md)): Species Java behaviours, real pack Kinds/immunities, Jade describers, spell VFX/audio, gem veins, once-per-player dungeons, Stint stave carving/tracing, final pack roster (`tools/suite.js staves`), non-staff typed weapon triggers, late-game solo towers. |
| **Lode (`0.2.3`)** | Remaining pack metal veins beyond tin, Cantrip gem veins, cave-biome host-rock ores (Alex's Caves Abyssal Chasm etc.), and final dowsing rod art. |
| **Trellis (`0.2.1`)** | Segments 10–12 (`suite/trellis/docs/architecture.md`): client screens (begin, radial menu, seed picker), HUD row, staking outline, block/pest renderers & author art, final pack species/crossbreeds/loot, 4-plot author play stop. |
| **Tendon (`0.3.1`)** | Stage 2+ animation/IK expansions and additional custom EntityJS/GeckoLib creatures beyond the Leshy. |

## 2. Planned Compatibility & System Mods (Unbuilt)

Per settled compatibility policy: KubeJS, EMI, Jade, Curios, Photon, GeckoLib, and FTB Teams stay optional hooks inside each suite mod; **separate compatibility mods** exist only where version-pinned mixins or hard hooks touch a large external mod:

- **Create Compatibility Mod (Phase 3a/3b):** Hard hooks into Create `6.0.10` for (1) **Effluvia's Create half** (fans, nozzles, open pipe ends, kinetic Gas Vent), (2) **Tailor Qualia carry hooks** (washing, heated mixing, sequenced assembly, spout filling — replacing rejected 3×3 generated recipe variants), (3) Create filter & Factory Gauge *"at least X"* Qualia attribute, and (4) fluid-blending hooks where differing Qualia fluids meet in tanks/pipes.
- **Dynamic Trees Compatibility Mod (Woodcutting / Carpenter):** Treats suite mods as optional; supplies standing-tree & felled-log Stint target providers, `BranchDestructionData` 4-way branch-break rule, saved felled-log entity, and Carpenter timber-scribe geometry reading (`bole`, `crook`, `fork`, `burl`).
- **Woodcutting System Mod (`B-237`):** Requires `stint` + `heddle`; implements felling steps (aimed notch via `stint:carve`, creak-stopped back cut, felling wedges, synthetic lean) and ground-log trimming ([Craft Designs](../professions/craft-designs.md)).
- **AgriCraft Compatibility Mod (Conditional):** Built only if AgriCraft remains beside Trellis and needs native `AgriGrowthConditionRegistry` / Qualia / Effluvia bridges.
- **Exception-Only Pack Java Jar (Reserve Only):** Unpublished pack-only jar created *only* if single-profession Java fits no reusable mechanism mod; registers strictly into suite registries.

## 3. Independent Proposals

- **Instinct (In build — [#45](https://github.com/acemagex/Faetouched/issues/45)):** Hierarchical State Tree mob AI + terrain way-finding (slopes, 2–3 block ledges, leaps, boss area guardians, grab/gore moves) for EntityJS creatures, separate from client-only visual IK in [Tendon](../../technical/suite-bridges/suite-tendon.md). Full design archived in [archive/proposals/state-tree.md](../../archive/proposals/state-tree.md) (released by the author on 2026-12-22; its first step is carried across from `task/B-228` in `acemagex/Faetouched-archive`).
- **Helve, the diegetic UI library (`helve`, draft — [design](../diegetic-ui/index.md)):** In-world captions, sockets, controls, pages, and choice fans over Heddle `Scenes`/picking, in a library mod of their own (the author, 2026-12-22); the first use is the staff workshop.

## 4. Explicitly Retired / Shelved Concepts (Not Planned)

Kept here so future sessions do not re-propose them:

- **Geis / vow enchanting & happenings history** (rejected 2026-11-30 in favor of skill-expression knacks).
- **Sequenced mining & Astral mining** (deprecated 2026-12-20); **Tempo striking** (archived in `suite/archive/tempo/`).
- **Market / Stock Demand suite integration** (frozen 2026-12-10; [Economy](../economy.md)).
- **Batch/lot kin tracking & Verdicts** (no active consumer).
- **Pacing / encounter director** (claim raids stay KubeJS).
- **Seemings / per-viewer illusions** (deferred indefinitely due to Sodium/Iris shader risk).
- **Third-party `Ore Growth` mod** (dropped 2026-12-20; custom system if needed) and **Technique #38 `Exaltation`** (dropped 2026-12-20 with disabled `Modest Magic`).

## Sources

- Extracted from archived [systems-suite-gameplan.md](../../archive/proposals/systems-suite-gameplan.md), [systems-suite-components.md](../../archive/proposals/systems-suite-components.md), [state-tree.md](../../archive/proposals/state-tree.md), `knowledge/now.md`, and `knowledge/ideas.md` (lines 63–76).
