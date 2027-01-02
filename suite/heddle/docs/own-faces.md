---
title: "Heddle Own Faces: Light and Material of Their Own"
summary: "OwnFace (0.39.0): a face of a block in the world with its own light and the material of another block, under Sodium, under a shader pack, and without either."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/client/OwnFace.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/client/FaceHook.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/client/MaterialHook.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/client/PlainFaces.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/compat/sodium/**
  - suite/heddle/src/main/java/dev/acemagex/heddle/compat/iris/**
---

# Faces with a Light of Their Own (0.39.0)

One block can show many small ones, as Dwindle's tiny blocks do. To the game it is still one block, with one light and one name. So a dark room inside it can't be dark, and a shader pack takes its leaves, lamps and metal for whatever the block itself is. `OwnFace` is a face that says both for itself.

## For a Mod

1. The model gives `OwnFace`s from `getQuads`, beside plain faces if it likes.
2. In `ModelEvent.ModifyBakingResult` the mod wraps it: `HeddleClientApi.withOwnFaces(model)`.

| Call | Gives |
|---|---|
| `OwnFace.lit(vertices, direction, sprite, shade, shows, light, open, around)` | A face with its own light and material |
| `OwnFace.showing(face, shows)` | A face that the game lights as usual, with the material of `shows` |
| `still()` | The same face, standing still where a shader pack lets leaves and plants sway |
| `plain()` | The same face for whoever draws it knowing nothing of this |

- **`shows`** may be null: the material of the block that stands there.
- **`light`** holds one value a corner, packed as `LightTexture` does, in sixteenths of a level: lamps and sky apart. It takes the place of the block's light; it is not added to it.
- **`open`** is how much of the light is left in a corner between solid blocks, 0 to 1.
- **`around`** is the light that the game would give. Only the plain version needs it.
- **The vertices hold the undarkened colour and no light** (`UV2` is 0), but for a face that shines by itself: what stands there is the least that it gets.

The faces are made when a piece of the world is built, on the terrain threads. Once they are in the picture, they cost no more than any other face.

## Who Draws It How

| Drawn by | Light | Material |
|---|---|---|
| Sodium | Its own; the darkness of corners where Sodium keeps its own, so shader packs find it there too | The block's own |
| Sodium and Iris, with a shader pack on | The same | That of `shows` |
| Anything else: the game itself, a moving contraption, the cracks of a block being broken | In the colour (`plain()`) | The block's own |

**The plain version is a likeness.** The game then multiplies the colour by the light round the block. The colour carries what is missing from that; a lamp's light goes into the corner's own light and shines at night. Two things are lost: the darkness is fixed at the middle setting of brightness, and light that is stronger than both can't be told apart as lamp or sky.

## How It Works

Both hooks stand in `META-INF/heddle/hooks.properties` and load only when their mod is there.

- **Sodium** (`SodiumFaces`) asks a model for its faces and then a `LightPipelineProvider` for the light of each, in the same order. While a wrapped model is drawn, Heddle's own provider stands in and is taken out again right after. It walks the list beside Sodium and checks each face's first corner, so a face that another mod put in or took out gets the game's light and nothing else. Each terrain thread has its own.
- **The shade by direction** (a ceiling darker than a floor) is the game's, and a shader pack makes its own instead. Iris then has the level say "none" to whoever asks by direction. For a face inside the block Sodium asks by the way it points, and nobody tells it: such a wall was darkened twice, to a third. So Heddle looks at what the level says, and where that is "none" it has Sodium ask by direction.
- **Iris** (`IrisMaterials`) writes a number for the block into every corner, by the shader pack's own list. Heddle has it write the number of `shows`. Nothing of a shader pack is read or changed. A face that stands `still()` is told at most 13 levels of sky while a pack is on: packs tell a plant in a room from one in the wind by that, and a sway made for a whole block would carry a tiny leaf its own length aside.

**When Sodium or Iris has changed:** a hook that no longer fits is logged once and switched off. Without Sodium's every face is a plain one; without Iris's the light stays right and the material is the block's.

Tests: `OwnFaceTest` holds the plain version's sums and that the Sodium hook finds what it reaches into. What a picture looks like is judged by the paired scene in `prototypes/truly-tiny`.
