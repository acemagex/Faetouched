---
title: "Faetouched Fixes: Status of Every Fix"
summary: "Every fix of Faetouched Fixes with its side, its state, the mod versions it is made for and the page that explains it."
kind: reference
status: active
updated: 2027-01-01
covers:
  - fixes/src/main/java/net/faetouched/fixes/core/Fixes.java
depends_on:
  - fixes/docs/index.md
---

# Status of Every Fix

As `Fixes.java` declares them. A fix arms only when every mod it targets is loaded at a version named here ([how](architecture.md)).

| Fix ID | Side | Status | Targets | Doc |
|---|---|---|---|---|
| `caelus_flight_gate` | client | Active | `caelus 7.0.1+1.21.1` | [page](runtime-and-ui.md) |
| `registrate_listener_dedupe` | both | Active | `create 6.0.10`, `azimuth 1.4.10` | [page](runtime-and-ui.md) |
| `registrate_table_lock` | both | Active | `create 6.0.10` | [page](runtime-and-ui.md) |
| `create_item_rescue` | both | Active | `create 6.0.10`, `neoforge 21.1.265`-`268` | [page](runtime-and-ui.md) |
| `bop_chest_boat_contents`, `bop_boat_leash` | both | Active | `biomesoplenty 21.1.0.14` | [page](item-losses.md) |
| `fermenter_packages` | both | Active | `createdieselgenerators 1.21.1-1.3.16`, `create 6.0.10` | [page](item-losses.md) |
| `emi_search_order` | client | Active | `emi 1.1.24+1.21.1+neoforge`, `emixx 2.1.0` | [page](runtime-and-ui.md) |
| `attributesetter_apothic_id` | both | Active | `attributesetter 2.3-neoforge` | [page](runtime-and-ui.md) |
| `citadel_tick_rate` | both | Active | `citadel 2.7.1` | [page](runtime-and-ui.md) |
| `zombieawareness_data_lock` | both | Active | `zombieawareness 1.21.0-1.13.2` | [page](runtime-and-ui.md) |
| `commonnetworking_packet_queue` | both | Active | `commonnetworking 1.0.21-1.21.1` | [page](start-races.md) |
| `astages_stopwatch` | both | Active | `astages 2.5.3-1.21.1` | [page](start-races.md) |
| `copycats_idle_refresh` | client | Active | `copycats 3.0.11+mc.1.21.1-neoforge`, `emi 1.1.24+1.21.1+neoforge` | [page](start-races.md) |
| `patchouli_guide_book` | both | Active | `patchouli 1.21.1-93-NEOFORGE` | [page](guide-book.md) |
| `mixin_signature_repair` | both | Active | `neoforge 21.1.265`-`268` | [page](runtime-and-ui.md) |
| `litho_parameter_order` | both | Active | `lithostitched 1.8.1` | [page](worldgen-and-c2me.md) |
| `litho_lean_lookup` | both | Active | `lithostitched 1.8.1` | [page](less-memory.md) |
| `juxtui_full_ui_check` | client | Active | `juxtui_core 1.4.3 / 1.4.6` | [page](less-memory.md) |
| `chunksfadein_far_land_shaders` | client | Active | `chunksfadein 3.0.30-1.21`, `iris 1.8.14-beta.1`, `distanthorizons 3.5.0` | [page](far-land-shaders.md) |
| `rhino_closed_worlds` | both | Active | `rhino 2101.2.8-build.91` | [page](closed-worlds.md) |
| `fabric_local_receivers` | both | Active | `fabric_networking_api_v1 4.3.1+204211bf19` | [page](closed-worlds.md) |
| `fabric_local_receivers_client` | client | Active | `fabric_networking_api_v1 4.3.1+204211bf19` | [page](closed-worlds.md) |
| `fabric_early_packets` | both | Active | `fabric_networking_api_v1 4.3.1+204211bf19`, `neoforge 21.1.265`-`268` | [page](start-races.md) |
| `connectivity_closed_worlds` | client | Active | `connectivity 7.7` | [page](closed-worlds.md) |
| `watut_closed_worlds` | client | Active | `watut 1.21.0-1.2.7` | [page](closed-worlds.md) |
| `alexscaves_closed_worlds` | client | Active | `alexscaves 2.0.4` | [page](closed-worlds.md) |
| `closed_server_templates` | client | Active | `minecraft 1.21.1` | [page](closed-worlds.md) |
| `renderer_registration_lock` | client | Active | `minecraft 1.21.1` | [page](start-races.md) |
| `bettercaves_world_floor` | both | Active | `bettercaves 3.1.7` | [page](worldgen-and-c2me.md) |
| `unium_dt_preview` | both | Active | `unium 2.1 / 2.0.1`, `dynamictrees 1.7.2` | [page](worldgen-and-c2me.md) |
| `structurify_height_cache` | both | Active | `structurify 2.0.43` | [page](worldgen-and-c2me.md) |
| `world_preview_quiet_server` | both | Active | `world_preview 1.3.1`, `terrablender 4.1.0.8`, `structurify 2.0.43` | [page](world-preview.md) |
| `world_preview_own_land` | both | Active | `world_preview 1.3.1`, `lithostitched 1.8.1` | [page](world-preview.md) |
| `world_preview_running_world` | both | Active | `world_preview 1.3.1`, `wover 21.0.37`, `betterend 21.0.44` | [page](world-preview.md) |
| `world_preview_portals_server` | both | Active | `world_preview 1.3.1`, `immersive_portals_core 6.0.7` | [page](world-preview.md) |
| `world_preview_one_reading` | both | Active | `world_preview 1.3.1` | [page](world-preview.md) |
| `world_preview_no_standstill` | client | Active | `world_preview 1.3.1` | [page](world-preview.md) |
| `world_preview_cooked_tags` | both | Active | `world_preview 1.3.1`, `lmft 1.1.1+1.21.9` | [page](worldgen-and-c2me.md) |
| `world_preview_put_away` | both | Active | `world_preview 1.3.1`, `c2me 0.4.0-alpha.0.124` | [page](worldgen-and-c2me.md) |
| `neoforge_cancelled_hits` | both | Active | `neoforge 21.1.265 / 21.1.268` | [page](cancelled-hits.md) |
| `neoforge_quiet_tab_event` | client | Active | `neoforge 21.1.265 / 21.1.268` | [page](item-groups.md) |
| `neoforge_edge_reactions` | both | Active | `neoforge 21.1.265`-`268` | [page](liquid-reactions.md) |
| `flywheel_helpers` | client | Active | `flywheel 1.0.6` | [page](flywheel-helpers.md) |
| `iris_near_distance` | client | Active | `iris 1.8.14-beta.1` | [page](small-players.md) |
| `iris_small_torch` | client | Active | `iris 1.8.14-beta.1` | [page](small-players.md) |
| `lambdynlights_small_torch` | client | Active | `lambdynlights 4.8.12` | [page](small-players.md) |
| `amendments_small_swimmers` | both | Active | `amendments 1.21-2.3.7` | [page](small-players.md) |
| `walljump_small_players` | client | Active | `walljump 1.21.1-1.3.8-neoforge` | [page](small-players.md) |
| `icarus_small_players` | client | Active | `icarus 4.8.1` | [page](small-players.md) |
| `aileron_small_players` | client | Active | `aileron 1.21.1-neoforge-1.1.4` | [page](small-players.md) |
| `aileron_small_smoke` | both | Active | `aileron 1.21.1-neoforge-1.1.4` | [page](small-players.md) |
| `hangglider_small_players` | both | Active | `hangglider 21.1.0` | [page](small-players.md) |
| `hangglider_small_picture` | client | Active | `hangglider 21.1.0` | [page](small-players.md) |
| `jetpack_small_players` | both | Active | `oilcanister 1.0.0` | [page](small-players.md) |
| `jetpack_small_exhaust` | client | Active | `oilcanister 1.0.0` | [page](small-players.md) |
| `fence_gaps_small_players` | both | Active | `neoforge 21.1.265`-`268` | [page](small-players.md) |
| `flight_speed_limit` | both | Active | `neoforge 21.1.265`-`268` | [page](flight-speed.md) |
| `effortless_building_small_players` | both | Active | `effortlessbuilding 4.2` | [page](small-players.md) |
| `building_expanded_small_players` | both | Active | `effortlessbuildingexpanded 7.1.1` | [page](small-players.md) |
| `building_expanded_unloaded_settings` | client | Active | `effortlessbuildingexpanded 7.1.1` | [page](start-races.md) |
| `immersive_portals_sodium` | client | With the mod | `sodium 0.8.15+mc1.21.1` | [page](immersive-portals.md) |
| `immersive_portals_nested` | client | With the mod | that mod alone | [page](immersive-portals.md) |
| `immersive_portals_flywheel` | client | With the mod | `flywheel 1.0.6` | [page](immersive-portals.md) |
| `immersive_portals_culling` | client | With the mod | `entityculling 1.12.3` | [page](immersive-portals.md) |
| `immersive_portals_lightmap` | client | With the mod | `badoptimizations 3.0.1` | [page](immersive-portals.md) |
| `immersive_portals_photon` | client | With the mod | `photon 2.2.14`, `ldlib2 2.2.52` | [page](immersive-portals.md) |
| `immersive_portals_far_land` | both | With the mod | `unium 2.1` | [page](immersive-portals.md) |
| `immersive_portals_crossing_events` | both | With the mod | that mod alone | [page](immersive-portals.md) |
| `c2me_opencl_lithostitched` | both | Dormant | `c2me` and 2 of its modules, `lithostitched 1.8.1` | [page](worldgen-and-c2me.md) |
| `litho_cellular_cells` | both | Parked | `lithostitched 1.8.1` | [page](worldgen-and-c2me.md) |
| `surface_stored_biomes` | both | Parked | `minecraft 1.21.1`, `lithostitched 1.8.1`, `biomeswevegone 2.6.3` | [page](worldgen-and-c2me.md) |

**With the mod:** also needs `immersive_portals_core 6.0.7`. **Parked:** out of `Fixes.ALL`. **Retired:** `createbetterfps_sodium_push` (mended there), `emi_accelerator_registry_key` (mod gone), `better_climbing_small_players` (whoever makes a player small now slows their climb, whatever mod drives it).
