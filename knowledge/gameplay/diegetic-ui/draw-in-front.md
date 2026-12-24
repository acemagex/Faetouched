---
title: "Drawn in Front: What the Ring Needs From Heddle"
summary: "Specification for Heddle 0.27: a scene that nothing in the world covers, how it looks at night and under a shader pack, and what a wall does."
kind: proposal
status: draft
date: 2026-12-24
updated: 2026-12-24
depends_on:
  - knowledge/gameplay/diegetic-ui/fan.md
  - suite/heddle/docs/scenes-props-and-drawings.md
relates_to:
  - suite/helve/docs/fans.md
  - reference/research/2026-12-24-in-world-interfaces.md
---

# Drawn in Front: What the Ring Needs From Heddle

The author chose on 2026-12-24 that the garden's [ring](fan.md) stands in the world and is drawn in front: grass and blocks never cover it. Heddle draws scenes among the blocks today, so it needs one addition. It is meant as Heddle 0.27, after 0.26. [Helve](library.md) is its first user.

**The addition:** a mod can ask, for a whole scene, that it is drawn in front of the world. Everything else about the scene stays: the same place, size and perspective, the same put and remove, the same picking. A scene that doesn't ask looks as before. How the switch is written is Heddle's to choose. Only the client needs it: Helve makes the ring's scene there and never sends it.

**What must work in front:** props with an item, a block or a model of the mod's own, see-through ones too, and texts with their backing. Bodies, ribbons, meters, decals, GeckoLib models and props backed by an entity need not. Write down what happens to them.

# What Must Be Behind It

| In the world | The ring |
|---|---|
| Blocks, plants, leaves, glass, water | In front |
| Creatures, players, dropped items, block entities | In front |
| Rain, snow, clouds, particles, fog | In front |
| Other scenes of Heddle's, its cues and outlines, and the game's outline of the block looked at | In front |
| The player's own hand and what it holds | Either way. Write down which |
| The outline of a glowing creature, which the game lays over the finished picture | Either way. Write down which |
| Everything on the screen: crosshair, Helve's words, the garden's row, open menus | Behind them, as today |

**Within the scene** things cover each other by their distance: a choice stands before its dark sheet, and its price before both. Two scenes in front do so between them too.

**The dark sheet is a thin plate,** a see-through prop with a model of Helve's own, so Heddle needs no new kind of drawing. It does need another order than today's, where a see-through prop hides whatever is drawn behind it later: first solid props, then see-through ones from the farthest to the nearest, then texts.

**Only the ring is in front.** The bed and the creatures behind a wall stay hidden, so it is no way to see through walls.

# A Wall Between the Player and the Bed

- **The ring is drawn over the wall,** whole and as bright as ever, like over grass. It isn't cut off, faded or outlined.
- **It stays where it opened,** even if that is inside the wall or behind it. Coming nearer to the eye is no longer needed, and Helve drops it.
- **It can still be picked.** Helve finds the choice from the crosshair and the ring's plane and asks no block, and the server checks distance, not sight.
- **A wall doesn't close it.** The [rules there are](fan.md#picking) do that, such as two blocks of walking or half a second of looking away.
- **It can't be opened through a wall by a click on a tile,** since the game's click stops at the wall.
- **Nobody else sees it,** through a wall or otherwise.

# How It Looks

| | Must |
|---|---|
| **Night, caves, shade** | As bright as at noon. Heddle's text is always fully lit, but props take the light of their spot, so a prop needs full light as a choice |
| **Grey choices** | A prop at alpha 0.35 before a dark sheet shows the sheet through it. Today it would be a hole to the world |
| **Shader pack** | White words on a `0xC0101010` sheet keep a contrast of 4.5 to 1, and nothing behind shows through that sheet more than without shaders |
| **No shader pack** | Every graphics setting, "Fabulous!" included |
| **Camera** | It stands still in the world while the player walks and the view bobs, and swings with it as blocks do |

The pack has one shader pack, Complementary Reimagined 5.6.1. A second one of another kind should be tried too; installing it is the author's or the delegating session's call.

# How It Could Be Done

Two ways. Either is fine if it passes the checks.

| | 1. After the whole level (try first) | 2. Squeezed depth, as tried |
|---|---|---|
| **How** | At `AFTER_LEVEL`, with the depth buffer cleared, through a buffer source of Heddle's own | At `AFTER_TRANSLUCENT_BLOCKS`, between `glDepthRange(0, 0.1)` and `glDepthRange(0, 1)` |
| **Known** | Read in the code, not tried: Iris draws its last pass inside `LevelRenderer.renderLevel` (`finalizeLevelRendering`), and the game calls `AFTER_LEVEL` after that | Works in a real client over stone, leaves and grass, with and without Iris |
| **For it** | The shader pack is done, so it should neither dim the ring nor lay leaves over it. Water, creatures and rain are drawn already, and fog is off | Proven |
| **Against it** | Other mods that draw at this stage and read the depth. The game itself clears it right afterwards, for the hand | With Iris the words and a chest came out dimmer, and leaves showed faintly through both. Particles, rain and clouds come later, and the level's fog falls on the ring |
| **The hand** | Without shaders before the ring, with Iris behind it | Not tried |

Traps for both ways, found by the trial:

- A sheet behind words is drawn first and in a batch of its own, the letters a little nearer.
- An enchanted item needs the glints' own buffers, or the client crashes.
- The depth range is global: set it back in a `finally`. The same goes for any other state that is changed.

Traps for the first way, read in the code:

- **The camera's turn is gone by then.** Put the event's model view matrix on the model view stack, and take it off in the `finally`. With shaders it also holds the view's bobbing, without them the projection does, so one setting can look right while the other is wrong.
- **"Fabulous!" has already merged its layers.** A grey item and one like glass are drawn into the game's layer for items, which then never shows. Draw them into the main picture. Iris turns "Fabulous!" off while a shader pack is on.
- **Portals call this stage too.** Immersive Portals draws each portal view with the whole of `GameRenderer.renderLevel`, without shaders in the middle of the player's own view. In a portal's view neither draw nor clear the depth, or water, rain and particles outside show through walls. A portal may lead into the same dimension, so comparing levels isn't enough: compare the camera's place with the player's eye too, as Helve's `WordsDraw.world` does.

# Also Needed

- **A failure stops as little as today.** A prop that throws is left out by itself, and the state is set back.
- **Immersive Portals is installed.** The ring shows in the player's own view of their level, never a second time through a portal.
- **Cost:** nothing while no scene is in front. With nine enchanted items, nine sheets and nine prices, give the time per frame beside the same scene drawn as today.
- **A command,** such as `/heddle test draw front`, that shows a small ring with one enchanted item, one block, one grey item, sheets and words. The author can look at it without a garden.
- **Not needed:** single props or labels in front, a fade, an outline seen through walls, VR.

# Checks Before Release

Pictures from a hidden client: without shaders on "Fancy" and on "Fabulous!", and with Complementary Reimagined. Each beside a control drawn as today:

| | Scene | Passes when |
|---|---|---|
| 1 | Noon, behind stone, leaves and tall grass | All of the ring is seen |
| 2 | Midnight, no lamp | As bright as in 1 |
| 3 | Behind water, and with the eye under water | All of it is seen |
| 4 | A creature before it, and one walking through it | All of it is seen |
| 5 | Rain and particles | All of it is seen |
| 6 | A wall half a block from the eye | All of it is seen |
| 7 | An item held in each hand | No flicker; which one is in front is written down |
| 8 | The grey item and the enchanted one | The sheet shows behind both |
| 9 | A portal in sight, once into another dimension and once into the same | One ring, no crash, and water, rain and particles round the portal as in the control |
| 10 | An ordinary scene and a cue in the same picture | They look as in the control |
| 11 | Turning, and walking with view bobbing on | The ring keeps its place against the blocks |

For the shader pack's row, measure the words' and the sheet's colours in pictures 1 and 2.

# Then in Helve

After Heddle 0.27, a small change: the ring's scene asks to be in front and fully lit, no longer comes nearer, and gets a dark sheet behind each choice, a ✖ on grey ones and a price under each. The sheets' colour, the sizes and the ✖ are placeholders.

**Check there:** with a wall half a block from the eye, a choice is picked through it.

**If both ways fail under a shader pack,** the ring drawn flat on the screen is built already ([`flattened()`](../../../suite/helve/docs/fans.md)). Changing to it is the author's decision.
