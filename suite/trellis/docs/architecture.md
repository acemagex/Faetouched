---
title: "Trellis Architecture & Stint Wiring"
summary: "Pure rules vs world layer vs trellis.wiring boundary, Stint 0.9.0 S1-S12 live session contract, Heddle services, and segments 9a-12."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/trellis/src/main/java/dev/acemagex/trellis/**
---
# Trellis Architecture & Stint Integration

Trellis (`trellis`, package `dev.acemagex.trellis`, version `0.7.0`) is the first system mod depending on **Heddle** (`[0.18.1,)`), **Stint** (`[0.9,)`) and **Helve** (`[0.6,)`). Its core gameplay engine is isolated from Stint behind a narrow host interface so rules run in plain JUnit tests and a standalone test host without live Stint sessions.

## Layered Architecture

1. **Pure Rules (`dev.acemagex.trellis.core.rules`):** Zero Minecraft or Stint imports. `GardenSession` owns board generation, ticks, acts, pest reports, timers, checkpoints (`GardenState`), and coalesced client views (`GardenView`), calling out strictly through `GardenHost` (`holders`, `place`, `spawnPest`, `removePest`, `send`, `win`, `fail`).
2. **World Layer (`dev.acemagex.trellis.core.world`):** Registers the 6 tile blocks, `trellis:gardening_tool`, `trellis:seed`, the 3 pest entity types (goals, damage filter, checkpoint respawn), and the standalone test host (`-Dtrellis.test=true`, `/trellis test begin|tick|end|restart`).
3. **Stint Wiring (`dev.acemagex.trellis.wiring`):** The **only** package permitted to reference `dev.acemagex.stint.api` (enforced by a Trellis unit architecture test). Implements `LiveMechanic<Unit, GardenRun, GardenAct, GardenView>` as `trellis:garden` on target `trellis:plot` and sequence `trellis:garden`: no step settings (the party is Trellis's own data), and `GardenRun` holds the running session, saved as a `GardenState`.

## Stint `0.9.0` Live Session Contract

All twelve requirements (`S1`–`S12`) are fulfilled by Stint `0.9.0` and wired in Trellis `0.2.0`:

- **Ticking & chunk loading (`S1`, `S12`):** `LiveMechanic.tick` runs only while at least one holder is online in survival within `8` blocks and the entire watched box is loaded and compared against expected blocks. Far-chunk unloads pause the session cleanly without firing `unloading` (pests are never chunk-saved and respawn from checkpoint on reload). Expired deadlines while unloaded resolve as a loss upon reload.
- **Session lifecycle (`S2`, `S3`, `S5`, `S10`, `S11`):** `Stints.begin(player, file, touched, args)` delivers the 4 species and board seed to `begun`, which calls `LiveContext.setLength` once for the tier's timer. State stays in memory by reference and encodes to `GardenState` only on checkpoint saves (last holder leaving, unload, world save, server stop). Completion from a tick (`pass`) resolves on an alive survival holder (or waits won until touched); unlocks write to Heddle `PlayerData` for all current `holders()` before passing.
- **Acts & views (`S4`, `S6`, `S7`, `S8`):** Client act codec (`stint:act`) permits **only** purchases and plantings within reach (bucket of 20, +1/tick); tile clicks and pest hits execute server-side (a gardener's click comes as `Pressed`, whose reach, tool and garden the server checks itself), and a ring's choice is the garden's own act, decided again when it comes (`Stints.worldAct` routes pest reports while held). Full views (`≤ 4 KiB`, `changes_per_second` default `4`) sync mana, charges/refills, seed hand, and defence state to all watchers — checkpoints never go to clients, and the tier deadline reads from Stint's record. Live session holders have no idle timeout.
- **Block placement & data safety (`S9`):** `LiveContext.place` clears/places up to `2,028` blocks (3 layers of `26×26`) without neighbour updates (`7`–`13 ms` warm tick). Running gardens keep their initial rules across `/reload` (except `party` cap); gardens whose referenced data disappeared pause safely until data returns or the timer expires.

## Heddle & Display Boundaries

- **Heddle services used:** `heddle:zone` (`max_size: [26, 3, 26]`, `#trellis:plot_ground`), `PlayerData` (death-persistent species unlocks), client outlines (the first click and the staked rectangle), the HUD row, a sync channel (`trellis:species`, below), and `Describers` (a seed's lines, below).
- **The zone's watch is Stint's.** A tile set any other way than `LiveContext.place` is a change nobody expects, and fails the plot.
- **What clients are told of the data:** only the server reads the garden's files. Heddle sends every client the **seed book** (`SeedBook`): each species' values and whether it is a crossbreed, each weed's and pest's model, and each pest's grade, as they join and after each `/reload`. It never holds which two parents make one.
- **A seed's lines:** `SeedLines` is Heddle's describer of the component `trellis:species`, so another mod can show them without naming Trellis; the seed's own tooltip asks through the same door.
- **Names are language lines:** a species is called by `trellis.species.<namespace>.<path>` in a resource pack's language file, and by its path spelled out (`dew_cap`: Dew Cap) where there is none.
- **Qualia boundary:** Species properties and pair tables are plain Trellis data. Trellis colours its own lines and does not name Qualia, and Qualia never alters stint mechanics.

| Visual Element | Owner |
|---|---|
| Soil, rings, edge, rocks, grass, obstacles | Vanilla block states and models |
| Plants and weeds by species | Baked models picked by the tile's own data (`TileModels`, below) |
| Pests (walking, flying, burrowing) | Trellis entity renderers (`PestLook`) on vanilla's shapes (walking and burrowing a silverfish, flying an endermite), sized by grade; no emerge or eat animation |
| Staking outline | Heddle's client outlines (`PickOutline`), from the corner the server says is picked |
| Tile bursts (rock crack, weed emerge, pollen, wilt) | `TileEffect`: vanilla particles and Trellis's own sound events, sent by the server as it places a tile |
| HUD status | `HudRow` (what is said) drawn by `GardenHud` in Heddle's HUD row; the time left is Stint's own clock |
| The rings of seeds and of purchases | `GardenRings` in `wiring`, drawn by Helve's fan in front of the world; what they offer is `core.rules.Rings` |
| Beginning a garden | `SeedSockets` in `wiring`, a surface of Helve's for one player; which marks it takes is `core.rules.SeedMarks` |
| Seed property & tier tooltips | Heddle `Describer`, filled by Trellis (`SeedLines`) |

## How a Tile Looks, and What It Costs

A plant's block entity keeps its species, and its model is built into the chunk like any block's: `TileModels` wraps the plant's and the weed's block models and picks by model data. Nothing is drawn plant by plant each frame, so a full plot costs what a flower field costs; the price is that a change of a tile rebuilds its 16×16×16 section.

A species' `model` (a weed's too) names its model files; where one is missing, a placeholder of Trellis's own stands in, shaped and coloured by the species' place in the list, so data can be played before it is drawn. The files are listed in [art-and-sound.md](art-and-sound.md).

**The cost of 500 plants** (529 in view at once, placeholder models, a client with Heddle, Stint and Trellis alone, 1280×720, an RTX 3060 and a Ryzen 7 9700X with other builds running):

| Scene | Median time a frame, each run of 3,000 frames |
|---|---|
| The field's bare soil | 1.30 and 1.41 ms |
| 529 grown plants, a third enchanted and a quarter magical | 1.17, 1.61 and 1.56 ms |
| The same with 40 plants changing each second | 1.58 and 1.42 ms |

A placeholder plant is 16 to 28 sides grown, and each mark on it 24 to 30: about 18,000 sides for that field, 34 a plant. `LooksTest` keeps a plant with every mark to 130 sides. The runs of one scene lie as far apart as the scenes do, so the plants cost less than this can show: under about 0.3 ms a frame. A model of the author's with many more sides is measured again.

## Build Status & Open Items

| Segment | Scope | Status |
|---|---|---|
| **9a (`0.1.0`)** | Mod frame, data loaders/schemas, pure `GardenSession` rules, blocks/items/pests, standalone test host | **Built** |
| **9b (`0.2.0`)** | `trellis:garden` Stint `0.9.0` wiring, `GardenBegins`, `PlayerData` unlocks, `#trellis:plot_ground`, survival-only gate | **Built** |
| **10 (`0.7.0`)** | Changing the tool's mode by sneaking and scrolling | **Built** |
| **0.3.0** | What a garden leaves (`produce`), the seed book, a seed's tooltip | **Built** |
| **0.4.0** | Tiles that look different: soil, rock, grass and obstacle states, plants and weeds by species, placeholder models | **Built** |
| **0.5.0** | HUD row, staking outline, pests by type, short effects and sounds | **Built** |
| **0.5.1** | Fixes from a bug hunt: every species a win grows is unlocked, data limits, shown mana pays | **Built** |
| **0.5.2** | the bug hunt's suspects mended, and no view or tile state made anew each tick for a quiet garden | **Built** |
| **0.6.0** | The press (let go or held), the ring of seeds, the ring of what mana buys, both in Helve's fan; the sockets a garden is begun at | **Built** |
| **11** | The pack's garden data with unique crossbreeds per tier, checked by `PackDataTest` | **Built** as a placeholder roster; its names and looks are the author's |
| **12** | Author play stop (4-plot feel check: T1 solo, T5 co-op, T9 two-round, T5 un-scythed) | Pending |

**Open items:**
- **Optional per-species `"magical"` override:** Currently every crossbreed bred in-session is marked `magical` on its tile; a species-level override flag can be added to species data if needed later.
- **Modded damage & tool compat:** Verify pest damage filter against combat mod AoE/thorns/magic and check how third-party tools interact with `held` Trellis blocks.
- **Art and sound (author-owned):** the files by path, and what nothing reads yet, in [art-and-sound.md](art-and-sound.md).
