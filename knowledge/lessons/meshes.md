---
title: "Lessons: Meshes & Shapes"
summary: "Path-scoped traps in working out and drawing shapes of our own: pictures on faces, the way a face points, and the world a block to be drawn lies in."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/**/client/**
relates_to:
  - knowledge/lessons/index.md
  - knowledge/lessons/client-drawing.md
---

# Lessons: Meshes & Shapes

Loaded on demand when working on matching paths (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). Light and shader packs are in [Client Drawing](client-drawing.md), a hidden client's pictures in [Client Scenes](client-scenes.md). Remove a lesson only with the author's approval.

- A solid block that is drawn beside its place leaves a hole: the game leaves out every side of a neighbour that a full block covers, so at the foot of Pollard's leaning trunks one looked through the ground into the sky. No server row or unit test showed it, only a close look in a client. Look at the foot, and on a slope, and see `getFaceOcclusionShape`. (2026-12-25)
- **A flat item that hangs in the world or lies in a hand is a line when seen from its edge,** and a creature's own head hides what hangs before it: of Stint's golem the missing flint and the arrows it held could not be told in pictures from two sides, though every check passed (they read what the client knows, not what is seen). Turn such an item to the camera (`180 - camera.getYRot()` about the upright axis), hang it above the head, and look at it from the front and from behind. (2026-12-30)
- **Heddle draws an item (`PropModel.Item`) about the middle of its model:** a pose with `Vec3.ZERO` as its pivot puts it half its size aside. Hand and Hearth drew every laid thing beside its place from the first version on, and no row saw it, since the box to click was right. Give the pivot (0.5, 0.5, 0.5). (2026-12-30)
- **A model's element that stands out of its block (below 0 or above 16) names its `uv`:** without one the game works it out from the place, outside the picture, and shows whatever stands beside it in the atlas. The retting vat's raised lid was red at its top. (2026-12-30)
- **A face whose corners all lie on one edge of the picture shows the picture beside it:** the rim of Anneal's plate took u or v of exactly 0 or 1 for all four corners and drew specks of other textures. Set such a face a little inward. A grid bent into a disc has a second trap: at its four corners both edges run in one line, so the way a point faces comes from the squares' diagonals. (2026-12-31)
- **`Vec3.normalize()` gives zero for anything shorter than 1e-4:** the way a plate's metal faces came from two steps of 0.002, whose product is 4e-6 long, so every mark had no width and good blows would have counted as dents. Divide the steps by their length first. With no build allowed, the same sums in plain Node, the game's limit included, show such a thing at once. (2026-12-31)
- **A client's block entity is not always in the player's level:** Create's `VirtualRenderWorld` says `isClientSide` but is no `ClientLevel`; Immersive Portals keeps one per dimension. Key what is shown by dimension and place; after a respawn show it again (Heddle clears scenes). (2026-12-30)
- **A synced attachment doesn't reach a creature in another dimension seen through a portal:** NeoForge's `ClientPayloadHandler` looks the creature up in `player.level()`, and Immersive Portals' `ClientWorldLoader.withSwitchedWorld` switches `Minecraft.level` only. So a body, a look or a clip sent that way is dropped (`instinct:look` is one). Read in the bytecode of 21.1.268 and 6.0.7, not seen in the game. (2027-01-01)
- **`net.minecraft.client.ScrollWheelHandler` is not in 1.21.1** (a build of Trellis stopped on it): the game counts part steps of the wheel inside `MouseHandler`, and a listener of `InputEvent.MouseScrollingEvent` that cancels it must add them up itself (Trellis's `WheelInput`). (2026-12-31)
- **What a mod draws later in the world doesn't lie on top in the pack:** the game draws a kind (`RenderType`) as soon as another one begins, but ImmediatelyFast gathers everything and draws one kind after the other, in an order of its own. So the dark plate behind Wicket's pictures lay over the gold about them, in the whole pack only. Call `endBatch()` at each change of kind, and draw into a `MultiBufferSource.immediate` of your own: with Iris in and its shaders off, the game's own source may still hold the creatures, and your `endBatch()` would draw them with your matrices. Put ImmediatelyFast into every small client that is for looking. (2026-12-31)
- **`RenderTarget.destroyBuffers()` leaves the game drawing into the window:** it binds framebuffer 0. In `RenderFrameEvent.Pre` the game has just bound its own target, so the solid land of that one picture goes nowhere, and the water, the clouds and all that is drawn later land on the picture before. It lasts one picture, and a shader pack hides it, since it draws into targets of its own. `RenderTarget.resize` does the same whatever the size, and so does `LevelRenderer.resize`, which resizes the outline effect's targets: Wicket 0.7.1 had mended the one and still broke a picture by the other. Ask `GlStateManager.getBoundFramebuffer()` first and bind that again afterwards (Wicket's `Sight.free`), or bind the game's own target once after all your work before a picture (`Doorstep.listen`). (2026-12-31)
- **A step between two pictures is looked at before it gets a cause:** at the end of Wicket's flight one picture differed from the next by 12.5 of 255. The game's dark border and then the hand were found in the code, taken for the cause and mended: they were 2 and 1 of it. Six pictures from around the step showed the real one at a glance, the lake over the castle's walls. Keep such pictures in memory and write them down later (`FlightPart.keep`): saving one halts a hidden client for 0.3 s, and what flashes is gone. (2026-12-31)
- **`ItemInHandRenderer.itemUsed(hand)` lowers the hand only at the next tick's end:** the game draws it between the old height and the new one, so told once it stands there whole for a picture. Tell it at every picture for as long as the hand has to stay below. (2026-12-31)
- **A check that allows as much as the largest step on the way can't see one broken picture** while the eye moves fast: the rush through Wicket's door makes steps of 30 of 255, so clouds over the grass (13) passed. Compare the first picture after such a step with the next one, where nothing moves any more, and fly the faulty jar once to see the check fail. (2026-12-31)

## Colours

- **Bring a colour worked out in OKLab back to the screen at its own hue:** where a channel falls below 0 and is cut off there, the colour turns. Deep yellow came out amber and deep orange red. Take the fullness back until all three channels fit (`FleeceColour.room` in Qualia). (2027-01-01)
- **Try a colour rule on all sixteen dyes, not only on those a picture will show:** orange was not among the six. The game multiplies wool by one colour, so a picture of a white sheep can be given any other without a client. (2027-01-01)
