---
title: "Lessons: Client Drawing & Hidden-Client Trials"
summary: "Path-scoped traps in drawing blocks under Sodium and Iris, and in trials that drive a hidden client and take pictures."
kind: reference
status: active
updated: 2026-12-24
covers:
  - suite/**/client/**
relates_to:
  - knowledge/lessons/index.md
  - knowledge/lessons/suite-and-testing.md
---

# Lessons: Client Drawing & Hidden-Client Trials

Loaded on demand when working on matching paths (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). Remove a lesson only with the author's approval.

- A step of a trial driver must fail when its effect didn't happen: the tilted-tree trial (CR-9) broke a trunk as a spectator, the game refused it, `destroyBlock`'s answer went unread, and the run ended with "steps failed: 0" and a film of a tree standing still. Read the answer, then look at the world (is the block gone?), and throw if not. (2026-12-24)
- Moving a block model's corners changes its light under Sodium: `SmoothLightPipeline` lights a quad by where its corners sit inside the block's cube, so leaves slanted with a tree were 14% darker on the side away from the lean at 7 degrees (one run, mean brightness of the crown). Compare brightness against an upright control in the same picture, not by eye. (2026-12-24)
- A ticket for the whole computer (`node tools/headless-test.js whole`) gives up after 240 minutes unless `--wait <min>` says more, and a long line outlasts that: the second tilted-tree run stood third after 3 h 40 min and would have lost its place. Give `--wait` for the line there is, queue the new ticket before ending the old one, and let the script's last line say whether the client ever started ("started pid" in its log), never the exit code alone. (2026-12-24)
- Heddle's `putDrawing` throws when the scene as put already holds that key: from a hover the scene then stops, from a client tick the game crashes. Pollard's two views would have done both (a review of pull request 334), as Stint's trace did in 0.7.2. Put a scene with its picks only, stamp every line with `removeDrawing(key)` and then `putDrawing`, and test that order in a plain test: server rows never see it. (2026-12-24)
- Heddle cancels a held stroke when the pick volume it began on leaves the scene: a view that redraws during a hold must keep that volume's key until the hold ends. (2026-12-24)
- A picture that should show something missing needs a control where it must go missing: the tilted-tree trial's map-section pictures showed nothing lost and proved nothing. The view was reckoned for a field of view of 70, but a flying spectator has 77 (70 times 1.1), so the section was still in view, and at 7 degrees the tree chosen did not reach far enough anyway. Turning one picture's view onto the other in a script found it. (2026-12-24)
