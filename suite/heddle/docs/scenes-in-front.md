---
title: "Heddle Scene Looks: in Front, Lit, Tinted"
summary: "SceneLook: a scene nothing covers, props in full light, a tint and an alpha that change while shown; what goes in front, order, portals, cost."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/client/SceneLook.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/client/FrontDraw.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/client/FrontPass.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/client/TintDraw.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/client/TintBook.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/client/FaceSort.java
depends_on:
  - suite/heddle/docs/scenes-props-and-drawings.md
---

# Scenes in front of the world (0.27.0)

For mod authors. A [scene](scenes-props-and-drawings.md) stands among the blocks: grass covers it, and night darkens its props. A menu that stands in the world should be seen whole. Ask for it when you put the scene:

```java
HeddleClientApi.scenes().put(MY_SCENES, scene, SceneLook.FRONT);
```

| `SceneLook` | Means |
|---|---|
| `front` | Drawn over the finished world. Its place, size and perspective stay, and so do put, remove and picking |
| `bright` | Its props are drawn in full light, at night as at noon. A text always is |
| `tint`, `alpha` (0.33.0) | A colour laid over all its props, and how much of them is seen: [A tint](#a-tint-0330) |

`SceneLook.USUAL` is neither, and is what `put(id, scene)` asks for. `SceneLook.FRONT` is both; `new SceneLook(false, true)` lights a scene that stays among the blocks. **Each put asks anew:** a put without a look takes the scene back among the blocks. `SceneHandle.look(look)` changes it while the scene is shown (0.33.0). The look is this client's alone, neither stored nor sent.

## A tint (0.33.0)

A scene's props can wear one colour and fade together, on this client alone, and both may change while they are shown:

```java
SceneLook ghostLook = new SceneLook(false, true).withTint(0xB28DB4FA);
SceneHandle ghosts = HeddleClientApi.scenes().put(MY_SCENES, scene, ghostLook);
ghosts.look(ghostLook.withAlpha(pulse));   // each tick or frame: no new put, the props stay as they are
```

- **tint** is laid over the prop's own texture, as a `TINT` drawing is over its surface: the alpha of the argb is its strength, 0 for none and 255 for the bare colour in the prop's shape. A dark block and a pale one come out in the same hue. It is laid on before the light, so a prop in the dark is dark; `bright` shows the colour as it is. A shader pack lights it in its own way: with Complementary Reimagined full light is warm at night, and a pale blue turns pinkish there.
- **alpha** counts times each prop's own. A scene without a tint at alpha 1 is drawn exactly as before.
- It works for blocks, items, models of your own and GeckoLib models. An enchanted item loses its glint. Drawings and texts keep their own colours, and a prop that is a real entity its own look.
- A scene holds 64 props. For more, put a second scene in the same look: the faces of both are sorted together.
- 256 colours at a time hold on one client. One that changes with every frame is fine.
- **See-through props behind each other** show through each other, with a shader pack and without: Heddle draws the faces of all tinted props among the blocks from the farthest to the nearest, over all scenes. So the more of them lie behind each other, the stronger the colour. Faces that cross each other can't be ordered.
- **Ghosts without a tint are not in order under a shader pack.** The game sorts those itself, but reads each corner in steps of 52 bytes where Iris 1.8.14 has made it 54. The order is then left to chance, and of two ghosts the one behind may be missing.

## What goes in front

| In a scene in front | Drawn |
|---|---|
| Props with an item, a block or a model of your own, see-through ones and those with an `alpha` too | In front |
| Texts with their backing | In front |
| Ribbons, marks, decals, meters, bodies of cells | Among the blocks, as ever |
| A prop drawn by its GeckoLib model | Among the blocks; in full light if asked. Without GeckoLib its block model stands in, in front |
| A prop that is a real entity | Among the blocks, by its own renderer and in its own light |
| The outline of what is hovered | Among the blocks |

Everything in the world is behind it: blocks, water, creatures, particles, weather, clouds, other scenes, cues and outlines. Everything on the screen is before it. Two cases go either way:

- **The player's own hand** is before it without a shader pack, and behind it with one, since Iris draws the hand within the level.
- **The outline of a glowing creature** is laid over it by the game.

**A wall doesn't hide such a scene, but still stops [picking](scenes-picking-and-effects.md)**, as for any scene: a volume behind the nearest block or creature under the crosshair isn't hit. A menu that must answer through a wall has to test the player's look itself, or stand nearer. A mod that wants the wall to hide its scene has to ask the world.

## The order within

Things in front cover each other by their distance, those of several scenes too. Drawn are first what is solid, then what is see-through from the farthest to the nearest, then the texts from the farthest to the nearest.

- **A sheet behind a thing** is a see-through prop with a thin model of your own. A grey item (`alpha` 0.35) before it shows the sheet through itself.
- How far a see-through prop is goes by the middle of what it draws. Give each thing a sheet of its own size: before one wide sheet, a grey item far off its middle may count as the farther one, and then shows the world instead of the sheet.
- A text behind a see-through prop is hidden by it. Put texts before.

## Where it is not drawn

A portal's view (Immersive Portals) is a world drawn within the player's own. A scene in front is drawn in the player's own view only, first person or not: the one drawn by the camera the frame began with. A view from outside that itself crosses a portal is drawn by the portal mod, and shows none.

## When something fails

As for [any scene](scenes-props-and-drawings.md#when-something-fails-0241): a prop that throws is left out by itself. If it drew well before and throws halfway, the scenes in front miss that one frame, or part of it. A text that throws stops its own scene. Only if five frames in a row break with nobody to blame do all scenes then in front stop until they are removed; the log says so.

## How it is drawn, and what it costs

At NeoForge's `AFTER_LEVEL`, after every other mod's listener there. The level is finished by then, a shader pack's last pass included, so a pack neither tints the scene nor lays anything over it. Heddle clears the depth, as the game does right afterwards for the hand, and draws into the picture itself, on "Fabulous!" too. The sheet behind a text is the screen's plain one here (`RenderType.gui()`): Iris gives the game's text background the pack's own shader at any time, and once the level is finished nothing of that is seen.

While no scene is in front it costs a look at the list of scenes. Each prop is written twice if any part of it is see-through, which flat items are. Measured on a Ryzen 7 9700X, the processor's part of a frame, the middle one of 240, for nine enchanted swords with nine sheets and nine prices:

| Graphics | In front | The same among the blocks |
|---|---|---|
| Fancy | 0.50 ms | 0.22 ms |
| Fancy with Complementary Reimagined | 0.56 ms | 0.35 ms |
| "Fabulous!" with ImmediatelyFast | 0.40 ms | 0.19 ms |

## Look at it

Under the [test switch](testing.md#4-in-game-test-switch):

| Command | Shows |
|---|---|
| `/heddle test draw front` | A small ring in front: an enchanted sword, a block and a grey apple, each before a dark sheet and over a price |
| `/heddle test draw front usual` | The same among the blocks, to compare |
| `/heddle test draw front nine [usual]` | Nine enchanted swords with nine sheets and nine prices, for the cost |
| `/heddle test draw front cost` | What both kinds of scene took in the last frames, in milliseconds: the processor's part |
| `/heddle test draw clear` | Takes it away |
