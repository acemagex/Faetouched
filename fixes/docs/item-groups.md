---
title: "Fixes: Creative Tabs Built Faster"
summary: "neoforge_quiet_tab_event: building a creative tab no longer puts two log lines together for every mod that no log takes."
kind: reference
status: active
updated: 2027-01-01
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/neoforge/QuietTabEvent.java
  - fixes/src/main/java/net/faetouched/fixes/mixin/neoforge/QuietTabEventMixin.java
depends_on:
  - fixes/docs/architecture.md
relates_to:
  - knowledge/technical/hitches.md
---

# Creative Tabs Built Faster

`neoforge_quiet_tab_event` runs on the client.

- **Targets:** `neoforge 21.1.265` and `21.1.268` (both with FancyModLoader 4.0.45).
- **Problem:** each time a world opens, JEI and EMI have the creative tabs built on the drawing thread. For each tab NeoForge tells every mod, at each of five priorities, and `ModContainer.acceptEvent` writes "Firing event for phase" and "Fired event for phase" around every one of these calls. Its log settings let all that is marked `LOADING` through, whatever its level. So both texts are put together in full, and then no log takes them. In 14 recordings of the whole pack this was 42% of the time it takes to build the tabs.
- **Fix:** `QuietTabEventMixin` wraps the one call in `EventHooks.onCreativeModeTabBuildContents`. `QuietTabEvent` hands the event to each mod's bus itself, in the same order, and names a mod that fails as NeoForge does. After a failed start NeoForge's own call runs, which tells no mod anything.
- **Measured:** the building takes half as long. The whole pack was started twice, with the fix off and on, and opened four new flat worlds each time (2027-01-01). The drawing thread built tabs for 1,855 ms with the fix off (346 to 636 ms a world) and for 928 ms with it on (149 to 288 ms). JEI's own clock for its item list says the same: 1,662 and 837 ms. Both times there were 86 tabs, 14,326 stacks and 108,830 recipes.
- **Also changes:** the two lines are missing for this event at every log level, and the error line comes from `faetouched_fixes` instead of `ModContainer`.
- **Tests:** `QuietTabEventTest` has NeoForge's own `acceptEvent` and the fix tell the same mods, and compares the order, the error and who is told after it. It also holds the mixin's place and the two lines against NeoForge's classes.
- **Not covered:** other events that go through `ModLoader.postEvent`. They are posted at the start, not in every world.
- **Remove when:** NeoForge writes the lines no more (`neoForgeStillWritesTheLinesAndPostsInTheOnePlace` fails then).
