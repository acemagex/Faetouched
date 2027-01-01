---
title: "Heddle Documentation"
summary: "Canonical standalone technical documentation for Heddle (0.37.0), the shared library beneath the systems suite."
kind: router
status: active
updated: 2027-01-01
covers:
  - suite/heddle/gradle.properties
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/**
---

# Heddle (`0.37.0`)

Shared NeoForge 1.21.1 library (`heddle`, `dev.acemagex.heddle`, network version `"13"`, MIT). Supplies rule registries, cross-mod hooks, world actions, activities, scenes, carving, and client services with zero pack content.

## Architecture & Core Hooks

| Doc | Kind | Scope |
|---|---|---|
| [architecture.md](architecture.md) | spec | Isolation contract, registries, hooks, visual defaults, built vs planned services |
| [data-formats.md](data-formats.md) | reference | `DataFormat` integer format-version validation; `Spelling`, both spellings of a key |
| [merging.md](merging.md) | spec | Multi-portion `DataComponentType` mergers and rational remainder transport |
| [made-notice.md](made-notice.md) | spec | `MadeEvent` hook for transforming crafted, processed, and harvested outputs |
| [describers.md](describers.md) | spec | Cross-mod component tooltip/text describers |
| [medium.md](medium.md) | spec | Pluggable world-cell medium emission and reading interface |
| [sync.md](sync.md) | spec | Server-to-client definition sync channels and clear hooks |

## Rules & Registries

| Doc | Kind | Scope |
|---|---|---|
| [rules-context.md](rules-context.md) | spec | Rule evaluation context, named subjects, deterministic seeds, block/dying subjects |
| [rules-vanilla-bridge.md](rules-vanilla-bridge.md) | reference | Vanilla predicates/loot numbers inside rules and `heddle:rule`/`heddle:outcome` loot entries |
| [rules-writing.md](rules-writing.md) | reference | Schema-validated JSON syntax and built-in conditions, quantities, and outcomes |
| [rules-in-machine-recipes.md](rules-in-machine-recipes.md) | spec | A rule in plain words (`says`), and a Multiblocked2 recipe that asks one |
| [rules-custom-types.md](rules-custom-types.md) | guide | Late binding, client-safety policy, reading rules in Java, registering custom types |

## World Services, Input & Client Rendering

| Doc | Kind | Scope |
|---|---|---|
| [actions-and-guards.md](actions-and-guards.md) | spec | `PlayerActions` block breaks, `TouchGuard` checks, and non-breaking tool costs |
| [zone-watches-and-input.md](zone-watches-and-input.md) | spec | `ZoneWatches`, `Worn` equipment (Curios hook), and `UnusedUseEvent` reporting |
| [chunk-holds.md](chunk-holds.md) | spec | `ChunkHolds`: places kept ticking with nobody near, caps, freezing, elapsed time |
| [clocks-and-curves.md](clocks-and-curves.md) | spec | `TimeClock` (game, day) and `TimeCurve`: values both sides work out from a clock |
| [stack-parts.md](stack-parts.md) | spec | `StackParts`: the named stacks an assembled stack is made of, read only |
| [activities.md](activities.md) | spec | Player activity arbitration, priority bands, lifecycle rules, and player clock |
| [claims.md](claims.md) | spec | Band-ordered `InputClaims` resolving button ownership across mods |
| [body-size.md](body-size.md) | spec | `BodySize`: what a length, a pace or a push is for a small body; `SmallBodies`: between the tiny and the large |
| [player-data.md](player-data.md) | spec | Persistent per-player data slots and private client sync |
| [targets.md](targets.md) | spec | Pluggable target kinds (`block`, `block_blob`, `zone`, `entity`), anchors, and `target_number` |
| [timed-input.md](timed-input.md) | spec | Beat-based timed input sessions, real-time judging, and server bounds |
| [timing-readout.md](timing-readout.md) | guide | Client timing diagnostics, CSV readout, and `/heddle calibrate` |
| [scenes-props-and-drawings.md](scenes-props-and-drawings.md) | spec | Scenes, frames, posed props (GeckoLib hook), a tint over them, decals/ribbons/darken-grain, text |
| [scenes-cell-bodies.md](scenes-cell-bodies.md) | spec | `Drawing.Body`: a `CellGrid` workpiece drawn solid, its guide and a client's own chips |
| [scenes-weaves.md](scenes-weaves.md) | spec | `Drawing.Weave`: small models in rows (the rings of a sheet of mail) drawn as one thing, changed row by row |
| [scenes-in-front.md](scenes-in-front.md) | spec | A scene drawn in front of the world and in full light: a menu that nothing covers |
| [scenes-sheets.md](scenes-sheets.md) | spec | `Sheet`: something that bends, its form, the crosshair on it and its drawing |
| [scenes-picking-and-effects.md](scenes-picking-and-effects.md) | spec | Pick volumes (`Boxes`, `Cells`, `Faces`, `Surface`) and effect slot/runs (Photon hook) |
| [effect-files.md](effect-files.md) | guide | Making a spell's visuals: layers, moments, gem and wood colours, live preview, cost |
| [spell-files.md](spell-files.md) | spec | A spell's visuals made in Photon (`.spellfx`): moments, spell colours, and the plain mark where one can't be played |
| [client-cues-and-hud.md](client-cues-and-hud.md) | spec | Block-face cues, shared HUD row, `heddle-client.toml`, `/heddle cue` |
| [client-outlines.md](client-outlines.md) | spec | Block outlines, face-set outlines (`NEAR`/`FACING`/`ALL`), and see-through pass order |
| [station-words.md](station-words.md) | spec | `Accessed`: a station's words show from a click or a closer look until 3 seconds after the player looks away |

## Scripting, Schemas, Commands & Testing

| Doc | Kind | Scope |
|---|---|---|
| [scripts-rules.md](scripts-rules.md) | guide | KubeJS `HeddleEvents.registerTypes` and script rule evaluation |
| [scripts-services.md](scripts-services.md) | guide | KubeJS medium engine adapter and player/activity helpers |
| [commands.md](commands.md) | reference | Server and client `/heddle` command reference |
| [schemas.md](schemas.md) | reference | Embedded JSON Schemas (`META-INF/heddle/schemas/`) and doc markers |
| [typings.md](typings.md) | reference | Embedded KubeJS TypeScript typings (`META-INF/heddle/typings/heddle.d.ts`) |
| [testing.md](testing.md) | guide | JUnit tests, suite mutants, bare server, world faults, the pack's test world, what only a real game shows |
