---
title: "Faetouched Fixes"
summary: "Router and status matrix for Faetouched Fixes (1.25.2): 15 active fixes, a Flywheel trial switch, 6 for Immersive Portals, 1 dormant and 3 parked."
kind: router
status: active
updated: 2026-12-24
covers:
  - fixes/gradle.properties
  - fixes/src/main/java/net/faetouched/fixes/core/Fixes.java
depends_on:
  - knowledge/decisions/0017-faetouched-fixes.md
---

# Faetouched Fixes (`1.25.2`)

Pack-owned NeoForge 1.21.1 compatibility and performance patch mod (`faetouched_fixes`, `net.faetouched.fixes`). Settled policy lives in [ADR 0017](../../knowledge/decisions/0017-faetouched-fixes.md).

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [architecture.md](architecture.md) | spec | `FixGate`, config & `-D` toggles, verify mode, Mixin extensions, upstream reporting |
| [runtime-and-ui.md](runtime-and-ui.md) | reference | 10 active runtime/UI/startup patches (Caelus, Registrate, the lock and check for Create's items, EMI, AttributeSetter, Citadel, Zombie Awareness, Common Network, Mixin signature repair) |
| [item-losses.md](item-losses.md) | reference | Mods that delete players' items (boats, fermenters, Deployers); how to show a loss |
| [worldgen-and-c2me.md](worldgen-and-c2me.md) | reference | Active worldgen/preview patches (`litho_parameter_order`, `unium_dt_preview`), dormant `c2me_opencl_lithostitched`, and 3 parked worldgen fixes |
| [immersive-portals.md](immersive-portals.md) | reference | 6 fixes for Immersive Portals `6.0.7` beside Sodium 0.8, Flywheel, Entity Culling, BadOptimizations and Unium; what stays broken |
| [flywheel-helpers.md](flywheel-helpers.md) | reference | `/flywheel_helpers`: Flywheel's helper threads as they are, at a higher priority, or not used; what was measured |
| [development.md](development.md) | guide | Adding fixes, Gradle build & shell jars, `tools/fixes.js`, headless/Java 25 testing, target updates, packwiz stamping |

## Fix Status Matrix (`Fixes.java`)

| Fix ID | Side | Status | Targets | Doc |
|---|---|---|---|---|
| `caelus_flight_gate` | client | **Active** | `caelus 7.0.1+1.21.1` | [runtime-and-ui.md](runtime-and-ui.md) |
| `registrate_listener_dedupe` | both | **Active** | `create 6.0.10`, `azimuth 1.4.10` | [runtime-and-ui.md](runtime-and-ui.md) |
| `registrate_table_lock` | both | **Active** | `create 6.0.10` | [runtime-and-ui.md](runtime-and-ui.md) |
| `create_item_rescue` | both | **Active** | `create 6.0.10`, `neoforge 21.1.265`-`268` | [runtime-and-ui.md](runtime-and-ui.md) |
| `bop_chest_boat_contents` | both | **Active** | `biomesoplenty 21.1.0.14` | [item-losses.md](item-losses.md) |
| `fermenter_packages` | both | **Active** | `createdieselgenerators 1.21.1-1.3.16`, `create 6.0.10` | [item-losses.md](item-losses.md) |
| `deployer_held_item` | both | **Active** | `create 6.0.10` | [item-losses.md](item-losses.md) |
| `emi_search_order` | client | **Active** | `emi 1.1.24+1.21.1+neoforge`, `emixx 2.1.0` | [runtime-and-ui.md](runtime-and-ui.md) |
| `attributesetter_apothic_id` | both | **Active** | `attributesetter 2.3-neoforge` | [runtime-and-ui.md](runtime-and-ui.md) |
| `citadel_tick_rate` | both | **Active** | `citadel 2.7.1` | [runtime-and-ui.md](runtime-and-ui.md) |
| `zombieawareness_data_lock` | both | **Active** | `zombieawareness 1.21.0-1.13.2` | [runtime-and-ui.md](runtime-and-ui.md) |
| `commonnetworking_packet_queue` | both | **Active** | `commonnetworking 1.0.21-1.21.1` | [runtime-and-ui.md](runtime-and-ui.md) |
| `mixin_signature_repair` | both | **Active** | `neoforge 21.1.265`-`268` (Mixin extension) | [runtime-and-ui.md](runtime-and-ui.md) |
| `litho_parameter_order` | both | **Active** | `lithostitched 1.8.1` | [worldgen-and-c2me.md](worldgen-and-c2me.md) |
| `unium_dt_preview` | both | **Active** | `unium 2.1 / 2.0.1`, `dynamictrees 1.7.2` | [worldgen-and-c2me.md](worldgen-and-c2me.md) |
| `flywheel_helpers` | client | **Trial** (changes nothing until used) | `flywheel 1.0.6` (in Create `6.0.10`) | [flywheel-helpers.md](flywheel-helpers.md) |
| `immersive_portals_sodium` | client | **With the mod only** | `immersive_portals_core 6.0.7`, `sodium 0.8.15+mc1.21.1` | [immersive-portals.md](immersive-portals.md) |
| `immersive_portals_nested` | client | **With the mod only** | `immersive_portals_core 6.0.7` | [immersive-portals.md](immersive-portals.md) |
| `immersive_portals_flywheel` | client | **With the mod only** | `immersive_portals_core 6.0.7`, `flywheel 1.0.6` | [immersive-portals.md](immersive-portals.md) |
| `immersive_portals_culling` | client | **With the mod only** | `immersive_portals_core 6.0.7`, `entityculling 1.12.3` | [immersive-portals.md](immersive-portals.md) |
| `immersive_portals_lightmap` | client | **With the mod only** | `immersive_portals_core 6.0.7`, `badoptimizations 3.0.1` | [immersive-portals.md](immersive-portals.md) |
| `immersive_portals_far_land` | both | **With the mod only** | `immersive_portals_core 6.0.7`, `unium 2.1` | [immersive-portals.md](immersive-portals.md) |
| `c2me_opencl_lithostitched` | both | **Dormant** | `c2me`, `c2me_opts_dfc`, `c2me_opts_accel_opencl`, `lithostitched 1.8.1` | [worldgen-and-c2me.md](worldgen-and-c2me.md) |
| `litho_density_memo` | both | **Parked** | `lithostitched 1.8.1` (out of `Fixes.ALL`) | [worldgen-and-c2me.md](worldgen-and-c2me.md) |
| `litho_cellular_cells` | both | **Parked** | `lithostitched 1.8.1` (out of `Fixes.ALL`) | [worldgen-and-c2me.md](worldgen-and-c2me.md) |
| `surface_stored_biomes` | both | **Parked** | `minecraft 1.21.1`, `lithostitched 1.8.1`, `biomeswevegone 2.6.3` (out of `Fixes.ALL`) | [worldgen-and-c2me.md](worldgen-and-c2me.md) |

**Retired in `1.17.0`:**
- `createbetterfps_sodium_push` — CreateBetterFps `1.1.6` calls Sodium `0.8.15`'s `VertexBufferWriter.sodium$push` natively.
- `emi_accelerator_registry_key` — EMI Accelerator was removed from the pack.

## Sources

- Archived v1 monolith & playbook: [faetouched_fixes.md](../../knowledge/archive/fixes-v1/faetouched_fixes.md), [faetouched-fixes-playbook.md](../../knowledge/archive/fixes-v1/faetouched-fixes-playbook.md).
