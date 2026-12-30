---
title: "Fixes: NeoForge's Cancelled Hits"
summary: "neoforge_cancelled_hits: a hit that a mod cancels no longer stays in the creature's memory; what cancels hits, tests and measured result."
kind: reference
status: active
updated: 2026-12-24
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/neoforge/CancelledHit.java
  - fixes/src/main/java/net/faetouched/fixes/mixin/neoforge/CancelledHitMixin.java
depends_on:
  - fixes/docs/architecture.md
---

# NeoForge's Cancelled Hits

`neoforge_cancelled_hits` runs on both sides.

- **Targets:** `neoforge 21.1.265` and `21.1.268` (the same `LivingEntity.hurt` in both).
- **Problem:** `LivingEntity.hurt` puts a `DamageContainer` on the creature's `damageContainers` stack and returns without taking it off when a mod cancels `LivingIncomingDamageEvent`. Each cancelled hit then stays, attacker included, until the creature unloads. Instinct (a creature stuck under a low roof), Cantrip, Apothic Attributes (dodges), Twilight Forest and Alex's Caves cancel hits; [NeoForge's issue 3793](https://github.com/neoforged/NeoForge/issues/3793) reports 5.9 GB after 62 hours on a server with another mod's cancels. NeoForge mended it for 26.1 only.
- **Fix:** `CancelledHitMixin` wraps the call that posts the event in `hurt`. If the hit was cancelled and its container is still the newest, it comes off. Hits that go on keep theirs.
- **Also changes:** when a listener of one hit deals the same creature a second hit that is cancelled, the first now goes on with its own damage; before, it read the second one's record.
- **Tests:** `CancelledHitTest` runs the mixin's own handler, covers hits inside hits and a stack somebody else already mended, and holds the mixin's target and the fault against NeoForge's own class.
- **Verified on a server** (163 of the pack's jars, 2026-12-24), off and on: 200 cancelled hits left 200 and 0 records; a hit of 4 around a cancelled hit of 1 took 1 and 4 health; an ordinary hit worked in both.
- **Remove when:** NeoForge takes it off itself (`neoForgeStillLeavesACancelledHitOnTheStack` fails then).
