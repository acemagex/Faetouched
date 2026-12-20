# The analyst's check of Heddle 0.11.0's signatures sketch (B-152)

The analyst's reply as the B-152 build session received it on 2026-12-12, copied by hand: every finding, its evidence and its fix kept, a few phrases shortened in the copying. It checked the sketch's first version (`suite/heddle/docs/api-sketch-0.11.md` at `69c329a4`) against Cantrip's contract, Stint 0.2.0 and Heddle 0.10.0 as built, and the NeoForge 21.1.265 sources. The sketch's second version answers each finding (its head says how).

---

Spec check of the Heddle 0.11.0 signatures sketch (B-152), 2026-12-12, by an analyst (claude-opus-5-5)

Scope and method: I read the sketch, Cantrip's contract (sections 3.3, 3.4, 3.5, 3.9, 6), Stint 0.2.0 and Heddle 0.10.0 as committed at HEAD 69c329a4 (via git show, because the worktree is being edited while I read: uncommitted 0.11.0 changes to Heddle.java, CauseBook, ZoneWatchesImpl, DisturbanceCause, CalibrateCommand and new LastTap/LastTapTest), and the NeoForge 21.1.265 sources (extracted to my scratch folder), Curios 9.6.1 and Photon 2.2.12 jars. Where the build in progress touches a finding, I say so. Line numbers are in the sources jar for game files.

FINDINGS

1. Sections 2.4 and 2.6 (A1): Stint cannot get a target file's blocks or entity types from the api. Blocking if A1 (a) is chosen.
Stint's `Defs.TargetFile` (Defs.java:26-27) holds only `TargetSpec spec`; `TargetSpec` exposes `kind`, `find`, `stillThere`, `numbers`, `anchors`, `harvest`, nothing that gives its blocks. Heddle's blob kind keeps "blocks" as a `Predicate<Block>` inside the internal `target/Kinds.java` (`entries(...)`, tags read lazily). So `f.kind()`, `f.blocks()`, `f.entities()`, `resolve(...)` have nothing to stand on, and Stint would have to re-parse the JSON key itself, duplicating Heddle's internal ID/#tag/list logic.
Fix: give `TargetSpec` two default methods, `Set<Block> claimBlocks()` and `Set<EntityType<?>> claimEntities()` (default empty; additive on a mod-implemented interface), which Heddle's blob and entity kinds answer by filtering `BuiltInRegistries` through their predicate when called (after tags are bound). Or let `KindClaim` take the specs and Heddle resolve them. Add it to section 11.

2. Section 2.4: when Stint claims. Not blocking for Heddle, but the written-out call does not work as given.
`TagsUpdatedEvent` at world load is posted from `WorldLoader` (WorldLoader.java:63-64) before the `MinecraftServer` exists and off the server thread; `claimKinds` is server-thread only. On /reload it does run on the server thread (MinecraftServer.java:1502-1511).
Fix: Stint claims kinds on `ServerStartedEvent` (where it already builds its Engine, Stint.java:94) and on reload via `TagsUpdatedEvent` with SERVER_DATA_LOAD while a server is running (or `OnDatapackSyncEvent` with no player, as Heddle.java:263-265 does).
Same for place claims: they are not saved, so Stint must claim every live record when the Engine starts (as its constructor re-watches zones, `zones.rewatchLater`), not only "when a record begins or is resumed". Heddle should clear both tables on `ServerStoppedEvent`, so a second single-player world starts empty.

3. Section 2.1: `ClaimPlace.Box` limit is too small for Stint's held zones. Blocking (one number).
The sketch says 1 to 64 each way and that "a held zone's air above it fits". It does not: a zone's `max_size` y is 1 to 64 (Kinds.java:255), and Stint watches up to 8 layers above (Readers.java:76, MAX_WATCH_ABOVE = 8), so `Zones.watched(z, above)` can be 72 tall, and Stint's `new ClaimPlace.Box(...)` would throw on a valid file.
Fix: limit a Box as a watch is limited (volume at most `ZoneWatches.MAX_VOLUME`, inside the build height) or allow up to 72 each way.

4. Section 2.5: Cantrip's direct-key call asks at spell range, not reach. Not blocking for Heddle; correct the call.
The call is `CantripAim.firstHit(player, spell.range())` then `at(...)` with no distance check. Cantrip's contract 3.3 says "with the aim ray's first hit within reach". As written a bolt aimed at tin ore 30 blocks away is refused, and under A1 any block of a claimed kind anywhere in a spell's range refuses the cast.
Fix: ask only when the hit is within reach (`player.canInteractWithBlock(pos, 0)` / `canInteractWithEntity(e, 0)`), or add `at(Player asker, HitResult hit, PickButton)` to `InputClaims` that applies the reach.
Open 3 is narrower than written: the game's use packet carries the client's look and the server applies it before `useItem` (ServerGamePacketListenerImpl.java:1166-1172), so `under()` in item use differs from the client only in position by up to a tick; Cantrip's `cantrip:cast` should carry the look the same way.

5. Section 12, A1: the choice should state its whole cost. Not blocking.
A kind claim on an entity type covers every entity of that type in every dimension. Stint's test data already has `faetouched:t_cow` (t0_stint_data.js:13): in the test world the staff could not cast at any cow and no direct key could target one. A target file naming a common block (stone, logs, a broad ore tag) claims most of the world within reach.
Fix: say so in A1; suggest Cantrip honour `ClaimSource.KIND` only within reach, and Heddle log once when a kind claim resolves to more than about 64 blocks or names a living entity type.

6. Section 6.2: the growth mark misses half the plants it names. Blocking (small).
`CommonHooks.canCropGrow` posts Pre at a position that is not always where the plant changes:
- Sugar cane: Pre at the cane; the new cane at pos.above() via `setBlockAndUpdate`, compared at once by NeighborNotify (SugarCaneBlock.java:61-67).
- Cactus: Pre at pos.above(); its own AGE changes at pos (CactusBlock.java:62-71).
- Bamboo: Pre at pos; changes at pos.above(), pos.below(), pos.below(2) (BambooStalkBlock.java:136-138, 214-223).
- Stems: Pre at the stem; the fruit lands on a horizontal neighbour (StemBlock.java:85-99).
- Growing plants: Pre at the new head; the old head turns body (GrowingPlantHeadBlock.java:45-49).
- Chorus: Pre at pos.above(); changes at pos and sideways (ChorusFlowerBlock.java:65-131).
So a mob standing in the air above sugar cane still gets MOB for the new cane, and that position is air-expected, where Stint counts only named causes (Zones.java:87-88): the stint fails. The build in progress (`CauseBook.growing`, `ZoneWatchesImpl.onCropGrow`) has the same gap.
Fix: on Pre, drop and block guesses over the box pos-(1,2,1) to pos+(1,1,1), each position checked against the watches; this covers all ten classes. Add plain tests for the cane case (new block above) and the cactus case (age below).
Separately: where growth replaces the block itself (stem to attached stem, kelp head to body, chorus flower to chorus plant) Stint counts the change whatever its cause (Zones.java:89). That is a Stint rule for the garden job, not Heddle's.
Timing is sound: random ticks run before entities in a level tick; crops write with flag 2 (CropBlock.java:93), so no neighbour notify fires and the change is found later (by the next griefing call, which compares before guessing, ZoneWatchesImpl.onMobGriefing, or the shared check), by which time Pre has dropped the old guess. Blocking new guesses "until the tick ends" is unneeded but harmless.

7. Section 6.3 and the build in progress: a refused guess no longer queues the end-of-tick compare. Not blocking.
The code `if (book.guessMob(...)) pending.add(...)` differs from 0.10.0, which queued every griefing check at a watched position. A sheep that grazes (check and change in one call) at a position holding a live other note has its change found later by the shared check, after that note expired: UNKNOWN instead of the noted cause.
Fix: always queue the compare when the position is watched.

8. Sections 7 and 10: "cancel the next attack trigger, then clear the mark" lets the tap mine. Blocking for the sketch's wording and test list; the code in progress already does it right.
In one `handleKeybinds`, `startAttack` fires the trigger (cancelled); if the button is still down, the same tick's `continueAttack` fires a second `InteractionKeyMappingTriggered` on a block (Minecraft.java:2018-2035, 1630) and, uncancelled, calls `continueDestroyBlock`: mining starts, and in creative the block breaks. A tap is usually still held at that tick.
`LastTap` (in progress) swallows every attack trigger within 500 ms, which is right; section 7 and section 10's "swallowed once" must say so.
Timing: input is polled at the end of a frame (`Window.updateDisplay`) after that frame's ticks, so the trigger comes in the first client tick of a later frame: 0 to 50 ms plus a frame; past 500 ms only in a stutter.
A tick-based rule is sturdier: swallow until the end of the first client tick after the mark, and while the attack key stays down from that tap. For the mouse, cancelling the last tap's `MouseButton.Pre` also works (the mapping is then neither set nor clicked, MouseHandler.java:82); `InputEvent.Key` is not cancellable (KeyboardHandler.java:481-485).

9. H-C6 (b) is more than a table row. Not blocking for M2b, but should land in 0.11.0.
The arbiter ends a lower activity only when the two share a claim (ActivityRules.java:108; activities.md:62). A stint's session claims `heddle:attack` and `heddle:beat` (Sessions.java:63); `Claims` has only those two names. A channel "claiming only its own name and use" shares nothing with a session, so a stint begun mid-channel would not end the channel, contrary to Cantrip 3.3 and section 6.
Fix: add `Claims.USE` (`heddle:use`, additive) now; Stint's session claims it in Stint's job, Cantrip's channel claims it too.

10. Section 4.4: a quiet change of behaviour. Not blocking.
With Photon installed and the switch off, a one-anchor call with `argb` other than 0 on a file naming a Photon effect plays vanilla particles; 0.10.0 plays Photon uncoloured (`EffectPlayer.play`). No suite mod plays a coloured effect today (Stint plays none), so nothing changes in play, but under "additive only" list it in sections 9 and 11, or keep 0.10.0's path while the switch is off.

11. Sections 4.2 and 4.3: late trackers work as written; three gaps. Not blocking.
`ChunkWatchEvent.Sent` fires after the chunk packet (PlayerChunkSender.java:76-83), `StartTracking` after the entity's spawn data went (ServerEntity.java:239-244), and `ChunkMap.getPlayers` leaves out players whose chunk is still pending, so no double send. Stint already uses both events this way (Stint.java:109-120).
Gaps: (a) the `except` player gets the run again as a late tracker if they leave and come back while their own client handle still plays: keep `except` for the whole run; (b) clients should key runs by id so a re-send replaces rather than doubles; (c) a player never tracks their own entity: say a run on a player ends when the player respawns or changes dimension.

12. Small corrections. Not blocking.
- Section 3: 0.10.0's stored form already refuses unknown anchor tags by name (Anchor.java:115-116 checks the tag before dispatch). The build must add "point" to that check, not only a dispatch case.
- Sections 3 and 9: say whether a pick volume may sit at a Point; if not, refuse it at construction, so `PickReport`'s sent layout and its per-anchor flags (PickReport.java:77-98) stay as they are.
- Section 4.4: Cantrip's status-on-a-mob call needs a `TargetIdentity` for an arbitrary mob; add `EffectCall.at(id, Anchor.EntityPoint)` (kind `heddle:entity`) as for the point.
- Section 11: `schemas/effect.schema.json` gains `line`, `repeat`, `beam_width`.
- Section 6.1 wording: water flowing into an air position is still FLUID, which is right (a fluid came in); only still and flowing water at a position that already held water becomes unnamed.

13. Section 2.1 and build rule 4: `under()` on the client. Sound on conditions the sketch should state: the common code picks its path by `player.level().isClientSide()`, never by `FMLEnvironment.dist` (on an integrated server a dist test would make the server thread read the client's crosshair); on a client it calls a static hook in a common internal class set by `HeddleClient.init` (the 0.10.0 pattern of SceneClientBridge and `UseReports.holdBackWhile`); the hook answers only for `Minecraft.getInstance().player`, using the game's own `hitResult` (set in `Minecraft.tick` before `handleKeybinds`, Minecraft.java:1801-1837, so it is what the use acts on) and the Picker's hovered volume (`Picker.takesUse()` exists; ATTACK needs the same); client and server claim tables kept apart in one JVM.

14. Section 2.2: the claim sync is sound with: idempotent changes by id carrying the dimension; the whole set replaced on login, dimension change and respawn into another dimension, End credits included (precedent Heddle.java:255-258); claims dropped when a level unloads. Size is no risk: NeoForge splits payloads over 1 MiB (GenericPacketSplitter).

CHECKED AND FOUND SOUND

- Coverage of Cantrip's asks: H-C1 (`Anchor.Point`), H-C2 (`EffectRun.to`), H-C3 (timed runs with a handle following their anchor), H-C4 (`argb`, Photon behind switches per A2), H-C5 (`Worn` plus an event), H-C6 (a) as place, kind and `under` on either side. The calls in 4.4 work against these forms, apart from item 12's identity.
- The staff that passes does reach Stint: its use returns pass on both sides, `startUseItem` falls through to Heddle's tail report (`UseReports.tail`), and Stint marks first at HIGH (Stint.java:108). The use packet is sent whatever the client's own `use()` answers.
- `ZoneDisturbance`'s seventh component is binary-compatible: accessors unchanged, the six-argument constructor kept and delegating, and a record pattern compiles to accessor calls, so even a six-component pattern compiled against 0.10.0 still links; only source breaks, and the suite has none (git grep). Enforce "key present only for OTHER" in the canonical constructor. OTHER goes after UNKNOWN, as the diff in progress does, so ordinals do not move.
- No mod outside Heddle implements `Effects`, `ClientEffects`, `ZoneWatches`, `Targets` or `HeddleApi.Services`. Stint, Knack and Qualia have no switch over `Anchor`; Stint's switch over `DisturbanceCause` has a default (Zones.java:103-111).
- Network version "5" is right: NeoForge refuses a version mismatch (NetworkComponentNegotiator.java:174-175), and it already refuses missing required channels, so the step is extra cover, but it is warranted because an anchor of type 3 can ride inside `heddle:effect` and other mods' payloads.
- Section 6.1's fix is correct: `Fluid.isSame` treats still and flowing water as one, matching Stint's own check (Zones.java:89); a source forming becomes UNKNOWN with the same block and fluid, which Stint does not count.
- Nothing changes Stint's behaviour unasked: the fluid and growth fixes were asked for; the griefing ranking only changes which cause a failure message names; OTHER would read "unknown". Stint's client is untouched (no anchor switches, plays no effects).
- Curios: `CurioChangeEvent` is a `LivingEvent` on NeoForge's bus from the server's `EntityTickEvent.Post`, with slot identifier and index; armour slot types HUMANOID_ARMOR and ANIMAL_ARMOR exist; `LivingEquipmentChangeEvent` is posted from `collectEquipmentChanges` (LivingEntity.java:2542).
- Photon 2.2.12 has `BeamConfig`, `BeamEmitter` and `startColor`, and the spike's `PhotonPiece2` compiles against them.

WHAT I WOULD VERIFY IN GAME
1. A staff right-click on unstarted tin ore starts the stint and casts nothing.
2. A direct key aimed at a far vein still casts (after finding 4's fix).
3. A villager standing over a growing sugar cane in a held zone, before and after finding 6's fix.
4. A calibration's last tap with the button held about 300 ms, survival and creative.
5. A late tracker seeing a timed run already going, and the `except` player returning.
6. A stint begun mid-channel, after finding 9.

ISSUES DURING THIS WORK
- My first Bash call tried to cd into .tasks/B-152 and the cd-task-folder command check blocked it; I reran with git -C. Cause: my own mistake, covered by the existing check, no new lesson needed.
- The worktree was being edited by another session while I read it: a Read of ZoneWatchesImpl showed 0.10.0 code and minutes later `git diff` showed 0.11.0 changes. I took 0.10.0 from HEAD via git show; my remarks on the code in progress (items 6, 7, 8) may go stale.
- Being read-only I logged nothing; the parent session can log either point if it sees fit.

Files: the sketch is C:\Users\Ace\AppData\Roaming\PrismLauncher\instances\Faetouched\.tasks\B-152\suite\heddle\docs\api-sketch-0.11.md. NeoForge sources I extracted are in C:\Users\Ace\AppData\Local\Temp\claude\s\599339531920\scratchpad\analyst011\src.
