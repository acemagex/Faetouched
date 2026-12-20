# Knack 0.1.0's signatures sketch, checked against Heddle 0.7.0 as built

An analyst's fit check (read-only), 2026-12-09, of `.tasks/B-124/suite/knack/docs/api-sketch-0.1.md` (branch `task/B-124`, 1,063 lines) against `knowledge/apis/suite-knack.md` (the contract), Heddle 0.7.0's code in `suite/heddle/src/main/java/dev/acemagex/heddle/` (main folder), Heddle's pages, and NeoForge 21.1.265's patched sources. Nothing was run in the game. Line numbers are the sketch's unless a file is named. Written as found; a partial file is still in order.

Severities: **must fix before building** (a signature every behaviour implements, a stored or synced format, or a rule every mod follows); **should fix** (the build would otherwise be redone or hit a wall); **note**.

## Findings

### 1. must fix before building: `ActivationResult.Started` carries a run every behaviour must look up again, and cannot say "acted without a run"

- **Where:** section 3.1, lines 146-151 (the frozen `ActivationResult`); 3.4, line 277 (`KnackRuns.start` returns Heddle's `Begun`); example 2, lines 731-737; example 5, lines 836-841.
- **What is wrong:** (a) `KnackRuns.start` hands back Heddle's `Begun.Started(Activity, paused, ended)` (Heddle `api/Begun.java` line 16), so every activated behaviour then calls `KnackApi.running().run(p, id).orElseThrow()` to build `Started(KnackRun)`: a second lookup and an `orElseThrow` in every behaviour, for something Knack's own `KnackRuns` just made. (b) `Started(KnackRun run)` requires a run, so a behaviour whose activation acts at once (pays the cost, runs `on_activate`, posts `KnackActivatedEvent`, sets a cooldown) and starts nothing has no case to return: `Ignored` skips the cost and the event. The case list and its components are frozen (line 13: they change only with a major version), and behaviours construct these records, so neither can be repaired later without breaking every behaviour.
- **Smallest fix:** `KnackRuns.start` returns Knack's own sealed result (`Started(KnackRun run)`, `AlreadyRunning(KnackRun run)`, `Refused(Component reason, Optional<ActivityView> by)`), keeping `KnackRun.activity()` for the timed input; and the frozen case becomes `Started(Optional<KnackRun> run)` (or `Activated(Optional<KnackRun>)`), so "acted, no run" is `Started(Optional.empty())`. The examples then lose their re-lookups.

### 2. must fix before building: a toggle mode orphaned by a swap cannot be switched off, is invisible, and blocks the next mode

- **Where:** section 6, lines 591-592 and the rows at 624-628; example 5, lines 833-841, 865 and 868; example 7, line 919 ("a running knack is the player's and goes on"); 3.8, line 387 (the HUD draws only the held stack's knacks).
- **Trace,** Tempo striking switched on, then the swap item turns that pickaxe's knack into Surge (example 7 writes a whole new component; nothing in Knack watches it):
  - Server: `engaged()` (line 848) is `carries(mainHand, tempo)`, now false, so Heddle never suppresses (`TimedInputsImpl.suppressed`, `timed/TimedInputsImpl.java` 289-300, needs `engaged && applies`) and refuses hits ("not engaged", line 311). Mining, fighting, placing all work: harmless so far.
  - Client: the beat keeps its time and `TimedClient.onTick` calls the handler's `beat()` and `tick()` for every beat whether engaged or not (`client/TimedClient.java` 175-182). Example 5's client half "plays sounds.beat locally" (line 865) without asking `engaged`, so as sketched the player hears a beat for ever with no tool showing why.
  - Right-click: activation step 3 (line 600) resolves only the held stack's active knack, now Surge, which starts (`knack:run`, no claims). Tempo can no longer be switched off by the player; only `/knack stop` (an operator), death, `/reload` or leaving survival end it.
  - HUD: `knack:held` draws only the held stack's knacks (line 387): the running mode shows nowhere.
  - A second mode (another `knack:timed_strike` knack on another tool): `knack:mode` begin meets the orphan sharing `heddle:beat` at equal priority 10 and is refused (`activity/ActivitySet.java` 160-164, `REFUSED_CLAIMED`); example 5 shows `knack.timed_strike.busy` and drops Heddle's reason, which names the holder.
  - Swapping back to Tempo later: the mode is still on, and the first left click on stone is suppressed and judged. Consistent with decision 1, but a surprise after a swap.
- **The other cases:** the knack's file removed by `/reload`: every Knack run ends with `RELOAD` (`Keep.END`; `ActivitiesImpl.onReload`, `activity/ActivitiesImpl.java` 228-230) through the previous set: fine (but see finding 10 on the ordering). The stack destroyed (lava, broken): the same orphan, with no player act to hook. The stack given to another player: the giver keeps the orphan; the receiver's right-click toggles the receiver's own mode: fine for the receiver.
- **Smallest fix,** none ending a run because the tool left the hand and none growing `KnackEndReason`:
  - **R1, one mode per player:** in `KnackRuns.start` for `RunningKind.MODE`, when another `knack:mode` run of this player is current **and not paused**, end it first (`STOPPED`, recorded before `Activity.end()`), then begin. A paused one means something higher (a stint's session) holds the claim, so the refusal stands. No behaviour codes this.
  - **R2, the swap ends what it takes off:** `knack:swap`, `knack:remove` and `knack:grant` with `replace`, when the context's actor is a player with a current mode run of the knack being taken off, end that run (`STOPPED`). The burst (`PLAIN`) keeps example 7's behaviour: it ends by itself.
  - **R3, segment 4:** the beat's sound and the cue only while `engaged` (the contract, `suite-knack.md` line 165: "the cue and the beat's sound come back with the tool").
  - Widen `STOPPED`'s comment (line 167) to "ended by code, or by Knack when another mode replaced it or an outcome took its knack off the tool"; decide now, since the list is frozen. What remains (a destroyed or given-away stack) is then harmless and ends at death or reload: say so in the lifecycle table.

### 3. must fix before building: "never read the client's clock" does not keep the two sides' break speeds agreeing; every speed that ends, ends on the server first

- **Where:** section 3.1, lines 97-101 (the `breakSpeed` rule); section 8, line 683; section 11, line 962 and P9 (the rule written into `suite/README.md` for every suite mod); example 2, lines 742-744; example 4, line 822.
- **The game's judge:** at `STOP_DESTROY_BLOCK` the server multiplies its speed **now** by the ticks since the start and accepts at 0.7 (`ServerPlayerGameMode.handleBlockBreakAction`, sources lines 206-207); at `START` it breaks at once only if its own progress is 1 or more (line 183). So a slower client is harmless and a client above about 1.43 times the server's speed flickers blocks back. In survival an instant break sets no `destroyDelay` (`MultiPlayerGameMode.startDestroyBlock`, client sources lines 136-185; only creative sets it), so at a burst's 8 times on stone the client breaks a block a tick.
- **Moment by moment** (window = the packet's one-way trip plus up to a client tick):

| Moment | Changes first | Disagreement | Direction |
|---|---|---|---|
| Burst starts | server (`begin`, then `save`, then `PlayerData.set`, sent at once: `ActivitiesImpl.java` 147-148, `api/PlayerData.java` 157-159) | one window | client slower: harmless |
| Burst ends by time | server, at its player tick when the clock reaches `endsAt` (`ActivitySet.tick` line 228, `ActivitiesImpl.onTick` 233-244) | one window | **client faster: every block it breaks in the window flickers back (about 1 to 3 at ordinary pings, each burst)** |
| Ramp step rises | server (`updateData`) | one window | client slower: harmless |
| Ramp step falls one step (0.25 of 2.5) | server | one window | client faster by at most 1.11 times, under 1.43: harmless |
| Ramp step drops to plain at once (`costRefused`, line 796; death, game mode, `/reload` clearing data) | server | one window | **client faster by up to 2.5 times: flicker on a block finished in the window, likely on blocks the step made instant** |
| Run paused by a stint | server (only `knack:mode` pauses; `KnackView.running()` is false when paused, line 283) | one window | client faster; harmless today (the strike sets no speed), a trap for any speeding `MODE` behaviour |
| Tool swapped in the hand | no disagreement | none | the client restarts the block on any stack change (`MultiPlayerGameMode.sameDestroyTarget`, 278-280) and sends the carried item before its next destroy packet (`ensureHasSentCarriedItem`, line 202 and the tick); the server reads the main hand in that order |
| `/reload` changing definitions | server (the new set is installed in the reload's apply stage; clients get it at `OnDatapackSyncEvent`, ticks may run between) | from apply to the client's receipt | client faster where the server lost a speed: rare |

- **What `view(...).running()` is on a client:** `Activities.list(Player)` reads `heddle:activities` (`ActivitiesImpl.list`, 167-171, through `PlayerData.get`): the copy NeoForge's attachment sync last delivered, replaced whole at every `save` (each begin, end, pause, resume and `setTimed`) and on login, respawn and travel. On the server it is the same `PlayerData`, written at each change. So example 2 keeps the sketch's rule, and still flickers at every end. Heddle's own sketch states the falling case backwards (`api-sketch-0.7.md` line 820: "a step that falls drops on the server first, and the block breaks a little late, without flicker"): when the server drops first, the client is the faster side.
- **Smallest fix:** state the rule asymmetrically, in `breakSpeed`'s javadoc, section 8 and P9: *the client may be slower than the server, never faster: a speed begins on a client only from what the server sent, and a client may end a speed early by its own clock.* Then the burst's `breakSpeed` on a client drops the multiplier once its own clock (`KnackView.clock()`) is within a margin of `endsAt` (about 10 ticks, wider than a bad ping), and on the server reads the run alone; the ramp falls a step at a time (or the reset is sent a few ticks ahead of being applied on the server). Correct line 820 of Heddle's sketch in the same breath, since segment 3 will read it.

### 4. should fix: `Knacks` methods with no level are ambiguous in single player, where a wrong pick makes every cost 0

- **Where:** section 3.2, lines 211-230 (`knack(id)`, `all()`, `toolType(id)`, `slots(stack)`, `playSound`), lines 187 and 190 (on a client `onActivate` is empty and the cost amount a constant 0), section 4.3 line 563.
- **What is wrong:** in single player the server's set and the client's set live in one JVM behind one static `KnackApi.knacks()`. A server-thread call that reached the client's set (the strike's `settingsOf(key)`, line 851; the per-block cost; `KnackCosts.amount`) would take every cost as 0 and never run `on_activate`, silently, in single player, which is where the play stop is played, and the dedicated-server test world cannot see it.
- **Smallest fix:** say how a level-less call picks its set (by the calling thread: the logical server's thread gets the server's set, any other the client's), or give those methods a `Level` or `LogicalSide`; add to section 14's person checks "in single player, a per-block and an activation cost wear the tool".

### 5. should fix: section 13 point 2 is mistaken; Knack can fill the costed knack's ID at read time, and should, before format 1 is fixed

- **Where:** section 13, line 977; section 7, lines 638-639.
- **What is wrong:** "a knack file's rule is read late ... so Knack cannot fill a default at read time either." Heddle's late binding keeps the settings JSON it was handed and re-parses that JSON whenever the types change (`rule/Bound.java` 37-41 and 91-110; `rule/Reader.java` 141 and 156). So Knack, reading a knack file, can add `"knack": "<this file's ID>"` to every `knack:charge` and `knack:running` object that lacks one before handing `cost.amount` to `RuleReader.quantity`; the key survives every re-resolve. As sketched, an omitted `knack` inside a knack file means "the active slot's knack", which is wrong for a passive knack's cost, and a later `RuleContext.value` would change what existing files mean.
- **Smallest fix:** inside a knack file an omitted `knack` means this knack (filled at read time as above); elsewhere it keeps meaning the active slot's. No phase 2a file changes.

### 6. should fix: one of section 11's mutants cannot bite, so `node tools/suite.js mutants` fails in commit 1

- **Where:** section 11, line 958: "rule 4, ... `api.client` reached from common code (`KnackDefinition` naming `KnackClientBehaviour`)" and "The rules need no new code".
- **Evidence:** rule 4 knows only `CLIENT_PREFIXES` (`net/minecraft/client/`, `com/mojang/blaze3d/`, `com/mojang/realmsclient/`, `net/neoforged/neoforge/client/`: `tools/suite.js` line 105, applied at 338-350). A common class naming `dev/acemagex/knack/api/client/KnackClientBehaviour` names none of them, so the check passes that copy, and `mutants` requires every breach to fail (`suite.js` 552-556).
- **Smallest fix:** extend rule 4 with "common code names no class under the mod's own `client` packages" (a real server-safety rule: such a class drags `GuiGraphics` and `LocalPlayer` in when resolved), with its case in `tools/test-suite.js` and the README's rule 4 text; or drop that mutant. Either way "no new code" is not so.

### 7. should fix: no version handshake for the component's network form (Qualia has one)

- **Where:** section 3.9, line 407 ("It registers no network payload of its own"); 3.3, line 243 (`KnackSlots.STREAM_CODEC`).
- **Evidence:** Qualia's component is "versioned by the `qualia:format` payload, which NeoForge compares at login" (`suite/qualia/.../value/QualiaValues.java` 20-22; `net/FormatPayload.java` 10 and 32: a payload type never sent, registered for its version). Knack's definitions channel carries its own format (line 563), but the component's network form does not: a client on a Knack build whose stream codec differs misreads every stack with knacks instead of being refused at login.
- **Smallest fix:** one never-sent `knack:format` payload, as Qualia's. Adding it later also works, hence not a must.

### 8. should fix: the definitions channel has a hard 64 KiB ceiling, past which no client gets any knack

- **Where:** section 4.3, line 563.
- **Evidence:** Heddle does not truncate or split: a channel value over the limit is logged and **not sent** (`sync/SyncService.java` `payloadOf`, 127-131), so every client then holds no definitions: no tooltip, no activation note, no client-side `breakSpeed` hooks. The JSON "as the server accepted it" includes what the client skips (`cost.amount`, `on_activate`, line 680), and the gameplan foresees knacks per tool type and later for equipment and parts. If the strings go through `ByteBufCodecs.STRING_UTF8`, one file is also capped at 32,767 characters.
- **Smallest fix (format 1, now):** send each file without `cost.amount` and `on_activate`; state the budget on the page; log a warning at load (and in `/knack list`) above about 48 KiB encoded. Ordering is sound (Gson keeps key order, slots are a list, tool type ties fall to the ID); a client lacking a behaviour's mod leaves that file out and shows nothing, while the server still applies that knack's speed (server faster: harmless).

### 9. should fix: one cost per knack is baked into the api, though the rest is ready for several

- **Where:** section 3.2, line 184 (`Optional<CostSpec> cost()`); 4.1, line 472; example 2, line 711 ("a file holds one cost").
- **What is wrong:** `BehaviourSpec.costs()` is a set (line 74) and `KnackCosts.amount` takes the `when` (line 317), so only the file and `KnackDefinition` hold one. A knack costed on activation and per block while it runs is foreseeable. Accepting a list in the file later is additive; the api method would need a twin and a deprecation.
- **Smallest fix:** `List<CostSpec> costs()` now, and the reader taking an object or a list with distinct `when`s.

### 10. should fix: the lifecycle table (section 6, lines 614-629) against Heddle's code: omissions and two orderings to write down

- **Login and the beat:** Heddle restarts a restored activity's timed input itself, from the spec saved with the activity, **before** the owner's `restored` (`ActivitiesImpl.java` 303-308: the observer's `restored`, then the listener's; `TimedInputsImpl.restored`, 174-205). So the strike's `restored` must not start another (it would get `Optional.empty()`: `TimedInputsImpl.java` line 115), and the restored input carries the `data` (cue colours) saved when it started, not the current file's. Say so in the Login row and example 5.
- **Login with the knack's file gone:** Knack ends it itself (its own `GONE`, then `Activity.end()`). There is no previous set at login, so `behaviour.ended` cannot be called: say so. Heddle never reports `KIND_GONE` (declared in `api/EndReason.java` line 29, used nowhere; a gone kind is dropped with a log, `ActivitiesImpl.java` 286-287), so `EndReasonTest`'s `KIND_GONE` row maps dead code. Also end (`GONE`) a restored run whose knack's behaviour now has another `RunningKind` or is never activated (a pack changed between restarts).
- **`/reload` reaches players online only:** `ActivitiesImpl.onReload` walks the player list (228-230), and Knack's data clearing will too. A player offline, or one who disconnects inside the reload, keeps runs and data, which come back at login (a restored mode with the old beat). Write "players online" and accept it.
- **`/reload` ordering:** Knack's loader installs the new set in the reload's apply stage, before `PlayerList.reloadResources` posts `OnDatapackSyncEvent`, where Heddle ends the runs (`RELOAD`). Ticks can run between. So "the previous set" (line 594) must be kept until Heddle has told the ends: register Knack's own `OnDatapackSyncEvent` listener below Heddle's priority and drop the previous set there. Do not instead defer installing to that event: Heddle's channel computes its value at send time in its own handler (`SyncService.onDatapackSync`, 87-93) and would send the old set.
- **Death ordering:** Knack's data clearing (`LivingDeathEvent`, lowest) runs after Heddle's ends (also lowest) only because Heddle registered first (same priority, registration order; Knack is constructed after Heddle by its `AFTER` ordering). Write the dependency where it is coded.
- **The End's exit portal:** a respawn without a death (`PlayerList.respawn` keeping all data; `PlayerEvent.Clone` with `isWasDeath()` false, so `AttachmentInternals.copyEntityAttachments` copies every attachment, lines 52-58); `PlayerRespawnEvent` restarts beats (`TimedInputsImpl.onRestart`, 231-250); no `PlayerChangedDimensionEvent` and no death: runs, cooldowns and data kept. Add a row.
- **Missing one-liners:** keepInventory changes only the stack (death still ends runs and clears data); a totem stops `die()`, so no `LivingDeathEvent` and nothing ends (right: no death); `/kill` is a death; spectator ends runs with `GAME_MODE` and clears data.
- **Game mode wording:** Heddle never ends "at once on the game's event": `onGameMode` only marks the player and the next tick checks (`ActivitiesImpl.java` 222-225, 236-239).
- **Checked and sound:** cooldowns on the player's clock: the clock saves its reading with the player's data (`activity/PlayerClock.java` 65-69, read back 73-76) in the same save as `knack:state`, so they agree after logout, a restart and a crash.

### 11. should fix: the interface as a behaviour author meets it (casts, double lookups, an Optional that is never empty)

- **Casts to `ServerPlayer` in server-only hooks:** `activated`, `charge` and `costRefused` (lines 95, 105, 116) reach the player through `KnackContext.player()`, typed `Player` (line 138) because the context is shared with `breakSpeed` and the HUD; examples cast at lines 733, 796 and 834. Fix: a `ServerPlayer player` component in `ActivationRequest` (line 143) and `KnackCostRefused` (line 156), and a record of its own for `charge` (`ChargeQuery<S>(ServerPlayer player, KnackContext<S> knack)`), so `charge` can grow without growing `KnackContext`. Knack alone constructs these records, so a component added later breaks only record patterns; still cheaper now.
- **Typed lookups every behaviour writes for itself:** the ramp's `cast(k)` (line 804), the strike's `heldContext(p, key)` and `settingsOf(key)` (lines 851, 857): unchecked casts from `KnackContext<?>` and `KnackDefinition<?>`, and a timed input's owner key parsed back into an ID. Fix (additive, on Knack-implemented interfaces): `<S> List<KnackContext<S>> held(Player, KnackBehaviour<S>)`, `<S> Optional<KnackDefinition<S>> knack(ResourceLocation, KnackBehaviour<S>)` (matched by behaviour identity), `Optional<KnackContext<?>> held(Player, ResourceLocation knack)`.
- **`KnackContext.carried` is `Optional`** (line 138) though always present in `activated`, `breakSpeed` and `costRefused` (line 137): every behaviour unwraps it. A note on each record, or a non-optional accessor on those records.
- **Can segments 3 and 4 be written without touching `api`?** Yes, with the casts above. The ramp learns "mining, as the server sees it" from NeoForge alone: `PlayerInteractEvent.LeftClickBlock` is posted on the server for `START`, `STOP` and `ABORT` (`ServerPlayerGameMode.handleBlockBreakAction`, line 139) and `BlockEvent.BreakEvent` covers an instant break (Heddle's `api-sketch-0.7.md` lines 770-791). It must skip cancelled `LeftClickBlock` events (the strike's suppression cancels `START`, `TimedInputsImpl.onLeftClick` 283-286). Its server-only bookkeeping cannot be an attachment: segment 3 may not edit `Knack.java`, and `RegisterKnackEvent` comes at common setup, after registries freeze. So a map keyed by UUID, cleared on logout and server stop; say so in section 10 beside P5.
- **A tick hook:** not needed now; the ramp's own `PlayerTickEvent` listener does it, and a default method later changes no record.
- **One record per method:** kept everywhere; only `charge` shares `KnackContext` (see above). `paused`, `resumed` and `restored` share `KnackChange`, which can gain Heddle's `by` for all three.
- **The client half:** the burst's "plays ready when the cooldown runs out" (line 822) has no hook outside the HUD methods, which are asked only while the held stack carries the knack (line 378): segment 3 needs its own `ClientTickEvent` listener (or a side effect in `renderHud`); say which.

### 12. should fix: a strike beside a passive per-block knack can break the block and then find its own cost would break the tool

- **Where:** section 3.5, line 328; example 5, lines 858-860; P8.
- **Evidence:** `PlayerActions.breakBlock` breaks through `ServerPlayerGameMode.destroyBlock` (`action/PlayerActionsImpl.java` line 153), which posts `BlockEvent.BreakEvent` (sources line 249) before the game's wear (`mineBlock`, line 270). So Knack's per-block listener runs for the strike's own breaks. The strike knack is never charged twice (a file holds one cost and the listener charges only `"block"` costs), but a passive per-block knack on the same tool is charged inside the break: after the strike's `check(STRIKE, pos)` and before its `take(STRIKE, null)`. The `take` can then answer `WouldBreak` after the block already broke: the strike acted unpaid, and the player is told afterwards.
- **Smallest fix:** the strike's `check` counts what that break will also take (`KnackCosts.check(…, STRIKE, pos)` adds the tool's `"block"` amounts for that block), or P8's single `takeAround` does it. Rare in 0.1.0 (no passive per-block knack in the pack).

### 13. should fix: no rule that a tool type is asked of the stack alone, which both a cache and the two sides' agreement need

- **Where:** section 4.2, lines 535 and 542; section 6, line 610; 3.8, line 387.
- **What is wrong:** `toolTypeOf` and the picks run on every `BreakSpeed` (each tick, both sides), on every frame for the HUD (Heddle asks a `HudPiece` for `visible`, `width`, `height` and `render`: `api/client/HudPiece.java` 15-24, so four resolutions a frame unless memoised), for every tooltip frame, and per player per tick in the ramp's listener. A `heddle:tool_can` "no" builds a translatable component with the stack's hover name each time (`tool/ToolRulesImpl.java` 76-77). Cheap at one tool type; the problem is the format: the load rule asks only `answersOnClient`, so a client-safe condition that reads the world (light, time of day) is accepted, can answer differently on the two sides at a boundary, and then break speed disagrees (finding 3).
- **Smallest fix:** write into the tool type format now that `stacks` and every pick's `when` are asked of the stack alone (item and components); then cache `on(stack)` keyed by the item and its component patch (`ItemStack.isSameItemSameComponents`, `hashItemAndComponents`), a definitions generation and Heddle's types generation, with a per-frame memo for the HUD.

### 14. note: question 1 (a strike mode on while another item is held): no fault in Heddle; decision 1 is met

- When `engaged` is false, Heddle suppresses nothing: the server cancels a `LeftClickBlock` `START` only when an input is engaged **and** applies (`TimedInputsImpl.suppressed`, 289-300; `onLeftClick`, 283-286) and refuses hits "not engaged" (line 311); the client's `onAttack` returns before cancelling (`TimedClient.java` line 147) and also returns when the target is not a block (line 146), so attacking a mob is never touched. Mining with a shovel, fighting and placing blocks all work.
- The claim on `heddle:attack` suppresses nothing by itself: `Claims.ATTACK` is read only by `TimedInputsImpl.start` (line 108, to allow `suppressMining`) and by the arbiter's conflicts (`ActivityRules.sharesClaimWith`). It decides who wins, nothing more.
- The beat's start reaches the client whatever is held, and `beat()` and `tick()` are called for every beat (`TimedClient.java` 175-182). Whether the sound plays and the cue shows is segment 4's client handler's choice: it must ask `engaged` (finding 2, R3; the sketch's line 865 does not say so).

### 15. note: question 6 (the rule types the example files use): no fault, two caveats

- `heddle:if` as a quantity reads `condition`, `then` and an optional `else`, and gives 0 without one (`rule/Builtins.java` 208-217); `heddle:compare` reads `left`, `op`, `right`, with `op` one of `<`, `<=`, `=`, `>=`, `>`, `!=` (367-381); a bare number reads as a constant (`Reader.java` 148-152); a type with no namespace is Heddle's (`Reader.typeId`, 236-238). Momentum's cost reads exactly as written.
- `heddle:tool_can` reads `ability` by name and looks it up at each test; it answers on a client, as type and as bound rule (`tool/ToolRulesImpl.java` 56-99). A rule in a knack file is read late, as section 13 says (`Bound.java` 15-17, 91-110).
- Caveat 1: an unknown type is **not** a read error (`Bound.first`, 64-71: logged, answers as a stand-in). A typo in `cost.amount` loads and costs 0, so section 4.1's row "a `cost.amount` that does not read" will not catch it, and `KnackReaderTest` must not expect it to. Caveat 2: an unknown type in `stacks` resolves as not answering on a client and is refused as "needs the server", a misleading message: Knack should name the unknown type.

### 16. note: question 8 (cost), the rest of it

- Order: the per-block cost in `BreakEvent` comes before the game's wear and counts it through `breakingNext`, as H4 says. Unbreaking reduces only what `hurtAndBreak` takes (`PlayerActionsImpl.java` line 210), while the check uses the full amount (conservative). A tool with no durability, or a player with infinite materials, is `Free` (line 204). An instant break still posts `BreakEvent`; the game's wear is 0 at hardness 0 (line 227).
- Section 12 point 1 is true, but its second reason is not: the check is deterministic (`amount + wear >= remaining`, 216-218), and the damage reaches the client with the stack; Unbreaking acts only on what is taken. The real obstacle is that the amount may be server-only (P11's `knack:charge`). Also, on a nearly worn tool Momentum gives one fast, unpaid block per ramp cycle (`costRefused` drops the step, and the ramp rebuilds while mining continues); segment 3 can hold the step at 2 or below while the cost would break the tool.
- The strike's own break and the per-block listener: finding 12.

### 17. note: question 10 (the build and the tests)

- The test rows reach Heddle's internals as H14 and H16 do, but not "by reflection": they call `onTick` directly on the object `HeddleApi.activities()` returns (`h14_heddle_actions.js` lines 65 and 314; `h16_heddle_timed_input.js` 48 and 94-95), and H16 uses `TimedInputsImpl.instance()`. Fix the wording.
- H15 does not post `UnusedUseEvent` itself: it drives `UnusedUseService.instance().receive(fake, payload, tick)` (`h15_heddle_unused_use.js` line 85), which runs Heddle's checks and posts the event. Posting `new UnusedUseEvent(...)` works (public constructor, `api/UnusedUseEvent.java` line 37) but skips the note's path; `receive` with Knack's note would also prove the note travels.
- A stand-in's own tick does nothing, so Knack's `PlayerTickEvent` listeners (the once-a-second data check, the ramp's tick) are not driven by these rows; K4 will need to post `PlayerTickEvent.Post` or call Knack directly. Knack's death and game-mode data clearing must also accept a `FakePlayer` under `-Dknack.test=true` (the sketch names the switch only for activation, break speed and the cost), or K3's "clears the data" row fails.
- `AddPackFindersEvent` works on a dedicated server: it is posted for `SERVER_DATA` by `ResourcePackLoader.populatePackRepository` (sources lines 69-74), and `addPackFinders` reads a folder in the mod's own file (`AddPackFindersEvent.java` 70-84). The folder needs a `pack.mcmeta` (`Pack.readMetaAndCreate`); with `alwaysActive` true it is always on; a world that once ran with the switch logs a missing pack without it, which is harmless.
- Section 11 otherwise keeps the README's rules: priorities 0 and 10 sit in the bands (README "Rules every suite mod follows in play", 2); the rule 1, 2, 3 and 6 mutants bite as the check is written (`suite.js` line 284 for a declared `qualia`; the prefix scans for the rest). Only the rule 4 mutant fails: finding 6.

### 18. note: question 7 (formats), what needs no change

- Carriers other than the main hand: the component sits on any stack; the activation note would gain a `carrier` key later (additive, absent means `HELD`).
- A slot holding more than one conferred knack: the contract foresees none; a pack adds a slot instead.
- Per-knack data that must outlive death: a `BehaviourSpec` flag later (additive); `knack:state`'s form already holds it.
- `KnackSlots.CODEC` refusing a newer format follows Qualia (`QualiaValues.java` 55-58). Such a refusal makes the whole stack fail to load, so a stack saved by a newer Knack is lost on a downgrade. Accepted precedent; worth a line in the README.

### 19. note: smaller things in passing

- Example 5, line 836: a refused mode start shows `knack.timed_strike.busy` in place of Heddle's `Begun.Refused.reason()`, which names the holder; pass it through.
- Activation step 7 (line 604): `take` after `Started` can still answer `WouldBreak` if the stack changed between the check and the take (the behaviour's own act, `on_activate`); say whether the new run is then ended or kept.
- `time_of_day` and `moon_phase` are client-safe yet read the world (`rule/WorldRules.java` 54-57), which is what finding 13 guards against.
- Checked and sound: logout, login, a portal, the server restarting and a script reload match Heddle (`ActivitiesImpl.onLogout` 198-204 ends only kinds that end; `onChangeDimension` 213-216; the restore at login 282-313; `TimedInputsImpl.onLogout` saves the beats left, 256-275); the respawn copy (`keepOnDeath` registers `copyOnDeath`, `PlayerData.java` 107-111, and NeoForge copies at `PlayerEvent.Clone`, `AttachmentInternals` 57-58).

## The brief's questions, one line each

1. A strike mode on while another item is held: no fault in Heddle, decision 1 met (finding 14); the beat's sound and cue are segment 4's to gate (finding 2, R3).
2. An orphaned toggle: must fix (finding 2).
3. Both sides agreeing on break speed: must fix (finding 3).
4. The lifecycle table: should fix (finding 10); the clock and cooldowns, logout, login, portal and restart rows checked and sound (findings 10 and 19).
5. The interface: must fix for `Started` (finding 1); should fix for the rest (finding 11); no tick hook needed now.
6. The rule types: no fault, two caveats (finding 15).
7. Formats: should fix (findings 7, 8, 9); the rest needs no change (finding 18).
8. Cost: should fix (finding 12); the rest checked (finding 16).
9. Performance: should fix (finding 13).
10. The build and the tests: should fix (finding 6); the rest checked, with wording fixes (finding 17).
11. Anything else: findings 4 and 5 (should fix), finding 19 (notes).

## The plan session's rulings (2026-12-09, session a0e04d03)

Sent to the B-124 session as corrections to the sketch. "Accepted" means the sketch is changed as the finding's smallest fix says, unless a line here says otherwise. Three points wait on the author and are marked.

| Finding | Ruling |
|---|---|
| 1 | Accepted. `KnackRuns.start` returns Knack's own result carrying the `KnackRun`; the frozen case is `Started(Optional<KnackRun>)`. |
| 2 | Accepted as the sketch's proposal, **the author to confirm** (choice A10): R1 (a new mode ends the player's other unpaused mode), R2 (an outcome that takes a knack off a tool ends its actor's mode run of that knack), R3 (the beat's sound and cue only while engaged, written into example 5 and into segment 4's brief). A run still never ends because the tool left the hand. No new end reason: `STOPPED`'s comment is widened. |
| 3 | Accepted, with one change to the fix: the player gets the stated duration. The rule is "a speed rises on the server first and falls on the client first; the client is never the faster side". For an end by time the server holds the speed a margin past the end the client plays to (the run's own end is the stated duration plus the margin; the client's `breakSpeed`, HUD and cooldown read the stated duration), not the client ending early. For a fall the server decides (a refused cost, a ramp lapsing), the server applies it a margin after sending it, or falls a step at a time. The sketch says which fields carry this and shows examples 2 to 4 keeping the rule. P9's rule for every suite mod is restated the same way. |
| 4 | Accepted: every `Knacks` call says which set it reads (a `Level` or a side), and the author's checks gain "in single player, an activation cost and a per-block cost wear the tool". |
| 5 | Accepted: inside a knack file an omitted `knack` in `knack:charge` and `knack:running` means that file's knack, filled at read time. Section 13 point 2 is withdrawn as a want from Heddle. |
| 6 | Accepted as the extension, not the dropped mutant: rule 4 gains "common code names no class under the mod's own client packages", with its case in `tools/test-suite.js` and the README's text. If Heddle or Qualia as built breach the extended rule, the session reports it and changes neither. |
| 7 | Accepted: a never-sent `knack:format` payload, as Qualia's. |
| 8 | Accepted: the channel carries each file without its server-only parts, the page states the budget, a warning at load past about 48 KiB. Splitting the channel is a want from Heddle, not Knack's to build. |
| 9 | Accepted: `List<CostSpec> costs()`; the file's `cost` is an object or a list with distinct `when` values. |
| 10 | Accepted, every point: the rows and orderings are written into the table and where each is coded. |
| 11 | Accepted, every point, including the typed lookups on `Knacks`. |
| 12 | Accepted: a strike never breaks a block it cannot pay for. One call does check, break and take (P8's alternative), counting the tool's per-block costs for that break. |
| 13 | Accepted: the tool type format says `stacks` and every pick's `when` are asked of the stack alone; the cache is keyed as the finding says. Knack cannot enforce it (Heddle has no such declaration): a want from Heddle. |
| 15 | Caveat 1: the page and `KnackReaderTest` do not claim an unknown rule type is refused. Caveat 2: Knack's message names the unknown type. |
| 16 | Section 12 point 1 keeps its conclusion and drops the Unbreaking reason. For segment 3's brief: hold the ramp's step at 2 or below while its cost would break the tool. |
| 17 | Accepted: the wording, `UnusedUseService.receive` with Knack's note in K3, the test switch covering the data clearing for a stand-in, the test pack's `pack.mcmeta`. |
| 18 | A README line on a downgrade losing stacks saved by a newer Knack. |
| 19 | Heddle's refusal reason is passed through. An activation whose cost answers `WouldBreak` after `Started` (the stack changed in between): the run is stopped (`STOPPED`), nothing is taken, the player is told. |

The plan session's own points, from reading the sketch:

- `/knack` commands state their permission level (2 for those that write).
- The mod's pages (not this sketch's segment 5 examples) write a pack's IDs as `mypack:`, never `faetouched:`.
- P13 counts its loads as "all the jars, Heddle alone, and Heddle with each feature mod alone" without a number.
- P10: the version and the change list are raised by a build session the plan's session names once segments 3 and 4 are both merged, since the plan's session writes no mod code.
- The javadoc of `KnackRunning.updateData` states the rule that a knack's data is cleared at death, at a reload and on leaving survival.
- P1 to P7, P11, P12 and P14 stand as proposed.

Wanted from a later Heddle, recorded in Heddle's contract (none blocks phase 2a): an owner's note on `Activity.end`; a client-safe "item is" condition; a way for a condition type to declare it reads the stack alone; a sync channel that splits a value past 64 KiB.

**Corrected after the sketch's second version (2026-12-09):** finding 8 calls 64 KiB a hard ceiling; it is not. Heddle refuses a value only past `SyncPayload.MAX_VALUE_BYTES`, 1,000,000 bytes (`sync/SyncPayload.java` line 17, `sync/SyncService.java` 126-131, whose log line gives 64 KiB as guidance). Past it a joining player gets no value and a connected client keeps the old one after a `/reload`. The ruling on finding 3 also needed one more piece, which the session added: toggling off, `STOPPED`, `RELOAD` and a pause hold the server's speed for the margin too, not only an end by time. Two choices the second version added are accepted: P15 (the margin is a constant of 10 ticks in the api, not a setting) and P16 (the extended rule 4 excepts a mod's `@Mod` entry class naming its own client entry class behind the dist check, which is how Heddle as built is written).

Waiting on the author: the sketch's choices A1 to A8; A9, whether Momentum and Surge speed a pickaxe on every block (dirt included) or only on blocks a pickaxe is the right tool for; A10, the rules of finding 2.
