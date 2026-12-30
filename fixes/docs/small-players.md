---
title: "Faetouched Fixes: Small Players"
summary: "Shaders and swimming for small players, and six fixes that keep jumps, ladders, flying and building tools from them. All ask for the size alone."
kind: reference
status: active
updated: 2026-12-29
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/iris/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/iris/**
  - fixes/src/main/java/net/faetouched/fixes/fix/amendments/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/amendments/**
  - fixes/src/main/java/net/faetouched/fixes/fix/small/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/walljump/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/betterclimbing/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/hangglider/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/oilcanister/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/effortlessbuilding/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/effortlessbuildingexpanded/**
depends_on:
  - fixes/docs/architecture.md
---

# Small Players

Some mods write down lengths that only fit a body of 1.8 blocks. The fixes read the size, or what follows from it, where the game keeps it. Two make such a mod work for a small player; the others keep it from them until somebody makes it fit. For a player of normal size or larger every number stays exactly what it was.

## `iris_near_distance` (client)

- **Target:** `iris 1.8.14-beta.1+mc1.21.1`.
- **Problem:** the game draws nothing nearer to the eyes than 0.05 blocks, and Iris tells every shader that number once, when the shader is made (`CameraUniforms`: `near`). For a small player the picture must begin nearer, or they see through walls. Then the shaders work out depths from the wrong number, and with them whatever they place by depth: fog, shadows, reflections.
- **Fix:** the number is given each frame, read back from the matrix the game has just made for the world (`near = m32 / (m22 - 1)`), so it is right whichever mod changed it. Within a hundred-thousandth of 0.05 it is exactly 0.05, as Iris says.
- **The hand** has a matrix of its own and is left alone.
- **Remove when:** Iris reads the distance itself.

## `amendments_small_swimmers` (both sides)

- **Target:** `amendments 1.21-2.3.7`.
- **Problem:** a small player can hardly climb out of deep water. With `water_jump_needs_depth = true` Amendments allows the push over a rim only where the water stands 0.3 blocks above the feet, so that nobody kicks off with their toes. At the surface it never stands higher than the body, and a sixteenth of a player is 0.11 tall. With `surface_swimming = true` it also draws them to a place 0.2 blocks above the water, so they leap instead of floating.
- **Fix:** the six lengths in Amendments' `SurfaceSwimming` are multiplied by the player's scale when it is below 1. Its pull toward the surface is divided by the scale's root, since a small body's speeds shrink less than its lengths.
- **Why not the config:** switching the two options off changes swimming for everybody.
- **Remove when:** Amendments measures by the body's size.

## Not for a player of a quarter or smaller

Each of these pushes a player by a fixed amount, or builds at full reach with full blocks. A wall jump of 0.55 lifts one of a sixteenth with a quarter of the gravity nearly 6 blocks. `TooSmall` holds the limit: a scale of 0.25 or less. A larger player sees no difference.

| Fix | Target | What it does |
|---|---|---|
| `walljump_small_players` (client) | `walljump 1.21.1-1.3.8-neoforge` | No wall jump, no double jump, no boost while sprinting or gliding: `WallJumpLogic`, `DoubleJumpLogic` and `SpeedBoostLogic` end before they begin |
| `better_climbing_small_players` (client) | `better_climbing 4` | On a ladder at most the game's own 0.2 blocks a tick up and 0.15 down, taken after `LivingEntity.travel` has asked what Better Climbing changed |
| `hangglider_small_players` (both sides) | `hangglider 21.1.0` | `PlayerGlidingHelper.isAllowedToGlide` says no, so a glider that is open carries nobody |
| `jetpack_small_players` (both sides) | `oilcanister 1.0.0` | `JetpackFlightHandler` takes them for somebody who wears none: it ends their flight by its own rule and never pushes |
| `effortless_building_small_players` (both sides) | `effortlessbuilding 4.2` | `PacketHandler` builds, breaks, undoes and redoes nothing |
| `building_expanded_small_players` (both sides) | `effortlessbuildingexpanded 7.1.1` | The same, in `ServerBlockPlacer.acquireRequest`, which every request passes |

The two building mods set blocks without asking NeoForge's events, so no other mod can refuse them. Their fixes say "You are too small for that" over the hotbar. The rest is silent, since a jump that doesn't come needs no words.

- **Remove when:** the mods measure by the body's size.

## Checked

- **Unit tests:** `TooSmallTest` (the limit, and the speeds on a ladder), `NearDistanceTest` (matrices as the game makes them, for views from 30 to 110 degrees) and `SmallSwimmerTest` (nothing changes at normal size; a small swimmer comes to rest with the head out of the water).
- **In a small hidden client** (2026-12-28 and -29, players of 1/16 and 1/32, Complementary Reimagined): at views of 70 and 110 the shaders are told the picture's own distance, and no wall, floor or ceiling is seen through. The player rests at a pool's surface with the eyes above the water, without bobbing, and climbs out over the rim.
- **The six refusals** (2026-12-29, the same client in survival, a player of 1/32): the game's log shows all eight patches applied. With the real keys a full-size player clung to a wall and could glide, and the tiny one did neither. The ladder, the jetpack and the building tools were not played.
- **Not played without the fixes:** the problem with Amendments was read in its bytecode, not met.
