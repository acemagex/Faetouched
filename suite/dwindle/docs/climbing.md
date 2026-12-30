---
title: "Dwindle: Climbing"
summary: "What a tiny player climbs: ladders and cloth they touch, rough walls they press against; the block tag, the pace, and what the server knows of it."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/tiny/Rough.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/Climbing.java
  - suite/dwindle/src/main/resources/data/dwindle/tags/block/rough.json
depends_on:
  - suite/dwindle/docs/body.md
---

# Climbing

To the game a block with a ladder in it is a ladder from wall to wall. For somebody of 1/32 that is a shaft of thin air 50 bodies wide. So a tiny player climbs what they touch, and more than anybody large can: whatever is rough or woven.

| What | When it holds |
|---|---|
| **Ladders, vines, scaffolding** and whatever else the game calls a ladder | The body is no more than its own width from what is seen of the block, whichever way it goes |
| **Cloth without a body:** wall banners, curtains, ropes in the tag `dwindle:rough` | The same |
| **Rough walls:** blocks with a body in the tag `dwindle:rough` | They press against it: the keys lead into the wall, or up to 45 degrees along it. In a corner either wall will do |

On a rough wall one climbs by walking into it, without a jump. **Sneaking** holds on where one is, as on a ladder. It doesn't take hold by itself, since a wall jump begins with the same key. Letting go of all keys slides down beside the wall, as on a ladder; turning away from it with a key held lets go of it. Who flies or glides climbs no wall.

If another mod says that somebody climbs who stands at no ladder, that counts as ever.

## What Is Rough

The block tag `dwindle:rough` ships with the game's own blocks: logs with their bark, leaves, natural stone and cobble, bricks, earth, wool, carpets, banners. Smooth things are left out: planks, stripped logs, polished stone, glass, metal, ice. A pack adds its own by the same tag, in data or a script.

## How Fast

The number [`climb`](body.md#the-numbers), a quarter as shipped, holds for the way up, down and aside. Up a ladder a tiny player makes 0.59 blocks a second, about as much as they walk; a full-size player makes 2.35. The upward push is worked out from the gravity of the moment, so a change of pace never turns a ladder into a slide. Whatever another mod makes of the speed on a ladder is asked for at full size, and that share of it taken.

## On the Server

A player's own computer moves them and alone knows their keys, so the mixins are the client's ([how each thing follows](body.md#how-each-thing-follows)). The server knows no more than that something climbable is close beside them, on any side. While it is, the fall behind them is nothing: whoever climbs falls no farther than from there.
