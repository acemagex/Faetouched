---
title: "Faetouched Fixes: Small Players"
summary: "Shaders, torches, swimming, wall jumps, wings, gliders and jetpacks for small players, and two building tools kept from them. All ask the game alone."
kind: reference
status: active
updated: 2027-01-01
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/iris/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/iris/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/lambdynlights/**
  - fixes/src/main/java/net/faetouched/fixes/fix/amendments/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/amendments/**
  - fixes/src/main/java/net/faetouched/fixes/fix/small/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/walljump/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/icarus/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/aileron/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/hangglider/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/oilcanister/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/effortlessbuilding/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/effortlessbuildingexpanded/**
depends_on:
  - fixes/docs/architecture.md
---

# Small Players

Some mods write down lengths that only fit a body of 1.8 blocks. The fixes read the size, or what follows from it, where the game keeps it. All but two make such a mod work for a small player; those two keep it from them until somebody makes it fit. For a player of normal size or larger every number stays exactly what it was.

## `iris_near_distance` (client)

- **Target:** `iris 1.8.14-beta.1+mc1.21.1`.
- **Problem:** the game draws nothing nearer to the eyes than 0.05 blocks, and Iris tells every shader that number once, when the shader is made (`CameraUniforms`: `near`). For a small player the picture must begin nearer, or they see through walls. Then the shaders work out depths from the wrong number, and with them whatever they place by depth: fog, shadows, reflections.
- **Fix:** the number is given each frame, read back from the matrix the game has just made for the world (`near = m32 / (m22 - 1)`), so it is right whichever mod changed it. Within a hundred-thousandth of 0.05 it is exactly 0.05, as Iris says.
- **The hand** has a matrix of its own and is left alone.
- **Remove when:** Iris reads the distance itself.

## A Torch in a Small Hand (client)

Since 1.44.0.

- **Targets:** `lambdynlights 4.8.12+1.21.1` and `iris 1.8.14-beta.1+mc1.21.1`.
- **Problem:** the torch of a player who is a hand's breadth tall lit the large world as far as anybody's, nearly eight blocks around them.
- **What is wanted** (the maintainer's choice, 2027-01-01): outside it lights only the ground close by, just as a real torch does for a big player.
- **`lambdynlights_small_torch`:** the light keeps its strength and fades on a shorter way: whole down to half size, then shorter as the carrier gets smaller, but not under two blocks. The large world has one light for each block, and with less it would jump from block to block. On the short way it stays high near by and falls late: the ground at the feet gets the middle of four blocks, and dark neighbours would take half of it. It goes by the size of whoever carries it, so it holds for everybody in the picture.
- **`iris_small_torch`:** a shader pack lights what is about the player by itself, from a number that Iris tells it. From half size down it gets less, 8 in place of 14 for a torch at 1/32. A pack takes nothing as nearer than some blocks, and to somebody tiny all is nearer.
- **Within tiny blocks** the light is [Dwindle's](../../suite/dwindle/docs/tiny-light.md), which asks LambDynamicLights only how strong it is.
- **Remove when:** the mods go by the body's size.

## `amendments_small_swimmers` (both sides)

- **Target:** `amendments 1.21-2.3.7`.
- **Problem:** a small player can hardly climb out of deep water. With `water_jump_needs_depth = true` Amendments allows the push over a rim only where the water stands 0.3 blocks above the feet, so that nobody kicks off with their toes. At the surface it never stands higher than the body, and a sixteenth of a player is 0.11 tall. With `surface_swimming = true` it also draws them to a place 0.2 blocks above the water, so they leap instead of floating.
- **Fix:** the six lengths in Amendments' `SurfaceSwimming` are multiplied by the player's scale when it is below 1. Its pull toward the surface is divided by the scale's root, since a small body's speeds shrink less than its lengths.
- **Why not the config:** switching the two options off changes swimming for everybody.
- **Remove when:** Amendments measures by the body's size.

## Pushes by Their Own Measure

Mods that jump, glide or fly push the player by a fixed speed. A wall jump of 0.55 lifts one of a sixteenth with a quarter of the gravity nearly 6 blocks. `SmallPace` gives the share of such a push that fits, for any scale below 1:

| Share | Is | For |
|---|---|---|
| `length` | the scale | how far something is felt for, or drawn |
| `jump` | the jump strength that is left, of the usual 0.42 | pushes that are a jump |
| `air` | the gravity that is left, of the usual 0.08 | speeds in the air |
| `rise` | what a jump has left after its first tick | the speed below which a second jump may come |

All but the first come from the game's attributes, so whoever makes a player small sets the pace of all these mods with them. A glide whose gravity and whose pushes are all cut by one share is the same glide, only slower (`SmallPaceTest` flies one). Everybody's glide is cut that way once more: Icarus, Aileron and Wall-Jump ask for both shares at once (`Flight.push`, [how fast one flies](flight-speed.md)).

| Fix | Target | What it cuts |
|---|---|---|
| `walljump_small_players` (client) | `walljump 1.21.1-1.3.8-neoforge` | How near a wall must be and how far the ground (`length`), the leap (`jump`), the slide and the boosts (`air`), and when the second jump may come (`rise`): by the jump's share alone, holding the key would spend it on the first. The second jump itself is the game's own. It also lets go of a wall when the size changes: it holds a clinging player in one place each tick, and would pull somebody who has grown back into it |
| `icarus_small_players` (client) | `icarus 4.8.1` | The look that its wings pull along (`air`) |
| `aileron_small_players` (client) | `aileron 1.21.1-neoforge-1.1.4` | The dash, the boost, and the lift over a campfire with its highest speed (`air`) |
| `aileron_small_smoke` (both sides) | the same | How far from the body a boost's flames and smoke begin (`length`) |
| `hangglider_small_players` (both sides) | `hangglider 21.1.0` | The push forward (`air`). It slows the fall by a share of the fall, which needs nothing |
| `hangglider_small_picture` (client) | the same | The half block by which it draws a gliding body lower (`length`) |
| `jetpack_small_players` (both sides) | `oilcanister 1.0.0` | Thrust, highest climb, and the speeds of hovering (`air`) |
| `jetpack_small_exhaust` (client) | the same | How far behind, apart and high its two flames begin (`length`) |

- **Aileron's boost** stands in a method that Aileron's own mixin adds to `Player`, under a name that Mixin makes up (`handler$...$postTick`). `PlayerTickMixin` finds it by [our own selector](architecture.md#changing-what-another-mods-mixin-brought-in-mergedmethod), and has a higher priority, since Mixin lets nobody change what a later mixin added.
- **Better Climbing** needs no fix: whoever makes a player small can take a share of whatever speed it asks for.
- **Remove when:** the mods measure by the body's size.

## `fence_gaps_small_players` (both sides)

- **Target:** the game's own `FenceBlock` and `FenceGateBlock`, under `neoforge 21.1.265` to `268`.
- **Problem:** to the game a fence is a wall of one and a half blocks. A tiny player sees the gaps, and runs into nothing.
- **Fix:** a player or creature of a quarter or smaller meets the posts and rails as the game's models draw them (`ThinFences`). Under the lower rail there is room of 6 pixels, between the two 3. The top is the fence's own, at one block. For everybody else the shape is the game's.
- **Which blocks:** the block tag `faetouched_fixes:fence_gaps`, all of the game's two fence tags but for those that are drawn in another way (Macaw's, rope, wicker, mesh, wrought iron, copycats). Those stay walls. After adding a mod with fences, look how it draws them.
- **Growing** beside a fence asks for the shape a large body meets, which is why whoever checks for room must not ask in the tiny player's name.

## Not for a Player of a Quarter or Smaller

Two mods build at full reach with full blocks. `TooSmall` holds the limit: a scale of 0.25 or less. A larger player sees no difference.

| Fix | Target | What it does |
|---|---|---|
| `effortless_building_small_players` (both sides) | `effortlessbuilding 4.2` | `PacketHandler` builds, breaks, undoes and redoes nothing |
| `building_expanded_small_players` (both sides) | `effortlessbuildingexpanded 7.1.1` | The same, in `ServerBlockPlacer.acquireRequest`, which every request passes |

They set blocks without asking NeoForge's events, so no other mod can refuse them. Both say "You are too small for that" over the hotbar.

- **Remove when:** the mods measure by the body's size.

## Checked

- **Unit tests:** `TooSmallTest` (the limit), `SmallTorchTest` (how far a torch reaches; nothing changes at normal size), `SmallPaceTest` (the shares; everybody else gets exactly the whole push; ten seconds with Icarus' wings keep their shape), `ThinFencesTest` (where a tiny body passes, and where not), `NearDistanceTest` (matrices as the game makes them, for views from 30 to 110 degrees) and `SmallSwimmerTest` (nothing changes at normal size; a small swimmer comes to rest with the head out of the water).
- **In a small hidden client** (2026-12-28 and -29, players of 1/16 and 1/32, Complementary Reimagined): at views of 70 and 110 the shaders are told the picture's own distance, and no wall, floor or ceiling is seen through. The player rests at a pool's surface with the eyes above the water, without bobbing, and climbs out over the rim.
- **In the same client, with the movement mods** (2026-12-30, 1/32, with the real keys): with feathered wings, a rocket, the hang glider and the jetpack a tiny player makes a quarter of the full-size way, to within 1%. A key held through a jump leaves the second jump unspent, a leap off a wall is an eighth as high, and a tiny player walks under a fence and through a closed gate, where the server leaves them.
- **Not judged there:** Aileron's smoke, its dash and its boost, whose patches were only seen to apply. The pack turns off the push of rockets in Aileron's settings; the trial turned it on.
- **Not played without the fixes:** the problem with Amendments was read in its bytecode, not met.
