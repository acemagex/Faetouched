---
title: Structure Placement & Terrain Physics
summary: How 1.21.1 jigsaw structures meet terrain — chunk generation order, Beardifier kernel reach and 116-block cap, heightmaps, projection, and water.
kind: reference
status: active
updated: 2026-12-20
relates_to:
  - knowledge/world/structures/tools-and-rules.md
  - knowledge/guides/structure-dev/index.md
---

# Structure Placement & Terrain Physics

## Invariants

- **Jigsaws plan on bare noise from a single height sample:** Almost every visual defect (floating corners, sheer walls, buried doors, dirt skirts, leaves in rooms) comes from planning before surface/trees exist and hanging pieces from one column.
- **116-block reach cap with terrain adaptation:** Any adaptation inflates a start's bounding box by 12 blocks (`Structure.adjustBoundingBox`), and `JigsawStructure.verifyRange` rejects `reach + 12 > 128` (the 8-chunk reference limit). Max reach is **116** with adaptation, **128** without.
- **Template air erases neighbours; `structure_void` preserves them:** Use `structure_void` anywhere a piece does not strictly need interior clearance.
- **End every dead-end pool in `minecraft:empty`:** Referencing a missing pool spams logs and stalls servers.

## Chunk Generation Order

| Stage | What Runs | Consequence |
|---|---|---|
| `structure_starts` | Full jigsaw layout planned | Heights sample bare noise only — no surface, caves, trees, or other structures exist yet |
| `structure_references` | Chunks record starts within 8 chunks | Hard 128-block reach ceiling |
| `noise` | Terrain density + Beardifier applied | Only stage where terrain reshapes around structures |
| `surface` | Grass, dirt, sand painted | Beard fill looks like natural ground |
| `carvers` | Caves and ravines carve | Carvers ignore structures and can undercut beard fill |
| `features` | 11 decoration steps (structures, then features) | `surface_structures` (step 4) precedes `vegetal_decoration` trees (step 9) inside the same chunk, but neighbouring chunks decorate in arbitrary order |

Each chunk writes only its own 16×16 slice (`ChunkGenerator.getWritableArea`), re-running piece processors per chunk. Features may write up to 8 surrounding chunks; further writes drop with `"Detected setBlock in a far chunk"`.

## Terrain Adaptation (The Beardifier)

`Beardifier` injects one density term per block after noise caves, before surface painting. Its kernel is a 24×24×24 Gaussian table `e^(-(x^2 + (y+0.5)^2 + z^2)/16)` (radius 12, practical reach **4–6 blocks**). Only **rigid** pieces get a beard, plus every jigsaw junction at 0.4 weight. Template layer `y = 0` and below receive fill; `y >= 1` is carved.

| `terrain_adaptation` | Below Floor | At & Above Floor | Sideways | Vanilla Use |
|---|---|---|---|---|
| `beard_thin` | `+0.557` (-1), `+0.263` (-4), `+0.085` (-6) | `-0.557` (0), `-0.160` (+4), `-0.040` (+6) | ~45° skirt over 0–4 blocks | Villages, outposts |
| `beard_box` | Same fill | Full piece height at `-0.557`, +4–6 margin | Same | Ancient cities |
| `bury` | `1.0` at floor, `0.5` at ±6, `0` at ±12 | — | `0` at 6 out | Strongholds, trail ruins |
| `encapsulate` | `0.8` inside box, `0` at 12 out on all axes | — | 12 | Trial chambers |
| Junction | `0.278` at joint, `0.053` at 2, `0.013` at 4 | — | — | Every connection |

**Visual failure modes on slopes:** Downhill develops a 3–4 block skirt then hangs; uphill carves a steep cliff wall with doors facing dirt; elevated rigid pieces pull ground up into mounds whenever terrain comes within ~6 blocks.

## Heightmaps, Projection & Water

- **`WORLD_SURFACE_WG`** stops at the first non-air block (water and leaves count as ground); **`OCEAN_FLOOR_WG`** skips water.
- **Single-column snapping:** Start pieces snap at their centre column to `start_height` + heightmap. Rigid children keep relative height to rigid parents; all other children snap at the parent jigsaw's single column — causing cliff-edge starts or terrain-matching street attachments to float or bury.
- **`terrain_matching` & processor order:** Vanilla implements `terrain_matching` via the `gravity` processor (`WORLD_SURFACE_WG`, offset -1). An element's own processors run *before* gravity (`SinglePoolElement.getSettings`), so world-block checks see pre-gravity coordinates (explaining why vanilla path-to-plank processors miss shallow water, MC-200492).
- **Clipping causes:** Explored `full` chunks never retroactively place new structure slices; world top/bottom clips pieces without Lithostitched `dimension_padding`.
- **Water & aquifers:** Carving below local aquifer height floods unless YUNG's `aquifer_override` solidifies it. Set `liquid_settings: ignore_waterlogging` (1.21) to stop underwater stairs/slabs from auto-waterlogging.

## Open Questions (Untested in Game)

- Exact block-flip counts from the computed Beardifier curve in live terrain.
- Whether vanilla `terrain_adaptation` on a structure stacks with YUNG per-piece adaptation.
- Confirming pre- vs. post-gravity world reads inside custom rule processors.

## Sources

- Archived v1 snapshot: [structure-placement.md](../../archive/pilot-v1-world/structure-placement.md).
- Full bytecode evidence: `reference/research/2026-11-24-structure-generation.md` (Minecraft 1.21.1 SRG classes, vanilla village data).
