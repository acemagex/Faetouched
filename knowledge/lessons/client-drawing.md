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
