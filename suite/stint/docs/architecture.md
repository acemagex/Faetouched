---
title: "Stint Architecture & Public Library API"
summary: "Act-driven vs live stints, world record storage, multiplayer sync, world clock, sessions, held zones, yields, and public library API."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/stint/src/main/java/dev/acemagex/stint/api/**
---
# Stint Architecture & Library Contract

Stint (`stint`, package `dev.acemagex.stint`, current version `0.29.0`) is the systems suite's library for **stints**: sequences of physical, in-world actions a player takes on a target to obtain a resource or hand off a new target. System mods (such as gardening or woodcutting) depend on Stint and register custom step types or live mechanics, while simpler systems (such as tiered ore mining) compose Stint's built-in step types purely through datapack JSON.

## Core Model: Act-Driven vs Live Stints

Every stint belongs to one of two execution styles, both backed by the same record, target, and sync model:

- **Act-driven stints** advance only when a player takes an action (marking, recalling, setting props, chiselling, tracing, hammering, carving, or running a timed beat). Nothing simulates while unattended. Leaving keeps all progress, and an untimed step waits for good. A deadline or a sequence's clock runs on while the player is away, on purpose: a timed stint must not be paused by walking off (the author).
- **Live stints** (`stint:live_session`) run a continuous simulation (`LiveMechanic<C>`) inside a staked zone on an active session clock (for example, a timed gardening plot). The simulation ticks only while at least one holder is present and the entire zone is loaded; the outer deadline runs on world game time regardless.

## Target Kinds

Stint reads targets through **Heddle's** target-kind registry (`heddle:block_blob`, `heddle:zone`, entity kinds, or station kinds):

| Kind | Identity | How It Forms | Anchor Types |
|---|---|---|---|
| **Block blob** | `{ kind, dimension, id: { type: "block", pos } }` | Bounded flood-fill from a touched block (capped at `max_size <= 64`, refused at load above 64). Marks only when the fill terminates naturally inside the cap. | Face (`pos, face, u, v`) |
| **Zone** | `{ kind, dimension, id: { type: "zone", corner, size } }` | Staked bounding box (1 to 64 blocks each way, `16 x 8 x 16` where the file says nothing), watched through Heddle's zone watch. | Zone (`offset, normal`) |
| **Entity** | `{ kind, id: { type: "entity", uuid } }` | Living or custom world entity (no dimension in identity, so dimension travel preserves one record). | Entity (`uuid, part, local, normal`) |
| **Station** | Target kind provided by a station block | Not built. The record is in `stint_records.dat` as for any target; the station's block entity keeps only its slots and the hold ([station contract](../../../knowledge/gameplay/suite-roadmap/station-contract.md)). | Station-defined |

## Steps, Sequences & the Builder's Floor

A **target file** (`data/<ns>/stint/target/<path>.json`) binds matching world targets to a **sequence file** (`data/<ns>/stint/sequence/<path>.json`). Multiple target files may share a block; on touch, Stint tries each matching file in turn and reports a refusal only when none accepts the target (`0.12.0`).

- **Step states:** `Pending` (an open step too), `Passed` (score in `[0, 1]`), `Failed`, and `Skipped` (an unplayed optional step passed over when the next required step resolves). A step never returns to `Pending` by leaving and re-entering.
- **Ordering:** A sequence is ordered and must end on a required step. Optional steps between two required steps may be played in any order until the next required step resolves.
- **Failure consequences** (validated at data load): `count_as_missed` (continue with misses scored `0`), `end_with_score` (resolve immediately with current score), or `fail_stint` (end the stint as `FAILED`, consuming inputs and optionally granting `remains`).
- **Builder's floor on ore targets:** A vein sequence can always be completed with zero skill for its full base drop count (with score-driven qualia falling back to defaults). `fail_stint` is refused at load on ore targets. A `yield` outcome that changes the count breaks this floor, and no load check sees it: on ore, let outcomes only mark the items. Required steps that consume inputs (such as spikes) refuse cleanly with a reason when the player lacks items and never fail the stint.
- **`ended_by`:** A step may allow an action on the following step to close it early with its current score after one warning (`0.8.0`).

## World Record & Persistence

Stint stores active and released records in one vanilla saved-data file in the overworld: **`data/stint_records.dat`** (`format: 1`). Using one world-wide file lets dimension-hopping entity targets retain a single record and lets veins spanning chunk borders resolve cleanly from any member block.

- **Record fields:** `target` (identity, anchor, a blob's members), `numbers` (drawn target values such as richness), `released` (operator reset flag), `carved_identity` (set if `stint:carve` removed the blob's anchor block), `sequence`, `steps` (`id, state, score, deadline`), `inputs` (drawn item stacks), `props` (`id, model, anchor, state, pose, entity?`), `live` (versioned mechanic checkpoint), `playing` (the choreography under way), `clock` and `clock_out`, `finish` (a harvest under way), `file` (target file ID), and `expected` (palette-encoded expected blocks for held zones).
- **In-memory indexes:** Rebuilt at load and updated live: `member pos -> target`, `chunk -> targets`, and `entity UUID -> target`.
- **Lifecycle & no abandoning:** Anyone may resume an unheld stint, keeping prior step scores. Records never expire and **cannot be abandoned by players**. A record ends only on `COMPLETED`, `FAILED`, `TARGET_GONE` (members removed or entity killed/discarded), or operator commands:
  - `/stint reset` shrinks the record to a `released` stub (`identity`, `anchor`, `members`, `numbers`, `target`) so drawn values persist when started again.
  - `/stint complete` finishes a stint administratively; `/stint prune` removes a record outright.
  - A newer file format version on disk is frozen and never overwritten.

## Multiplayer Sync

**Every player sees everything in every stint equally** (the author's rule). A new step draws for all who watch; only the aids under the holder's own crosshair (the ghost, the picks) are the holder's alone. The server owns the record, and every watching client draws from its summaries:

| Trigger | Server Sync Behaviour |
|---|---|
| `ChunkWatchEvent.Sent` | Sends summaries (capped at `8 KiB`) for indexed block/zone targets the player does not yet hold. |
| `PlayerChangedDimensionEvent` | Counts anew what the player holds from the chunks they still have (none on an ordinary change; those in view beside Immersive Portals), and sends a forget for the rest (`0.16.1`). |
| `ChunkWatchEvent.UnWatch` | The server counts each target's chunks for the player and sends a forget when the last one goes. |
| Entity start/stop tracking | Sends the entity target's summary on start and a forget on stop. |
| Record change | Sends updated summary (at most once per record per tick) plus current holders to all watching players. |
| Live session running | Sends whole live views to watchers capped at `changes_per_second` (`stint:live`, network version `6`). |
| Choreography | Sends one start payload stamped in game time; latecomers interpolate to current progress. A record plays one at a time: another `StepContext.choreograph` replaces it, and nobody is told the first one's end, so a step that waits for its own must also look in `resumed`. |
| Preview lines | Built server-side and carried in the summary (outcomes never evaluate on clients); no client screen shows them yet. |

## World Clock, Sessions & Input Priority

- **World clock:** Step deadlines and live-session outer timers run on **overworld game time** (shared across dimensions; immune to sleeping and `/time set`; stops when the server stops or single-player pauses; obeys `/tick freeze` and `/tick rate`). Deadlines advance while chunks are unloaded and resolve on next touch or chunk load. A step type may set its own at any time (`StepContext.deadlineIn`, `0.16.0`). Timed beats (`stint:beat`) use Heddle's real-time window instead.
- **Sessions:** Act-driven stints hold one player via Heddle activity `stint:session` at **priority 20**, claiming `heddle:attack`, `heddle:beat`, and `heddle:use` (ending lower-priority spell channels). Sessions end on idle (`1,200` ticks), distance (`8` blocks; a target file's `session` sets its own), death, logout, dimension change, or leaving survival. Live sessions (`stint:live`) support a capped party of holders, each running an activity anchored around the zone.
- **Input priority:** Stint registers input claims with Heddle (`stint:mark` at `HIGH` on unused right-click) for target-starting blocks and active record footprints. A touch aimed at a stint target goes to Stint ahead of Knack and ahead of spells; non-target blocks and air clicks pass through untouched.
- **Zone disturbance rule:** Held zones register a Heddle zone watch (no mixins). A block change differing from `expected` (whether live or detected across chunk unload / server restart) fails the stint immediately, consuming inputs and lifting guards. A change without a known cause counts only when it replaces an expected block or its fluid: one in expected air, or of a block's properties alone, does not ([change rules](data-formats-targets-and-sequences.md)). Players or entities walking through the zone do not count as a disturbance.

## Props, Yields & Hand-Offs

- **Props:** Stored as lines in the record (`PropLine`). State transitions carry start tick and duration so every watcher sees smooth animation instead of snapping. By default, props are **client-drawn** via Heddle (`H5`) with light sampled at the anchor, generous crosshair hitboxes, and an optional GeckoLib hook. A prop line has a place for an `entity` type, for props that must collide or be seen by other mods, but Stint refuses such a line today.
- **Yields & `finish`:** Passed step scores combine as weighted means fed into Heddle outcomes (such as Qualia qualia setters). Vein harvesting uses Heddle's no-tool break (`H3`), bypassing enchantments (Fortune, Silk Touch) and durability. Sequences with `finish` run a light along the path, then harvest the target's blocks one by one, paying per block, so a player leaving, an unload or a clean stop loses and doubles nothing (`0.11.0`); a crash keeps the game's own risk, since chunks, players and records are saved at different moments.
- **Remains & hand-offs:** A sequence's `remains` grants items and runs Heddle outcomes (optionally consuming the target) when a stint fails (`0.7.0`). `hand_off` lets completion spawn new world targets (such as a felled log).

## Public Library API & Suite Boundary

System mods that declare `stint` as a required dependency may import **`dev.acemagex.stint.api`** and (in client-only code) **`dev.acemagex.stint.api.client`**. Every other package is internal and enforced by `tools/suite.js check` (Suite Rule 2). Heddle, Qualia, and Knack never require Stint, and Stint never names any system mod.

| Capability | Public Entry Point | Notes |
|---|---|---|
| Register step types / trace paths / live mechanics | `RegisterStintEvent` (`StepType<S, T, A>`, `TracePathSource`, `LiveMechanic<M, C, A, L>`) | Single context object (`StepContext`, `LiveContext`) per call so new fields stay source-compatible. |
| Client rendering & input halves | `RegisterStintClientEvent` (`api.client`, `StepClient`, `LiveClient`) | Registered apart under `Dist.CLIENT` so dedicated servers never load client classes. |
| Begin, act, inspect, workpieces | `StintApi.stints()`, `StintApi.records(server)`, `StintApi.workpieces()` | Read-only `RecordView`; records mutate only through steps, live mechanics, or `worldAct`. `Workpieces.PLACED_FROM` is the name rules read a workpiece's item by (`0.19.0`). |
| Tell others how a step went (`0.23.0`) | `StepType.numbers(settings, state)`, `StepView.numbers()` | Small named figures beside the score, for an outcome or another mod to read from the record. `stint:trace` tells `face`, the one side its paths lie on (the game's 3D data value), `wide` and `high`, the size of a surface its source gave, and `accuracy`, the share of the samples that kept to them. Of those that did, no more count than one pass along the paths brings, so going over a line again hides nothing that went astray. A ray past the surface's edge or out of reach is no sample and counts neither way. The step's score still counts them all. |
| Say that a target may be gone (`0.23.0`) | `Stints.recheck` | Looked at when the tick ends, and the stint ended if so. For what takes a target without breaking a member: a tree chopped above its foot. |
| Trace on what is no block face (`0.23.0`) | `TracePathSource.surface`, `TraceSurface` | A flat rectangle anywhere, up to 4 by 4 blocks (a round trunk's side), picked in cells of 1/32 block. `Stints.trace` gives a sample from the server. |
| Strike from the server (`0.23.0`) | `Stints.strike` | One blow of an open `stint:hammer` step on one of its props. |
| Trace by where the player stands (`0.23.0`) | `TracePathSource.againUntilTraced` | The paths are worked out afresh for whoever takes the stint up, until some of them is traced. |
| Pay with the target itself (`0.23.0`) | A sequence with `"harvest": false` | While the stint pays, its yield's outcome may break the target for the player paid; Stint's guard refuses everyone else and every blast, and refuses it before then. An outcome that finds it may not take the target says `Stints.unpaid`: nothing is given, and the stint waits for the next touch to pay again. |
| Lifecycle events | `StintBegunEvent`, `StepResolvedEvent`, `StintEndedEvent` | Mirrored into optional KubeJS server scripts (`StintEvents`, read-only `Stint`). |
| Datapack schemas | `data/<ns>/stint/{target,sequence,pattern}/` | JSON Schemas shipped in jar (`META-INF/stint/schemas/`); see [data-formats.md](data-formats-targets-and-sequences.md). |

**Versioning discipline (`0.x`):** Patch releases (`0.y.z`) never break public signatures, wire payloads, or data/record formats. Minor releases (`0.y`) may add API or make documented breaking changes (with format migration or network version bump and simultaneous rebuild of dependent suite mods). Some breaks compile everywhere and still count: a data field that means something else, an event posted at another moment, a new abstract method on an interface other mods implement.

**Dependencies:** Requires Heddle `>= 0.21.0` (loaded first), NeoForge, and Minecraft. Uses only `dev.acemagex.heddle.api` (and `api.client` on clients). KubeJS integration is optional.
