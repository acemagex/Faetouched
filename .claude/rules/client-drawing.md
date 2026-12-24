---
paths:
  - "suite/**/client/**"
---

<!-- Generated from knowledge/lessons/client-drawing.md by tools/agents-rules.js; edit knowledge/lessons/client-drawing.md instead. -->

# Lessons: Client Drawing & Hidden-Client Trials

Loaded on demand when working on matching paths (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). Remove a lesson only with the author's approval.

- A step of a trial driver must fail when its effect didn't happen: the tilted-tree trial (CR-9) broke a trunk as a spectator, the game refused it, `destroyBlock`'s answer went unread, and the run ended with "steps failed: 0" and a film of a tree standing still. Read the answer, then look at the world (is the block gone?), and throw if not. (2026-12-24)
- Moving a block model's corners changes its light under Sodium: `SmoothLightPipeline` lights a quad by where its corners sit inside the block's cube, so leaves slanted with a tree were 14% darker on the side away from the lean at 7 degrees (one run, mean brightness of the crown). Compare brightness against an upright control in the same picture, not by eye. (2026-12-24)
