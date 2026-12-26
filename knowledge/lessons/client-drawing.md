---
title: "Lessons: Client Drawing & Hidden-Client Trials"
summary: "Path-scoped traps in drawing blocks under Sodium and Iris, and in trials that drive a hidden client and take pictures."
kind: reference
status: active
updated: 2026-12-25
covers:
  - suite/**/client/**
relates_to:
  - knowledge/lessons/index.md
  - knowledge/lessons/suite-and-testing.md
---

# Lessons: Client Drawing & Hidden-Client Trials

Loaded on demand when working on matching paths (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). Remove a lesson only with the author's approval.

- A step of a trial driver must fail when its effect didn't happen: the tilted-tree trial (CR-9) broke a trunk as a spectator, the game refused it, `destroyBlock`'s answer went unread, and the run ended with "steps failed: 0" and a film of a tree standing still. Read the answer, then look at the world (is the block gone?), and throw if not. (2026-12-24)
- Moving a block model's corners changes its light under Sodium: `SmoothLightPipeline` lights a quad by where its corners sit inside the block's cube, so leaves slanted with a tree were 14% darker on the side away from the lean at 7 degrees (one run, mean brightness of the crown). Compare brightness by number, not by eye, and against the same tree from the same place with the change switched off: two trees side by side differed by 4% only because the camera saw another side of each, while one tree with the switch on and off differed by 0.4% at most. (2026-12-24, 2026-12-25)
- A solid block that is drawn beside its place leaves a hole: the game leaves out every side of a neighbour that a full block covers, so at the foot of Pollard's leaning trunks one looked through the ground into the sky. No server row or unit test showed it, only a close look in a client. Look at the foot, and on a slope, and see `getFaceOcclusionShape`. (2026-12-25)
- Time the rebuild of map sections by the last change of the geometry bytes Sodium holds (its line in the debug screen), not by `hasRenderedAllSections()`: that still says yes for the first frames after `allChanged()`, and a timer that trusted it gave 3 to 127 ms for the same view. Waiting until the renderer was seen busy missed most rebuilds. By the bytes, 30 rebuilds of one wood with shaders lay within about 5% of their medians; without shaders the first ones ran slow, so measure in turns (A, B, B, A). Don't take it from the flight recorder's processor times: `Watch.java` leaves out a thread's first reading, and each `allChanged()` starts new builder threads, so four equal rebuilds read 8.3, 7.5, 1.5 and 6.4 s. In a flight the threads live on, and the figure holds. (2026-12-25)
- Look at a changed block model with smooth lighting off too: Sodium's `FlatLightPipeline` takes the light in front of a face without a side only if the face is aligned with the block or parallel to it. Pollard's slanted trunk took the light inside its own full block, which is 0, and was almost black, while two rounds of pictures with smooth lighting on showed nothing wrong. (2026-12-25)
- A chopped limb of Dynamic Trees can be gone for one frame: the falling piece is drawn from its first client tick on (`isClientBuilt`), the map section without the limb perhaps a frame earlier. In seven films it blinked in the two where the piece arrived in the middle of a tick. Before blaming a change for such a blink, log the tick with every frame and film it several times with the change off. (2026-12-25)
- A ticket for the whole computer (`node tools/headless-test.js whole`) gives up after 240 minutes unless `--wait <min>` says more, and a long line outlasts that: the second tilted-tree run stood third after 3 h 40 min and would have lost its place. Give `--wait` for the line there is, queue the new ticket before ending the old one, and let the script's last line say whether the client ever started ("started pid" in its log), never the exit code alone. (2026-12-24)
- Heddle's `putDrawing` throws when the scene as put already holds that key: from a hover the scene then stops, from a client tick the game crashes. Pollard's two views would have done both (a review of pull request 334), as Stint's trace did in 0.7.2. Put a scene with its picks only, stamp every line with `removeDrawing(key)` and then `putDrawing`, and test that order in a plain test: server rows never see it. (2026-12-24)
- Heddle cancels a held stroke when the pick volume it began on leaves the scene: a view that redraws during a hold must keep that volume's key until the hold ends. (2026-12-24)
- A picture that should show something missing needs a control where it must go missing: the tilted-tree trial's map-section pictures showed nothing lost and proved nothing. The view was reckoned for a field of view of 70, but a flying spectator has 77 (70 times 1.1), so the section was still in view, and at 7 degrees the tree chosen did not reach far enough anyway. Turning one picture's view onto the other in a script found it. (2026-12-24)
- Before hooking a game method, search every jar of the pack, nested ones too, for mixins into it, not only the mods one can think of: Pollard's hook in `GameRenderer.pick` was checked beside five mods, and a reviewer found a sixth, Cut Through, that puts its own hit in the middle of the same method and hands the old one back at its end. Then try both orders of loading, and set a mixin priority where the order matters. (2026-12-25)
