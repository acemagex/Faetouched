---
title: "Dwindle: The Body"
summary: "What follows from a small player's size: the numbers of taste and their limits, paces, pushes, the camera, and trying numbers while playing."
kind: spec
status: active
updated: 2026-12-29
covers:
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/rules/Num.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/rules/Numbers.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/rules/Pace.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/body/Body.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/body/Settings.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/**
depends_on:
  - suite/heddle/docs/body-size.md
---

# The Body

**One rule:** everything is worked out from `getScale()`, the game's own answer with everybody's modifiers in it. So a player made small by something else moves and sees rightly too. At the start of each player's tick, on the server and on the player's own computer, each attribute is compared with what the size asks for and set if it differs. At size 1 and above nothing of Dwindle's is on a player, and the camera is the game's own.

A number holds for a body of a sixteenth. Other sizes follow by [a power of the size](../../heddle/docs/body-size.md).

## The Numbers

`config/dwindle-server.toml`, or `/dwindle try <number> <value>` while playing.

| Number | Shipped | Allowed | What it does |
|---|---|---|---|
| `size` | 0.0625 | 0.0625 to 1 | How small `/dwindle` makes a player: 11 cm |
| `walk` | 0.125 | 0.02 to 1 | Walking, against a normal player's; also the push in the air and at a sprinting jump, and being knocked back |
| `sprint` | 0.25 | 0.02 to 1 | The same attribute while sprinting |
| `jump` | 0.167 | 0.02 to 1 | How hard a jump takes off |
| `gravity` | 0.25 | 0.02 to 1 | How fast a small body falls |
| `step` | 0.0625 | 0.02 to 1 | How high it steps up without a jump |
| `reach` | 1.0 | 0.1 to 4.5 | Reach to blocks, in blocks |
| `reach_creatures` | 0.67 | 0.1 to 3 | Reach to creatures, in blocks |
| `swim` | 0.25 | 0.02 to 1 | Swimming, also upward |
| `hop` | 0.175 | 0.12 to 0.7 | How many blocks the hop out of water lifts. A pond's rim is 0.111 |
| `falls` | 0 | 0 to 1 | The share of a fall's harm |
| `bob` | 1 | 0 to 2 | How much the view bobs, against a full-size walk |
| `near` | 0.9 | 0.1 to 0.95 | How close to the eye the picture begins, as a share of the way to the nearest wall |

A value that isn't allowed is refused by the command, and in the file set back to the shipped one. **As shipped** a player of a sixteenth walks 0.54 blocks a second, sprints 1.40, and jumps 0.156 blocks high, two and a half of their own block.

`falls` alone goes in a straight line to 1, since no power leads there from nothing. `hop` is a height and no factor: the push is worked out from the gravity of the moment, so a change of pace never makes a pond a trap.

### Paces

| Pace | `walk` | `sprint` | `jump` | `gravity` | How it feels |
|---|---|---|---|---|---|
| `stately` | 0.0625 | 0.0625 | 0.0625 | 0.0625 | True proportion: a tiny room is crossed as a normal one is, and the world is endless |
| `brisk` | 0.125 | 0.25 | 0.167 | 0.25 | As shipped |
| `quick` | 0.25 | 0.25 | 0.167 | 0.25 | Four of a normal player's steps in one |

## Who Knows the Numbers

NeoForge reads the file again when it changes, but sends it to players only as they join. So Dwindle sends the numbers itself (`dwindle:numbers`), as somebody joins and at each change, and a player's own computer goes by what it was sent, never by its own file. The game reports a changed file on another thread; the server takes the numbers over on its own, and tells nobody if they are the same.

## How Each Thing Follows

| What | How |
|---|---|
| Walking, jumping, falling, stepping, reach, harm from falls, swimming | A transient modifier `dwindle:follows` on the attribute, which is never saved |
| Being thrown by a blast | The same, but added: the attribute's own value is 0, and any multiple of that stays 0 |
| Being thrown by a blow | `LivingKnockBackEvent`, times `walk` |
| The push at a sprinting jump, a fixed 0.2 | `LivingJumpEvent` takes the surplus off again |
| The push in the air | `Player.getFlyingSpeed`, times `walk`; not while flying in creative |
| Slow steps: the game stops what moves less than 0.003 a tick, along each axis alone | `LivingEntity.aiStep`: 0.003 times `walk`. Without it a small player veers toward the axes, and sneaks at half the pace |
| The hop out of water and lava | `LivingEntity.travel`: the push that lifts by `hop` |

The last three are mixins on the client, since a player's own computer moves them. They act for whoever is small there, the server of a world played alone included.

## What Stays as It Is

Dwindle has no number for these, so a small player has them as at full size: health, the harm they deal and take (falls aside), how fast they strike, and how fast they mine. The hand is drawn as large as ever. A length that another mod adds in blocks stays that long, unless that mod asks [`BodySize`](../../heddle/docs/body-size.md).

## The Camera

- **Where the picture begins.** The game draws nothing nearer than 0.05 blocks, which is farther than a small player's walls. Dwindle takes `near` times the way to a ceiling that the head touches, seen in the picture's corner: `near * 0.18 * size / sqrt(1 + t² + (t * aspect)²)`, with `t = tan(view / 2)`, and never more than 0.05. At a sixteenth on a wide screen that is 0.0058 at a view of 70 degrees and 0.0033 at 110. The camera's own near plane, by which the game tells whether the eyes are under water, follows it.
- **From behind** the game feels for walls at the corners of a box 0.1 blocks from the eyes: times the size. The picture begins at `size * min(0.05, near * 0.1 / the same root)`, so that its corners stay inside that box: 0.0031 at 70 degrees, 0.0018 at 110. A full-size player keeps the game's own 0.05, whose corners pass the box from a view of about 80 degrees on.
- **Bob.** As strong as on a full-size walk, times `bob`, in the rhythm of the small player's own steps. The world shifts by their own measure; the hand, which is drawn as large as ever, shifts as ever. Dwindle changes the numbers inside the game's own sway, so what other mods do to it still counts: Immersive Portals stills it beside a portal.
- **Width of the view.** The game narrows the view of who is slow. Dwindle takes its own factor out, so only sprinting and potions change it.
