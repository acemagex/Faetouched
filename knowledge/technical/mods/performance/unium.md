---
title: Unium
summary: Chunk generation & world loading optimizer (2.1): runs as C2ME's companion in singleplayer; dedicated servers require -Dunium.leadOnServer=false.
kind: reference
status: active
updated: 2026-12-30
covers:
  - minecraft/config/unium-common.toml
relates_to:
  - knowledge/technical/mods/performance/c2me.md
  - knowledge/technical/mods/performance/modernfix.md
  - fixes/docs/worldgen-and-c2me.md
---

# Unium

**Mod ID:** `unium` `2.1` (by Norevy; PolyForm Shield 1.0.0; renamed Yuna Boost, declares `yunaboost` incompatible). Pure mixins (`118` mixins in 2.0.1+) plus worker pool — adds no blocks, items, data, or assets.

## Role in Faetouched

Installed for chunk-generation speed and smooth distant terrain streaming ahead of flying players. Kept active across all headless tiers via `keep` in `tools/headless-test.json` (author call, 2026-12-12) unless explicitly dropped via `--drop-mod unium`.

## Operating Modes Beside C2ME

One mod must own chunk scheduling when [C2ME](c2me.md) (`0.4.0-alpha.0.124+1.21.1`) is present:

- **Companion mode (always used in singleplayer):** C2ME keeps chunk scheduling and generation order while Unium applies ~51 non-conflicting shortcuts: fast biome zoom, flattened climate search tree, zero-shortcut beardifiers, single-value section serialization, cached game rules/registries, distant terrain previews (`distantPreviews`), wait-free flight (`flightNoWait`, hooked into Lithium), `StallWatch` / `HeapGuard`, and JVM-switched `unium.climateMemo` + `unium.fastTags`.
  - `unium.climateMemo` is active in Faetouched (measured 2026-12-16: cut surface biome lookup from `48.0 µs` to `13.5–14.3 µs` and answered `1.72M` lookups from memory). **Not built: a biome cache shared by all threads.** Beside this memo it would save next to nothing, though a profile still shows biome lookups as a big share; the author dropped it (2026-12-16).
  - Previews beside C2ME run the heights-only tier (`SharpTerrain`); accurate `RawTerrain` (`exactPreviews`) runs only when Unium leads. Distant previews require Unium on the client too.
- **Lead mode (dedicated server default — DO NOT USE):** Dedicated servers default to Unium's own `Unium-Worker` pool when matching C2ME `0.4.0-alpha.0.124+1.21.1`. On Faetouched, BetterX's `ChunkGenerator.wover_configuredWorldPreset` mutable state forces `FEATURES` back to serial, and B-109 benchmarks showed lead mode delivers **18–25 chunks/s** (with tick spikes up to `40 ms` and low CPU utilization) versus **~30–57 chunks/s** (`~1 ms` tick) without leading.
  - **Mandatory dedicated server flag:** Pass **`-Dunium.leadOnServer=false`** so dedicated servers stay in companion mode. (2.0.1+ removed `-Dunium.leadInClient`; clients always run companion mode.) Unium's public 1.20.1 source has the opposite default, so check a claim from it against the jar.

## Config & Integrations

- **`minecraft/config/unium-common.toml` (23 keys, restart required):**
  - `[general]`: `chunkyInFlight = 200` (lead-mode Chunky boost only), player ticket slots, `flightNoWait = true` (creative and spectator flying only, not Elytra or wings), `distantPreviews = false` (no far land, by the author's choice, 2026-12-23), `exactPreviews = true`, `prefetch = true` (chunks ahead of a flying player; does nothing in single player beside C2ME).
  - `[worldgen]`: off-lane steps, priority pool, sky cells, stronghold ring shortcut, lock-free jigsaws/structures, layer/column caches, fast biome search (most apply only when leading).
  - `[compat]`: game-rule cache, vanilla lookup cache.
- **Active pack integrations:** [C2ME](c2me.md), Chunky, [ModernFix](modernfix.md) (`ProtoDropMap`, `UnloadPacing`, `SkyCells`, `BiomeZoomGrid`), Balm (`BalmConfigMixin`), [Lithium](lithium.md), [Sodium](sodium.md), and JourneyMap. (`FlywheelPageBoundsMixin` is pinned to Flywheel 1.0.4 while Create 6.0.10 bundles 1.0.6, so it stays inactive; Iris has no Unium preview hook.)
- **[Immersive Portals](immersive_portals.md):** replaces the client chunk store, so the far land disappears in every world beside it. [Faetouched Fixes](../../../../fixes/docs/immersive-portals.md) `1.20.0` brings it back (`immersive_portals_far_land`).
- **Distant Horizons:** switched off ([below](#far-land-both-ways-are-off)).
- **Dynamic Trees distant previews (fixed):** Unium's built-in previewer sketches trees from vanilla features (which Dynamic Trees strips), leaving far Dynamic Trees forests bare. [Faetouched Fixes](../../../../fixes/docs/worldgen-and-c2me.md) (`unium_dt_preview`, added in `1.12.0`, verified on Unium `2.1`) injects Dynamic Trees' own placements into Unium previews.
- **Lithostitched variance & combined speed:** After Faetouched Fixes `1.10.0` fixed Lithostitched's per-launch injector ordering (`B-111`), full-pack headless generation with Unium stabilized at `5.48 ± 0.23` chunks per CPU-second (+72% over unfixed baseline).

## Far Land: Both Ways Are Off

The pack shows no land beyond the normal view distance, by the author's choice both times:

- **Unium's previews** (`distantPreviews = false`, 2026-12-23) draw land that is not finished yet.
- **Distant Horizons 3.5.0** (its jar disabled, 2026-12-26): no setting flew over new land as smoothly as without it ([what was measured](../../../../reference/research/2026-12-25-distant-horizons.md)).

Before switching Distant Horizons on again:

- **Settings:** [the best that were found](../../../../reference/research/2026-12-25-distant-horizons.md#settings), with its own land making and its updater off.
- **Shaders** run beside it by [a fix of ours](../../../../fixes/docs/far-land-shaders.md), for exactly the versions named there.
- **Unium 2.1 "only adds its fixes" beside it:** climate memo and most shortcuts are off ([why](../../../../reference/research/2026-12-25-distant-horizons.md#world-generation)). The fix that keeps them, and lets its thread setting count, is what the research calls Fixes 1.30.0. It was never merged: it waits in the closed [pull request 429](https://github.com/acemagex/Faetouched/pull/429).
- **The mod list** follows as after any change of mods ([refresh reference](../../../guides/refresh-reference.md)).

## Test Pack

`full` in `reference/testpack-tiers.json` (performance-only), overridden to stay loaded in headless `test`/`light` runs via `tools/headless-test.json` `keep`.

## Open Questions

- Measure Unium's isolated companion-mode gain on top of `Faetouched Fixes 1.10.0+` (all earlier B-109 runs predated the Lithostitched variance fix; see `prototypes/unium-bench/README.md`).
- Measure player flight frame-pacing with `/biome bench` in game (visually confirmed smooth by the author on 2026-12-13, unmeasured in figures).
- Verify whether Unium's shortcuts preserve exact terrain determinism once non-deterministic pack ore placement is isolated.

## Sources

- Installed jar `unium-neoforge-1.21.1-2.1.jar`, `reference/research/unium/2.0.1-neoforge-jar.md`, `reference/research/unium/speed-additions.md`, `prototypes/unium-bench/README.md`, `minecraft/config/unium-common.toml`.
- Archived v1 note (incl. 1.1 and 2.0.1 B-109 benchmark tables): [archive/v1-snapshots/mods/unium.md](../../../archive/v1-snapshots/mods/unium.md).
