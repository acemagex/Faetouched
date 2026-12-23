---
title: "Faetouched Fixes: Runtime, Startup & UI Patches"
summary: "Active compatibility patches for Caelus, Registrate/Azimuth, EMI/EMI++, AttributeSetter, Citadel, Zombie Awareness, Common Network, and Mixin signatures."
kind: reference
status: active
updated: 2026-12-22
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/attributesetter/**
  - fixes/src/main/java/net/faetouched/fixes/fix/caelus/**
  - fixes/src/main/java/net/faetouched/fixes/fix/citadel/**
  - fixes/src/main/java/net/faetouched/fixes/fix/commonnetworking/**
  - fixes/src/main/java/net/faetouched/fixes/fix/emi/**
  - fixes/src/main/java/net/faetouched/fixes/fix/registrate/**
  - fixes/src/main/java/net/faetouched/fixes/fix/signature/**
  - fixes/src/main/java/net/faetouched/fixes/fix/zombieawareness/**
depends_on:
  - fixes/docs/architecture.md
---

# Runtime, Startup & UI Fixes

All 9 active non-worldgen fixes in `Fixes.ALL`. Each toggle key matches the fix ID (`<id>=false` in `config/faetouched_fixes.properties` or `-Dfaetouched.fixes.<id>=false`).

## `caelus_flight_gate` (client)

- **Targets:** `caelus 7.0.1+1.21.1` (interacts with Do a Barrel Roll `3.7.3`, Icarus wings, Wall-Jump TXF).
- **Problem:** `ClientMixinHooks.checkFlight()` starts non-elytra flight by calling `startFallFlying()` directly instead of `Player.tryToStartFallFlying()`, bypassing Do a Barrel Roll's `activation_behaviour` gate (Triple Jump) and Fabric elytra events.
- **Fix:** Cancelling head inject on `checkFlight()` preserves Caelus `DENY` and lets native elytra use vanilla's path; non-elytra Caelus flight routes once through `tryToStartFallFlying()` with a per-thread probe marker passing the chest check (`@ModifyExpressionValue` on `canElytraFly`), sending Caelus's packet only if flight started.
- **Limits & status:** Verified in game for Triple Jump + Wall-Jump; launching wings from water stays blocked by Caelus's server-side `isInWater()`. Remaining unverified edge cases: Hybrid roll toggle, vanilla elytra, Aileron campfire launch, broken elytra + flight attribute, Apothic `elytra_flight`.

## `registrate_listener_dedupe` (both sides)

- **Targets:** `create 6.0.10` (nested Registrate `1.3.0+67`) + `azimuth 1.4.10`.
- **Problem:** Azimuth's `RegistrateOTERFix` flushes Registrate's queued mod listeners per registrate using an unlocked `HashSet` without emptying the queue, occasionally re-adding the same listener objects and crashing launch with duplicate `create:cardboard_helmet` client extensions.
- **Fix:** Cancelling head inject on `OneTimeEventReceiver.addListener(IEventBus, EventPriority, Class, Consumer)` tracks `(bus, eventClass, priority, listener)` by identity, drops repeats, and logs `registrate_listener_dedupe: dropped a Registrate listener added twice for <event>`.
- **Remove when:** Azimuth fixes its flush (draft upstream patch lives in `prototypes/azimuth-oter-fix/`).
- **Not covered:** the unbound-item launch crash below, which happened twice with this fix armed and no listener dropped.

## `create_item_audit` (both sides, logs only): Create's unbound-item launch crash

- **Targets:** `create 6.0.10` (nested Registrate `1.3.0+67`), read by reflection. The crash's cause is open; this gathers the evidence and repairs nothing.

- **Seen:** twice, both on Java 25: `create:belt_connector` (2026-12-17) and `create:chocolate_bucket` (2026-12-22). `Create.onRegister` builds `AllAdvancements` at the trigger-type event, and `DeferredHolder.value` finds no such item in the registry ("Trying to access unbound value"). The crash report names Photon instead; the first `ExceptionInInitializerError` in `latest.log` is the real one.
- **Known from the 2026-12-22 log:** Registrate's register listener was on Create's bus, ahead of `Create.onRegister`. Dozens of Create items checked before the bucket were bound. No registration error was logged before the crash, and only one mod-loading thread logged anything while mods were constructed.
- **Not known:** whether one item was missing or every item after some point. The code stops at the first, and both items fit either case.
- **Ruled out as the cause of the 2026-12-22 crash:** a missing Registrate listener. ModernFix's changed event loop keeps the phase and mod order, so it is unlikely.
- **Suspect, unproven:** `-XX:+UseCompactObjectHeaders`, which the 2026-12-22 launch used. `MappedRegistry` finds items by the identity hash of their `ResourceKey`, so one wrong hash would hide one item. A 40-second stress of key interning and identity maps on the same Java (25.0.5) lost none of about 45 million keys with the flag, and none without it. Whether the first crash ran with the flag is not recorded.
- **What it does:** just before `AllAdvancements` is built, it looks up every item on Registrate's Create list in the item registry. A good launch logs nothing. Otherwise `create_item_audit:` error lines name each missing item (the first 40) with its place in the list, both key hashes, and whether a second lookup finds it; the last line gives the thread, the Java version and the compact-headers flag.
- **Reading it:**
  - Name present, same key object: the identity lookup failed, which points at the JVM.
  - Name present, another key object: key interning made two keys.
  - Name absent for one item: its registration was skipped or removed.
  - Names absent from one place to the end: Registrate's loop stopped early.
- **Status:** unit-tested only; not yet run in a game or on a server. Look for `Fix create_item_audit armed`.
- **Remove when:** the cause is known.

## `emi_search_order` (client)

- **Targets:** `emi 1.1.24+1.21.1+neoforge` + `emixx 2.1.0`.
- **Problem:** EMI runs each keystroke search on its own `EmiSearch$SearchWorker` thread; EMI++'s tail inject (`SearchWorkerMixin.afterSearch`) regroups shared `EmiSearch.stacks` without locking or checking currency, so a slow early worker can overwrite newer keystrokes and leave the index unfiltered.
- **Fix:** Workers draw an ordered ticket inside `EmiSearch.search`'s lock; `@WrapMethod` on `run()` waits for earlier tickets (5 s timeout prevents deadlock) so EMI++'s regrouping and `compiledQuery` settle in keystroke order. Verified in game.
- **Remove when:** EMI++ checks worker currency or synchronizes its write.

## `attributesetter_apothic_id` (both sides)

- **Targets:** `attributesetter 2.3-neoforge` (string target; checks `apothic_attributes` at runtime so Apothic updates do not disarm it).
- **Problem:** `Attributesetter.commonSetup` checks `ModList.get().isLoaded("attributeslib")` (Apothic's 1.20 ID instead of `apothic_attributes`), so `isApothic` stays false and `AttributeSetterClient.mergeTooltips` overwrites NeoForge/Apothic's merged gold attack-damage tooltip.
- **Fix:** `@ModifyExpressionValue` on that `ModList.isLoaded` call also returns `true` when `apothic_attributes` is loaded. Verified in game (gold merged tooltip restored).
- **Remove when:** AttributeSetter recognizes `apothic_attributes` or adds a tooltip-merge config switch.

## `citadel_tick_rate` (both sides)

- **Targets:** `citadel 2.7.1`.
- **Problem:** `CitadelEvents.onServerTick` calls `resetGlobalTickLengthMs()` on every tick with no active Citadel global modifier, resetting `/tick rate` back to `20` and broadcasting tick-state packets every tick.
- **Fix:** Two `@WrapWithCondition` guards gated by per-server `CitadelTickRateGate` allow a reset **only once** after Citadel itself set a global modifier, and only re-apply a modifier length when changed. Local/entity rates (Alex's Caves Sugar Rush) are untouched. Verified headless (`--test-world F1`) and in game.
- **Remove when:** Citadel stops resetting server tick rate when idle.

## `zombieawareness_data_lock` (both sides)

- **Targets:** `zombieawareness 1.21.0-1.13.2` (string target).
- **Problem:** `ZombieAwareness.getPersistentData` and `setPersistentData` mutate a static unsynchronized `HashMap<UUID, CompoundTag> entityData`. Under C2ME multi-threaded chunk generation, concurrent `NaturalSpawner` entity saves raced resizes, returning `null` and throwing `Invalid null NBT value with key za_data` (hanging world creation at `Preparing spawn area`).
- **Fix:** `@WrapMethod` serializes both methods under a single lock (`PersistentDataLock`), covering all 5 jar accesses to `entityData`. Proven by `PersistentDataLockTest` (8-thread concurrency test + failing unlocked control) and headless seed run.
- **Open note:** `entityData` is never evicted during a play session (~140–300 bytes/mob touched by wandering/repath hooks); measure size in long sessions before adding eviction.
- **Remove when:** Zombie Awareness uses a thread-safe map or stops keeping a static map.

## `commonnetworking_packet_queue` (both sides)

- **Targets:** `commonnetworking 1.0.21-1.21.1` (string target).
- **Problem:** `DelayedPacketRegistrationHandler.QUEUED_PACKET_MAP` is a plain static `HashMap`. During NeoForge's parallel mod construction, Sparkweave (Icarus's 3 packets) and JourneyMap (27 packets) race `registerPacket()`, dropping entries and causing `"packet not registered on the server"` / `"Couldn't place player in world"`.
- **Fix:** Tail inject on `<clinit>` swaps `QUEUED_PACKET_MAP` to a `ConcurrentHashMap` (`PacketQueue`). Proven by `PacketQueueTest` (8-thread + real 27-vs-3 race simulation) and full-pack headless run.
- **Remove when:** Common Network makes the queue thread-safe.

## `mixin_signature_repair` (both sides, Mixin extension)

- **Targets:** `neoforge 21.1.265` (sponge-mixin `0.16.4+mixin.0.8.7`). No mixin classes (`Fixes.WITHOUT_MIXINS`).
- **Problem:** Mixin's `ClassSignature` parser drops formal type parameters bounded by another type parameter when merging generic mixins (e.g. Sparkweave `0.510.0` on NeoForge `DeferredHolder<R, T extends R>` → `<R>`, and Extended Wrenches `2.0.2` on Registrate `ItemProviderEntry`). On Java 25, reflection (`getGenericInterfaces()` via Rhino/KubeJS and LDLib2) throws `TypeNotPresentException: Type T not present`; subclasses throw `MalformedParameterizedTypeException` on Java 21 and 25 alike.
- **Fix:** `SignatureRepairExtension` records each transformed class's original signature before mixins run and repairs lost/altered formals in `postApply` while keeping Mixin's merged superclass/interfaces (`Fix mixin_signature_repair mended <class>`). Verify mode (`-Dfaetouched.fixes.mixin_signature_repair.verify=true`) logs `would mend` without editing.
- **Verified:** 7 JUnit tests (`SignatureRepairTest`, including `mixinsOwnMergeLosesTheFormal`), full 1,504-class Mixin export scan (confirming only those 2 classes were damaged), and headless Java 25 `--test-world F2` (0 LDLib2 `PLAYER_UI` errors).
- **Remove when:** Upstream Mixin preserves inter-dependent formal bounds (detected automatically by `mixinsOwnMergeLosesTheFormal`) or no installed mod carries such a generic mixin.

## Sources

- [Fixes.java](../src/main/java/net/faetouched/fixes/core/Fixes.java), archived v1 audit [faetouched_fixes.md](../../knowledge/archive/fixes-v1/faetouched_fixes.md).
