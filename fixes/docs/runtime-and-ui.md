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
- **Not covered:** the unbound-item launch crash below. That is another fault of the same start: entries lost from a registrate's table.

## `registrate_table_lock` (both sides)

- **Targets:** `create 6.0.10` (nested Registrate `1.3.0+67`).
- **Problem:** the rare launch crash "Trying to access unbound value: … `create:<item>`". NeoForge constructs mods on several threads, and one waits for another only if its `neoforge.mods.toml` says `ordering = "AFTER"`. Create Deco 2.1.3 says `"NONE"` for Create, yet its constructor reads `AllItems.ANDESITE_ALLOY` (`registerCageLamps`). So Create's item list loads on Create Deco's thread while Create's own thread adds to the same registrate. That keeps its entries in a plain `HashBasedTable`; two writes at once can lose an entry from it, and a lost entry is never registered.
- **What a loss does:** a lost item crashes the start only if one of Create's advancements shows it (`Create.onRegister` builds `AllAdvancements`; the report names Photon, the first `ExceptionInInitializerError` in `latest.log` is the real one). Otherwise the game starts without it, and a world opened then drops every one it holds.
- **Fix:** every read and write of the tables a registrate registers from holds one lock while mods are constructed, the entry table itself (`TableLockMixin`), and so does the static list of mod listeners that wait for their bus (`WaitingListenersLockMixin`). Only the maps' own steps run inside, never another mod's code, so two mods can't wait for each other there. Guava's synchronized wrappers would hold the lock while `forEach` runs callbacks. A callback left for an entry while it is being added is handed over with it. `TableUsersTest` reads Registrate's bytecode and fails on a way into the tables that is neither locked nor known to come after construction.
- **Not covered:** Create's `currentTab` and tooltip fields can still be changed by the other thread, so an entry could land in the wrong creative tab or lack its tooltip. Only the load order mends that.
- **In reserve, not in use:** make Create Deco wait for Create, in `minecraft/config/fml.toml`:

  ```toml
  [dependencyOverrides]
  createdeco = ["+create"]
  ```

  It ends this one overlap, fields included, but not that of another mod with the same fault. Untested here.
- **Remove when:** every addon in the pack that loads Create's classes is constructed after Create. Create Deco 2.2.0 is (`ordering = "AFTER"`), but asks for NeoForge 21.1.268; we run 21.1.265. 18 more jars touch Create without being ordered after it; none was seen to read its lists while it is built ([known bugs](../../reference/research/2026-12-24-known-bugs.md)).
- **Proved by:** bare servers with only Create, on Java 25, with the two threads made to meet before each write (fault `race`, [development.md](development.md)). Items are counted in the registry:

| Started with | Starts | With entries lost |
|---|---|---|
| Create and Create Deco | 3 | 3 (616, 598 and 1 of 699 items; two starts crashed) |
| Create alone | 3 | 0 |
| Create, Create Deco and the lock | 6 | 0, with 109 entries written by Create Deco's thread |
| The same with the lock switched off | 6 | 6 |

Left to chance (no pause, no Fixes, starts taken in turn), 60 starts with Create Deco lost entries four times and 60 without it never did. Two of the four lost about 590 items and crashed in `Registry initialization` (`Index 0 out of bounds for length 0`); two lost one item (`schematicannon`, `tree_fertilizer`) and **came up as if nothing were wrong**.

### The crashes seen in this pack

`create:belt_connector` (2026-12-17), `create:chocolate_bucket` and `create:copper_backtank` (2026-12-22), `create:wrench` and `create:potato_cannon` (2026-12-23), all on Java 25. **This cause is very likely, not proven, for them:** the forced loss gives the same error from the same place, `create:wrench` among them, and Create Deco 2.1.3 was loaded in the last four (the first one's log is gone). None of their logs records which items were registered.

**The silent loss happened here too.** Of 257 kept logs, two show a session with exactly one Create item missing: `create:steam_engine` (2026-12-18) and `create:mechanical_mixer` (2026-12-22, a world open for two seconds). Both sessions ended in a crash of another cause.

**Looking for a loss by hand, without this fix:** the mark is `Unknown registry key in ResourceKey[minecraft:root / minecraft:item]: create:<item>`. It is written while a world's data loads, so in a world just opened it comes too late, and nothing shows earlier (both logs compared with 19 healthy ones). The "Create New World" screen loads the same data before any world exists: open it, search `latest.log`, cancel, and restart the game on a hit. An item with neither recipe nor loot table leaves no mark.

An early check then compared the registry with `Registrate.getAll`, which reads the damaged table, so its silence proved nothing.

- **Ruled out: [JDK-8385993](https://bugs.openjdk.org/browse/JDK-8385993).** Java's C2 compiler, from JDK 23 on, can read null or 0 from an object it wrongly optimised away (`ReduceAllocationMerges`). The fourth crash came with `-XX:+UnlockDiagnosticVMOptions -XX:-ReduceAllocationMerges` set. These arguments still avoid that bug elsewhere: its test program gives wrong values on this Java every time without them. The fix is in JDK 28; the backport to 25 is open (2026-12-22).
- **Not needed for it:** `-XX:+UseCompactObjectHeaders`; the first crash came without it.

## `create_item_rescue` (both sides)

- **Targets:** `create 6.0.10`, `neoforge 21.1.265` to `268`.
- **Problem:** if the lock above is off, or something else loses entries, the game may start without them.
- **Fix:** each entry a registrate is asked to take is noted before the table sees it, with the mod and thread that asked (`RegistrateWrites`). Create's are compared with the registries themselves:

| When | What is checked | On a loss |
|---|---|---|
| Just before `AllAdvancements` | Items and blocks | A lost item is registered after all, by Registrate's own code, and blocks that already took air for their item look again. A lost block, or a repair that fails, stops the start; the reason is in `latest.log`, since the client can crash in Photon before it shows its error screen |
| At common setup, before a world can be opened | Every entry of every kind | The start stops and says to start the game again: on NeoForge's error screen, which leads into no world, or in a server's log |

- **In the log:** a healthy start has two lines: `0 of 700 Create items and 0 of 643 Create blocks missing from their registries`, with who wrote how many entries, and one for every kind of entry (`all … Create entries of … kinds are in their registries`). A loss gives one `LOST` line for each entry: its kind and name, the mod and thread that asked for it, and the other thread's write closest in time. Keep such a log: with the lock on it shows another cause.
- **At the throw:** if a Create entry is unbound all the same, the log says whether it was ever asked for and by whom, what the registry finds by key and by name, and which threads are in registry code. Nothing is repaired there: a lost entry was never registered under any name.
- **Limits:** a repaired item gets its number at the end of the registry, and can lack its Create tooltip. Worlds store item names, and a server sends its numbers to each client that joins. Only Create's registrate is checked.
- **Proved by:** bare servers on Java 25 and 21 with planted faults ([development.md](development.md)). A lost item is repaired (`absent`); a loss that nothing notices stops the start before a world (`quiet`). With the fix off, both open a world without the item.
- **Remove when:** the lock is retired.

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

- **Targets:** `neoforge 21.1.265` to `268` (all with sponge-mixin `0.16.4+mixin.0.8.7`). No mixin classes (`Fixes.WITHOUT_MIXINS`).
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
