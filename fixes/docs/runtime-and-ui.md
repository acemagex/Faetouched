---
title: "Faetouched Fixes: Runtime, Startup & UI Patches"
summary: "Active compatibility patches for Create, Caelus, Registrate/Azimuth, EMI/EMI++, AttributeSetter, Citadel, Zombie Awareness, Common Network, and Mixin signatures."
kind: reference
status: active
updated: 2026-12-23
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/attributesetter/**
  - fixes/src/main/java/net/faetouched/fixes/fix/caelus/**
  - fixes/src/main/java/net/faetouched/fixes/fix/citadel/**
  - fixes/src/main/java/net/faetouched/fixes/fix/commonnetworking/**
  - fixes/src/main/java/net/faetouched/fixes/fix/create/**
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

## `create_item_rescue` (both sides)

- **Targets:** `create 6.0.10` (nested Registrate `1.3.0+67`, read by reflection), `neoforge 21.1.265`.
- **Problem:** a rare launch crash, "Trying to access unbound value", seen five times on Java 25: `create:belt_connector` (2026-12-17), `create:chocolate_bucket` and `create:copper_backtank` (both 2026-12-22), `create:wrench` (2026-12-23, a scripted test client with Fixes 1.18.0, so without this fix) and `create:potato_cannon` (2026-12-23, 19:54, a scripted test client with this fix armed, from Fixes 1.20.0). `Create.onRegister` builds `AllAdvancements` at the trigger-type event, and one icon's `DeferredHolder` has no item. The crash report names Photon; the first `ExceptionInInitializerError` in `latest.log` is the real one. **The cause is unknown.**
- **Evidence, third crash:** a check like the one below had just run and logged no missing item (nor its list's length).
- **Evidence, fifth crash:** the early check logged nothing, and the rescue at the throw, which then asked by key only, gave up without a line. So the item was not found by its key twice in a row at the throw. Either the check had found it just before, or its list was empty: that version's log can't tell. The log also doesn't say whether the item could still be found by its name.
- **Fix, at the crash itself (`HOLDER`):** where a Create holder is about to throw, the log always gets a record (below). The registry is asked by key, then by name, which uses another map and not the key's identity hash; if both fail, both are asked again for 50 ms after the record is written. An entry with a value and this exact name goes to the holder, with one `REPAIRED` warning. If none turns up, the log says `NOT REPAIRED` and it throws as before. After two records of one entry, or 20 in all, a failure gets one short line (ten for one entry) and no waiting.
- **Limit of that repair:** it fills this one holder and leaves the registry as it is, because refiling a map that another thread may be writing could lose more. If the item was found by its name only, lookups by key still miss it: recipe and predicate items fail with "Failed to get element", and if the key is gone from the map altogether, loading a tag that holds the item throws a `NullPointerException`. The `REPAIRED` line then warns of it.
- **Fix, before it:** just before `AllAdvancements` is built, every item on Registrate's Create list is looked up. Every start logs one line, `0 of N Create items missing from the item registry`, and a warning if the list was empty. With items missing the log gets a full record, then a repair and one `REPAIRED` warning, or `not repaired` with the reason:

| State | Repair | Why it is safe |
|---|---|---|
| `HASH`: name there, same key object, lookup by its hash fails | The registry's two maps by key are emptied and filled again | Same items, keys and ids; only their places in the maps change |
| `SECOND_KEY`: name there under another key object | The held key is added beside it, for the same item | Same item and id. The two keys stay unequal: code that walks the registry's keys meets the item twice, `is(key)` on the registry's own holder knows only its own key, and data stored by the other key can be missed |
| `ABSENT`: one item, or all from one place to the end | Registrate's own registration of them runs now, callbacks included. Blocks that already remember air as their item (`Block.asItem` caches its first answer, and Create asks some early) look it up again | Registries stay open until all register events are over. Worlds store item names; ids move to the end, and a server sends its item ids to each client that joins. The late items can lack their Create tooltip |
| Anything else, or a mix | None: the start goes on as without the fix | Unknown state |

- **A repair that fails** once it has begun stops the start, since a world opened without some items would lose them.
- **Ruled out: [JDK-8385993](https://bugs.openjdk.org/browse/JDK-8385993).** Java's C2 compiler, from JDK 23 on, can read null or 0 from an object it wrongly optimised away (`ReduceAllocationMerges`), and `DeferredHolder.bind` has that shape. But the fourth crash came on Temurin 25.0.5.1 with `-XX:+UnlockDiagnosticVMOptions -XX:-ReduceAllocationMerges` in its crash report's flags, so the arguments do not prevent it. They still avoid that bug elsewhere: its test program gives wrong values on this Java every time without them. The fix is in JDK 28; the backport to 25 is open (2026-12-22). Another compiler fault is possible; nothing points to one.
- **Reading the record at the throw:**

| The record says | It means |
|---|---|
| By key nothing, by name an entry; a walk meets the same key object; asked again nothing; a fresh copy finds it | The key sits under a wrong hash or in a wrong place of the registry's map |
| The same, but asked again the map finds it, or the copy misses it too | The lookup went wrong, not the data: compiled code, or a race that is over |
| By key nothing, by name an entry; a walk meets none | The map of keys lost the entry, as an unlocked write by two threads can |
| By name an entry under another key object | Two key objects for one name; with another name after it, an alias |
| Found at a later try, or `ConcurrentModificationException` in the maps' line | Another thread was changing the registry; the thread lines may name it |
| Nothing at any try, "ids of this name" 1 | It was registered, then lost from both maps |
| Nothing at any try, "ids of this name" 0 | It was never registered. The check's line counts only for an entry on its list |
| Both find it at once | Only the holder was empty, or the fault lasted less than a moment |

The counts of keys by a walk, names and ids should agree. If they don't, entries were lost.

- **Possible:** another thread that looked the item up before it was registered and wrote its empty answer late. No installed mod was found that touches this code, and only one thread logged at the time (in the fourth crash too, for the second before it).
- **Unlikely for the fifth crash: the garbage collector moving the key.** Its log shows no pause in the 1.3 s before the throw, with the two clocks tied to within some milliseconds. The record counts the runs of each collector since the check; under G1 only the young and old ones move objects.
- **Ruled out for 2026-12-22:** a missing Registrate listener (it was on Create's bus, first in line). No registration error was logged.
- **Not needed for the crash: `-XX:+UseCompactObjectHeaders`.** Prism's launch log shows the first crash's launch without the flag; the other two had it on. A stress of over 100 million registry-style keys lost none, with or without it.
- **Proved by:** fault injection on a server with only Create and this mod, on Java 21 and 25 ([development.md](development.md), "Fault injection"). In the full pack on Java 25 with compact object headers, a start with an emptied holder is repaired. Untested: a repaired client start, and a client joining a repaired server.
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

## Sources

- [Fixes.java](../src/main/java/net/faetouched/fixes/core/Fixes.java), archived v1 audit [faetouched_fixes.md](../../knowledge/archive/fixes-v1/faetouched_fixes.md).
