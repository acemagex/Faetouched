---
title: "Faetouched Fixes: Runtime, Startup & UI Patches"
summary: "Active patches for Create, Caelus, Registrate, EMI, AttributeSetter, Citadel, Zombie Awareness, Common Network, Mixin signatures and NeoForge's hits."
kind: reference
status: active
updated: 2026-12-24
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/attributesetter/**
  - fixes/src/main/java/net/faetouched/fixes/fix/caelus/**
  - fixes/src/main/java/net/faetouched/fixes/fix/citadel/**
  - fixes/src/main/java/net/faetouched/fixes/fix/commonnetworking/**
  - fixes/src/main/java/net/faetouched/fixes/fix/create/**
  - fixes/src/main/java/net/faetouched/fixes/fix/emi/**
  - fixes/src/main/java/net/faetouched/fixes/fix/neoforge/**
  - fixes/src/main/java/net/faetouched/fixes/fix/registrate/**
  - fixes/src/main/java/net/faetouched/fixes/fix/signature/**
  - fixes/src/main/java/net/faetouched/fixes/fix/zombieawareness/**
depends_on:
  - fixes/docs/architecture.md
---

# Runtime, Startup & UI Fixes

All 10 active non-worldgen fixes in `Fixes.ALL`. Each toggle key matches the fix ID (`<id>=false` in `config/faetouched_fixes.properties` or `-Dfaetouched.fixes.<id>=false`).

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

## `create_item_rescue` (both sides)

- **Targets:** `create 6.0.10` (nested Registrate `1.3.0+67`, read by reflection), `neoforge 21.1.265`.
- **Problem:** a rare launch crash, "Trying to access unbound value", seen four times on Java 25: `create:belt_connector` (2026-12-17), `create:chocolate_bucket` and `create:copper_backtank` (both 2026-12-22), and `create:wrench` (2026-12-23, a scripted test client with Fixes 1.18.0, so without this fix). `Create.onRegister` builds `AllAdvancements` at the trigger-type event, and one icon's `DeferredHolder` has no item. The crash report names Photon; the first `ExceptionInInitializerError` in `latest.log` is the real one. **The cause is unknown.**
- **Evidence:** at the third crash a check like the one below had just run and logged no missing item (nor its list's length). So the registry was very likely whole, and the item's own `DeferredHolder` came up empty.
- **Fix, at the crash itself (`HOLDER`):** where a Create holder is about to throw, the registry is asked once more. If it has the entry with a value, the holder gets it, and the log gets a full record (with any other thread in registry or Create code) and one `REPAIRED` warning. If not, it throws as before.
- **Fix, before it:** just before `AllAdvancements` is built, every item on Registrate's Create list is looked up. A healthy start logs and changes nothing. Otherwise the log gets a full record, then a repair and one `REPAIRED` warning, or `not repaired` with the reason:

| State | Repair | Why it is safe |
|---|---|---|
| `HASH`: name there, same key object, lookup by its hash fails | The registry's two maps by key are emptied and filled again | Same items, keys and ids; only their places in the maps change |
| `SECOND_KEY`: name there under another key object | The held key is added beside it, for the same item | Same item and id. The two keys stay unequal: code that walks the registry's keys meets the item twice, `is(key)` on the registry's own holder knows only its own key, and data stored by the other key can be missed |
| `ABSENT`: one item, or all from one place to the end | Registrate's own registration of them runs now, callbacks included. Blocks that already remember air as their item (`Block.asItem` caches its first answer, and Create asks some early) look it up again | Registries stay open until all register events are over. Worlds store item names; ids move to the end, and a server sends its item ids to each client that joins. The late items can lack their Create tooltip |
| Anything else, or a mix | None: the start goes on as without the fix | Unknown state |

- **A repair that fails** once it has begun stops the start, since a world opened without some items would lose them.
- **Ruled out: [JDK-8385993](https://bugs.openjdk.org/browse/JDK-8385993).** Java's C2 compiler, from JDK 23 on, can read null or 0 from an object it wrongly optimised away (`ReduceAllocationMerges`), and `DeferredHolder.bind` has that shape. But the fourth crash came on Temurin 25.0.5.1 with `-XX:+UnlockDiagnosticVMOptions -XX:-ReduceAllocationMerges` in its crash report's flags, so the arguments do not prevent it. They still avoid that bug elsewhere: its test program gives wrong values on this Java every time without them. The fix is in JDK 28; the backport to 25 is open (2026-12-22). Another compiler fault is possible; nothing points to one.
- **Next evidence:** the record this fix writes at the next occurrence. It shows whether the registry had the item, and any other thread in registry or Create code.
- **Possible:** another thread that looked the item up before it was registered and wrote its empty answer late. No installed mod was found that touches this code, and only one thread logged at the time (in the fourth crash too, for the second before it).
- **Ruled out for 2026-12-22:** a missing Registrate listener (it was on Create's bus, first in line). No registration error was logged.
- **Not needed for the crash: `-XX:+UseCompactObjectHeaders`.** Prism's launch log shows the first crash's launch without the flag; the other two had it on. A stress of over 100 million registry-style keys lost none, with or without it.
- **Proved by:** fault injection on a server with only Create and this mod, on Java 21 and 25 ([development.md](development.md), "Fault injection"). In the full pack on Java 25 with compact object headers, a healthy start logs nothing and a start with an emptied holder is repaired. Untested: a repaired client start, and a client joining a repaired server.
- **Remove when:** the cause is found and mended.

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

## `neoforge_cancelled_hits` (both sides)

- **Targets:** `neoforge 21.1.265` and `21.1.268` (the same `LivingEntity.hurt` in both).
- **Problem:** `LivingEntity.hurt` puts a `DamageContainer` on the creature's `damageContainers` stack and returns without taking it off when a mod cancels `LivingIncomingDamageEvent`. Each cancelled hit then stays, attacker included, until the creature unloads. Instinct (a creature stuck under a low roof), Cantrip, Apothic Attributes (dodges), Twilight Forest and Alex's Caves cancel hits; [NeoForge's issue 3793](https://github.com/neoforged/NeoForge/issues/3793) reports 5.9 GB after 62 hours on a server with another mod's cancels. NeoForge mended it for 26.1 only.
- **Fix:** `CancelledHitMixin` wraps the call that posts the event in `hurt`. If the hit was cancelled and its container is still the newest, it comes off. Hits that go on keep theirs.
- **Also changes:** when a listener of one hit deals the same creature a second hit that is cancelled, the first now goes on with its own damage; before, it read the second one's record.
- **Tests:** `CancelledHitTest` runs the mixin's own handler, covers hits inside hits and a stack somebody else already mended, and holds the mixin's target and the fault against NeoForge's own class.
- **Verified on a server** (163 of the pack's jars, 2026-12-24), off and on: 200 cancelled hits left 200 and 0 records; a hit of 4 around a cancelled hit of 1 took 1 and 4 health; an ordinary hit worked in both.
- **Remove when:** NeoForge takes it off itself (`neoForgeStillLeavesACancelledHitOnTheStack` fails then).

## Sources

- [Fixes.java](../src/main/java/net/faetouched/fixes/core/Fixes.java), archived v1 audit [faetouched_fixes.md](../../knowledge/archive/fixes-v1/faetouched_fixes.md).
