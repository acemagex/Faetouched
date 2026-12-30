---
title: "Lode Architecture, Vein Generation & Dowsing Rod"
summary: "Chunk-complete sealed ore vein generator, chunk attachment record, LodeApi, dowsing rod aiming/closing/blending maths, and /lode commands."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/lode/src/main/java/dev/acemagex/lode/**
---

# Lode Architecture (`0.2.3`)

Lode (`lode`, package `dev.acemagex.lode`, requiring Heddle `>= 0.10.0`) is the suite's ore vein generator and dowsing mod. It defines no ores, blocks, or recipes of its own; packs declare all veins and rods as data.

## Chunk-Complete Vein Generator (`gen/`)

- **Timing:** Runs once on the server main thread when a new chunk first finishes full generation (`ChunkEvent.Load` for new chunks at lowest priority; under C2ME, posted on the main thread before sending to clients). Pre-existing chunks are untouched.
- **Deterministic placement:** Each `lode:vein` entry rolls in sorted ID order using a deterministic RNG seeded by `(worldSeed, dimension, chunkPos, oreId)`. Each vein draws a triangular size (`8`–`64`), chooses a host-rock start position, and grows face-to-face strictly inside the matching `hosts` entry. If it cannot reach its target size cleanly, nothing is written and another start is tried up to `tries`.
- **Invariants enforced at placement:**
  - **Size bounds:** Always `8`–`64` face-connected blocks.
  - **Sealed cover:** Every vein face out to `cover` blocks (default `1`) borders either the vein or valid cover (opaque full motion-blocking block, no fluids, non-falling/flammable/meltable/infested, not `#minecraft:enderman_holdable`, not a vein block, not `#lode:not_cover`, not scheduled to tick on chunk load).
  - **Spacing:** No two veins lie closer than `max(spacingA, spacingB)` on the largest axis (default `2` — never touching even at corners), enforced within chunks and via chunk-border margins derived from the widest spacing across all loaded ores.
- **Chunk attachment & failure retry:** Placed veins record their ore ID, nearest-to-centre block, and block count in chunk attachment `lode:veins`. Chunks whose planning throws are marked pending, retried on reload, and abandoned after 3 logged failures.

## Public API (`dev.acemagex.lode.api.LodeApi`)

- `veinsIn(chunk)` — Reads recorded veins placed in a chunk (placement record only; does not track subsequent mining).
- `pending(chunk)` — Reports whether a chunk failed vein placement and awaits retry.
- `stats()` — Exposes generator metrics (chunks processed, veins placed, mean/worst chunk timing).

## Dowsing Rod (`0.2.0`–`0.2.3`)

- **Item & attunement:** `lode:dowsing_rod` carries component `lode:attunement` naming a `lode:rod` datapack file (`veins`, `range`, `over`, `worked`, `close`, `blend`). Packs supply crafting recipes. An unattuned rod shows `"Not attuned: finds nothing"` in its tooltip; one naming a rod file that does not exist still shows `"Attuned: <id>"`. Both warn on the action bar every 2 s when held.
- **Server sensing (`lode:dowse`, network format `3`):** Every 10 ticks while held, scans `lode:veins` in loaded chunks within horizontal `range` (depth ignored), dropping worked veins once no ore remains within `worked` blocks of centre (cached 2 s), keeping the active target with 4-block hysteresis, and sending the nearest **two** veins plus `over`, `close`, and `blend` parameters.
- **Client rendering & aiming (`RodAim`):** Held two-handed in first person (plain item in third person). Blends direction smoothly between the nearest two veins within `blend` blocks (default `6`, so nothing jumps when the nearer of the two changes; a third vein coming in can still turn the aim a little, [the limits](data-formats.md)), eased over time, and closes gradually to crossed along a smoothstep curve from `over + close` (default `close = 8`) down to `over` columns above the vein.

## Commands

- `/lode stats` (op) — Generator counts and mean/worst chunk timing.
- `/lode here` (op) — Recorded veins in the current chunk.
- `/lode rod [<file>]` (op) — Gives an attuned rod, or (with no file) inspects the held rod's attunement, veins in range, aim/easing state, closing percentage, and last server payload.
- `/lode test ...` (op, `-Dlode.test=true` only) — Built-in test ores and rod verification commands.
