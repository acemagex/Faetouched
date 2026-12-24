---
title: Systems Suite Roadmap
summary: Master map of Faetouched's 8 built NeoForge suite mods, amended suite architecture policies, and unbuilt planned mods (Effluvia, Hand & Hearth, Haft & Helm, compat).
kind: router
status: active
updated: 2026-12-24
covers:
  - suite/README.md
  - tools/suite.js
depends_on:
  - knowledge/decisions/0013-factories-use-mbd2.md
  - knowledge/decisions/0019-equal-agent-parity.md
---

# Systems Suite Roadmap

Authoritative pack-level roadmap for Faetouched's custom NeoForge 1.21.1 mod suite (`suite/`). Standalone technical docs, schemas, and tests live beside each mod under `suite/<mod>/docs/` (zero pack lore); pack-specific wiring lives in `knowledge/technical/suite-bridges/suite-*.md`.

## Built Suite Mods (8 Live in `suite/`)

| Mod (`id`, ver) | Role | Standalone Docs | Pack Integration Bridge |
|---|---|---|---|
| **Heddle** (`heddle`, `0.24.1`) | Shared library: rules, activities, scenes, picking, effects, `Medium`, `Worn`, `CellGrid` | [suite/heddle/docs](../../../suite/heddle/docs/index.md) | [suite-heddle.md](../../technical/suite-bridges/suite-heddle.md) |
| **Qualia** (`qualia`, `0.11.0`) | Graded item/fluid/gas/entity traits, carry/combine rules, looks, EMI/Jade | [suite/qualia/docs](../../../suite/qualia/docs/index.md) | [suite-qualia.md](../../technical/suite-bridges/suite-qualia.md) |
| **Knack** (`knack`, `0.4.1`) | Skill-based tool abilities (`Momentum`, `Surge`; `Tempo` archived) | [suite/knack/docs](../../../suite/knack/docs/index.md) | [suite-knack.md](../../technical/suite-bridges/suite-knack.md) |
| **Stint** (`stint`, `0.13.2`) | Shared library: resumable scored sequences, veins, carving, tracing, live sessions | [suite/stint/docs](../../../suite/stint/docs/index.md) | [suite-stint.md](../../technical/suite-bridges/suite-stint.md) |
| **Cantrip** (`cantrip`, `0.6.0`) | Real-time four-face carved-staff magic, 8 elements, enemy resistances & Break Meter | [suite/cantrip/docs](../../../suite/cantrip/docs/index.md) | [suite-cantrip.md](../../technical/suite-bridges/suite-cantrip.md) |
| **Lode** (`lode`, `0.2.3`) | Sealed face-connected ore vein worldgen & attuned dowsing rods | [suite/lode/docs](../../../suite/lode/docs/index.md) | [suite-lode.md](../../technical/suite-bridges/suite-lode.md) |
| **Trellis** (`trellis`, `0.2.1`) | Stint-based fae gardening & crossbreeding (first mod requiring `stint`) | [suite/trellis/docs](../../../suite/trellis/docs/index.md) | [suite-trellis.md](../../technical/suite-bridges/suite-trellis.md) |
| **Tendon** (`tendon`, `0.3.1`) | Standalone client-only procedural IK for GeckoLib creatures | [suite/tendon/docs](../../../suite/tendon/docs/index.md) | [suite-tendon.md](../../technical/suite-bridges/suite-tendon.md) |

## Unbuilt Planned Mods & Roadmap Docs

Empty: `handandhearth`, `pollard`, `nock`, `cotter`. Begun: `effluvia`, `helve`. Begun, and installed by `tools/suite.js`: `instinct`, [`anneal`](../../../suite/anneal/docs/index.md), [`haftandhelm`](../../../suite/haftandhelm/docs/index.md). Built and not installed: [`snag`](../../../suite/snag/docs/index.md), the hitch recorder. `tools/suite-new.js` adds one ([README](../../../suite/README.md)).

| Doc | Kind | Scope |
|---|---|---|
| [Effluvia (Phase 3a)](effluvia.md) | proposal | Planned Java gas engine (`effluvia`), per-cell gas Qualia, chunk-hold ticking, AgriCraft fluidlogging/under-soil decision, open host-block gaslogging |
| [Hand and Hearth (Phase 3b/4)](hand-and-hearth.md) | proposal | Planned interactive & unloaded world-process host blocks (`handandhearth`), ADR 0013 MBD2 boundary, Tailor first client, hand stations |
| [Station Contract](station-contract.md) | proposal | How a stint holds a station block: reserved and attended, shut slots, leaving, breaking, crash recovery; used by Hand and Hearth and Stint |
| [Haft and Helm (Phase 5)](haft-and-helm.md) | proposal | Built: parts that wear, symptoms, a mending bench (`haftandhelm`). Planned: nested-stack assembly, cloth linings |
| [Deferred Features, Compat Mods & Parked Work](deferred-and-compat.md) | proposal | Deferred work on the 8 built mods; Create/Dynamic Trees/AgriCraft compat mods; Woodcutting (`B-237`); parked `Instinct` (`#45`); shelved Phase 2 ideas |

## Surviving Suite Architecture Policies

Enforced across `suite/` via `node tools/suite.js check` (amended 2026-12-20 to match built reality):

- **Professions are data (3-layer contract):** **Data** holds definitions, structure, curves, windows, and `condition/quantity/outcome` rules (no loops/variables); **KubeJS callbacks** handle server-side settling/custom outcomes only (never ticking/drawing); **Java registries** hold reusable step types, effect pieces, block kinds, renderers, and target providers.
- **Amended Decision 9 (content boundary, 2026-12-20):** Suite mods **may** register generic, pack-agnostic mechanic primitives (`stint:workpiece`, `lode:dowsing_rod`, `trellis:*`, `cantrip:spell_bolt`, broken staff) so every mod loads and plays standalone without KubeJS; all pack-themed content stays `faetouched:`.
- **Enforced dependency tiers (`tools/suite.js`):** Two shared libraries (`heddle`, `stint`), one standalone exception (`tendon`, zero suite deps), and one required external dependency (`cantrip` → `LDLib2`). All other third-party bridges (KubeJS, EMI, Jade, Curios, Photon, GeckoLib, FTB Teams) load as optional hooks inside each mod; version-pinned mixin hooks into Create, Dynamic Trees, or AgriCraft live in dedicated compatibility mods.
- **Fit-to-publish & parity bar:** MIT license, standalone docs & JSON schemas (`suite-schemas.js`), dedicated-server & single-player parity, EntityJS + scripts + suite mods for creatures, zero existing-world migration burden, market integration excluded ([Economy](../economy.md)), and full agent parity under [ADR 0019](../../decisions/0019-equal-agent-parity.md).

## Sources

- Distilled from archived [systems-suite.md](../../archive/proposals/systems-suite.md), [systems-suite-components.md](../../archive/proposals/systems-suite-components.md), and [systems-suite-gameplan.md](../../archive/proposals/systems-suite-gameplan.md); synced with `tools/suite.js` and 2026-12-20 author rulings.
