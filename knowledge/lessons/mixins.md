---
title: "Lessons: Mixins"
summary: "Path-scoped traps in hooks into the game's own code: what a hook at a call can still change, and when MixinExtras puts its hooks in."
kind: reference
status: active
updated: 2026-12-31
covers:
  - suite/**/mixin/**
  - fixes/**/mixin/**
---

# Lessons: Mixins

Loaded on demand when working on matching paths (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). Who else changes a method, and how to look for them, is in [Client Drawing](client-drawing.md). Remove a lesson only with the author's approval.

- **A hook before a call can't change what the call is given:** its arguments were read before the hook runs. Wicket set a player's "last good place" right before the server's `absMoveTo(firstGoodX, ...)`, so somebody with the ground gone from under them was put back on every tick and never fell. Hook the step before (`doTick`, `shift = AFTER`). Unit tests and the build saw nothing, only a fall tried in a client did. (2026-12-31)
- **MixinExtras puts its hooks in after `postApply`:** `@WrapWithCondition` and its like aren't in the class yet when a mixin plugin looks for them there. Wicket's own check counted one as missing and shut its door for the whole run. In Wicket's door take Mixin's own injectors, or have the check leave out those of MixinExtras. (2026-12-31)
