---
title: "Dwindle: The Body"
summary: "What follows from a small player's size: the numbers of taste and their limits, paces, pushes, the camera, and trying numbers while playing."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/rules/Num.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/rules/Numbers.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/rules/Pace.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/body/Body.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/body/Floor.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/body/Settings.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/**
depends_on:
  - suite/heddle/docs/body-size.md
---

# The Body

**One rule:** everything is worked out from `getScale()`, the game's own answer with everybody's modifiers in it. So a player made small by something else moves and sees rightly too. At the start of each player's tick, on the server and on the player's own computer, each attribute is compared with what the size asks for and set if it differs. At size 1 and above nothing of Dwindle's is on a player, and the camera is the game's own.

**A number holds for a body of a sixteenth and for every smaller one.** Sizes from there up to a normal body follow by [a power of the size](../../heddle/docs/body-size.md). So at 1/32 a stroll takes as long and a hand reaches as far as at 1/16; only what lies on the body itself, its box, eyes, camera and sway, goes on shrinking with it.

## How Small

The game stops every size at a sixteenth (`minecraft:generic.scale`). Dwindle lowers that to 0.03 as the game finishes loading, on the server and on each player's own computer, and after mods that set such ranges from a file. The attribute doesn't know whose size it holds, so the lower floor is there for every creature; only one that something else makes smaller than a sixteenth is any different for it.

| Size | Tall | Wide | Eyes | In pixels of a block |
|---|---|---|---|---|
| 1/32, as shipped | 0.056 | 0.019 | 0.051 | 0.9 tall, the eyes at 0.81 |
| 1/16 | 0.113 | 0.038 | 0.101 | 1.8 tall, the eyes at 1.62 |

## The Numbers

`config/dwindle-server.toml`, or `/dwindle try <number> <value>` while playing.

| Number | Shipped | Allowed | What it does |
|---|---|---|---|
| `tiny_size` | 0.03125 | 0.03 to 1 | How small `/dwindle` and the draught make a player: 5.6 cm |
| `walk` | 0.125 | 0.02 to 1 | Walking, against a normal player's; also the push in the air and at a sprinting jump, and being knocked back |
| `sprint` | 0.25 | 0.02 to 1 | The same attribute while sprinting |
| `jump` | 0.167 | 0.02 to 1 | How hard a jump takes off |
| `gravity` | 0.25 | 0.02 to 1 | How fast a small body falls |
| `glide` | 0.25 | 0.02 to 1 | The gravity on open wings, in the place of `gravity`. With it goes all that keeps a glide in the air: at a quarter it is the same flight at a quarter of the speed |
| `fly` | 0.25 | 0.02 to 1 | Flying in creative, forward and up |
| `climb` | 0.25 | 0.02 to 1 | [Climbing](climbing.md), up, down and aside |
| `step` | 0.0625 | 0.02 to 1 | How high it steps up without a jump, against a normal player's 0.6 blocks: 0.0375, two thirds of a body of 1/32 |
| `reach` | 1.0 | 0.1 to 4.5 | Reach to blocks, in blocks |
| `reach_creatures` | 0.67 | 0.1 to 3 | Reach to creatures, in blocks |
| `swim` | 0.25 | 0.02 to 1 | Swimming, also upward |
| `hop` | 0.175 | 0.12 to 0.7 | How many blocks the hop out of water lifts. A pond's rim is 0.111 |
| `falls` | 0 | 0 to 1 | The share of a fall's harm |
| `bob` | 1 | 0 to 2 | How much the view bobs, against a full-size walk |
| `near` | 0.9 | 0.1 to 0.95 | How close to the eye the picture begins, as a share of the way to the nearest wall |

A small player's sounds go by three more: `tempo` (1.5, from 0.25 to 4), how quickly their steps follow each other; `loud` (0.4, from 0.02 to 1); and `pitch` (1.5, from 0.5 to 2).

A value that isn't allowed is refused by the command, and in the file set back to the shipped one. A file from before 1/32 calls the first number `size`: that line is dropped, and `tiny_size` stands in its place as shipped. **As shipped** a player of a sixteenth or less walks 0.54 blocks a second, sprints 1.40, climbs 0.59, and jumps 0.156 blocks high, five blocks of somebody of 1/32.

`falls` alone goes in a straight line to 1, since no power leads there from nothing. `hop` is a height and no factor, and the push up a ladder has to win against the gravity of the moment: both are worked out from it, so a change of pace never makes a trap of a pond or a ladder.

### Paces

| Pace | `walk` | `sprint` | `jump` | `gravity` | `step` | How it feels |
|---|---|---|---|---|---|---|
| `snug` | 0.03125 | 0.03125 | 0.03125 | 0.03125 | 0.03125 | The true proportion of a thirty-second: at home in [a house of 1/32 blocks](tiny-blocks.md), and the world is endless |
| `stately` | 0.0625 | 0.0625 | 0.0625 | 0.0625 | 0.0625 | The same for a house of 1/16 blocks |
| `brisk` | 0.125 | 0.25 | 0.167 | 0.25 | 0.0625 | As shipped |
| `quick` | 0.25 | 0.25 | 0.167 | 0.25 | 0.0625 | Four of a normal player's steps in one |

## Who Knows the Numbers

NeoForge reads the file again when it changes, but sends it to players only as they join. So Dwindle sends the numbers itself (`dwindle:numbers`), as somebody joins and at each change, and a player's own computer goes by what it was sent, never by its own file. The game reports a changed file on another thread; the server takes the numbers over on its own, and tells nobody if they are the same.

## How Each Thing Follows

| What | How |
|---|---|
| Walking, jumping, falling, stepping, reach, harm from falls, swimming | A transient modifier `dwindle:follows` on the attribute, which is never saved |
| Being thrown by a blast | The same, but added: the attribute's own value is 0, and any multiple of that stays 0 |
| Being thrown by a blow | `LivingKnockBackEvent`, times `walk` |
| The push at a sprinting jump, a fixed 0.2 | `LivingJumpEvent` takes the surplus off again |
| Gliding | The game works out a glide from the gravity attribute alone, and all of it in proportion. So that attribute holds `glide` while the wings are open, on both sides. A rocket's pull (`FireworkRocketEntity.tick`) takes the same share |
| The push in the air | `Player.getFlyingSpeed`, times `walk`; in creative flight times `fly`, and so is the push up and down (`LocalPlayer.aiStep`) |
| Climbing | `LivingEntity.onClimbable` asks [another question](climbing.md); the speeds there, up, down and aside, times `climb` |
| Dust of a sprint and a landing, splashes, crumbs, sparks and smoke of a flight | [See below](#dust) |
| Footsteps, one for each 1.7 blocks | `Entity.move`: as many more on the same way as keep the `tempo` at every pace. Others on a server without a player of its own hear them at the game's |
| Every sound that comes from them: steps, splashes, bites | `PlayLevelSoundEvent`, by its place or whom it goes along with, and its kind: `loud` and `pitch`. What the player at this computer hears of themselves goes past the first: `LocalPlayer.playSound` |
| Legs that walk, and that a glide holds still | `LivingEntity.updateWalkAnimation`: by the same steps. `HumanoidModel.setupAnim`: the speed over `glide` |
| Slow steps: the game stops what moves less than 0.003 a tick, along each axis alone | `LivingEntity.aiStep`: 0.003 times `walk`. Without it a small player veers toward the axes, and sneaks at half the pace |
| The hop out of water and lava | `LivingEntity.travel`: the push that lifts by `hop` |

Where a method is named, it is a mixin on the client, since a player's own computer moves them. Those act for whoever is small there, the server of a world played alone included.

## Dust

The dust of a sprint and of a landing is the game's own: bits of the block below, up to 0.2 blocks wide, that fly up to a block high. The game and other mods make such specks in dozens of places, all beside the body. So a speck is known by where it is born: within two widths of the way that a small player went in the last ten ticks, an arm's length,, since a server's word comes late. It is made as small as they are and falls by their `gravity`; its speed is cut by the root of both together, so it flies as many of their heights high as at full size (`Specks`, where `ParticleEngine` makes it).

Two of the game's begin at a fixed distance, which is cut too: a sprint's a tenth of a block above the ground, and crumbs before the mouth. What a small speck leaves behind as it flies, such as the smoke of a spark, is as small, however far it has gone. A speck that belongs to a block or a creature and is born that close to them, such as a torch's flame, is small for once.

## What Stays as It Is

Dwindle has no number for these, so a small player has them as at full size: health, the harm they take (falls aside) and how fast they strike. What they do to anybody larger, and that they break nothing while tiny, is [a rule of its own](tiny.md). The hand is drawn as large as ever. A length or a push that another mod adds in blocks stays as it is, unless that mod asks [`BodySize`](../../heddle/docs/body-size.md) or goes by the gravity and the jump strength that are left.

## The Camera

- **Where the picture begins.** The game draws nothing nearer than 0.05 blocks, which is farther than a small player's walls. Dwindle takes `near` times the way to a ceiling that the head touches, seen in the picture's corner: `near * 0.18 * size / sqrt(1 + t² + (t * aspect)²)`, with `t = tan(view / 2)`, and never more than 0.05. At 1/32 on a wide screen that is 0.0029 at a view of 70 degrees and 0.0016 at 110. The camera's own near plane, by which the game tells whether the eyes are under water, follows it.
- **What that costs far away.** The nearer the picture begins, the less exactly the game tells which of two far things is in front: at 1/32 and a view of 70 degrees about half a block at a distance of 160. Tree crowns there show a few thin dark lines, one pixel high; with shaders they hardly show.
- **From behind** the game feels for walls at the corners of a box 0.1 blocks from the eyes: times the size. The picture begins at `size * min(0.05, near * 0.1 / the same root)`, so that its corners stay inside that box: 0.0016 at 70 degrees, 0.0009 at 110. A full-size player keeps the game's own 0.05, whose corners pass the box from a view of about 80 degrees on.
- **Bob.** As strong as on a full-size walk, times `bob`, in the rhythm of the small player's own steps. The world shifts by their own measure; the hand, which is drawn as large as ever, shifts as ever. Dwindle changes the numbers inside the game's own sway, so what other mods do to it still counts: Immersive Portals stills it beside a portal.
- **The name over a small player** is written as large as it would look eight blocks away, however near one is, and as much nearer to the head; never smaller than they are themselves.
- **Width of the view.** The game narrows the view of who is slow. Dwindle takes its own factor out, so only sprinting and potions change it.
