# Trellis 0.2.0: the wiring to Stint (segment 9b)

Written before the code (B-211, 2026-12-16), on Trellis 0.1.0 and Stint 0.9.0. It starts from section 5.1 of Stint's [live-sessions sketch](../../stint/docs/api-sketch-live-sessions.md) and from [the contract](../../../knowledge/apis/suite-garden.md), "The wiring" and "What Stint 0.9.0 gives, need by need"; where it differs from section 5.1, section 9 says so. Nothing a player sees is made here: the look is segment 10, the pack's species segment 11.

**Checked by an analyst before the build** (2026-12-16): the design holds against Stint 0.9.0; nine points were changed, and the text below is the corrected one. The two that mattered most: a pest type is registered as never saved (`noSave`), since an entity that only answers "do not save me" stays hidden in memory across an unload instead of going; and a garden resumes only when everything its checkpoint names still loads (weeds, pests, seeds in hand and a child to come as well as plants), since a tick that met a missing one broke off midway.

## 1. The shape in one paragraph

A garden is a `stint:live_session` on a staked zone, run by the live mechanic `trellis:garden`. Trellis's rules (`core.rules.GardenSession`) are unchanged but for one act and one check. A new package, **`trellis.wiring`**, is the only one that names Stint: its mechanic hands each of Stint's calls to the session through a `GardenHost` bound to that call's context. What the world side needs from "the board at this place", whoever runs it, becomes an interface, **`core.world.Board`**, with two makers: the test host of 0.1.0 (`WorldHost`, test switch only, kept for its rows) and Stint's (`wiring.StintBoard`). The pests, the gardening tool and the held-tile rule talk to a `Board` and never learn which it is.

## 2. Packages

| Package | New in 0.2.0 |
|---|---|
| `core.rules` | `GardenAct.PestReport`; `BeginCheck.locked` (an unbred crossbreed may not be brought) |
| `core.world` | `Board`, `Boards` (who knows of a board at a place), `BoardWorld` (a board's blocks and pests in a level, shared by both makers), `Unlocks` (Heddle `PlayerData`) |
| `wiring` | `TrellisWiring`, `GardenMechanic`, `GardenRun`, `StintHost`, `StintBoard`, `GardenBegin`, `GardenBegins`, `GardenCodecs`; `GardenRows` (the server rows, test switch only) |
| `wiring.client` | `GardenViews`: keeps the last view of each garden the client watches, for segment 10's screens |

`ArchitectureTest` changes from "nothing names Stint" to "nothing outside `trellis.wiring` names Stint"; the entry class and the client entry name only the wiring's own `register`.

## 3. The world side, shared

```java
/** A garden's board in a level, whoever runs it: the test host, or Stint. Server thread. */
public interface Board {
    BoardWorld world();
    Optional<GardenSession> play();     // to read only; empty while it cannot be read (part of the plot not loaded, its data gone) and once it ended
    boolean gone();                     // the garden is over for good, or completed and waiting for a touch: its pests go
    boolean held();                     // its simulation moves now: somebody holds it and all of it is loaded
    boolean holds(Player p);
    Optional<Component> join(ServerPlayer p);               // empty when they hold it now, else why not
    void act(ServerPlayer p, GardenAct act);                // a refusal is told to the player
    void report(UUID pest, PestState.Report report);
    default Vec3 lure() { return null; }                    // test host only
}

public final class Boards {              // who knows of boards: each maker registers a finder once
    static void finder(BiFunction<ServerLevel, BlockPos, Optional<Board>> f);
    static Optional<Board> at(ServerLevel level, BlockPos pos);
}

/** Where a board stands and how its tiles and pests are made there. Moved out of WorldHost, unchanged in what it does. */
public record BoardWorld(ServerLevel level, BlockPos origin, int width, int depth) {
    interface Setter { void set(BlockPos pos, BlockState state); }   // the test host: setBlock; Stint: LiveContext.place
    boolean contains(BlockPos p); Tile tile(BlockPos p); BlockPos ground(Tile t);
    void clearAbove(Setter s);                                // layer 2, only where it is not air
    void place(Setter s, Tile at, TileState state);           // both layers, then the species or weed type in the block entity
    void spawn(Board board, PestState pest);  void remove(UUID pest);
    void respawn(Board board, GardenSession s);               // pests the rules keep and no entity carries
    void hide(GardenSession s);                               // burrowers the rules sent under this tick
    void ordinary(Setter s);                                  // the plot afterwards: held off; the edge's mark, dry, pollinating and defended gone; any weed left to air
}
```

- **A pest is bound to its `Board`** (0.1.0: a key looked up in the test host's map). `StintBoard` is a handle (server, identity, `BoardWorld`) that asks Stint each time, so it is never stale.
- **When a pest discards itself:** the garden can be read and does not know it, or the garden is `gone`. Not when the garden merely cannot be read now (S1's far chunks): it stands still. Its type is looked up in the garden's own data, so a `/reload` changes no pest of one that runs.
- **A held tile's break is cancelled only where a board stands** (`Boards.at`), so tiles left held by a garden that went without its end being heard (section 10) can be cleared by hand.

## 4. The live mechanic

```java
public final class GardenMechanic implements LiveMechanic<Unit, GardenRun, GardenAct, GardenView> {
    static final ResourceLocation ID = trellis:garden;
    DataResult<Unit> settings(StepSettings in);      // no keys: the party is Trellis's own setting
    Party party(Unit s);                             // Party.upTo(TrellisData.get().settings().party()), read live
    StepFormat<GardenRun> checkpoint();              // { state: GardenState } or {} before begun
    StreamCodec<…, GardenAct> acts();                // a purchase or a planting; nothing else has a wire form
    Class<GardenAct> actType();  StreamCodec<…, GardenView> changes();  Class<?> beginArgs(); // GardenBegin
    boolean mayJoin(ctx);                            // the gardening tool in either hand
    void begun(begin);  void tick(ctx);  void act(act);  void loaded(ctx);  void deadline(ctx);  void ended(end);
    Optional<GardenView> view(ctx);
}

/** What Stint keeps by reference: the saved state until the session is made from it, then the session. */
public final class GardenRun {
    static final Codec<GardenRun> CODEC;             // encodes a running session as session.checkpoint()
    Optional<GardenSession> session();               // for reading outside a call: empty until resumed
    GardenSession resume(GardenData data);           // makes it once from the state; throws what GardenSession.resume throws
    final StintHost host;  long tickedAt;            // the last game time it ticked (not saved)
}
```

| Stint's call | What the garden does |
|---|---|
| `begun` | Clears layer 2, `GardenSession.begin(four, width, depth, seed, data, host)` (a refusal throws: the begin was checked before), `setLength(round(tier timer x 20))` |
| `tick` | `session.tick()`, then hides burrowers; once a second remakes missing pests; `tickedAt = now` |
| `act` | Source `WORLD`: a `PestReport` only, into `pestReport`. Any other source: the player's act into `session.act`, a refusal through `ctx.refuse`. A client's planting must be within the player's reach of the tile |
| `loaded` | Resumes the session, remakes missing pests |
| `deadline` | `session.timerRanOut()`, which calls `host.fail`, which calls `ctx.failStint`. With no session (its data gone): `ctx.failStint` itself |
| `ended` | If the session is there and not over: `session.end(WON if completed, else FAILED)`. Then, session or not, and whatever that threw: `world.ordinary(ctx::place)` |
| `view` | `session.view()` |

- **The host:** `StintHost` implements `GardenHost` over the context of the call under way: `host.during(ctx, () -> …)` binds it, runs, and restores what was bound before. Called while unbound it throws.
- **A win:** the rules call `host.win(unlocked)` inside the tick: every holder present gets the unlocks and is told, then `ctx.pass(1)`; Stint resolves after the tick and calls `ended(COMPLETED)`.
- **A session that cannot be resumed** (something its checkpoint names no longer loads): logged once, the garden stands still, a click on it is refused (`trellis.refuse.data`), `loaded` and, while somebody holds it, one tick a second try again, and the deadline still fails it and puts the plot in order. Its saved state is kept as it was.

## 5. Beginning

```java
/** What segment 10's begin screen will call. */
public final class GardenBegins {
    /** Empty when the garden began; else why not, with nothing changed. */
    static Optional<Component> begin(ServerPlayer player, BlockPos a, BlockPos b, List<String> four);
}
public record GardenBegin(List<String> four, long seed) { }
```

In order, each refusal leaving the world, the inventory and everybody's sessions as they were: the player within 8 blocks of the plot (farther, Stint would end their place at once and the seeds would be gone); no garden there already (begun on exactly its rectangle, Stint would take the player into it); the staking rule; the begin check (four species, the tier, the round); **an unbred crossbreed** (`BeginCheck.locked`: a species that is some pair's child may be brought only by a player who has unlocked it, the contract's "An unlock … lets the player bring the species' seeds to later plots"); the four seeds in the inventory; then `Stints.begin(player, trellis:plot, box, args)`. The seeds are taken only on `Begun`. The board's seed is the world's mixed with the plot's corner and, so a plot staked twice is not the same board twice, the game time.

## 6. Data

`data/trellis/stint/target/plot.json`: `heddle:zone`, `max_size` `[26, 3, 26]`, `floor` `none`, `ground` the predicate file `trellis:plot_ground`, which asks for the block tag of that name (a file, since a tag named in an inline predicate refuses the target as the server starts: tags are not there yet; found by the first server run) (the staking rule asks this and more; the data says it too, so nothing else can begin one on stone). The tag is `#minecraft:dirt` and `trellis:soil`, what an old garden leaves (the author, 2026-12-16, question 156). `data/trellis/stint/sequence/garden.json`: one `stint:live_session` step `session`, `length` 72,000 (always replaced), `on_fail` `fail_stint`, `changes_per_second` 4, no yield, no harvest. Both ship in Trellis's jar; a pack may replace them by path, keeping the step's ID `session` and its mechanic (the tool's clicks and the pests' reports name them).

`trellis_test_quick`, read only under the test switch beside `trellis_test`: five species of tier 1 that grow in a second, so a row plays a whole garden.

## 7. The client

`GardenViews` (a `LiveClient<GardenView>`) keeps the last view by record and forgets it when Stint says the record is gone. Nothing draws it: segment 10.

## 8. Tests

- **Plain:** the architecture rule; the view's and the acts' codecs (a round trip, the largest view under 4 KiB, an act with no wire form refused both ways); `GardenRun` (empty, saved, running; the same session on every call; a resumed run plays on as the original); the host unbound throws, and a nested binding restores the outer one; `BeginCheck.locked`; the unlocks' saved form; a `PestReport` from a player refused. A mutant for each.
- **Server rows** (`/trellis test row garden-<name>`, a bare server, stand-ins; each lays its own plot at y 200 over a chunk corner): `begin` (refusals change nothing; on ground covered in short grass, tall grass and snow; the seeds taken; the deadline the tier's timer; its cost logged on a 26 x 26 board), `win` (a whole garden through the tool's own clicks by two gardeners, one gone before the end: unlocks, the plot afterwards), `party` (a setting of 3, then of 4, one too many refused, an empty hand not joining, shared charges, two acts on one tile), `leave` (the simulation and its pests stand still, the timer does not; taken up again), `unload`, `restart` (Stint's own `/stint test restart`), `deadline` (passing while the plot is unloaded), `changed` (a block set from outside fails it, also while nobody watched; a holder's own punch does not; tiles left held by a prune break by hand), `finished` (`/stint complete` from the console waits for a touch; `/stint reset`), `pests` (a holder's fist, a stranger's, `/kill`, a report while unheld), `nodata` (a reload under a running garden; its data gone at a restart, back, and gone for good).
- **Rule 8:** `trellis_settings.party` and `trellis_tier.timer` become marked keys; the wiring's behaviours go into `testing/behaviours.json`; each with a fault its row catches. 0.1.0's five pest rows and faults stay on the test host; the code they break is the shared `BoardWorld` and `PestEntity`.
- **One full-pack run alone.**

## 9. Where this differs from Stint's sketch, section 5.1

- **The party is Trellis's setting** (`trellis/settings`, `party`, 1 to 16), not a key of the step's `mechanic_settings`: the contract says "the party from data", 0.1.0 already reads it there, and two places would disagree.
- **`changed` stays true** (its default): a garden's tick always moves a timer.

## 10. Known limits

- **Stint does not call `ended`** for `/stint prune`, for a garden whose checkpoint its codec cannot read at all, nor for one not in memory that is reset while its sequence does not load (after a restart or an unload with the data broken). The plot's tiles then stay held, with nothing holding them: they break by hand.
- **A won garden that waits** (no holder left alive in survival as it was won) can still be failed by a disturbance: its unlocks were given at the win, and the plot is put in order either way. `/stint complete` unlocks nothing.
- **A real server stop and start is not a row:** the headless runner makes a fresh world each time. `restart` goes through Stint's own save and load in one server, and `unload` through a real unload of the plot.
- **Stint's receiving side** of a client's act is internal to Stint and proven by its own rows; Trellis's hands the mechanic an act marked as a client's.

- A holder must be in survival (Stint's rule for every session; the author agreed for the garden, 2026-12-16, question 157), so nothing can be tried in creative.
- `/kill` on a pest of an unheld garden: it is made again when the garden is taken up.
