---
title: "Faetouched Fixes"
summary: "Router and status matrix for Faetouched Fixes (1.30.0): 24 active fixes, 7 for Immersive Portals, 1 dormant and 2 parked."
kind: router
status: active
updated: 2026-12-26
covers:
  - fixes/gradle.properties
  - fixes/src/main/java/net/faetouched/fixes/core/Fixes.java
depends_on:
  - knowledge/decisions/0017-faetouched-fixes.md
---

# Faetouched Fixes (`1.30.0`)

Compatibility and performance patches (`faetouched_fixes`, `net.faetouched.fixes`). Policy: [ADR 0017](../../knowledge/decisions/0017-faetouched-fixes.md).

## Documentation Map

| Doc | Scope |
|---|---|
| [architecture.md](architecture.md) | `FixGate`, switches, verify mode, Mixin extensions, reporting |
| [runtime-and-ui.md](runtime-and-ui.md) | 10 active runtime, UI and startup patches |
| [item-losses.md](item-losses.md) | Mods that delete players' items |
| [cancelled-hits.md](cancelled-hits.md) | Cancelled hits a creature remembers |
| [worldgen-and-c2me.md](worldgen-and-c2me.md) | 4 worldgen patches, 1 dormant, 2 parked |
| [less-memory.md](less-memory.md) | 2 fixes for mods that use much memory |
| [immersive-portals.md](immersive-portals.md) | 7 fixes for Immersive Portals `6.0.7`; what stays broken |
| [flywheel-helpers.md](flywheel-helpers.md) | Flywheel's helper threads, `/flywheel_helpers` |
| [far-land-shaders.md](far-land-shaders.md) | Shaders beside Distant Horizons |
| [beside-distant-horizons.md](beside-distant-horizons.md) | Unium and threads beside Distant Horizons |
| [development.md](development.md) | Building, testing and installing fixes |

## Fix Status Matrix (`Fixes.java`)

| Fix ID | Side | Status | Targets | Doc |
|---|---|---|---|---|
| `caelus_flight_gate` | client | **Active** | `caelus 7.0.1+1.21.1` | [page](runtime-and-ui.md) |
| `registrate_listener_dedupe` | both | **Active** | `create 6.0.10`, `azimuth 1.4.10` | [page](runtime-and-ui.md) |
| `registrate_table_lock` | both | **Active** | `create 6.0.10` | [page](runtime-and-ui.md) |
| `create_item_rescue` | both | **Active** | `create 6.0.10`, `neoforge 21.1.265`-`268` | [page](runtime-and-ui.md) |
| `bop_chest_boat_contents` | both | **Active** | `biomesoplenty 21.1.0.14` | [item-losses](item-losses.md) |
| `bop_boat_leash` | both | **Active** | `biomesoplenty 21.1.0.14` | [item-losses](item-losses.md) |
| `fermenter_packages` | both | **Active** | `createdieselgenerators 1.21.1-1.3.16`, `create 6.0.10` | [item-losses](item-losses.md) |
| `emi_search_order` | client | **Active** | `emi 1.1.24+1.21.1+neoforge`, `emixx 2.1.0` | [page](runtime-and-ui.md) |
| `attributesetter_apothic_id` | both | **Active** | `attributesetter 2.3-neoforge` | [page](runtime-and-ui.md) |
| `citadel_tick_rate` | both | **Active** | `citadel 2.7.1` | [page](runtime-and-ui.md) |
| `zombieawareness_data_lock` | both | **Active** | `zombieawareness 1.21.0-1.13.2` | [page](runtime-and-ui.md) |
| `commonnetworking_packet_queue` | both | **Active** | `commonnetworking 1.0.21-1.21.1` | [page](runtime-and-ui.md) |
| `mixin_signature_repair` | both | **Active** | `neoforge 21.1.265`-`268` | [page](runtime-and-ui.md) |
| `litho_parameter_order` | both | **Active** | `lithostitched 1.8.1` | [page](worldgen-and-c2me.md) |
| `litho_lean_lookup` | both | **Active** | `lithostitched 1.8.1` | [less-memory](less-memory.md) |
| `juxtui_full_ui_check` | client | **Active** | `juxtui_core 1.4.3 / 1.4.6` | [less-memory](less-memory.md) |
| `chunksfadein_far_land_shaders` | client | **Active** | `chunksfadein 3.0.30-1.21`, `iris 1.8.14-beta.1`, `distanthorizons 3.5.0` | [page](far-land-shaders.md) |
| `unium_beside_dh` | both | **Active** | `unium 2.1`, `c2me`, `distanthorizons 3.5.0` | [page](beside-distant-horizons.md) |
| `dh_threads_from_file` | both | **Active** | `distanthorizons 3.5.0` | [page](beside-distant-horizons.md) |
| `bettercaves_world_floor` | both | **Active** | `bettercaves 3.1.7` | [page](worldgen-and-c2me.md) |
| `unium_dt_preview` | both | **Active** | `unium 2.1 / 2.0.1`, `dynamictrees 1.7.2` | [page](worldgen-and-c2me.md) |
| `structurify_height_cache` | both | **Active** | `structurify 2.0.43` | [page](worldgen-and-c2me.md) |
| `neoforge_cancelled_hits` | both | **Active** | `neoforge 21.1.265 / 21.1.268` | [cancelled-hits](cancelled-hits.md) |
| `flywheel_helpers` | client | **Active** | `flywheel 1.0.6` (in Create `6.0.10`) | [flywheel-helpers](flywheel-helpers.md) |
| `immersive_portals_sodium` | client | **With the mod** | `immersive_portals_core 6.0.7`, `sodium 0.8.15+mc1.21.1` | [page](immersive-portals.md) |
| `immersive_portals_nested` | client | **With the mod** | `immersive_portals_core 6.0.7` | [page](immersive-portals.md) |
| `immersive_portals_flywheel` | client | **With the mod** | `immersive_portals_core 6.0.7`, `flywheel 1.0.6` | [page](immersive-portals.md) |
| `immersive_portals_culling` | client | **With the mod** | `immersive_portals_core 6.0.7`, `entityculling 1.12.3` | [page](immersive-portals.md) |
| `immersive_portals_lightmap` | client | **With the mod** | `immersive_portals_core 6.0.7`, `badoptimizations 3.0.1` | [page](immersive-portals.md) |
| `immersive_portals_far_land` | both | **With the mod** | `immersive_portals_core 6.0.7`, `unium 2.1` | [page](immersive-portals.md) |
| `immersive_portals_crossing_events` | both | **With the mod** | `immersive_portals_core 6.0.7` | [page](immersive-portals.md) |
| `c2me_opencl_lithostitched` | both | **Dormant** | `c2me`, `c2me_opts_dfc`, `c2me_opts_accel_opencl`, `lithostitched 1.8.1` | [page](worldgen-and-c2me.md) |
| `litho_cellular_cells` | both | **Parked** | `lithostitched 1.8.1` | [page](worldgen-and-c2me.md) |
| `surface_stored_biomes` | both | **Parked** | `minecraft 1.21.1`, `lithostitched 1.8.1`, `biomeswevegone 2.6.3` | [page](worldgen-and-c2me.md) |

**Retired:** `createbetterfps_sodium_push` (in the mod since `1.1.6`), `emi_accelerator_registry_key` (the mod is gone).

## Sources

- Archived v1 monolith & playbook: [faetouched_fixes.md](../../knowledge/archive/fixes-v1/faetouched_fixes.md), [faetouched-fixes-playbook.md](../../knowledge/archive/fixes-v1/faetouched-fixes-playbook.md).
