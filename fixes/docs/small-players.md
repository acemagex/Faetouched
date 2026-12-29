---
title: "Faetouched Fixes: Small Players"
summary: "Iris' shaders and Amendments' swimming for players of a small size: 2 fixes that ask for the size and know no mod that sets it."
kind: reference
status: active
updated: 2026-12-28
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/iris/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/iris/**
  - fixes/src/main/java/net/faetouched/fixes/fix/amendments/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/amendments/**
depends_on:
  - fixes/docs/architecture.md
---

# Small Players

Some mods write down lengths that only fit a body of 1.8 blocks. Both fixes read the size, or what follows from it, where the game keeps it. For a player of normal size or larger every number stays exactly what it was.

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

## Checked

- **Unit tests:** `NearDistanceTest` (matrices as the game makes them, for views from 30 to 110 degrees) and `SmallSwimmerTest` (nothing changes at normal size; a small swimmer comes to rest with the head out of the water).
- **In a small hidden client** (2026-12-28, a player of a sixteenth, Complementary Reimagined): at views of 70 and 110 the shaders are told the picture's own distance, and no wall, floor or ceiling is seen through. The player rests at a pool's surface with the eyes above the water, without bobbing, and climbs out over the rim.
- **Not played without the fixes:** the problem with Amendments was read in its bytecode, not met.
