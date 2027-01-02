---
title: "Lessons: Mixins"
summary: "Path-scoped traps in hooks into the game's own code: what a hook at a call can still change, and when MixinExtras puts its hooks in."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/**/mixin/**
  - fixes/**/mixin/**
---

# Lessons: Mixins

Loaded on demand when working on matching paths (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). Remove a lesson only with the author's approval.

- Before hooking a game method, search every jar of the pack, nested ones too, for mixins into it, not only the mods one can think of: Pollard's hook in `GameRenderer.pick` was checked beside five mods, and a reviewer found a sixth, Cut Through, that puts its own hit in the middle of the same method and hands the old one back at its end. Then try both orders of loading, and set a mixin priority where the order matters. (2026-12-25)
- **A hook before a call can't change what the call is given:** its arguments were read before the hook runs. Wicket set a player's "last good place" right before the server's `absMoveTo(firstGoodX, ...)`, so somebody with the ground gone from under them was put back on every tick and never fell. Hook the step before (`doTick`, `shift = AFTER`). Unit tests and the build saw nothing, only a fall tried in a client did. (2026-12-31)
- **MixinExtras puts its hooks in after `postApply`:** `@WrapWithCondition` and its like aren't in the class yet when a mixin plugin looks for them there. Wicket's own check counted one as missing and shut its door for the whole run. In Wicket's door take Mixin's own injectors, or have the check leave out those of MixinExtras. (2026-12-31)
- **A field that other mods' threads read can't be guarded, only left alone:** Wicket put the castle's world into `Minecraft.level` for 5 to 50 ms to close it, with every getter guarded. EMI fills its book on a thread of its own, reads the field itself, and left out 11,500 of 109,000 recipes. Leave such a field with the player's own value and hand the other one on. A test of it needs a thread that reads the field without a pause, by a volatile read (`VarHandle`), since a plain one in a loop may be read once and never again; and it must fail with the old jar first. (2027-01-01)
- **A bare `method = "<init>"` takes only the first constructor of the class:** World Preview makes its levels in the second one, so a hook for it scanned nothing, and the class failed to load in the middle of a run of the whole pack. The build doesn't notice. Write `<init>*` for all of them, or the whole descriptor, and look at the jar with `javap -p -c -s` first. The same holds for any method with overloads. (2027-01-01)
- **Hook the question, not the thing that answers it, where another mod may bring its own answerer:** Immersive Portals gives every client land a store of its own, which extends `ClientChunkCache` and has its own `getChunk`. A hook at the head of the game's `getChunk` loaded without a word and was never asked. `ClientLevel.getChunkSource` is asked whoever wrote the store. Look for classes that extend yours in the pack's jars first, and let a trial call the method from outside: that is what found it. (2027-01-01)
- **Not every speck passes `ParticleEngine.createParticle`:** the crumbs of a blow and of a broken block are made in `crack` and `destroy` themselves (`new TerrainParticle`), and a mixin that makes specks small there never saw them. Only a picture of a tiny player digging showed it. Measure the specks in the scene: `iterateParticles` and `getQuadSize`. (2027-01-01)
