---
title: "Faetouched Fixes: Mods That Collide at the Start"
summary: "renderer_registration_lock: mods register renderers one after the other, so a start no longer stops now and then in EntityRenderers.register."
kind: reference
status: active
updated: 2026-12-26
covers:
  - fixes/src/main/java/net/faetouched/fixes/mixin/minecraft/EntityRendererLockMixin.java
  - fixes/src/main/java/net/faetouched/fixes/mixin/minecraft/BlockEntityRendererLockMixin.java
depends_on:
  - fixes/docs/architecture.md
---

# Mods That Collide at the Start

`renderer_registration_lock` runs on the client.

- **Target:** `minecraft 1.21.1`.
- **Problem:** the game keeps its creature renderers in a plain map (`EntityRenderers.PROVIDERS`), and its block renderers in another. NeoForge's own registration event fills them on one thread, but some mods call `EntityRenderers.register` from `FMLClientSetupEvent`, which runs for many mods at once. Now and then the map breaks while it grows, and the start stops with `ArrayIndexOutOfBoundsException`, naming whichever mod came second: Zombie Awareness on 2026-12-22, Gravestone `1.0.40` twice on 2026-12-26. That two threads met is inferred from the trace. A lost entry without a crash is possible too; none has been seen.
- **Fix:** two mixins let `register` run for one caller at a time. Nothing but the map's own write happens inside the lock.
- **Tests:** `FixesListTest` holds the record, and the game's start shows both mixins applied. The crash is too rare to call up on purpose, so its absence is no proof.
- **Not covered:** other lists of the game that mods fill in the same event.
- **Remove when:** no mod of the pack registers renderers there any more.
