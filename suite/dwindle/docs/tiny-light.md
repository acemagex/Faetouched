---
title: "Dwindle: Light on Tiny Blocks"
summary: "How light falls on tiny blocks, tiny players and their torches, with a shader pack and without; what that costs, and what can't be as at full size."
kind: spec
status: active
updated: 2027-01-02
covers:
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/rules/Flood.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/TinyLight.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/TinyEyes.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/Torches.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/compat/lambdynlights/**
---

# Light on Tiny Blocks

**The aim:** a tiny player in a tiny room sees what a large one sees in the same room of real blocks. To the game a real block has one light and one name. So a closed tiny room would be as bright as the garden, and a shader pack would take tiny leaves, lamps and copper for one and the same thing.

## Where the Light Comes From

`Flood` spreads light from tiny block to tiny block as the game does from block to block: one level less for each, straight down from the sky without loss, none through what is solid. What comes in at the sides is the light that the large world has there. So a tiny room in the shade of a real tree, in a real cave or beside a real torch starts from that.

- **Across real blocks:** it looks at all 26 about the one that is drawn. A hall through several of them has no seam, and a wall at the edge of the next one darkens the corner here.
- **Corners** take the light of the open tiny blocks before them, and get darker by each solid one.
- **Small pieces** shine but stop no light.
- **A tiny lamp** lights the large world too, with a quarter of its strength (the maintainer's choice, 2027-01-01). That glow is taken out again before the large world's light comes in, or the outer walls of its own house would shine.
- **The large world's light** stops at a side that solid tiny blocks fill, all 256 of them. The block state says so for each of the six, since the game works out light where no block entity can be asked.
- **What is left of [a carved block](tiny-carving.md)** keeps the game's light on its outer sides, so it can't be told from its neighbours. The cuts have the light that falls into them.

## Who Is Lit by It

| What | How |
|---|---|
| The tiny blocks | Each face with its own light and its own corners, as an `OwnFace` of [Heddle's](../../heddle/docs/own-faces.md) |
| Players, creatures and things among them, and the hand | By the light of the tiny block that their eyes are in |
| Chests | By the light of theirs |
| A torch in a hand | The game gives it no light. Where LambDynamicLights does, `Torches` puts it into the tiny block where its carrier stands. From there it lights the room, fades twice as fast as a torch on the wall, as at full size, and stops at walls |
| The item, in a hand or in the bag | By its lamps within and by whoever carries it |

**A torch in a tiny hand lights the tiny room, and outside only the ground close by,** just as a real torch does for a big player (the maintainer's choice, 2027-01-01). The second half is LambDynamicLights' and the shader pack's own doing, so it is [Faetouched Fixes](../../../fixes/docs/small-players.md#a-torch-in-a-small-hand-client) that shortens it. Without that mod the torch shines as far as anybody's.

## With a Shader Pack and Without

**Without one** the picture is the game's own: light, hour and brightness setting work on tiny faces as on real ones.

**With one** the pack is told what each face is: its block by name, its light from the sky and from lamps apart, the darkness in its corners. So tiny lamps, copper, grass and water-clear glass look as the pack draws them at full size. A pack darkens sides by the way they face in its own manner, so the game's own shade is left out. Nothing of a pack is read or changed, and none is needed.

**Tiny leaves and plants stand still.** A pack lets them sway by lengths of the large world, and a tiny leaf would be carried its own length aside.

**Without Sodium or Iris,** or when one of them has changed, the darkness goes into the colour of the faces instead: close to right, but fixed at the middle setting of brightness.

## What It Costs

The light is found where the faces are made, on the threads that build the terrain, and both are kept together. A change next door asks for the light again. Only where it comes out different are faces made anew. What stands still costs nothing in a picture: over 102 ticks no face was made and no light looked for. In the paired scene one making takes 1.6 ms with its light, about 1,200 faces; without light from tiny block to tiny block (0.10.0) it took 1.4 ms. There are more makings, 48 in place of 34, since a neighbour whose light changes is made again. Somebody who walks through a tiny room with a torch has it made anew with each tiny block they pass.

## What Can't Be as at Full Size

| What | Why |
|---|---|
| The sun lays no patch on the floor behind a tiny window, with a shader pack | A pack finds sun and shade by a picture of the land as the sun sees it. One point of that picture is about as wide as the window |
| Tiny things throw no shadow on the ground, or a blurred one, with a shader pack | The same |
| Without a shader pack, nobody has the round shadow under their feet on a tiny floor | The game lays it on whole real blocks alone |
| Real grass about a tiny torch stays nearly dark | A real block has one light for all of it, and a tiny lamp gives the large world a quarter |
| A torch in a tiny hand reaches two blocks outside, not half a one | The same: with less the light would jump from block to block |
| With a shader pack, a torch in a tiny hand lights the floor at its feet less (about three quarters), and the far end of the room a little more | The pack reckons from the eyes, in large blocks, and to it all of a tiny room is equally near. So it is told of less light, which is right for the middle of the room |
| Real blocks beside tiny ones show sixteen times as large pixels | They are as large as they are; only their light is shared |

**How it is checked:** `FloodTest` holds the spreading, `OwnFaceTest` in Heddle what becomes of it without Sodium. The paired scene of `prototypes/truly-tiny` (`run.js --lights`) builds the same rooms of real and of tiny blocks and photographs both from the same place, with the shader pack and without.
