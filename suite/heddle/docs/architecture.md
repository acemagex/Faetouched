---
title: "Heddle Architecture & Settled Invariants"
summary: "Core isolation contract, rule registries, cross-mod hooks, world actions, scenes/carving defaults, and built vs planned services for Heddle 0.34.0."
kind: spec
status: active
updated: 2026-12-31
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/**
---
# Heddle Architecture & Settled Invariants

Heddle (`heddle`, package `dev.acemagex.heddle`, current version `0.36.0`, network version `"13"`) is the shared library beneath the systems suite. It defines the cross-mod questions (registries and hooks) and shared infrastructure so suite mods never depend on each other's internals.

## Core Principles

- **No pack content:** Suite mods supply reusable behaviour and data-driven functionality for datapacks and KubeJS scripts — never pack-specific items, blocks, or recipes. In the game's own registries Heddle adds one loot condition (`heddle:rule`), one loot function (`heddle:outcome`) and the data it saves on players (their activities and their clock); under the test switch also the block `heddle:test_workpiece` and a test player datum.
- **Dependency rule:** Every suite mod depends on Heddle, some on Stint or Helve as well; the standalone ones (Tendon, Snag) depend on none. Heddle defines the question; the owning mod registers the answer. Compatibility modules treat every optional mod as optional and live strictly under `compat/<mod>/`.
- **Public API boundary:** Only `dev.acemagex.heddle.api` (and `api.client`) is public. Everything else is internal and may change between releases. `HeddleApi.install(Services)` validates its caller by module and package.
- **Data versioning & settings:** Every suite data file carries an integer `"format"` version checked via `DataFormat`. Pack-specific tuning parameters (client timing bounds, held-site caps, margins, visual fallbacks) are config settings, never hardcoded pack preferences.
- **Where placed state lives:** three homes, by what the state is.
  - A suite mod's own block keeps its state in its **block entity**, non-ticking and settled on load or interaction.
  - Many small records on blocks that are not ours (gas cells, veins, a block's qualia) sit in a **chunk attachment**: they load, save and go with their chunk, and nothing reads them while it is away. Lode's veins do this.
  - A short list that must be walked while its chunks are unloaded (held sites, stint records) is **saved data**: on its level, or in the overworld's when one list serves every dimension, as Stint's records do.

## Registries & Rule Evaluation

- **Three registries:** **Conditions** (boolean + translatable refusal reason), **Quantities** (plain finite number — deliberately named *quantities* rather than *numbers*), and **Outcomes** (actions applied to context and outputs).
- **Late binding & graceful fallback:** Rules bind lazily against Heddle's own lookups so script reloads require no load-order coupling. Unknown types evaluate as safe stand-ins (`false`, `0`, no-op) with one warning log line.
- **No scripting control flow in JSON:** Data rules have no variables, loops, or user-defined functions; expressive logic goes into script callbacks (`HeddleEvents.registerTypes`).
- **Reserved keys:** `RuleReader.RESERVED` (`type`, `reason`, `subject`) and any `heddle_*` prefix are Heddle's own: all but `type` are stripped from a deep copy before a type's `parse()` sees the settings.
- **Finite numbers only:** No quantity evaluated through Heddle ever returns `NaN` or infinity; non-finite results clamp to `0` with one warning per rule.
- **Client evaluation policy:** Every rule type is **server-only by default** (`answersOnClient(JsonObject)` defaults to `false`). A rule evaluates on the client only when every type in its tree declares client safety; otherwise the client returns a stand-in (`heddle.rule.server_only` / `0`) logged once per rule. A **rule watch** (a server-only rule's answer sent to a client) is not built. The first mod that needs it has it built here, and no mod builds a syncing of its own (the author, 2026-12-04). The client asks, since a tooltip may hover a stack the server knows nothing about; it is answered at once, then again when the answer changes, at a limited rate ([worked design](../../../knowledge/archive/suite-api-sketches/heddle/api-sketch-0.7.md), section 9).
- **Vanilla bridge:** `predicate` and `loot_number` delegate world, entity, and item checks to vanilla predicates and number providers (loop guard at depth 16; loot parameter names are the public subject names; `Subject.entityUntilRemoved` preserves dying entities during loot rolls). Heddle adds only what vanilla predicates cannot express (`light`, `time_of_day`, `moon_phase`, `health`, `fluid_is`, and since 0.21.0 `item_is`).

See [rules.md](rules-writing.md), [scripts.md](scripts-rules.md), [schemas.md](schemas.md), and [typings.md](typings.md).

## Cross-Mod Data Hooks

- **Mergers:** One merger per `DataComponentType` (`Mergers.merge(prototype, ctx, portions)`). Equal components without remainders pass through; differing components without a registered merger fail the merge and keep stacks apart. Heddle transports copied remainder `Tag`s between holders and mergers without reading or persisting them. See [merging.md](merging.md).
- **Made notice:** `MadeEvent` fires before crafted/processed/harvested outputs are handed over. Listeners may mutate or replace output stacks in place, never add or remove slots. See [made-notice.md](made-notice.md).
- **Describers:** One `Describer` per `DataComponentType` lets any mod render another mod's component values in the owner's wording and colours. See [describers.md](describers.md).
- **Medium interface:** One engine (`RegisterHeddleEvent.mediumEngine` Java engine winning over `HeddleEvents.medium` script engine) answers cell emissions, readings (with stored-vs-default markers), and `"is anything simulating here?"`. Without an engine, emissions are accepted and vented; engine failures return zero accepted so emitters retain their fluid. See [medium.md](medium.md).
- **Rules in words and in machine recipes:** every condition and quantity can say itself (`says()`), and `compat/mbd2` gives Multiblocked2 a recipe condition that asks one. See [rules-in-machine-recipes.md](rules-in-machine-recipes.md).

## World Actions, Activities & Input

- **Player actions & guards:** `PlayerActions` routes block breaks (including optional `BreakRequest.noTool()` + `allowUnbreakable`) and non-breaking tool damage through standard game events and `TouchGuard`s (queried for suite actions and `GAME` break/explosion/place/fluid-formed events). Server-side fluid-spread mixins are intentionally excluded. See [actions.md](actions-and-guards.md).
- **Zone watches:** Disturbing a watched held zone notifies `ZoneWatchListener` with a `DisturbanceCause` (`PLAYER`, `EXPLOSION`, `FLUID`, `PISTON`, `MOB`, `OTHER`, `UNKNOWN`) rather than blocking fluid spread. Watches read via `getChunkNow` so watched zones never keep chunks loaded and catch up on reload. Entities are not zone intrusions; `mob_guess_yields` defaults to `false`.
- **Chunk holds:** A place with something running in it that cannot be worked out afterwards asks for a hold and is kept ticking with nobody near, within a cap per player and per server; past them it is frozen, and its owner is told why. Places that only need elapsed time never ask. See [chunk-holds.md](chunk-holds.md).
- **Clocks & curves:** Two clocks, the game's (what something really takes) and the day's (what takes days; a mod may bend it). A value that changes by itself is a curve over one of them, sent once and worked out alike on both sides, never stepped. See [clocks-and-curves.md](clocks-and-curves.md).
- **Stack parts:** The named stacks in an assembled stack, answered by the item's own mod and read by everyone else; copies only, with a depth limit and a guard against a stack in itself. See [stack-parts.md](stack-parts.md).
- **Activities & input claims:** `Activities` arbitrate claims, priorities, life rules, and a logout-paused player clock (fake/machine players refused). `InputClaims` resolve crosshair and ray-hit input priority by band (Stint band `20` overrides Spell band `10` on claimed blocks by kind and on entities while a stint runs; `Claims.USE` lets a stint stop a spell channel). See [activities.md](activities.md) and [claims.md](claims.md).
- **Unused right-clicks:** Reported once per fresh press (no hold spam) carrying one `OptionalLong` note per mod. Controlled by `config/heddle-server.toml` (`input.while_mining`, `sneaking_at_usable`).
- **Timed input:** First beat falls one period after start; client judges press timing on a real-time frame clock (`sound_on_frame = true`), server enforces real-time and player-clock bounds so slow server ticks never drop honest hits. Players calibrate delays with `/heddle calibrate sound|sight`. See [timed-input.md](timed-input.md) and [timing-readout.md](timing-readout.md).
- **Worn equipment:** `Worn` inspects armour plus optional Curios slots via `compat/curios/CuriosWorn` with `WornChangeEvent`. See [actions.md](actions-and-guards.md).

## Scenes, Carving & Client Rendering Invariants

- **Scenes & picking:** Scenes (`≤ 64 KiB` wire cap) group posed props (optional GeckoLib hook), drawings (decals, ribbons, meters, cell bodies), pick volumes (`Boxes`, `Cells`, `Faces` up to 512 faces, a bent `Surface`), and effect calls/runs (`EffectRun` up to 12,000 ticks, optional Photon hook with `photon_colour` and `photon_beams` enabled by default). Picks fire once per key press, never pick through nearer solid blocks, and route presses to the nearest pick volume accepting that button. See [scenes.md](scenes-props-and-drawings.md).
- **A new kind of anchor, drawing, pick shape, prop model or target raises `Heddle.NETWORK_VERSION`.** It travels inside messages that exist already, so an older client is let in and fails when the first one is sent. `SentFormsTest` counts the kinds.
- **Cell carving & planing:** `CellGrid` (up to `128^3`, `65,536` cells, `32`/block) syncs via `CellSnapshot` and `CellChanges` (cap `16,384` cells), replayed server-side by `CellReplay` with exact `CellShapes.blockShape`. Planing uses a single `CellChip` tag expanding to `CellGrid.layer(axis, at)` (`≤ 16,384` cells), one layer a click (the author's choice).
- **Draw order & settled visual defaults:**
  - HUD row draws at `hud_offset = -12` (above crosshair, clear of attack indicator).
  - Block cues default to `cue_draw = "shared"` with `"own"` fallback for shader packs where shared cues disappear under water.
  - Drawings render within `drawing_distance = 32` blocks in unsorted layer order (bodies before ribbons/marks) using Heddle's own buffer source (except entity-attached drawings and free-point tinted decals).
  - `Drawing.Text` (0.25.0) lays wrapped `Component`s over every layer, drawn as the game draws a text display; `Scenes.size` measures one.
  - `Drawing.Weave` (0.35.0) draws up to 1,024 small models in rows from the graphics card, kept as a body is; see [weaves](scenes-weaves.md).
  - Surface darkening (`Blend.DARKEN`) renders on the block-cracks pass (`drawing_darken = "tint"` fallback); `Drawing.Mark` supports world-anchored `grain` noise (`0..1`) via cached textures.
  - See-through pass uses explicit `SeenThrough.STATE` in fixed order: **face-set outlines → block outlines → chip outlines → x-ray guides**.
  - Face-set outlines default to `FaceOutline.Edges.NEAR` and cut out visible scene props/drawings/bodies so outlines never draw over spikes or ribbons.
  - A buffer source that draws nothing hands out a new consumer each time: an enchanted item joins two, and the same one twice throws "Duplicate delegates".
  - Carving x-ray guides show through their own body only (`xray_layer = "target"`, `xray_alpha = 0.25`, `guide_wireframe = true`, `guide_wireframe_edges = "near"`).
  - See [client.md](client-cues-and-hud.md).
- **Test switch:** `/heddle test on|off` (permission level 4) writes `local/heddle-test.json` for the next launch; `TestSwitch.on()` reads either that file or `-Dheddle.test=true` (fake-player activities remain JVM-property / debug-config only). See [commands.md](commands.md) and [testing.md](testing.md).

## Service Status & Roadmap

| Status | Services |
|---|---|
| **Built (`0.2.0`–`0.31.0`)** | Registries & late-bound rules, named subjects & random seeds, vanilla predicate/loot bridge, `DataFormat`, `Mergers` + remainders, `MadeEvent`, `SyncChannel` + clear hook, `Medium` + KubeJS plugin/typings, `ToolRules`, `PlayerActions` + `TouchGuard` + `ZoneWatches`, `ChunkHolds`, `TimeClock` + `TimeCurve`, `StackParts`, `UnusedUseEvent`, `Activities` + player clock, `PlayerData`, `BodySize` + `SmallBodies`, `TimedInputs` + calibration/readout, `Targets` (`block`, `block_blob`, `zone`, `entity`), `Spelling`, `Describers`, `Scenes` + picking + `Effects`/`EffectRun`, layered effects + spell files, `InputClaims`, `Worn`, `CellGrid` carving/planing, block & face-set outlines, `Blend.DARKEN` + grain, in-game test switch |
| **Planned (deferred to first caller)** | Rule-watch server-to-client service; station hold & station stint contract (Phase 4); rooms & fields (when first profession needs them) |

## Open Items

- **Large sync values:** chunked `SyncChannel` transfer above the `1,000,000`-byte ceiling (nothing comes near it).
- **Unitless numbers:** Whether quantities ever need unit tagging to prevent comparing mismatched domains.
