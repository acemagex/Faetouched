---
title: "Truly tiny 9: spec for step 1, a body that works"
summary: "Spec for step 1: which mod the tiny body lives in, its numbers and how to change them while playing, camera, room check, saved state, commands, tests."
kind: reference
status: active
updated: 2026-12-28
---

# Truly Tiny 9: Spec for Step 1, a Body That Works

Part of [Truly tiny](README.md), step 1 of [the build order](8-anywhere.md). It may be built once it has been read; the mod's name is the only answer it waits for.

**Done when** an operator can make a player 1/16 and big again anywhere, the player walks, jumps, swims and looks around for ten minutes with shaders on without seeing through a wall, the author can change every number below while walking, and no order of shrinking, growing, dying, leaving and joining puts anybody inside a block or at a wrong size.

## Where It Lives

| Part | Home | Why there |
|---|---|---|
| The body | **A new small suite mod**, here `scantling` until the author has picked | It works in other packs too. It isn't Heddle's: that is a library, and this changes how the game plays |
| How a length, a speed and a push follow a size | Heddle's `api`, class `BodySize`: plain arithmetic, no state | Cantrip, Anneal and the others need it for their offsets, and may only use a library's `api` |
| The `near` value told to shaders | Faetouched Fixes, a fix for Iris | The suite may patch the game's own classes only |

The mod requires Heddle and names nobody else. Its patches are client only, in a `client` package (`suite/AGENTS.md`, rules 4 and 5). That is enough: a player's own computer moves them. It also means that server rows can't test the patches.

**Names to pick from:** Scantling, Thimble, Pipkin (question 16). Asked of Modrinth on 2026-12-28; CurseForge wasn't.

## The Numbers

**One rule:** everything is worked out from `getScale()`, the game's own answer with all modifiers in it. At the start of each player's tick (`PlayerTickEvent.Pre`), on the server and on the player's own computer, each factor is compared with what it should be and set if it differs (`addOrUpdateTransientModifier`). Each tick, since sprinting changes one, and every attribute packet wipes the client's. If the size changed, `refreshDimensions()` is called at once: the game itself does that only at the end of the tick, after the body has moved.

A factor `f` at 1/16 becomes `size ^ p`, with `p = ln f / ln(1/16)`, so 1/8 needs no second table. At size 1 and above every factor is 1, and the camera is the game's own.

A value outside the allowed range is refused, or a slip of the finger breaks the picture or lets everybody float.

| Number in the file | Shipped | Allowed | What it does | How |
|---|---|---|---|---|
| `size` | 0.0625 | 0.0625 to 1 | How small `shrink` makes you: our own factor, whatever else acts on you | `generic.scale` |
| `walk` | 0.125 | 0.02 to 1 | Walking; also the push in the air and at a sprint jump, the cut for slow steps, and being pushed | `generic.movement_speed`, patches below |
| `sprint` | 0.25 | 0.02 to 1 | The same attribute while sprinting | " |
| `jump` | 0.167 | 0.02 to 1 | Take-off, so 2.5 tiny blocks high | `generic.jump_strength` |
| `gravity` | 0.25 | 0.02 to 1 | How fast you fall | `generic.gravity` |
| `step` | 0.0625 | 0.02 to 1 | Steppy's 1.25 becomes 0.078: one tiny block | `generic.step_height` |
| `reach`, `reach_creatures` | 1.0, 0.67 | 0.1 to 4.5 | In blocks, at 1/16 | `player.block_interaction_range`, `player.entity_interaction_range` |
| `swim` | 0.25 | 0.02 to 1 | Swimming, also upward | `neoforge:swim_speed` |
| `hop` | 0.175 | 0.12 to 0.7 | How many blocks the hop out of water lifts you, at 1/16. A pond's rim is 0.111. A height and not a factor: the push is worked out from the gravity, else a change of pace makes every pond a trap [W] | patch |
| `falls` | 0 | 0 to 1 | Share of a fall's normal harm at 1/16. In a straight line up to size 1, `falls + (1 - falls) * (size - 1/16) / (15/16)`: a power of 0 has no sense | `generic.fall_damage_multiplier` |
| `bob` | 1 | 0 to 2 | Bob of the view against a full-size walk; 0 for none | patch |
| `near` | 0.9 | 0.1 to 0.95 | Share of the distance to the nearest wall at which the camera begins to draw | patch |
| `stay_tiny_after_death` | false | | Question 10 | saved state |

All modifiers are **not saved** (transient), and `add_multiplied_total` but for one: blast resistance is `add_value`, since its base is 0 and any multiple of that stays 0.

**Pushes that no attribute covers**

| Push | How |
|---|---|
| In the air | patch, `Player.getFlyingSpeed`, times `walk`. Not while flying in creative, which stays as it is |
| At a sprint jump, a fixed 0.2 | `LivingJumpEvent`, take the surplus off again |
| Slow steps: below 0.003 a tick they are set to 0, on each axis alone | patch, `LivingEntity.aiStep`: 0.003 times `walk`. **Unmended you walk 9 degrees when you steer 20, and sneak at less than half the right pace** [W] |
| Out of water and lava, a fixed 0.3 | patch, `LivingEntity.travel`: the push that lifts by `hop` |
| When hit | `LivingKnockBackEvent` on the server, times `walk` |
| By a blast, which doesn't fire that event | `generic.explosion_knockback_resistance`, plus 1 - `walk` |

[movement.js](movement.js) gives what must come out as shipped: a walk of 0.54 blocks a second in every direction, a sprint of 1.40, sneaking at 0.3 of the walk, a jump of 0.156 lasting 0.4 s, a walking jump of 0.164.

## Changing the Numbers While Playing

They stand in `config/scantling-server.toml`. NeoForge reads the file again when it changes, but **sends it to players only as they join** [C `ConfigSync`]. So the mod sends the numbers to everybody itself, as they join and at each change, and a client reads only what was sent. The notice of a changed file comes on another thread, and may come twice for our own writing: it only asks the server's thread to take the numbers over (`server.execute`), which sends nothing if they are the same.

| Command (operators) | What it does |
|---|---|
| `/scantling try` | Lists every number: now, and as shipped |
| `/scantling try <number> <value>` | Changes it at once for everybody, and keeps it in the file |
| `/scantling try <number> back`, `/scantling try all back` | As shipped |
| `/scantling pace stately` | True proportion: `walk`, `sprint`, `jump`, `gravity` all 0.0625 |
| `/scantling pace brisk` | As shipped: 0.125, 0.25, 0.167, 0.25 |
| `/scantling pace quick` | 0.25, 0.25, 0.167, 0.25 |
| `/scantling shrink [players]`, `/scantling grow [players]` | To `size`, and back |
| `/scantling size <players> <0.0625 to 1>` | One player to a size of their own |
| `/scantling look [player]` | Size, every factor, both safe places, what else changes their size. Tests read this line too |

So the author walks about, types `/scantling try walk 0.18`, and feels it. What they like best becomes the shipped value.

## The Camera (Client)

- **Nearest distance,** below size 1 only: `min(0.05, near * 0.18 * size / sqrt(1 + t² + (t * aspect)²))`, with `t = tan(fov / 2)`: nine tenths of the way to a ceiling you touch, seen in the picture's corner. At 1/16 on a 16:9 screen 0.0058 at a view of 70 degrees, 0.0045 at 90, 0.0033 at 110. In third person `0.05 * size`, or the picture's sides reach farther than the camera's probes. Two places: `GameRenderer.getProjectionMatrix`, and `Camera.getNearPlane`, which decides whether you look out of water.
- **Iris** tells shaders a fixed 0.05, once [C `CameraUniforms.java:26`]. The fix reports, for each frame, the value in the matrix that `getProjectionMatrix` returns for the world, not for the hand. It needs to know nothing of our mod.
- **Third person:** the eight probes of 0.1 block, times the size (`Camera.getMaxZoom`).
- **Bob,** in `bobView`: the value becomes `bob * min(0.1, player's value / walk)`; the shift is that times the size, the turning stays without the size; the rhythm goes by the way walked divided by `walk`, else one sway takes 6 seconds.
- **Width of the view:** `ComputeFovModifierEvent` takes out the factor that the attribute holds at that moment, not the one expected, so only real sprinting widens it.

**Two pieces to take over** from the shelved door trial, on the branch [`feat/tiny-door-trial`](https://github.com/acemagex/Faetouched/tree/feat/tiny-door-trial/prototypes/tiny-door) (compiled, never run):

- **The wall scene:** a wall and a floor with lit magenta behind them, five views at 1/16, and a judge that counts the magenta in each picture (`Scene.build`, `Scene.atTheWall`, `Driver.shot`, `check.js`): over 2% unmended, under 0.1% mended. Without its door it needs no portals.
- **`Tiny.follow`,** which works four factors out from the size on both sides, and its two patches for the camera, whose targets a second reader found right. Their fixed `0.1 * size` sees through a touched ceiling from a view of about 73 degrees on [W], so the formula above replaces it.

## Changing Size

**The body changes in one tick, and only the picture glides:** the game's camera already moves half of the way to the new eye height each tick [C `Camera.tick`]. A body that grew over a second could walk under a bed meanwhile. A slower look comes later.

- **Shrinking** is refused while riding, sleeping, dead or a spectator.
- **Growing,** or a command to a larger size, first ends a ride, then looks for room. Speed and fall distance are set to 0.

**Room** means: the standing box of the size to come (0.6 x 1.8 for most) meets no block, no lava, no fire and no powder snow, inside the world's border, with a floor or water within one block below. The order:

1. Here, moved aside by up to half a full body, so that a wall beside you doesn't matter.
2. The nearest free spot within 2 blocks to which a straight line from your eye is free. So nobody grows through a wall.
3. **The newest safe place.** Once a second while you are tiny and on the ground, a spot where a full-size body fits is remembered.
4. **The place where you shrank.**
5. Your bed or the world's spawn, found as after a death, but without using up a respawn anchor's charge, and with our own room check there: the game measures the world's spawn by the body you have now, the tiny one.

**So growing always works.** For 3 to 5 the chunk is loaded first: in a chunk that isn't there the game calls solid rock free [C `Level.getChunkForCollisions`]. 3 and 4 are places you were at yourself, so they carry nobody through a wall either.

**Growing by another cause** (a quale, a command, a scaled portal): while *our* state is set, and the size grew since the last tick, and the body now meets a block, the same search moves it. Players who never shrank are left alone.

## Saved State

Heddle's `PlayerData`, form 1: `{ size, newest: { dimension, position }, shrank: { dimension, position } }`. It ends when you are big again by `grow`, or die.

| Moment | What happens |
|---|---|
| Joining | From the state: set the modifiers, `refreshDimensions()`, send the attributes to the player at once, then teleport them to their own saved spot. The server ignores steps until that is confirmed, and the client resizes the body before its next step |
| Death | The state is empty: you wake big. With `stay_tiny_after_death` the old body's state is copied in `PlayerEvent.Clone` (not by `keepOnDeath()`, which is fixed at the start) |
| Back from the End | NeoForge copies the state in `PlayerEvent.Clone`; listen at low priority, so after it, and set the modifiers |
| Nether, other portals | The body is the same. Nothing to do, but a test |
| The mod is taken out | Nothing of ours is in the saved attributes: everybody is big, wherever they stand |

**For other mods,** `dev.acemagex.scantling.api`: `shrink(player)`, `shrink(player, size)`, `grow(player)`, each with a result that names what happened (`DONE`, `MOVED`, `RIDING`, `SLEEPING`, ...). Step 2's potion calls these.

## Tests

By [How Much Is Tested](../../../knowledge/guides/testing/how-much-is-tested.md).

- **Unit tests:** each factor at 1, 1/8 and 1/16, and 1 for every size from 1 up; a value out of range refused; the nearest distance at three views, and 0.05 at size 1 for every view; the hop's height at each pace; the order of the room search on a made-up grid; the three paces; the saved form there and back.
- **Server rows, once, on the final text,** each named in `testing/behaviours.json`. A stand-in player never ticks, so the row posts the tick itself:

| Row | What must be true |
|---|---|
| `numbers` | At 1/16 every attribute has its value and the box its size, and a blast throws no farther than a blow. With a foreign factor of 16 all are normal, and tiny again without it |
| `try` | A number changed by command holds from the next tick, stands in the file, and `back` undoes it |
| `grow-open`, `grow-beside-wall`, `grow-in-hole` | Big, in no block; the last one at the newest safe place |
| `grow-not-through-wall` | A free room behind a wall is not taken |
| `grow-walled` | Newest place built over: at the place of shrinking. That too: at the bed or spawn |
| `grow-far` | The same with the safe place in a chunk that isn't loaded and is solid rock by now |
| `grow-riding` | In a boat under a ledge: off the boat first. Needs a stand-in whose `getVehicle` answers |
| `grown-by-others` | A tiny body enlarged in a tunnel stands free afterwards; a player who never shrank isn't moved |
| `kept` **(saves)** | Written and read back: same size, same places; none of our modifiers in the saved attributes |
| `death`, `end`, `nether` | Big after death; as before after the other two |

- **Planted faults, once each:** one for `kept`, the only row that guards saves. Step 1 touches no items.
- **One short hidden client,** with Sodium, Iris, the pack's shader, Steppy, Immersive Portals and Create: the wall scene, and the same under a ceiling, at views of 70 and 110, in third person, shaders off and on; a walk at 20 degrees that must go 20 degrees; a pond climbed out of; leaving and joining **under one overhanging block with an open side**, where the place may differ by no more than 0.01 (in a closed tunnel the game pushes nobody, so that would prove nothing); a minute on a moving Create lift.
- **One timing pair,** a full-size player before and after, since a few lines run each tick and frame for everybody.
- **At the install,** one start of the full pack. **Then the author.**

## Not in Step 1

A way in for players, the refusals, monsters, buried bodies, drowning in puddles, gas, thrown items, aiming past grass: all in step 2. **So until step 2 only operators can shrink anybody.** No tiny blocks, no sounds, no new look for the change.

## Work and Order

One medium piece (the room search) and twelve small, in three mods. 1. `BodySize` in Heddle. 2. The mod: numbers, commands, state. 3. The room search. 4. The camera, then the fix for Iris. 5. The hidden client.

**Open, and only a try will tell:** whether the shipped nearest distance flickers far away under the pack's shader; whether a player growing inside a moving Create cabin is pushed out of it, since its blocks aren't in the world and the room check can't see them.
