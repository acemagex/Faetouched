---
type: Proposal
title: Faetouched Fixes, the next candidates
description: Adopted in part (2026-11-29): the first two became B-082, Faetouched Fixes 1.2.0. Every problem the pack has recorded, crash reports and recent logs included, sorted by whether a patch in Faetouched Fixes is the right tool (2026-11-29). Three are ready to build: the intermittent cardboard-helmet launch crash (drop a Registrate listener added twice), EMI Accelerator's cache missing KubeJS and MBD2 registrations (hash the registries too), and an optional switch for Apothic Attributes' built-in 5% crit chance. Four more wait on a decision or a cause; the rest are config, data or noise. Builds nothing.
tags: [compat, faetouched-fixes, crashes]
status: draft
verdict: adopted
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-18T21:17:29Z }
mods: { faetouched_fixes: "1.16.0", azimuth: "1.4.10", create: "6.0.10", apothic_attributes: "2.11.0", placebo: "9.9.4", lithium: "0.15.4+mc1.21.1", dynamictrees: "1.7.2", structure_generation_improver: "2.1.3", yungsapi: "1.21.1-NeoForge-5.1.9" }
sources:
  - id: crashes
    resource: ../../../minecraft/crash-reports/
    title: The 45 crash reports, 2026-01-03 to 2026-11-28 (read 2026-11-29)
  - id: logs
    resource: ../../../minecraft/logs/
    title: latest.log and the four logs before it, 2026-11-28 and 2026-11-29
  - id: neo
    resource: ../../../../../libraries/net/neoforged/neoforge/21.1.265/neoforge-21.1.265-universal.jar
    title: NeoForge 21.1.265, ClientExtensionsManager.register (javap, 2026-11-29)
  - id: registrate
    resource: ../../../minecraft/mods/create-1.21.1-6.0.10.jar
    title: Create 6.0.10, nested Registrate-MC1.21-1.3.0+67, OneTimeEventReceiver (javap, 2026-11-29)
  - id: azimuth
    resource: ../../../minecraft/mods/azimuth-1.4.10.jar
    title: Azimuth 1.4.10, mixin.fix.RegistrateOTERFix (javap, 2026-11-29)
  - id: emiacc
    resource: ../../../minecraft/mods/emi_accelerator-1.1.4.jar
    title: EMI Accelerator 1.1.4, util.EmiStackCache.computeModHashBytes (javap, 2026-11-29)
  - id: placebo
    resource: ../../../minecraft/mods/Placebo-1.21.1-9.9.4.jar
    title: Placebo 9.9.4, patreon.WingsManager and TrailsManager (javap, 2026-11-29)
---

# The question

[Faetouched Fixes](/mods/faetouched_fixes.md) is the place for pack-specific Java patches ([decision 0017](/decisions/0017-faetouched-fixes.md)). This sweep went through every problem the pack has recorded (the Mod concepts' known issues and open questions, decisions, systems, the backlog, the log), the 45 crash reports and the last five game logs, and asks of each: is a patch the right tool, and is it safe to build? The two fixes already built (`caelus_flight_gate`, `createbetterfps_sodium_push`) are left out.

The bar for a patch, from the decision: a config, KubeJS script or datapack can't reach the problem; the fault is in a named class or method; and the patch is small enough to gate to the tested versions and remove when upstream fixes it.

# Ready to build

## 1. `registrate_listener_dedupe`: the cardboard-helmet launch crash

- **Problem:** five launches crashed at startup (2026-10-27, 2026-11-20 twice, 2026-11-21 twice) with `IllegalStateException: Duplicate client extensions registration for create:cardboard_helmet`. Each was fine on the next try.[^crashes] It is the pack's most frequent crash.
- **What the reports show:** both registrations are `CardboardArmorStealthOverlay`, two different instances of the same class, so Create's whole client-extension batch ran twice. NeoForge's `ClientExtensionsManager.register` throws on any second `put` for the same item.[^neo]
- **Cause, as far as it's known** ([Azimuth](/mods/azimuth.md) "Known issues"): Azimuth's mixin `fix.RegistrateOTERFix` replaces Registrate's one-time flush of its queued mod listeners with a flush per registrate. It tracks flushed registrates in an unlocked `HashSet` and never clears the queue. Every flush passes the queued listeners to `OneTimeEventReceiver.addListener(IEventBus, EventPriority, Class, Consumer)`, so a second flush re-adds the same `Consumer` objects.[^registrate][^azimuth] Removing Azimuth isn't possible: [Bits n Bobs](/mods/bits_n_bobs.md) requires it.
- **Patch:** a cancelling inject at the head of Registrate's `OneTimeEventReceiver.addListener`. It keeps a synchronized identity set of (event bus, listener) pairs and drops a pair it has already seen, logging `Dropped duplicate Registrate listener for <event>` once per drop.
  - It doesn't touch Azimuth's mixin. Patching another mod's mixin is fragile, and the prototype in `prototypes/azimuth-oter-fix/` is a jar edit for upstream, not a mixin.
  - It covers any path that hands the same listener object over twice, whatever the threading. It doesn't cover a listener made twice. If the crash came back with no drop logged, that would prove the cause is elsewhere.
- **Gate:** `create` `6.0.10` and `azimuth` `1.4.10`. Registrate is nested in Create, so Create's version pins Registrate 1.3.0+67. Client and server: the queue is shared.
- **Test:** no crash, and no new warnings at launch. Every launch with a drop line in the log is a launch that would have crashed or been at risk. The crash came in about 5 of the launches between 2026-10-27 and 2026-11-21, so one clean launch proves little. The log line is the evidence.
- **Remove when:** Azimuth fixes its mixin, or the author's upstream patch lands.
- **Cost:** one mixin and a small helper class, plus a unit test for the dedupe set. About an hour.

## 2. `emi_accelerator_registry_key`: EMI missing KubeJS and MBD2 items

- **Problem:** EMI Accelerator keys its cache on a SHA-256 of the sorted mod list only. Items or blocks registered without a mod change (KubeJS startup scripts, MBD2 machine files) stay missing from EMI until `/emiacc reload --force` ([EMI Accelerator](/mods/emi_accelerator.md); a lesson in `lessons.md`). The pack adds content this way all the time.
- **Patch:** a `@ModifyExpressionValue` on the joined mod-list string in `EmiStackCache.computeModHashBytes()`. It appends a digest of every item and block registry key. Then any new or removed registration changes the key and rebuilds the cache once.[^emiacc]
  - Registries are frozen before EMI reloads, so the digest is stable from launch to launch while nothing changes.
- **Gate:** `emi_accelerator` `1.1.4`, client only.
- **Test:**
  - add a KubeJS startup item;
  - launch;
  - it shows in EMI with no `/emiacc reload`;
  - the next launch still uses the cache: launch time stays short, and the log says the cache was hit.
- **Remove when:** EMI Accelerator keys on registries itself.
- **Cost:** one mixin, about an hour. Lets a lesson retire.

## 3. `apothic_crit_switch`: the built-in 5% crit chance (optional)

- **Problem:** Apothic Attributes gives every hit by any living attacker a 5% chance of 1.5x damage, in `AttributeEvents.apothCriticalStrike`, with no config key ([Apothic Attributes](/mods/apothic_attributes.md) "Open questions").
- **First, without Java:** add the damage types to the `apothic_attributes:cannot_critically_strike` tag, or zero the `crit_chance` base. Both are untested.
- **Patch, if those fall short:** a toggle that skips the base roll and keeps gear crit bonuses.
- **Gate:** `apothic_attributes` `2.11.0`.
- **Decision needed:** whether the author wants the 5% gone at all. It's a design call, so it's listed last.

# Worth a patch once something is decided or known

- **Dynamic Trees growing into structures:** `JoCode.isFreeToSetBlock` lets branches overwrite logs and leaves, so trees fuse into the fae treehouse village and other log-built structures ([Dynamic Trees](/mods/dynamictrees.md); upstream issue 493).
  - Try first: a `lithostitched:in_structure` filter on DT's placed feature (data only).
  - A patch, adding a structure check through the `WorldGenLevel`'s structure manager, is the fallback. Medium size, and on a worldgen thread.
- **SGI with YUNG's API:** SGI's `createNoiseChunk` wrapper fails the `instanceof` check in YUNG's `NoiseChunkMixin`, so YUNG structures in SGI chunks lose their noise-chunk link. A piece with `aquifer_override`, which the treehouse village plans, could then crash ([SGI](/mods/structure_generation_improver.md)).
  - A patch would unwrap SGI's wrapper before YUNG's check.
  - Build it only if the village keeps `aquifer_override` and a test world shows the problem. Untested today.
- **EMI Accelerator cache save errors:** each launch logs about 109 "Unregistered holder" errors for `alexscaves:jelly_bean`, and 11 to 33 for the three potion items, while saving the cache.[^logs] Those stacks are probably left out of the cache. The cause is unknown: read the save code before deciding.
- **Network Protocol Error disconnects** (a chunk packet's `PalettedContainer.read` fails, last reported 2026-11-22; [Streams Reflowing](/mods/streamsreflowing.md), [C2ME](/mods/c2me.md)): config tests are still running. A patch needs the cause first.

# Not patch material

- **Lithium with Mantle** (crash 2026-11-27): Lithium's `FlowingFluidMixin` clashes with Mantle's access transformer ([Lithium](/mods/lithium.md)). Lithium's mixins can be turned off only through `lithium.properties`, so a pack mod can't fix it. Mantle and Ceramics are off. Lithium 0.15.5 has the fix on its branch, but 0.15.4 was still the newest NeoForge release on Modrinth on 2026-11-29.
- **Placebo's Patreon lists:** Placebo fetches two text files from GitHub on every client launch, on background threads (`WingsManager.init`, `TrailsManager.init`), with no config key.[^placebo] Cancelling them is a two-line patch, but they cost nothing visible. Worth it only if the author wants no network calls at launch; Citadel does the same.
- **C2ME's density function compiler** (crash 2026-11-20): handled in data, since pack density functions use only vanilla types ([worldgen rules](../../../.claude/rules/worldgen.md)). Patching a bytecode compiler isn't small.
- **Recipe and loot parse errors** (Dramatic Doors' BWG doors, Beautify loot tables, Supplementaries, Bells and Whistles, Just Enough Breeding, Cosmetic Armours) and the **Dynamic Trees add-on warnings**: these are data. KubeJS recipe removal or a datapack override covers what matters; the rest is log noise.[^logs]
- **Log noise that's handled already:** Feature Recycler's "prevented a crash" lines (kept on purpose), Copycats+' discarded `@Unique` methods, Moonlight's creative-tab warnings, Reliable Remover's EMI exception (harmless), and ModernFix's reload-listener warnings from ShetiPhian's mods.
- **KubeJS gaps** (`BlockEvents.broken` not firing for Create drills and explosions, `/setblock` firing nothing, no event for a Create machine's recipe): real limits, but closing them adds features, and decision 0017 scopes the mod to fixes. They would belong in a script-hooks mod, if ever.
- **Old crashes** (January to October: BetterDays, Surveyor, Particle Rain, Every Compat, Yukami's Backpack Tab, Sound Physics, Iris Flywheel, and FML dependency errors): from mod sets since changed, with no repeat in the current logs.[^crashes]

# Verdict

Adopted in part (the author, 2026-11-29: "Yes, build both"): 1 and 2 became B-082, Faetouched Fixes 1.2.0. 3 and Placebo's fetches wait on the author's answers to questions 2 and 3.

# Recommendation

Build 1 and 2 together as Faetouched Fixes 1.2.0 (one backlog item):
- 1 targets the pack's most frequent crash;
- 2 removes a manual step in every content session;
- both are small, gated and easy to remove.

Leave 3 until the author decides on the crit chance, and the second list until its decision or cause is in.

# Questions for the author

1. Build 1 and 2 as Faetouched Fixes 1.2.0?
2. Should the base 5% crit chance go? If yes, try the tag first, then the patch.
3. Do you want Placebo's launch-time GitHub fetches cancelled?

[^crashes]: `minecraft/crash-reports/`, all 45 reports read 2026-11-29: `crash-2026-10-27_11.57.58`, `2026-11-20_08.49.31`, `2026-11-20_20.38.25`, `2026-11-21_10.36.18` and `2026-11-21_18.14.40` (client) for the cardboard helmet.
[^logs]: `minecraft/logs/latest.log` and `2026-11-29-1`, `2026-11-28-4`, `-5` and `-6`, counted 2026-11-29.
[^neo]: NeoForge 21.1.265 `ClientExtensionsManager.register`: throws `Duplicate client extensions registration for %s (old: %s, new: %s)` when `Map.put` returns an old value.
[^registrate]: Registrate 1.3.0+67 (nested in Create 6.0.10) `OneTimeEventReceiver`: `addModListener` queues `Pair<EventPriority, Consumer>` per registrate and event class, then flushes each through `addListener(IEventBus, EventPriority, Class, Consumer)`, which wraps the consumer and calls `IEventBus.addListener`.
[^azimuth]: Azimuth 1.4.10 `RegistrateOTERFix`: `azimuth$flushPerOwner` checks the static `HashSet azimuth$flushedOwners`, then calls `OneTimeEventReceiver.addListener` for each queued pair.
[^emiacc]: EMI Accelerator 1.1.4 `EmiStackCache.computeModHashBytes()`: maps `ModList.getMods()`, sorts, joins with newlines, and returns the SHA-256 of that string.
[^placebo]: Placebo 9.9.4 `WingsManager.init` and `TrailsManager.init`: each starts a `Thread` that reads `raw.githubusercontent.com/Shadows-of-Fire/Placebo/1.16/PatreonWings.txt` or `PatreonTrails.txt`.
