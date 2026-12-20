# Stint's live sessions made real, and a party of holders (the signatures sketch, segment 8)

On paper first (B-186, segment 8 of the systems suite), then built as **Stint 0.9.0** (B-199), after the veins' new order (0.8.0, B-182). Below, the sketch as it was written before the build, except where "As built" says otherwise; section 9 is the order it was built in.

**As built (B-199, 2026-12-16), where it differs:**
- "The whole zone loaded" (2.6, 3.1) is asked two ways at once: Heddle watches the zone, and every chunk of it is loaded now. A chunk near loaded ones can stop being loaded with no unload ever told, so a session also stands still then, and `unloading` is heard only at the first unload the game tells.
- A plot disturbed while part of it is not loaded, but no unload is told yet, fails once all of it is back, for that cause, unless the server stops first: the waiting failure is not saved, and the comparison below judges the plot instead. After the first unload told, or with the server down, nothing watches it: the comparison on its return finds what changed, with no cause, so a block that came into air is taken as it is and does not fail it.
- Rule 8 (7.4): the tool runs the faults (`testing/world-faults.json`), since B-179 lets it mark a behaviour (`testing/behaviours.json`) and a step's setting (`schemas/kinds.json`); no control jars by hand.
- 7.2's tests have other names: `LatestTest` (`CoalesceTest`), `ActBucketsTest` (`RateTest`), `HoldersTest` (`PartyTest`), `LiveReadTest` (the `ReadersTest` additions). `CheckpointTest` and `EndOrderTest` are server rows instead (`live-checkpoint` and the save, restart and disturb rows). 7.3's rows are in `testing.md`, section 2c, with those the reviews added.
- A client half hears a record go through `net/LiveKnown`, after a reset or a sequence gone too.

**Revised after an analyst's check (2026-12-14, before any build).** Its findings, and what changed here (the sections below are the revised text):
- **The whole zone loaded, on every path** (F1): Stint's `loaded` test for a zone read only its corner's chunk, and a chunk load ran a zone's passed deadline with no test at all; a live record's deadline, end, tick, acts and commands now wait for every chunk of its watched box.
- **The save** (F2): vanilla writes saved data only when it is marked changed, and Stint drops its engine on `ServerStoppingEvent`, before the server saves; the record file is now marked changed whenever a live checkpoint may have changed, and every in-memory checkpoint is written at the stopping event.
- **A live mechanic's own blocks** (F3): Heddle's watch places with neighbour updates, so a plant on the plot could pop and be reported as a disturbance inside `begun`; a live `place` sets its expected block and places without neighbour updates, a disturbance found during a live call is applied after it returns, an end is never re-entered, and `begin` answers `Refused` when the stint ended while beginning.
- **Trellis's world side** (F4): its pests and tool read the session outside any Stint call; 0.9.0 adds a read accessor and acts with no player (`ActSource.WORLD`).
- **`unloading` and `loaded`** (F5, F6): no world change while a chunk unloads (it is already marked not loaded); `loaded` fires on every full load, held or not, after the zone is compared again.
- **The act cap** (F7): 0.6.0 already caps `stint:act` at 4 a player a tick; the new bucket replaces it.
- **The rows** (F8): a pass from a tick, the move between activity kinds, faults that can bite, the stand-ins' activity tick, `heddle.test=true`.
- **The moderate points:** no change to completing with no harvester (M1); prune never refused (M2); the first checkpoint and a throwing `begun` (M3); begin arguments lost when the live step does not begin at once (M4); which hooks resolve (M5); live sessions on zones only (M6); `length` required, one live session a sequence, never optional, each a new refusal (M7, m14); acts refused while the zone is partly unloaded (M8); a garden's checkpoint about 31 KB (M9); acts dispatched by a live step's settings, the session lookup, ending the old activity first (M10); and the minor ones (names, the end's order, holders sent to a new watcher, joining by the gardening tool, the adapter's end, about 2,000 places, the 8-block range, the cost of no idle).

**Sources read for it** (what the page says Stint does today is read in these, at Stint 0.6.0 as installed, unless it names 0.7.0):
- Stint's contract, `knowledge/apis/suite-stint.md`: "What a stint is", "A step", "The record" and its sending table, "The world's clock", "The session, leaving, failing", "Stint as a library", "A plot shared by friends", "What the author has settled since", the segments table (row 8) and "7 to 12. The garden"; the author's C3, C4, C5, C12 to C19.
- Trellis's contract, `knowledge/apis/suite-garden.md`: "Timers", "A shared plot", "Failing, and what it costs", "The cut", "The boundary, as an interface", **"What Trellis asks of Stint" (S1 to S12)**, and its open questions 7 and 8 (the two disagreements `knowledge/mods/trellis.md` leaves open for 9b).
- Stint 0.6.0's code: `api/` (`LiveMechanic`, `LiveContext`, `LiveAct`, `Party`, `Stints`, `StepContext`, `StepType`, `StepFormat`, `RecordView`, `ActSource`, `StintRecords`, `client/`); `step/LiveSession` (the stub); `run/Engine`, `Sessions`, `Zones`, `Ctx`; `net/Payloads`, `Sender`; `record/RecordFile`, `Rec`; `data/Readers`, `StintData`; `Stint.java`; `test/TestMechanic`; `docs/data-formats.md`, `docs/testing.md`.
- Stint 0.7.0's sketch, `git show task/B-184:suite/stint/docs/api-sketch-0.7.md` (section 4, `remains`; the touch guard; `StepContext.dropMembers`; its rows' form).
- Trellis 0.1.0: `core/rules/GardenHost`, `GardenSession`, `GardenState`, `GardenView`, `GardenAct`; `core/world/WorldHost`, `PestEntity`, `GardeningTool`.
- Heddle: `docs/activities.md`, `api/ActivityRules`, and in its code (the analyst): a kind with no `idleTicks` never ends for idleness (`ActivitySet`), and distance to a box anchor is to the box, 0 inside (`ActivitiesImpl`); the zone watch's `place` sets the block with flags 3 (`ZoneWatchesImpl`).
- Vanilla 1.21.1 and NeoForge 21.1.265 by `javap` (the analyst): `SavedData.save` writes only when dirty; `ServerStoppingEvent` is posted before `stopServer()` saves; `ChunkEvent.Unload` comes after the chunk is marked not loaded and before it is saved.

## 0. The version rule, and what is additive

Stint's rule (the contract's "The discipline it needs"): a minor release may add api; a **break** is a removed or changed public method, type or constant, a new abstract method on an interface system mods implement, a stored or sent format read differently, a data field's meaning changed, or an event's timing changed.

| Change | Kind | Additive? |
|---|---|---|
| `LiveMechanic` gains nine `default` methods (2.1) | api, an interface system mods implement | **Additive** (default methods only) |
| `StepType` gains three `default` methods taking the settings: `acts(S)`, `actType(S)`, `clientActs(S)`, each returning the type-wide answer by default (2.7) | api, an interface system mods implement | **Additive** |
| `LiveContext` gains five methods (2.2); in a live context `state()` and `state(next)` keep the checkpoint by reference, never encoding at once | api, only Stint implements it | **Additive**: only Stint implements `LiveContext`; the stub threw on both, so nobody relied on `StepContext.state(next)`'s "encoded and written into the record at once" for a live context |
| New records `LiveBegin`, `LiveHolder`, `LiveEnd`; new enum `HolderChange` (open) | api | **Additive** |
| `ActSource.WORLD`, a new constant | api, an open enum ("a switch over it needs a default branch") | **Additive** |
| `Stints`: `begin(player, targetFile, touched, args)` and `worldAct(target, step, act)` | api, only Stint implements `Stints` | **Additive**: the three-argument `begin` stays and means "no args" |
| `StintRecords.live(identity, type)`, a read accessor (2.8) | api, only Stint implements it | **Additive** |
| `api.client`: `LiveClient<L>`, the records `LiveReceived` and `LiveForgotten`, `RegisterStintClientEvent.live(...)`; `StintClientApi.act` encoding a live step's act by its mechanic (2.5) | client api | **Additive** (a new interface and records; `act`'s signature unchanged, and it refused every live act before) |
| `stint:live_session`'s settings: `changes_per_second` (optional) | data | **Additive**: every 0.8.0 file using it loads unchanged; a 0.8.0 Stint refuses a 0.9.0 file using the new key, as any older reader refuses newer data |
| **Seven new load refusals for `stint:live_session`** (4; the seventh with Stint 0.8.0's `ended_by`): on a target that is not a zone; named by the step before it as its `ended_by`; optional; not the sequence's last required step; without `length`; twice in one sequence; one whose mechanic takes begin arguments anywhere but first (or straight after `stint:mark`) | data | **A narrowing**, named here as the rule asks: a file 0.8.0 loaded may be refused. In this repository only the test world's `faetouched:t_live` is affected (a sponge blob with a mark then a live session, `t0_stint_data.js`); its data moves to a zone in slice A, and with it the test world rows that use it: T1's list of loaded files (`t_sponge`, `t1_stint_core.js`) and T3's stub rows on the sponge at 364 150 4, which move to a staked zone. No pack data and no Trellis data uses a live session yet |
| `stint:live`'s view and a client's live act name the step's mechanic: `LiveSession.shown` carries `{ "mechanic": <id> }` in the summary's step line (2.5) | network, inside a step's shown data | Internal: a step's shown data is the step type's own, under its 4 KiB |
| `stint:live`, a new payload | network | Internal; **`Payloads.VERSION` moves to "4"** ("3" is 0.8.0's) (mixed client and server versions refuse each other at login, as for every Stint payload change) |
| `stint:holders` sent to a player who starts watching (today only on a change), up to 64 holders (shape unchanged) | network | Internal |
| The record file | saved | **Unchanged**: format 1; `live` keeps `{ format, value }` under the mechanic's own `StepFormat`; holders never saved; a deadline a mechanic sets is the step's `deadline`, already saved |
| Behaviour: `StepType.left` called when a target becomes **unheld** (its last holder leaves) | event timing | Not a break for an existing sequence: every act-driven stint has one holder, so the two moments are the same |
| Behaviour: `stint:act`'s cap, 4 a player a tick (`MAX_ACTS_PER_TICK`), replaced by a bucket of 20 refilled one a tick | internal | Not a break: no step type takes client acts today (none overrides `clientActs()`, 0.7.0's carve and trace included) |
| Behaviour: `Stints.begin` and `touch` answer `Refused` with the failure's reason, not `Begun`, when the stint ended while it was beginning | api behaviour | A narrowing of an answer no caller can have relied on: a `Begun` whose record was already gone was a lie (the analyst's F3) |

**What each party sees when 0.9.0 lands:**
- **An existing sequence** (the pack's tin veins; Cantrip's data when it comes): unchanged in meaning. None uses `stint:live_session`; their stints keep one holder (2.4).
- **An existing saved world:** loads unchanged. A record of the test world's `faetouched:t_live` (only under `-Dstint.test=true`) whose sequence no longer loads is kept and never played, as every record whose sequence changed is today, until `/stint prune`.
- **Trellis 0.1.0:** names no `dev.acemagex.stint` class (its architecture test refuses one in its core; the wiring is 9b), so it loads beside 0.9.0 as beside 0.6.0. Its range on Stint, `[0.2,)`, admits 0.9.0; 9b raises it to `[0.9,)`.

## 1. The shape in one paragraph

A `stint:live_session` step, on a zone, runs a registered **live mechanic** on its record. While at least one holder's session runs **and** every chunk of the zone's watched box is loaded, Stint calls the mechanic's `tick` once a server tick. Its checkpoint lives **in memory by reference** while the zone is loaded: the mechanic reads and changes the one instance, and Stint encodes it only at its own moments (the last holder leaving, a chunk of the zone unloading, the server stopping, the record file being saved, the stint ending) and when the mechanic calls `checkpoint()`; the record file is marked changed whenever the instance may have changed, so a world save writes it. Acts arrive from any holder, from clients (`stint:act`, at most 1 KiB, a bucket of 20 a player) and from server callers (`Stints.act`), and from the mechanic's own world side with no player (`Stints.worldAct`); each is applied at once, in the order the server receives it, and refused while the zone is not wholly loaded. Live changes are whole views, never the checkpoint: `send(view)` keeps the latest, sent at most `changes_per_second` a second to every player watching the zone. The session's length runs on the world's clock from the step's opening, whether held or not (C5); the mechanic may set it once when the stint begins. A data-defined **party** lets up to N players hold one record, each with a Heddle activity of their own; any holder may act; one leaving ends only their place; the last leaving checkpoints the state and stills the simulation. A live stint fails by its mechanic's call, its deadline (the default), or its zone disturbed; 0.7.0's `remains` apply.

## 2. The api

### 2.1 `LiveMechanic<M, C, A, L>`: nine default methods

```java
public interface LiveMechanic<M, C, A, L> {
    // unchanged: settings, checkpoint, acts, actType, changes, party, tick, act, deadline

    /** The type of the begin arguments this mechanic takes from Stints.begin(..., args); Void (none) by default. */
    default Class<?> beginArgs() { return Void.class; }

    /** Whether a player who is not a holder may join the party by this touch (ctx.player() the joiner; their hand, the block touched); true by default. Asked first, before the party's room is looked at, so a touch the mechanic does not take never becomes a refusal. */
    default boolean mayJoin(final LiveContext<M, C, L> ctx) { return true; }

    /** The live step began: before the first tick, ctx.player() the beginner. The one place setLength may be called. May resolve. A throw fails the stint (2.6). */
    default void begun(final LiveBegin<M, C, L> begin) { }

    /** A player joined or left the party, after Stint's holder set changed (ctx.holders() is the new set). Its resolutions apply after Heddle's activity listener returns. */
    default void holders(final LiveHolder<M, C, L> change) { }

    /** Every chunk of the zone is loaded and the zone has been compared with its expected blocks and watched again, held or not: remake what the world lost (the mechanic's own entities). The checkpoint is in memory. Once per load. May place and resolve. */
    default void loaded(final LiveContext<M, C, L> ctx) { }

    /** The first chunk of the zone is unloading (already marked not loaded): note what is going. No world change (place, setExpected refused) and no resolving. Stint writes the checkpoint just after and drops the in-memory instance. Once per load. */
    default void unloading(final LiveContext<M, C, L> ctx) { }

    /** The stint is ending: ctx.state() is the last state; the record and its watch still stand, so place and setExpected are expected, never reported. Resolving is ignored (logged). Called once, with the zone wholly loaded (2.6). */
    default void ended(final LiveEnd<M, C, L> end) { }

    /** A whole view for a player who starts watching when Stint holds none since the checkpoint was loaded. Empty by default. */
    default Optional<L> view(final LiveContext<M, C, L> ctx) { return Optional.empty(); }

    /** Whether the in-memory state may have changed in this call; true by default (the record file is then marked changed). A mechanic whose tick often changes nothing may answer from its state. */
    default boolean changed(final LiveContext<M, C, L> ctx) { return true; }
}
```

`tick` (now called, 3.1), `act` (now routed from every holder and from `worldAct`) and `deadline` (unchanged default: the stint fails with `stint.live.timed_out`) keep their signatures. **Which calls may resolve** (`pass`, `fail`, `skip`, `failStint`): `begun`, `tick`, `act`, `deadline`, `loaded` and `holders` (applied after the call, as today's `StepContext` rule); `unloading` refused and logged; `ended` ignored and logged.

### 2.2 `LiveContext<M, C, L>`: five methods, two meanings sharpened

```java
public interface LiveContext<M, C, L> extends StepContext<M, C> {
    void send(L change);       // real: keeps this view as the latest (3.4). Over 4 KiB encoded: not sent (logged once a minute). A view sent during `ended` is dropped.
    void checkpoint();         // real: encodes the in-memory state into the record now.

    /** The session's length from now, replacing the one data gave: in begun only, once; elsewhere refused and logged. At least 1 tick. */
    void setLength(long ticks);

    /** The begin arguments, in begun only (empty elsewhere and when none were given). */
    <T> Optional<T> args(Class<T> type);

    /** The party's cap now (the mechanic's party(settings)). */
    Party party();

    /** True when every chunk of the zone's watched box is loaded. */
    boolean loaded();

    /** The game time this session last ticked, or empty before its first tick. */
    OptionalLong lastTick();
}
```

- **`state()` and `state(next)` in a live context** (Trellis's open question 7): `state()` returns the in-memory instance, the same one on every call while the zone stays loaded; `state(next)` replaces the reference. Neither encodes. A mutable checkpoint type is allowed and is the expected use. The codec runs only at Stint's moments (3.2); a value it refuses is found then: logged with the record, the last good checkpoint kept, the stint not failed.
- **`player()`** is the acting holder in `act` (empty for a `WORLD` act), the beginner in `begun`, the joiner in `mayJoin`, the joining or leaving player in `holders`; empty in `tick`, `loaded`, `unloading`; in `deadline` and `ended`, the first online holder in the zone's level when there is one.
- **`holders()`** is every holder whose session runs, in the order they joined.
- **`place(pos, state)` in a live context** sets the expected block, then the block with flags 2 and 16 (clients told; no neighbour updates; neighbours' shapes not updated), so a mechanic's own changes cause no cascade inside the plot (a plant beside a replaced block does not pop and get reported). A mechanic that wants neighbour updates calls `setExpected` and sets the block itself. A position outside the watched box is refused and logged (Heddle's watch throws there). Refused after the record has ended, and refused while the zone is not wholly loaded (the call is logged; nothing is set and nothing expected).
- **`touch()`** keeps the acting holder's session alive, as today; a live session's activity has no idle time-out (2.4).
- **`dropMembers`** (0.7.0) is refused on a zone and logged.

### 2.3 New types

```java
/** What begun is handed. Read by accessor, never by a record pattern (components may be added). */
public record LiveBegin<M, C, L>(LiveContext<M, C, L> ctx, Optional<Object> args) {
    public <T> Optional<T> args(Class<T> type) { return args.filter(type::isInstance).map(type::cast); }
}

/** A holder joined or left. Read by accessor. */
public record LiveHolder<M, C, L>(LiveContext<M, C, L> ctx, ServerPlayer player, HolderChange change, Optional<dev.acemagex.heddle.api.EndReason> why) { }

/** Open: a switch needs a default branch. */
public enum HolderChange { JOINED, LEFT }

/** The stint is ending. Read by accessor. */
public record LiveEnd<M, C, L>(LiveContext<M, C, L> ctx, StintEndReason reason, Optional<Component> detail) { }
```

`why` is Heddle's end reason for a `LEFT`: too far, death, logout, travel, game mode, outranked, or owner (a holder who touched another target, whose activity Stint ended); empty for a `JOINED`. When the stint ends, every holder is released after `ended` with no `holders` call.

### 2.4 The party: `Stints`, `Sessions`, Heddle's activities

```java
public interface Stints {
    StintStart begin(ServerPlayer player, ResourceLocation targetFile, Touched touched);               // unchanged: no args
    StintStart begin(ServerPlayer player, ResourceLocation targetFile, Touched touched, Object args);  // 0.9.0
    StintStart touch(ServerPlayer player, Touched touched);                                            // 0.9.0: also joins a party
    ActResult act(ServerPlayer player, TargetIdentity target, String step, Object act);               // 0.9.0: any holder
    ActResult worldAct(TargetIdentity target, String step, Object act);                               // 0.9.0: no player, source WORLD (2.8)
}
```

**Who holds.** Stint keeps, per record, an ordered set of holders (today one `ServerPlayer`). The record's **cap** is 1, except while its `stint:live_session` step is open and begun: then it is the mechanic's `party(settings)` (1 to 64; the garden's 4). An act-driven stint keeps exactly today's one holder.

**Joining.** A `touch` or `begin` on a record in play by a player not holding it, while the record's zone is wholly loaded:
- `mayJoin` is asked first; false: `NotThis` (the touch is not Stint's, so the press goes on to a knack, as on any block no stint claims; the garden answers false unless the gardening tool is in hand, so an empty-handed click on a held plot, full or not, joins nothing and is swallowed by nothing, as the contract's "A plot shared by friends" says: friends join "by using the gardening tool on the held plot");
- `mayJoin` true and room in the party: the player joins (their activity begins, below), `Resumed` is returned, every watcher is sent the new holder list, and the mechanic hears `holders(JOINED)`;
- `mayJoin` true and no room: `Refused` with `stint.session.full` ("Full: %s of %s are working here.");
- a cap of 1 and its holder's session running: `Refused` with `stint.session.held`, as today.

`begin` with args on a record in play ignores them (logged at debug). A player who holds another target leaves it first, as today.

**Each holder's activity.** One Heddle activity per holder, keyed by the record's identity. Heddle's activities are per player and their rules are per kind, so a party needs **two kinds**, both Stint's:

| Kind | For | Rules |
|---|---|---|
| `stint:session` (today's) | every record whose cap is 1 and whose open step is not a live session | Unchanged: priority 20, claims attack, beat and use, idle 1,200 ticks, 8 blocks from the anchor |
| `stint:live` (new) | each holder of a record whose open step is a begun live session | Priority 20; claims `heddle:attack` and `heddle:use`; **no idle time-out**; 8 blocks from the zone's box (distance 0 inside it); death, logout, dimension change and leaving survival end it |

**Why no idle** (Trellis's S8): a gardener watching plants grow acts on nothing for a minute, and an idle party loses only its own board (pests eat what nobody defends); the 8-block range still ends the place of one who walks off. Its cost, for the author's list (section 10): while a player stands by a held plot, their knack's strike mode stays paused and a spell's channel ends, since the session claims attack and use at priority 20.

**Moving between kinds** (a sequence of `stint:mark`, then the live session, as the test world's `faetouched:t_live` had): when the live step begins, the holder is taken out of the holder set, their `stint:session` activity ended, a `stint:live` one begun and the holder put back, in one call, so no step hears `left` and no `holders` hook fires; Heddle refuses an activity of equal priority sharing a claim, so the old one ends first. When the live step resolves and an act-driven step follows (refused at load, section 4: a live session is the sequence's last required step), nothing moves back.

**`Ctx.session()`** finds the acting player's activity of either kind.

**One leaving.** Heddle ends their activity; Stint removes them from the set, tells every watcher, and calls `holders(LEFT, why)`. The others play on. `StepType.left` is not called.

**The last leaving.** After `holders(LEFT)`, the record is unheld: Stint writes the checkpoint (3.2), stops ticking it, and calls `StepType.left` on each begun open step, as 0.6.0 does on a session's end. The clock runs on (C5) and the zone stays watched. Anyone may take it up again (the first to touch holds it, subject to `mayJoin`, and others join).

**What a watcher who is not in the party may do.** See everything every watcher sees (the summary, the holder list, the live views, the blocks and entities the game sends). Not act: `stint:act` and `Stints.act` from a non-holder are refused (`stint.act.not_holder`, as today). Join, while there is room, as the mechanic allows. Disturb the zone, which fails the stint for everyone, as for anyone (C14). A system mod's own world interactions (a tile's use, a pest's hurt) are its own: it reads `RecordView.holders()` (already in the api) to refuse a non-holder.

**Takeover and range, read for a party.** Takeover was "when the holder's session ends, anyone may take over"; it becomes "while there is room, anyone may join; a place frees when its holder's session ends", the same for a cap of 1. Range is each holder's own: 8 blocks from the zone's box for that player alone (Trellis's test host used 16; section 10).

**The touch guard** (0.6.0 refuses another player's interaction at a held block record's member; 0.7.0 lets the holder break with `stint:carve`) reads "a holder" for "the holder". A zone is watched, not defended, as today.

### 2.5 The client half

```java
// api.client
public interface LiveClient<L> {
    /** A view arrived for this record's live step (every watcher, holder or not). */
    void received(LiveReceived<L> received);
    /** The record was forgotten (no chunk of it watched, or it ended). */
    default void forgotten(LiveForgotten forgotten) { }
}

/** One context object per hook, as every interface a mod implements (the contract's "What is fixed now"). Read by accessor, never by a record pattern. */
public record LiveReceived<L>(ClientRecord record, String step, ResourceLocation mechanic, L view) { }
public record LiveForgotten(TargetIdentity record) { }

// RegisterStintClientEvent, 0.9.0:
<L> void live(ResourceLocation mechanic, LiveClient<L> client);
```

**How the client knows the mechanic.** A summary's step line carries only the step's type (`stint:live_session`), so `LiveSession.shown` (the step type's shown data, already sent in the summary) carries `{ "mechanic": <id> }`, and `stint:live` carries it too: `{ identity, step, mechanic, bytes }`. Live mechanics are registered on both sides (`RegisterStintEvent` is common), so the client decodes a view with the registered mechanic's own `changes()` and hands it to the `LiveClient` registered for that ID. A view for a mechanic with no client half registered is skipped; one for a mechanic not registered on the client is dropped and logged once.

**A client's live act.** `StintClientApi.act(record, step, act)` encodes today with the step type's `acts()`, which for `stint:live_session` is `Acts.none()`. For a step whose shown data names a mechanic, it encodes with that mechanic's `acts()` and checks the act against its `actType()` before sending; the server decodes with the same (2.7). So the garden's radial-menu purchases and seed choices go through the one `StintClientApi.act`. `ClientRecord.holders()` carries the holder list, now also sent when a player starts watching (today a new watcher learns no holders until the next change).

### 2.6 Failing, completing, ending

- **What fails a live stint:** the mechanic's `failStint(reason)` (in a call that may resolve, 2.1; the step type offers `fail_stint`); its deadline (the default `deadline`); a disturbed zone; and a throw in `begun` (the board may be half made: the stint fails, `ended` runs and can clean up). A live session on ore is refused at load, as today.
- **The whole zone loaded, on every path** (Trellis's S12; the analyst's F1). Today `Engine.loaded` tests only the chunk of a zone's corner, and a chunk load sends every record indexed in that chunk to `resolveDue` with no test. For a live record, every path into its deadline, its end, its tick, an act, `holders` and an operator's `reset` or `complete` waits until every chunk of the watched box is loaded (`Zones.loaded(level, Zones.watched(zone, above))`) **and** `Zones.tick` has compared the zone again and watched it again after the load. A disturbance found then fails the stint first (`changed_while_down`, as today).
- **The order of an end** (every reason but prune): (1) `ended(LiveEnd)` with the last state, while the record and its watch stand, so the mechanic's own `place` calls (the garden making its tiles ordinary) are expected and never reported; resolving ignored; a view sent in it dropped; (2) the end is marked under way, so nothing re-enters it (a disturbance or a nested `failStint` during `ended` is ignored, logged); (3) 0.6.0's end: the watch stopped, every holder's activity ended (no `holders` call), the record removed or released, `StintEndedEvent` posted; (4) on `FAILED`, 0.7.0's `remains`, by 0.7.0's rule unchanged: to the player of the call that failed it (an act's actor; a deadline's player, who is the first online holder in the zone's level, as 0.6.0 picks it), and with no player (a disturbance, a tick, a deadline found with nobody online) dropped at the zone's corner; `consume` refused at load on a zone; (5) the failure's message to every holder; (6) watchers told (the summary's forget, then `LiveClient.forgotten`; a view still waiting to be sent is dropped, never sent after the forget). After (2), `place` on the record is refused.
- **A disturbance during a live call** (any hook, an act, a tick) is held and applied after the call returns, so `end` never runs inside the mechanic's own call.
- **Beginning that fails:** when the stint ended while `begin` or `touch` was beginning it (a throw in `begun`, a disturbance found after it), the answer is `Refused` with the failure's reason. Trellis takes the four seeds only on `Begun`.
- **Operators:** `/stint reset` and `/stint complete` of a live record whose zone is not wholly loaded are refused with `stint.command.load_first`. `/stint prune` is never refused (it is the last resort: a record in a dimension that is gone, or one whose files no longer load): it calls no hook, logs that the mechanic was not told, and removes the record, as today (prune posts no end event).
- **A pass from a tick** (Trellis's S10): `pass(score)` with no acting player resolves the step with the first online holder in survival in the zone's level as the player, so `complete` has its harvester; with none such (every holder in creative), the record waits complete for the next touch, as today. Nothing changes in `complete` itself.
- **The yield of a live stint** is the mechanic's to share out (C14, S11): the garden gives its unlocks to `ctx.holders()` before `pass`, and its sequence has no `yield`.

### 2.7 Acts dispatched by a step's settings

Today an act is decoded and type-checked by the step **type** (`type.acts()`, `type.actType()`, `type.clientActs()`), which for `stint:live_session` are `Acts.none()`, `Unit` and false. Three default methods let a type answer from its step's settings; `LiveSession` answers from its mechanic:

```java
public interface StepType<S, T, A> {
    default StreamCodec<RegistryFriendlyByteBuf, ?> acts(final S settings) { return acts(); }
    default Class<?> actType(final S settings) { return actType(); }
    default boolean clientActs(final S settings) { return clientActs(); }
}
```

`Stint.onAct` and `Engine.act` call these on the server, and `StintClientApi.act` on the client (through the step's shown mechanic, 2.5). No existing type overrides them.

### 2.8 Trellis's world side: a read accessor and acts with no player

Trellis's pest goals, its pests' damage filter and its gardening tool reach the running session outside any Stint call (Trellis 0.1.0: its pests through `WorldHost.byKey`, its gardening tool through `WorldHost.at`; the analyst's F4). Stint holds the checkpoint behind a context valid for one call, so 0.9.0 adds two ways in:

```java
public interface StintRecords {
    // ...unchanged
    /** A loaded live record's in-memory state, read-only by contract: server thread only; never used to change the world or the state, and never kept past the call. Empty when the record is not in play, its zone not wholly loaded, its open step not a live session of a mechanic whose checkpoint is of this type. */
    <C> Optional<C> live(TargetIdentity target, Class<C> type);
}

public enum ActSource { CLIENT, SERVER, COMMAND, /** 0.9.0: the mechanic's own world side, with no player (a pest's report). */ WORLD }
```

`Stints.worldAct(target, step, act)` is `Stints.act` with no player: checked as an act (the live step open and begun, the act's type) and refused while the record is **unheld** (the simulation stands still, C5, so a pest does not move the board while nobody plays) or its zone not wholly loaded. So everything that changes the session goes through `act` and is checkpointed and sent as acts are; everything that only reads goes through `live`. The gardening tool's choice (plant or till) moves into `act`: the tool sends `Use(mode, tile)` and the session decides.

## 3. Server and client: what runs where, and what is sent

### 3.1 The tick (server)

- **When:** once a server tick, in `Engine.tick` after deadlines and rechecks, for each record whose open step is a begun `stint:live_session` with at least one online holder in the zone's level and every chunk of the watched box loaded, its zone compared again since the last load. Never otherwise (C5, S1). The order between records is the record file's.
- **What it is handed:** a `LiveContext` whose `player()` is empty and `holders()` the party.
- **A throw** is logged (once a minute a record) and the tick goes on next time; the stint is not failed (its deadline still ends it).
- **Cost:** the mechanic's; Stint adds one context object a record a tick. The garden's begin places about 2,000 blocks in one call (layers 0 and 1 of a 26 x 26 board, and layer 2 cleared), each through the watch's expected block and a `setBlock` with flags 2 and 16; no cap is set, and the row `live-begin-grass` (7.3) runs it through `ctx.place`, not through a host with no watch.
- **Which thread:** the server thread.

### 3.2 The checkpoint (server)

- **In memory:** decoded from the record's `live` once, when the zone is wholly loaded and compared again (just before `loaded`), then kept by reference while it stays loaded, held or not.
- **The first checkpoint:** as the stub does, the step's begin writes `initial()` encoded into `live` before `begun`; a mechanic's `StepFormat.initial()` must therefore encode (Trellis's `GardenRun` encodes an empty run as "no state yet").
- **Marked changed:** the record file is marked changed after every tick, act, hook and `checkpoint()` whose mechanic answers `changed` true, so a vanilla world save (which writes saved data only when it is marked) writes it.
- **Written** (encoded by the mechanic's `StepFormat` into `Rec.live`): when the last holder leaves; after `unloading` (then the instance is dropped, and decoded again at the next full load); **inside `RecordFile.save`**, for every live record in memory, before the file is written; **at `ServerStoppingEvent`, before Stint drops its engine** (the server saves after that event, so this is the last moment Stint can encode; `unloading` is not called at shutdown, and a mechanic's remade entities never save, below); and on `checkpoint()`.
- **Never sent to a client** (Trellis's S6; section 8).
- **Entities a mechanic remakes from its checkpoint never save** (the contract's rule for a prop backed by an entity: "the entity's type never saves"); Trellis's pests already answer `shouldBeSaved` false, so the world never holds a second copy after a crash, and `unloading` need not remove them.
- **Size:** a 26 x 26 garden's `GardenState` is at least about 31 KB as NBT (676 cells at about 46 bytes, plus plants and pests), about a tenth of that gzipped on disk. The record file is written whole on each save; row `live-save-50` measures 50 such records.

### 3.3 Acts (server and client)

| From | Path | Bound |
|---|---|---|
| A client | `stint:act` (unchanged: identity, step, the act's bytes), decoded by the step's `acts(settings)` | 1 KiB an act (`Acts.MAX_BYTES`, unchanged). **A bucket of 20 a player, refilled one a tick**, across every record, replacing 0.6.0's 4 a player a tick (an act over it is dropped, counted, logged once a minute a player). The step's `clientActs(settings)` must be true (a live session's: true) |
| A server caller | `Stints.act(player, target, step, act)` | Not capped: the mod's own code |
| The mechanic's world side | `Stints.worldAct(target, step, act)`, source `WORLD` | Not capped; refused while unheld |

Each act is checked (a holder of this record, or `WORLD`; the live step open and begun; the act's type by `actType(settings)`; **the zone wholly loaded**, else refused `stint.act.not_loaded`) and handed to `act` at once, in its own `LiveContext`. Order is the order the server thread receives them: NeoForge hands play payloads to the main thread in arrival order, and a server call runs where it is made. Two acts on one tile in one tick are the mechanic's to judge (the garden refuses the second); Stint neither batches nor reorders. A refusal (`ctx.refuse`) is a message to the actor only.

### 3.4 Live changes (server to client)

- `stint:live` (new): `{ identity, step: string (32), mechanic: resource location, bytes: byte[] (at most 4,096) }`, the view encoded by the mechanic's `changes()`.
- **Coalesced:** `send(view)` keeps the latest; a record's latest unsent view goes out at the end of a tick once `ceil(20 / changes_per_second)` ticks have passed since its last send (rounded up, so 3 a second is a gap of 7 ticks and never more sends than the setting allows). So a view is never more than that late, and the last one is always sent (unless the stint ends first). A view is a whole picture, never a delta: dropping an intermediate one loses nothing. (Trellis's rules send at most every 5 ticks already.)
- **To whom:** every player watching any chunk of the zone (`Sender`'s chunk watch, as for summaries), holders or not.
- **A player who starts watching** gets, after the summary, the holder list and the latest view sent; with none since the checkpoint was loaded, the mechanic's `view(ctx)`; with neither, nothing until the next send.
- **`changes_per_second`:** a step setting of `stint:live_session`, 1 to 10, default 4 (the contract's "at most a few a second (a setting)").

### 3.5 How much is sent, for a garden

A plot is a zone of up to 26 x 3 x 26 with crowds of props: its tiles are Trellis's own blocks and its pests Trellis's own entities, so **the game sends them** (block updates for each `place`, entity tracking for each pest), and Stint sends nothing per tile or per pest. Stint's own traffic for one held plot, to each watcher:

| Message | When | Size |
|---|---|---|
| The summary | the record changes (a step resolving, the stint beginning or ending) | under 8 KiB (unchanged cap); a zone has no members in it |
| `stint:holders` | a join, a leave, a player starting to watch | 16 bytes a holder, at most 64 (1 KiB) |
| `stint:live` | at most `changes_per_second` a second | at most 4 KiB; Trellis's `GardenView` is about 200 bytes, so about 0.8 KiB a second at 4 a second |

From a client: at most 20 `stint:act` a second once its bucket is spent, 1 KiB each, so at most 20 KiB a second a player in the worst case; a garden's purchase or seed choice is a few bytes, a few a minute.

### 3.6 Server or client, piece by piece

| Piece | Side |
|---|---|
| The tick, acts, world acts, checkpoints, the party, the deadline, failing, `place` and `setExpected`, the read accessor | Server |
| The view's codec (`changes()`), the act's codec (`acts()`) | Common |
| `LiveClient`, drawing the view (Trellis's HUD of mana and charges, segment 10) | Client, registered apart in `api.client` |
| The holder list | Sent; `ClientRecord.holders()` |

## 4. Data

`stint:live_session`'s settings, at the same `"format": 1`:

| Key | Default | Meaning |
|---|---|---|
| `mechanic` | required | A registered live mechanic's ID (unchanged) |
| `mechanic_settings` | `{}` | The mechanic's own, read by its `settings` (unchanged; a party cap lives here, under the mechanic's own key: the garden's `party`) |
| `changes_per_second` | 4 | 0.9.0: 1 to 10, how often its views may be sent (3.4) |

**New load checks on a `stint:live_session` step** (each a narrowing, section 0), each refused with its reason:
- its target file's kind is a zone (`heddle:zone`): a live session on a blob or an entity is refused (what "loaded", the activity's anchor and `ended`'s `place` would mean there is not designed);
- it has a `length` (the session's cap on the world's clock, which a mechanic may replace once in `begun`): a live session with no deadline could be locked for good by a mechanic that never resolves;
- it is not optional, and it is the sequence's last required step;
- the sequence has no other live session (the record has one `live` slot);
- the step before it is not `ended_by` it (0.8.0's key): a live step not begun names its client no mechanic to code an act by;
- a mechanic whose `beginArgs()` is not `Void` has its live step first, or straight after `stint:mark`: begin arguments reach `begun` only when the live step begins inside the `begin` call (a step that waits on `needs`, inputs or a later touch begins with no args, logged). A `begin` with args on a sequence whose live step does not begin at once logs that they were dropped.

Nothing else in the sequence or target file changes.

```json
{ "format": 1, "harvest": false,
  "steps": [ { "id": "session", "type": "stint:live_session", "length": 72000, "on_fail": "fail_stint",
               "settings": { "mechanic": "trellis:garden", "changes_per_second": 4,
                             "mechanic_settings": { "party": 4 } } } ] }
```

(The garden's sequence: `length` a cap above its longest tier, replaced in `begun` by the tier's timer from the four seeds, S2; its target file a `heddle:zone` with `max_size` `[26, 3, 26]`, `floor` `none`.)

## 5. The two disagreements Trellis's page leaves open for 9b

**(7) How a live session keeps the checkpoint.** Settled as Trellis asked: by reference in memory, the same instance handed back on every call, encoded only at Stint's moments (3.2) and on `checkpoint()`, never on `state(next)` (2.2). Trellis's adapter keeps a small mutable `GardenRun` as its `C`: it holds a `GardenState` (just decoded, or empty before `begun`) or a running `GardenSession`; its `StepFormat` codec encodes a running session as `session.checkpoint()` through `GardenState`'s codec, an empty run as no state, and decodes into a run holding the state; the adapter resumes the session (`GardenSession.resume(state, data, host)`) in `loaded`, or in the first `act`, `tick` or `deadline` that finds it unresumed. Rejected: a separate "live object" type parameter on `LiveMechanic` (a break of its type parameters, giving nothing a mutable `C` does not).

**(8) How the four species reach the begun hook.** Settled through Stint: `Stints.begin(player, targetFile, touched, args)` carries an object of the mechanic's `beginArgs()` type to `begun` (`LiveBegin.args(GardenBegin.class)`). Trellis checks the begin itself first (four different species, a tier with a reachable round), calls `begin` with a `GardenBegin`, and takes the four seeds only when `begin` answers `Begun`, which since 0.9.0 means the stint is in play (2.6). Rejected: Trellis's own pending begin per player (a map that a refused or thrown `begin` leaves stale); the seeds as Stint inputs (`input` asks for one item or tag in a count, never four different species).

### 5.1 The adapter Trellis 9b will write (signatures only)

```java
// trellis.wiring: the only package of Trellis that names dev.acemagex.stint.api.
public final class GardenMechanic implements LiveMechanic<TrellisSettings, GardenRun, GardenAct, GardenView> {
    public static final ResourceLocation ID = /* trellis:garden */;
    DataResult<TrellisSettings> settings(StepSettings in);    // { party: 1 to 8, default 4 }
    StepFormat<GardenRun> checkpoint();                        // GardenState's codec, xmapped; initial() an empty run
    StreamCodec<RegistryFriendlyByteBuf, GardenAct> acts();    // the radial menu's purchases, the seed picker's choice, a tool's Use
    Class<GardenAct> actType();
    StreamCodec<RegistryFriendlyByteBuf, GardenView> changes();
    Party party(TrellisSettings s);                            // Party.upTo(s.party())
    Class<?> beginArgs();                                      // GardenBegin.class
    boolean mayJoin(LiveContext<...> ctx);                     // the gardening tool in the joiner's main hand
    void begun(LiveBegin<...> b);                              // GardenSession.begin(four, w, d, seed, data, host); ctx.setLength(the tier's timer)
    void tick(LiveContext<...> ctx);                           // run.session(ctx).tick()
    void act(LiveAct<...> a);                                  // a player's act, or a WORLD act (a pest's report, a pest hit checked by Trellis's damage filter)
    void loaded(LiveContext<...> ctx);                         // resume if needed; remake pests from session.pests() (pests never save)
    void unloading(LiveContext<...> ctx);                      // nothing: pests never save, and no world change is allowed here
    void deadline(LiveContext<...> ctx);                       // session.timerRanOut() -> host.fail -> ctx.failStint
    void ended(LiveEnd<...> e);                                // WorldHost.finish's scan of the box through ctx.place: tiles made ordinary, weeds and pests removed; needs no session (works when a resume threw)
    Optional<GardenView> view(LiveContext<...> ctx);           // session.view()
}

public record GardenBegin(List<String> four, long seed) { }       // Stints.begin's args

/** The checkpoint Stint keeps by reference: a decoded state until resumed, then the session. */
public final class GardenRun {
    GardenSession session(LiveContext<?, GardenRun, GardenView> ctx); // resumes on first use, with the host bound to ctx
    Optional<GardenSession> sessionIfRunning();                        // for read-only look-ups outside a Stint call: empty until resumed
}

/** GardenHost over the current Stint call: one per run, its context bound at the start of each call and cleared after; a call while unbound throws. */
final class StintHost implements GardenHost {
    void bind(LiveContext<TrellisSettings, GardenRun, GardenView> ctx);
    void unbind();
    Set<UUID> holders();                       // ctx.holders() as UUIDs
    void place(Tile at, TileState state);      // the world side's block for the tile -> ctx.place(pos, block)
    void spawnPest(PestState pest);            // the world side makes the entity
    void removePest(UUID pest);
    void send(GardenView view);                // ctx.send(view)
    void win(Set<String> unlocked);            // unlocks into each holder's Heddle player data, then ctx.pass(1)
    void fail(String reasonKey);               // ctx.failStint(Component.translatable(reasonKey))
}

// Trellis's world side, outside any Stint call (pest goals, the tool's look-ups):
//   reads   -> StintApi.records(level).live(identity, GardenRun.class).flatMap(GardenRun::sessionIfRunning)  (read-only)
//   changes -> StintApi.stints().worldAct(identity, "session", new GardenAct.PestReport(...))           (a new GardenAct case in 9b)
```

`GardenSession` keeps its host from `begin` or `resume`, while a Stint context lives one call; the bound `StintHost` lets Trellis's core keep its signatures. The pest report becomes a `GardenAct` case in 9b (today `GardenSession.pestReport` is called directly); that is Trellis's change, not Stint's.

## 6. Heddle

**Nothing is asked of Heddle.** A party is one activity per player; Heddle allows one activity per kind and key per player, and many across players. The rules a live session needs are a second kind's rules, given when Stint registers the kind: no `idleTicks` (read in Heddle's code: a kind with no idle limit never ends for idleness) and `maxDistance(8)` around a box anchor (read in its code: the distance is to the box, 0 inside). A live `place` with flags 2 and 16 is Stint's own `setExpected` and `setBlock`, not a change to Heddle's watch (whose `place` uses flags 3).

## 7. How it is proven

### 7.1 The toy live mechanic: `stint:test_live`

Registered only under `-Dstint.test=true`, beside 0.1.0's `stint:test_mechanic` (kept for its codec; its sequence moves to a zone, section 0).

```java
public final class TestLive implements LiveMechanic<TestLive.Settings, TestLive.Counter, TestLive.Act, TestLive.View> {
    record Settings(int party, int every, int goal, int tickGoal) { }  // party 1 to 8 (default 2); a block placed every `every` ticks (default 20); pass when the acts' total reaches goal (default 10), or when the ticks reach tickGoal (0: never)
    static final class Counter { long ticks; int total; int placed; List<UUID> order; List<String> log; }  // mutable, kept by reference; format 1
    sealed interface Act { record Add(int n) implements Act { } record World(int n) implements Act { } }
    record View(long ticks, int total, int holders) { }
    Class<?> beginArgs();       // Integer: the length in ticks, through ctx.setLength
    boolean mayJoin(...);       // false when the joiner holds a barrier block (a refusal the rows can drive)
    void begun(...);            // setLength(args); places a marker at the zone's corner
    void tick(...);             // ticks++; every `every` ticks place the next zone position and send a View; ticks reach tickGoal: pass(1) (no player)
    void act(...);              // Add: total += n (1 to 5, else refused); order.add(player, or "world"); send; total >= goal: pass(1)
    void holders(...);          // send a View
    void loaded(...);           // log "loaded <ticks> held=<n>"
    void unloading(...);        // log "unloading <ticks>"; tries a place (must be refused)
    void ended(...);            // logs alive=<record still in the file> watched=<watch live>; places a gold block at the zone's far corner
    Optional<View> view(...);
}
```

Its files ship in Stint's jar under `data/stint/stint/{target,sequence}/test/`, loaded only under the test switch (as 0.7.0 does): `stint:test/plot` (a `heddle:zone`, at most 24 x 2 x 24); `stint:test/live2` (one `stint:live_session`, `length` 6000, `on_fail: fail_stint`); `stint:test/mark_live` (`stint:mark`, then the live session: the move between activity kinds); `stint:test/live2r` (with 0.7.0's `remains`, the test item).

### 7.2 Plain tests (JUnit)

- `live/CoalesceTest`: views kept latest-wins, sent no faster than the rate and never later than its gap, the last one sent, at 1, 3, 4, 7 and 10 a second (the gap rounded up where 20 does not divide); a view sent during an end dropped.
- `live/RateTest`: the act bucket (20, one a tick), its refill, an act over it dropped.
- `live/PartyTest`: the holder set as a pure class: join under the cap, refused at the cap, refused by `mayJoin`, join order kept, one leaving frees one place, the last leaving makes it unheld, the move between kinds leaving the set unchanged.
- `live/CheckpointTest`: the counter by reference across calls; encoded at the moments a fake clock drives (last leave, unload, save, stop, `checkpoint()`); the changed mark set after a call answering `changed` true; a codec that throws keeps the last good checkpoint.
- `live/EndOrderTest`: the end as a pure sequence of steps: `ended` first, no re-entry, `place` refused after it, remains after the event, a disturbance during a call held until it returns.
- `data/ReadersTest` additions: `changes_per_second` read and refused (0, 11, a fraction, a string); a live session refused on a blob and an entity, without `length`, optional, not last, twice, with begin arguments behind another step.
- **Mutants** (`node tools/stint-mutants.js`), each caught by the class named: the bucket off (`RateTest`), the coalescer dropping the last view (`CoalesceTest`), a join past the cap (`PartyTest`), the last leave not making it unheld (`PartyTest`), `state(next)` encoding (`CheckpointTest`), `end` re-entered (`EndOrderTest`), a live session on a blob loading (`ReadersTest`).

### 7.3 Server rows (a headless server, two stand-ins)

Console command rows in `suite/stint/testing/world.json` (0.7.0's form), each a `/stint test live <case>` printing `[stint-test] <case> ok` or `FAIL <why>`, run by `node tools/suite.js world-faults --mod stint` on a bare server (NeoForge, Heddle, Stint) and by `headless-test.js` on the pack. **The live rows need both `-Dstint.test=true` and `-Dheddle.test=true`** (a stand-in may begin a Heddle activity only under Heddle's test switch or `allow_fake_players`), so the rows' `jvmProps` gain the second. **Two stand-ins** `a` and `b` (fake players, as Stint's other rows use), a third `c`, and a **watcher** `w` (`Sender.watchForTest`). A stand-in is in no level's tick list, so where a distance or an idle end must be seen the row posts `PlayerTickEvent.Post` for it (Heddle's activities tick on that event; Stint's jar may not call Heddle's internals); on the full pack that runs every mod's player-tick handler on a fake player, a risk named in the report. After `/stint test restart`, which empties Stint's holder set while Heddle's activities run on, the rows touch again before acting. **The toy plot straddles a chunk corner** (its 24 x 24 box over four chunks), so the rows that load and unload it see a partly loaded zone.

| Row | What it watches (over ticks) |
|---|---|
| `live-begin` | `a` begins with args 400: the marker placed, the deadline 400 ticks on, `begun` before the first tick |
| `live-begin-grass` | the plot first covered with short grass, tall grass and a flower on its two layers; begun, the toy's `begun` replaces both layers through `ctx.place`: the stint is not failed, nothing popped is reported |
| `live-tick-held` | 60 ticks with `a` holding: the counter at 60, three blocks placed, the watch reporting none of them |
| `live-still-unheld` | `a` leaves: 60 ticks pass; the counter unchanged, the deadline still moving (C5); the checkpoint written at the leave |
| `live-join` | `a` holds, `b` touches: `b` joins (`w`'s next holder message lists two, the next view says 2) |
| `live-join-refused` | `c` holding a barrier block: `mayJoin` false, `c` not joined, the touch not Stint's |
| `live-full` | cap 2: `c` with an empty hand (which the toy's `mayJoin` admits) refused `stint.session.full`; `c` holding a barrier block on the same full plot: `NotThis`, not a refusal |
| `live-act-client` | `a` sends an act built as the client builds it (`StintClientApi.act`'s encoding by the step's mechanic, through the wire codec, as `VeinTest.click` builds a pick): taken, total raised; a view decoded as the client decodes it names the mechanic and round-trips |
| `live-act-order` | `a` acts 2, `b` acts 3, `a` acts 1 in one tick: the order `a, b, a`, total 6 (both holders' acts taken) |
| `live-act-watcher` | `w`, not a holder, acts: refused `stint.act.not_holder`, total unchanged |
| `live-act-world` | a `worldAct` of 2 while held: taken, the order `world`; while unheld: refused |
| `live-act-rate` | `a` sends 30 client acts in one tick: 20 taken, 10 dropped |
| `live-one-leaves` | `b` moved 9 blocks from the box and ticked: `b` leaves with `TOO_FAR`, `a` plays on; `b` at 7 blocks stays |
| `live-last-leaves` | `a` leaves too: unheld, ticks stop, the step's `left` heard once |
| `live-idle` | `a` holds 1,500 ticks acting nothing, ticked by the row: still a holder |
| `live-kinds` | `stint:test/mark_live`: `a` marks (a `stint:session` activity); the live step begins: `a` holds a `stint:live` activity, no `left` heard, no `holders` hook fired |
| `live-view-watcher` | `w` receives views at no more than 4 a second, the last equal to the counter's final state; a non-holder watcher receives them too |
| `live-view-joiner` | after `/stint test restart`, a new watcher gets the holder list and `view()` before any send |
| `live-pass-act` | acts reach the goal: completes with `a` as the player |
| `live-pass-tick` | `tickGoal` 100: completes from a tick, `player()` empty in the tick, the first holder the finisher; `ended(COMPLETED)` logged `alive=true watched=true` and placed the gold block |
| `live-deadline-unloaded` | the deadline passes while the plot is unloaded; its four chunks loaded one at a time: nothing resolves until the last is loaded and compared; then `deadline`, then `ended(FAILED)`: the gold block at the **far** corner placed, the record gone |
| `live-unloading` | one chunk of the plot unloads: `unloading` logged once, its `place` refused, the checkpoint written, the instance dropped; the four loaded again: `loaded` logged once, held or not |
| `live-disturb` | a block set in the zone by the command (not through `place`): the stint fails for both holders, `ended` logged `alive=true watched=true` first |
| `live-restart` | `/stint test restart` mid-session: the counter decoded as it was at the save, `loaded` logged once, ticks resume when `a` touches again |
| `live-save-real` | the counter changed in place for 100 ticks with no other record change; the server's own `save-all` (the changed mark not forced); `data/stint_records.dat` read back from disk holds the counter at its value |
| `live-save-50` | U2's variant: 50 toy records held, each with a 48 KiB counter, saved and timed by `/stint test save` (the time reported, no pass mark) |
| `live-remains` | `stint:test/live2r`: a deadline with `a` online gives `a` one `stint:test_remains`; with nobody online, it drops at the zone's corner |

### 7.4 Rule 8

Rule 8 marks data keys the world acts on. 0.9.0's only new key is a step setting (`changes_per_second`), and a party cap is a mechanic's own setting; the check cannot yet mark a step's settings (B-179, the tooling gap). Until it can, each is proven **by hand**: a control jar built from a copy of `suite/` with one line changed, run on the rows named, the run folder and the row that stopped it in the report (as B-172, B-178 and 0.7.0 do). Each fault sits where no plain test or mutant of 7.2 sees it (in the engine's use of the value, not in the reader or the pure classes), so it is the row that catches it.

| Key or behaviour | Rows | Fault (in the engine) |
|---|---|---|
| `live_session.changes_per_second` | `live-view-watcher` | the sender's gap taken as 1 tick |
| the party cap (`party(settings)`) | `live-full`, `live-join` | the cap read as 1 where `Sessions` admits |
| any holder may act | `live-act-order` | the act's holder check reading the first holder only |
| the tick only while held (C5) | `live-still-unheld` | the tick run while unheld |
| no idle for `stint:live` | `live-idle` | `idleTicks(1200)` on the kind |
| 8 blocks from the box, each holder alone | `live-one-leaves` | `maxDistance` left off the kind |
| the whole zone loaded before a deadline | `live-deadline-unloaded` | the corner's chunk only |
| the checkpoint at the last leave | `live-restart`, `live-still-unheld` | the write skipped |
| the changed mark | `live-save-real` | the mark not set after a tick |
| `setLength` in `begun` | `live-begin` | `setLength` ignored |
| views to watchers, not holders only | `live-view-watcher` | views sent to holders only |
| `ended` before the watch stops | `live-disturb`, `live-pass-tick` | `ended` called after `zones.stop` (the toy then logs `watched=false`) |

When B-179 lands, these move into `world-faults.json` as marked faults.

### 7.5 What only a real game shows

Little of 0.9.0 is drawn: the holder list and the views reach a client's `LiveClient`, which only Trellis's segment 10 draws. The author's pass on 0.9.0 alone is none; the first real look is the garden's play stop (segment 12), which already lists "two players on one plot spending one pool of charges, one leaving and the other playing on". Two players on the joinable server is not asked of him (his rule: no second-player variants); the rows cover it.

## 8. What the contract should later say (for the plan session; this page edits no contract)

- "The record", sending table and summary note: a live board's checkpoint is **never sent**; clients get the mechanic's view (at most 4 KiB, at most `changes_per_second` a second), and a board of real blocks reaches them as blocks. Remove "at about 2 bytes a tile ... the garden's data caps a board's size".
- "A step": seeds are not a step's input; a mechanic takes its own begin arguments (`Stints.begin(..., args)`).
- "A plot shared by friends" (its line that each holder's idle, distance, death and logout end their own place): idle no longer does, for a live session; distance, death and logout still do.
- Trellis's contract, "The wiring": the live mechanic is `LiveMechanic<TrellisSettings, GardenRun, GardenAct, GardenView>`, its checkpoint the mutable `GardenRun` over `GardenState` (section 5), no longer `GardenState`.
- "The session, leaving, failing": one Heddle activity per holder, of kind `stint:session` (cap 1) or `stint:live` (no idle, 8 blocks from the box); `StepType.left` heard when the target becomes unheld; friends join through the mechanic's `mayJoin` (the garden: its tool in hand).
- "Its public api", the live mechanic's row: the hooks; the checkpoint by reference; `setLength`; `worldAct` and the read accessor.
- "Which systems are mods" or "A kind of target": a live session runs on a zone only.
- The segments table, row 8: "from this signatures sketch (`suite/stint/docs/api-sketch-live-sessions.md`)"; Trellis's open questions 7 and 8 answered as in section 5; its "boundary" interface listing updated to `GardenSession.begin(four, width, depth, seed, ...)` and `win(Set<String>)`, as built.

## 9. The order of the build

Each slice is its own commit series on one task branch, mergeable on its own with its tests; the release is cut after the last.

| Slice | Builds | Trellis 9b can then |
|---|---|---|
| **A. One holder, live** | The load checks (4) and `faetouched:t_live`'s data moved to a zone; acts dispatched by settings (2.7); the in-memory checkpoint and its moments (the changed mark, the save, the stop); the whole zone loaded on every path (2.6); the tick; acts and `worldAct`; the read accessor; `begun` with args, `setLength`, `loaded`, `unloading`, `ended` in its order; the live `place`; disturbances held past a call; no re-entry; `Refused` for a stint that ended while beginning; pass from a tick; failing with 0.7.0's `remains`; operators; the toy; rows `live-begin`, `-begin-grass`, `-tick-held`, `-still-unheld`, `-last-leaves`, `-act-world`, `-pass-act`, `-pass-tick`, `-deadline-unloaded`, `-unloading`, `-disturb`, `-restart`, `-save-real`, `-save-50`, `-remains` | Write `GardenMechanic`, `GardenRun` and `StintHost`, move pest reports into acts, and play a whole garden with one gardener on a server (no HUD yet) |
| **B. Live changes** | `stint:live`, the coalescer, `changes_per_second`, the watcher's first view and holder list, `LiveClient`, the mechanic in the step's shown data and in `stint:live`, `StintClientApi.act` for a live step, `Payloads.VERSION` "4", the act bucket; rows `live-view-watcher`, `-view-joiner`, `-act-rate`, `-act-client` | Send its `GardenView` and receive it (segment 10's HUD can start) |
| **C. The party** | Holder sets; the `stint:live` kind (no idle) and the move between kinds; joining with `mayJoin`; one leaving; the last leaving; the `holders` hook; the guard reading "a holder"; `stint.session.full`; rows `live-join`, `-join-refused`, `-full`, `-act-order`, `-act-watcher`, `-one-leaves`, `-idle`, `-kinds` | The shared plot: up to 4 gardeners |
| **D. The release** | The rule-8 control jars (7.4); `docs/data-formats.md`, `docs/testing.md`, `README.md`; the full-pack headless run; `node tools/suite.js check`; the version 0.9.0 | Raise its range on Stint to `[0.9,)` and merge 9b |

A, B and C touch the same files (`Engine`, `Sessions`, `Zones`, `Payloads`, `Stint.java`), so they run one after another.

**How it sits with 0.7.0 and 0.8.0.** It starts from 0.7.0 merged: it relies on 0.7.0's `remains` (a live loss leaves them), its touch guard (read for a party), its `StepContext.dropMembers` (refused on a zone in a live context) and its rows' form (`testing/world.json`, the test files in the jar under the switch). 0.8.0 (the veins' new order: the memory step first, spikes and web over the outer shell, the trace along the web, hammering, a clock over trace and hammer on higher tiers) changes the vein's step types and their data; its paper touches no live session, holder or payload. **It may touch `resolveDue`**, which slice A changes for a zone's full load, and its clock over trace and hammer runs through step deadlines: the merge there is more than a few lines, and whichever lands second reads the other's `resolveDue`. If 0.8.0 is not merged when this build starts, it can start from 0.7.0 and be numbered 0.8.0 instead, the veins taking 0.9.0. The plan session picks.

## 10. For the author

**No question changes what gets built.** What the party and the live session need was settled by the author's C3, C4, C5, C12 to C19 and Trellis's contract. The defaults this sketch picks, each a line of code or data, changed when he says so:

- **No idle time-out in a live session:** a gardener within 8 blocks of the plot keeps their place however long they act on nothing; walking farther ends it. While they stand there, their knack's strike mode stays paused and a spell's channel ends, since the session holds attack and use.
- **The range is 8 blocks from the plot's edge** for each gardener (Trellis's test host used 16).
- **Joining:** anyone with the gardening tool in hand may join a held plot while it has room (the garden's cap: 4); nobody's permission is asked, as the contract's "A plot shared by friends" says; an empty-handed click joins nothing.
- **A watcher who is not a holder** sees everything and acts on nothing; he can still fail the plot by disturbing it, as anyone can (C14).
- **A view (mana, charges, the seed hand) is sent at most 4 times a second.**
- **A live stint that fails** with nobody online drops any `remains` at the plot's corner (the garden has none).
- **Operators cannot reset or complete a live stint whose plot is not loaded** (`load it first`); prune always works, and leaves the plot's blocks as they are.

## 11. Not settled on paper

- **The garden's begin end to end** (Trellis checks, Stint begins, the seeds taken, about 2,000 places in one call): proven by 9b's rows; `live-begin-grass` covers Stint's half.
- **The grass cascade** (the analyst's F3) is read from code, not run: whether flags 2 and 16 leave every vanilla plant on the plot standing is `live-begin-grass`'s to show.
- **The shutdown order** (F2) is read from bytecode: `live-save-real` and a stop-and-start row in slice A's first run confirm it.
- **Posting `PlayerTickEvent` for a stand-in on the full pack** runs other mods' handlers on a fake player: a risk to the full-pack run, not to the bare one.
- **The cost of 50 garden-sized checkpoints in one save:** measured by `live-save-50`, not reasoned.
