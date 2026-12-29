---
title: "Faetouched Fixes"
summary: "Faetouched Fixes (1.31.1): 26 active fixes, 8 for Immersive Portals, 1 dormant and 2 parked."
kind: router
status: active
updated: 2026-12-29
covers:
  - fixes/gradle.properties
  - fixes/src/main/java/net/faetouched/fixes/core/Fixes.java
depends_on:
  - knowledge/decisions/0017-faetouched-fixes.md
---

# Faetouched Fixes (`1.31.1`)

Pack-owned patches (`faetouched_fixes`). Policy: [ADR 0017](../../knowledge/decisions/0017-faetouched-fixes.md).

## Pages

| Doc | Kind | Scope |
|---|---|---|
| [architecture.md](architecture.md) | spec | `FixGate`, toggles, verify, Mixin extensions, upstream |
| [runtime-and-ui.md](runtime-and-ui.md) | reference | Runtime, UI, startup |
| [item-losses.md](item-losses.md) | reference | Lost items |
| [start-races.md](start-races.md) | reference | Start-up collisions |
| [server-waits.md](server-waits.md) | reference | Waits for unmade land |
| [cancelled-hits.md](cancelled-hits.md) | reference | Remembered cancelled hits |
| [worldgen-and-c2me.md](worldgen-and-c2me.md) | reference | Worldgen and previews |
| [less-memory.md](less-memory.md) | reference | Memory-hungry mods |
| [immersive-portals.md](immersive-portals.md) | reference | 8 fixes for `6.0.7`; what stays broken |
| [flywheel-helpers.md](flywheel-helpers.md) | reference | Flywheel's helper threads, `/flywheel_helpers` |
| [far-land-shaders.md](far-land-shaders.md) | reference | Shaders beside Distant Horizons |
| [small-players.md](small-players.md) | reference | Shaders, swimming when small |
| [development.md](development.md) | guide | Building, testing, installing |

## Fixes (`Fixes.java`)

| Fix ID | Side | Status | Targets | Doc |
|---|---|---|---|---|
| `caelus_flight_gate` | client | **Active** | `caelus 7.0.1+1.21.1` | [page](runtime-and-ui.md) |
| `registrate_listener_dedupe` | both | **Active** | `create 6.0.10`, `azimuth 1.4.10` | [page](runtime-and-ui.md) |
| `registrate_table_lock` | both | **Active** | `create 6.0.10` | [page](runtime-and-ui.md) |
| `create_item_rescue` | both | **Active** | `create 6.0.10`, `neoforge 21.1.265`-`268` | [page](runtime-and-ui.md) |
| `bop_chest_boat_contents` | both | **Active** | `biomesoplenty 21.1.0.14` | [page](item-losses.md) |
| `bop_boat_leash` | both | **Active** | `biomesoplenty 21.1.0.14` | [page](item-losses.md) |
| `fermenter_packages` | both | **Active** | `createdieselgenerators 1.21.1-1.3.16`, `create 6.0.10` | [page](item-losses.md) |
| `emi_search_order` | client | **Active** | `emi 1.1.24+1.21.1+neoforge`, `emixx 2.1.0` | [page](runtime-and-ui.md) |
| `attributesetter_apothic_id` | both | **Active** | `attributesetter 2.3-neoforge` | [page](runtime-and-ui.md) |
| `citadel_tick_rate` | both | **Active** | `citadel 2.7.1` | [page](runtime-and-ui.md) |
| `zombieawareness_data_lock` | both | **Active** | `zombieawareness 1.21.0-1.13.2` | [page](runtime-and-ui.md) |
| `zombieawareness_no_chunk_wait` | both | **Active** | `zombieawareness 1.21.0-1.13.2` | [page](server-waits.md) |
| `commonnetworking_packet_queue` | both | **Active** | `commonnetworking 1.0.21-1.21.1` | [page](runtime-and-ui.md) |
| `mixin_signature_repair` | both | **Active** | `neoforge 21.1.265`-`268` | [page](runtime-and-ui.md) |
| `litho_parameter_order` | both | **Active** | `lithostitched 1.8.1` | [page](worldgen-and-c2me.md) |
| `litho_lean_lookup` | both | **Active** | `lithostitched 1.8.1` | [page](less-memory.md) |
| `juxtui_full_ui_check` | client | **Active** | `juxtui_core 1.4.3 / 1.4.6` | [page](less-memory.md) |
| `chunksfadein_far_land_shaders` | client | **Active** | `chunksfadein 3.0.30-1.21`, `iris 1.8.14-beta.1`, `distanthorizons 3.5.0` | [page](far-land-shaders.md) |
| `renderer_registration_lock` | client | **Active** | `minecraft 1.21.1` | [page](start-races.md) |
| `bettercaves_world_floor` | both | **Active** | `bettercaves 3.1.7` | [page](worldgen-and-c2me.md) |
| `unium_dt_preview` | both | **Active** | `unium 2.1 / 2.0.1`, `dynamictrees 1.7.2` | [page](worldgen-and-c2me.md) |
| `structurify_height_cache` | both | **Active** | `structurify 2.0.43` | [page](worldgen-and-c2me.md) |
| `neoforge_cancelled_hits` | both | **Active** | `neoforge 21.1.265 / 21.1.268` | [page](cancelled-hits.md) |
| `flywheel_helpers` | client | **Active** | `flywheel 1.0.6` | [page](flywheel-helpers.md) |
| `iris_near_distance` | client | **Active** | `iris 1.8.14-beta.1` | [page](small-players.md) |
| `amendments_small_swimmers` | both | **Active** | `amendments 1.21-2.3.7` | [page](small-players.md) |
| `immersive_portals_sodium` | client | **With the mod** | `sodium 0.8.15+mc1.21.1` | [page](immersive-portals.md) |
| `immersive_portals_nested` | client | **With the mod** | that mod alone | [page](immersive-portals.md) |
| `immersive_portals_flywheel` | client | **With the mod** | `flywheel 1.0.6` | [page](immersive-portals.md) |
| `immersive_portals_culling` | client | **With the mod** | `entityculling 1.12.3` | [page](immersive-portals.md) |
| `immersive_portals_lightmap` | client | **With the mod** | `badoptimizations 3.0.1` | [page](immersive-portals.md) |
| `immersive_portals_photon` | client | **With the mod** | `photon 2.2.14`, `ldlib2 2.2.52` | [page](immersive-portals.md) |
| `immersive_portals_far_land` | both | **With the mod** | `unium 2.1` | [page](immersive-portals.md) |
| `immersive_portals_crossing_events` | both | **With the mod** | that mod alone | [page](immersive-portals.md) |
| `c2me_opencl_lithostitched` | both | **Dormant** | `c2me` and 2 of its modules, `lithostitched 1.8.1` | [page](worldgen-and-c2me.md) |
| `litho_cellular_cells` | both | **Parked** | `lithostitched 1.8.1` | [page](worldgen-and-c2me.md) |
| `surface_stored_biomes` | both | **Parked** | `minecraft 1.21.1`, `lithostitched 1.8.1`, `biomeswevegone 2.6.3` | [page](worldgen-and-c2me.md) |

**With the mod:** needs `immersive_portals_core 6.0.7`. **Parked:** out of `Fixes.ALL`. **Retired:** `createbetterfps_sodium_push` (mended there), `emi_accelerator_registry_key` (mod gone).

## Sources

- Archived v1: [faetouched_fixes.md](../../knowledge/archive/fixes-v1/faetouched_fixes.md).
