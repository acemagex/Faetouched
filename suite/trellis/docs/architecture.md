---
title: "Trellis Architecture & Stint Wiring"
summary: "Pure rules vs world layer vs trellis.wiring boundary, Stint 0.9.0 S1-S12 live session contract, Heddle services, and segments 9a-12."
kind: spec
status: active
updated: 2026-12-23
covers:
  - suite/trellis/src/main/java/dev/acemagex/trellis/**
---
# Trellis Architecture & Stint Integration

Trellis (`trellis`, package `dev.acemagex.trellis`, version `0.3.0`) is the first system mod depending on both **Heddle** (`[0.18.1,)`) and **Stint** (`[0.9,)`). Its core gameplay engine is isolated from Stint behind a narrow host interface so rules run in plain JUnit tests and a standalone test host without live Stint sessions.

## Layered Architecture

1. **Pure Rules (`dev.acemagex.trellis.core.rules`):** Zero Minecraft or Stint imports. `GardenSession` owns board generation, ticks, acts, pest reports, timers, checkpoints (`GardenState`), and coalesced client views (`GardenView`), calling out strictly through `GardenHost` (`holders`, `place`, `spawnPest`, `removePest`, `send`, `win`, `fail`).
2. **World Layer (`dev.acemagex.trellis.core.world`):** Registers the 6 tile blocks, `trellis:gardening_tool`, `trellis:seed`, the 3 pest entity types (goals, damage filter, checkpoint respawn), and the standalone test host (`-Dtrellis.test=true`, `/trellis test begin|tick|end|restart`).
3. **Stint Wiring (`dev.acemagex.trellis.wiring`):** The **only** package permitted to reference `dev.acemagex.stint.api` (enforced by a Trellis unit architecture test). Implements `LiveMechanic<TrellisSettings, GardenState, GardenAct, GardenView>` as `trellis:garden` on target `trellis:plot` and sequence `trellis:garden`.

## Stint `0.9.0` Live Session Contract

All twelve requirements (`S1`–`S12`) are fulfilled by Stint `0.9.0` and wired in Trellis `0.2.0`:

- **Ticking & chunk loading (`S1`, `S12`):** `LiveMechanic.tick` runs only while at least one holder is online in survival within `8` blocks and the entire watched box is loaded and compared against expected blocks. Far-chunk unloads pause the session cleanly without firing `unloading` (pests are never chunk-saved and respawn from checkpoint on reload). Expired deadlines while unloaded resolve as a loss upon reload.
- **Session lifecycle (`S2`, `S3`, `S5`, `S10`, `S11`):** `Stints.begin(player, file, touched, args)` delivers the 4 species and board seed to `begun`, which calls `LiveContext.setLength` once for the tier's timer. State stays in memory by reference and encodes to `GardenState` only on checkpoint saves (last holder leaving, unload, world save, server stop). Completion from a tick (`pass`) resolves on an alive survival holder (or waits won until touched); unlocks write to Heddle `PlayerData` for all current `holders()` before passing.
- **Acts & views (`S4`, `S6`, `S7`, `S8`):** Client act codec (`stint:act`) permits **only** purchases and plantings within reach (bucket of 20, +1/tick); tile clicks and pest hits execute server-side (`Stints.worldAct` routes pest reports while held). Full views (`≤ 4 KiB`, `changes_per_second` default `4`) sync mana, charges/refills, seed hand, and defence state to all watchers — checkpoints never go to clients, and the tier deadline reads from Stint's record. Live session holders have no idle timeout.
- **Block placement & data safety (`S9`):** `LiveContext.place` clears/places up to `2,028` blocks (3 layers of `26×26`) without neighbour updates (`7`–`13 ms` warm tick). Running gardens keep their initial rules across `/reload` (except `party` cap); gardens whose referenced data disappeared pause safely until data returns or the timer expires.

## Heddle & Display Boundaries

- **Heddle services used:** `heddle:zone` (`max_size: [26, 3, 26]`, `#trellis:plot_ground`), `ZoneWatches` (`place` / `setExpected`, non-chunk-loading via `getChunkNow`), `PlayerData` (death-persistent species unlocks), weighted pick (seed summons), scenes/effects (staking outline & tile feedback), HUD row (mode & charges), a sync channel (`trellis:species`, below), and `Describers` (a seed's lines, below).
- **What clients are told of the data:** only the server reads the garden's files. Heddle sends every client the **seed book** (`SeedBook`): each species' values and whether it is a crossbreed, as they join and after each `/reload`. It never holds which two parents make one.
- **A seed's lines:** `SeedLines` is Heddle's describer of the component `trellis:species`, so another mod can show them without naming Trellis; the seed's own tooltip asks through the same door.
- **Names are language lines:** a species is called by `trellis.species.<namespace>.<path>` in a resource pack's language file, and by its path spelled out (`dew_cap`: Dew Cap) where there is none.
- **Qualia boundary:** Species properties and pair tables are plain Trellis data. Trellis colours its own lines and does not name Qualia, and Qualia never alters stint mechanics.

| Visual Element | Owner |
|---|---|
| Soil, rings, edge, rocks, grass, weeds, plants, obstacles | Vanilla block rendering (per-species plant/weed model strategy in Segment 10) |
| Pests (walking, flying, burrowing + emerge/eat animations) | Trellis entity renderers (Segment 10; silverfish/endermite placeholders in `0.2.0`) |
| Staking outline & tile bursts (rock crack, weed emerge, harvest, pollen, wilt) | Heddle scenes & effect slot |
| Begin screen, radial menu, seed picker, HUD status | Trellis client screens + Heddle HUD row |
| Seed property & tier tooltips | Heddle `Describer`, filled by Trellis (`SeedLines`) |

## Build Status & Open Items

| Segment | Scope | Status |
|---|---|---|
| **9a (`0.1.0`)** | Mod frame, data loaders/schemas, pure `GardenSession` rules, blocks/items/pests, standalone test host | **Built** |
| **9b (`0.2.0`)** | `trellis:garden` Stint `0.9.0` wiring, `GardenBegins`, `PlayerData` unlocks, `#trellis:plot_ground`, survival-only gate | **Built** |
| **10** | Client screens (begin, radial menu, seed picker), sneak+scroll mode switch, `<6t` release-vs-hold input, HUD row, staking outline, block/pest renderers + placeholder art | Pending |
| **0.3.0** | What a garden leaves (`produce`), the seed book, a seed's tooltip | **Built** |
| **11** | Final pack species with unique crossbreeds per tier, tiers/prices tuning | Pending |
| **12** | Author play stop (4-plot feel check: T1 solo, T5 co-op, T9 two-round, T5 un-scythed) | Pending |

**Open items for Segment 10+:**
- **Plant/weed per-species rendering:** Choose between block entity renderer vs baked model data and profile at ~500 visible plants.
- **Optional per-species `"magical"` override:** Currently every crossbreed bred in-session is marked `magical` on its tile; a species-level override flag can be added to species data if needed later.
- **Modded damage & tool compat:** Verify pest damage filter against combat mod AoE/thorns/magic and check how third-party tools interact with `held` Trellis blocks.
- **Art assets needed (author-owned):** Gardening tool + mode textures, 4 soil states, 3 rock sizes, 2 grasses, per-type weed models, per-species 4-stage + wilted plant models, 3 obstacles, seed item textures, pest models/animations (emerge & eat), radial menu icons, effects, and sounds.
