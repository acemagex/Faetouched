# Trellis 0.1.0: the signatures sketch (segment 9a, the core)

Written before any of Trellis's code (B-163, 2026-12-12), from [Trellis's contract](../../../knowledge/apis/suite-garden.md) as merged on `main` at `ef54c1cb` with the author's third round of answers at the head of its choices, and from the analyst's two numbers checks (`reference/research/2026-12-12-garden-numbers-check.md`, `-check-2.md`; the model in `prototypes/garden-numbers/core2.js` and `player2.js`). The contract decides; where this page fills a gap it says so ("proposed"), and section 13 lists the choices that are the author's. An analyst checked it before the build; section 14 lists the findings and what each changed, and where they disagree with the sections above, section 14 holds. Nothing here names Stint: that is 9b's.

## 1. The shape in one paragraph

Trellis is one mod, `trellis`, package `dev.acemagex.trellis`, requiring Heddle and Stint (the `neoforge.mods.toml` and the build already say so, so 9b adds no dependency), and naming nothing of Stint in 0.1.0. It has three layers. **`trellis.core.rules`**: the garden's game in plain Java, its own types only (tiles by board coordinates, species and type IDs as strings), no Minecraft world, driven through a `GardenHost` it is handed; every plain test drives it through a fake host. **`trellis.core.data`**: the six data kinds read from JSON (Gson) into the rules' records, with their load checks; no Minecraft types either, so the load checks are plain tests too. **`trellis.core.world`**: what needs the game: the reload listener that feeds the readers, the six tile blocks, the gardening tool, the three pest entities and their damage filter, staking, the begin step's server side, and the test host (`-Dtrellis.test=true`, `/trellis test ...`) that runs a session on a staked plot with no Stint. `trellis.wiring` does not exist in 0.1.0; 9b adds it as a `GardenHost` built on Stint's `LiveContext`.

## 2. Packages and the architecture rule

| Package | What | May name |
|---|---|---|
| `dev.acemagex.trellis` | `Trellis`, the `@Mod` entry: registers blocks, items, entities, components, the loader, commands | everything of Trellis's below; Heddle's api |
| `dev.acemagex.trellis.api` | `package-info` only in 0.1.0 (no other mod builds on Trellis yet; rule 1 needs the package) | nothing |
| `dev.acemagex.trellis.core.rules` | the game | the JDK, `com.mojang.serialization` (codecs) and nothing else |
| `dev.acemagex.trellis.core.data` | the data kinds' readers and load checks | `core.rules`, Gson |
| `dev.acemagex.trellis.core.world` | blocks, tool, entities, loader, staking, test host | `core.*`, Minecraft, NeoForge, Heddle's api |
| `dev.acemagex.trellis.client` | 0.1.0: entity renderers only (placeholders: a vanilla model tinted), so a pest is visible in a real client | client classes |

**`ArchitectureTest`** (plain): walks the compiled classes of the mod and fails on any constant-pool mention of `dev/acemagex/stint` or `dev.acemagex.stint` in any package (0.1.0 names Stint nowhere; 9b narrows it to "anywhere but `trellis.wiring`"), and on any mention of `net/minecraft`, `net/neoforged` or `dev/acemagex/heddle` in `core.rules` and `core.data`. Its control: a mutant (section 10) adds a `dev.acemagex.stint.api.Stints` constant to a rules class and the test must fail.

## 3. The data kinds

Under `data/<namespace>/trellis/<kind>/<path>.json`, every file `"format": 1`, unknown keys refused (as Stint's). IDs are `<namespace>:<path>` of the file. All times in data are **seconds of the simulation's time**; the rules work in ticks (20 a second). Each kind has a schema in `suite/trellis/schemas/`, `"packLater": true` (the pack's Trellis data is segment 11), a marked example in `docs/data-formats.md`, and three refused fixtures in `tools/suite-schema-fixtures/trellis_<kind>/`.

| Kind | Folder | Fields |
|---|---|---|
| `trellis_species` | `trellis/species` | `tier` 1..11; `difficulty` ≥1; `plot` ≥1 (tiles; shown, no rule, G6); `water`, `growth`, `fertility`, `wilt` (seconds, >0); `hardiness` >0; `mana` ≥0; `magical`: `"bred"` (default), `"always"` (third round, G21; `"never"` withdrawn, section 13 F1); `model` (a name, segment 10's); `produce` (an item ID, optional, for the plot afterwards; not read by the rules) |
| `trellis_pairs` | `trellis/pairs` | `pairs`: list of `{ "parents": [a, b], "child": c }`; all files merged |
| `trellis_pest` | `trellis/pest` | `grade` easy/medium/hard; `movement` walking/flying/burrowing; `speed` (blocks a second); `health` (fist hits); `strength` >0; `pattern` plain/flee/swarm (any grade, G25); `group` 1..8 (how many arrive together, default 1); `model` |
| `trellis_weed` | `trellis/weed` | `grade`; `fertility` (seconds between spreads); `health` 1..4 (scythe uses); `damage` ≥0 (extra seconds a second from each adjacent plant); `model` |
| `trellis_tier` | `trellis/tier` | `tier` 1..11; `introduces`: list of mechanics (below); `timer` (seconds of world time); `rounds` 1..; `weeds`: `{ type: weight }` (empty: none), `weed_interval`; `pests`: `{ type: weight }`, `pest_interval`, `pest_cap`; `defence_multiplier` ≥1; `board` (optional: share overrides, below) |
| `trellis_settings` | `trellis/settings` | one file (the last loaded wins, logged); every field optional with the contract's starting value: `start_mana` 10, `start_seeds` 2, `party` 4, `charges` `{ mattock: {cap 3}, watering_can: {cap 4}, scythe: {cap 3} }`, `refill` 15, `max_cap` 8, `water_boost` 5, `prices` `{ summon 8, raise 10, spare 4, trowel 12, trowel_uses 3, brush_per_difficulty 6 }`, `harvest` `{ step 0.25, max 3 }`, `eat_seconds` 8, `weed_tiles_cap` 196, `board` (the shares, below) |

**Mechanics a tier introduces** (each tier keeps those below it): `obstacles`, `small_rocks`, `rings`, `medium_rocks`, `short_grass`, `trowel`, `spares`, `tall_grass`, `large_rocks`. Pests and weeds are not mechanics: a tier has them when its `pests` or `weeds` mix is not empty, so the easy, medium and hard grades are the mixes' types (data), and so are flee and swarm. Crossbreeding and the rest of the base loop are always on.

**Board shares** (`board`, in settings, a tier's `board` overriding key by key): `small_rocks` 0.08, `medium_rocks` 0.04, `large_rocks` 0.02, `grass` 0.20, `tall_grass_part` 0.333, `obstacles` 0.04, `rings_per` 50 (one per that many interior tiles, at least 1), `weeds_per_100` 2, `weeds_max` 4, `tilled` 0.10.

**Load checks** (`core.data.TrellisReaders`, each a plain test): a pair whose parent or child is no species (refused, the pair dropped); a pair listed twice, in either order (the second refused); one pair giving two children (refused); a child's tier below its higher parent's (a warning; G19); a tier file with no species of its tier or lower from which its round can be reached (a warning); tiers not 1..n without a gap (a warning: a missing tier refuses beginning at it); a mix naming no weed or pest type (refused); the starting data of the contract loads with no warning but the expected ones (section 9).

## 4. The rules' types (`trellis.core.rules`)

```java
record Tile(int x, int z) {}                       // board coordinates; 0..width-1, 0..depth-1; the edge is x or z at either end
enum Mode { MATTOCK, WATERING_CAN, SCYTHE, BRUSH, FIST, TROWEL }
enum Mechanic { OBSTACLES, SMALL_ROCKS, RINGS, MEDIUM_ROCKS, SHORT_GRASS, TROWEL, SPARES, TALL_GRASS, LARGE_ROCKS }
enum Magical { BRED, ALWAYS }

record Species(String id, int tier, int difficulty, int plot, int water, int growth, double hardiness, int fertility,
               int wilt, int mana, Magical magical, String model) {}
record PestType(String id, Grade grade, Movement movement, double speed, int health, double strength, Pattern pattern, int group, String model) {}
record WeedType(String id, Grade grade, int fertility, int health, int damage, String model) {}
record TierDef(int tier, Set<Mechanic> introduces, int timer, int rounds, Map<String,Integer> weeds, int weedInterval,
               Map<String,Integer> pests, int pestInterval, int pestCap, int defenceMultiplier, BoardShares board) {}
record Settings(...)                               // section 3, with defaults
record GardenData(Map<String,Species>, PairTable, Map<String,PestType>, Map<String,WeedType>, SortedMap<Integer,TierDef>, Settings) {
    Set<Mechanic> mechanicsAt(int tier);            // the union of tiers 1..tier
}
final class PairTable { Optional<String> child(String a, String b); boolean isCrossbreed(String s); Set<String> parentsOf(String child); }
```

**What a tile holds** (the rules' state, and the coarse state the host places):

```java
record TileState(boolean edge, boolean tilled, boolean ring, Top top) {}
sealed interface Top {
    record None() ; record Rock(int size /*1..3*/) ; record Grass(boolean tall) ; record Obstacle(int variant /*0..2*/) ;
    record Weed(String type, int health) ;
    record Plant(String species, int stage /*0..3*/, boolean dry, boolean pollinating, boolean enchanted, boolean defended) ;
}
```

`TileState` is what the world side turns into a block state (and a block entity's species or weed type); the rules keep more per plant than they place (below), and place only when the coarse state changes.

**Per plant, kept in the rules:** species, stage, growth progress (ticks), water left (in twentieths of a second, so drain is an integer a tick), dry ticks, enchanted, magical, round, bred (from a seed bred here), defended, the pollination it is in.

**Seeds in hand:** a multiset of `SeedKey(String species, boolean bred, int round)`. Brought and summoned seeds are `(s, false, 0)`; the pollination's child is `(child, true, max(parent rounds)+1)`. The picker lists them; `Plant` names one.

**The begin input and check:**

```java
record BeginInput(List<String> species, int width, int depth, long seed) {}  // width and depth of the whole board, edge included
record BeginCheck(...)  static Result<Begin> GardenRules.check(BeginInput in, GardenData data)
```

Refused, each with a reason key: not exactly four; two of one species; a species not loaded; the board's interior outside 4..24 a side; no tier file for the highest seed's tier; the round not reachable (no pair named). The **tier** is the highest seed's `tier`; the **combined difficulty** is the four's summed `difficulty`, computed and handed to the generator, which ignores it (B for now). **Reachable:** starting from the four at round 0, a child is available at round `max(parents)+1` when both parents are available; iterate to a fixed point (rounds capped at 11, so a loop in the pair table ends); reachable when some species reaches round ≥ the tier's `rounds`.

## 5. The seam: `GardenHost` and `GardenSession`

As the contract's interface, with what writing it out settled:

```java
public interface GardenHost {
    Set<UUID> holders();                    // online holders now; the rules read it for acts and the shared plot
    void place(Tile at, TileState state);   // a tile's coarse state changed (called at begin for every tile, then only on change)
    void spawnPest(PestState pest);         // a new pest at an edge tile (the world side makes the entity; again after a chunk load, from pests())
    void removePest(UUID pest);
    void send(GardenView view);             // at most every 5 ticks, only when the view changed
    void win(Set<String> unlocked);         // the species unlocked; the host gives them to holders() (9b: Stint's pass after it)
    void fail(String reasonKey);            // the rules never fail on their own in 0.1.0 except through timerRanOut; kept for 9b
}

public final class GardenSession {
    static Result<GardenSession> begin(BeginInput in, GardenData data, GardenHost host); // generates, places every tile, views
    static GardenSession resume(GardenState checkpoint, GardenData data, GardenHost host); // places nothing; respawns pests
    void tick();                                  // one tick (1/20 s) of simulation time; the host calls it only while held and loaded
    ActOutcome act(UUID player, GardenAct act);   // applied, or refused with a reason key (nothing spent)
    void pestReport(UUID pest, PestReport report);
    void timerRanOut();                           // the loss: ends Failed("trellis.end.timer"); the host's deadline
    void end(EndKind kind);                       // the host ends it (a disturbance in 9b): every tile placed as ordinary, every pest removed
    GardenState checkpoint();  GardenView view();  boolean over();
    // read-only, for the world side and tests:
    TileState tile(Tile t); Collection<PestState> pests(); Optional<Tile> nearestPlant(double x, double z); int width(); int depth(); int tier();
}

sealed interface GardenAct {
    record Use(Mode mode, Tile tile) ;               // mattock, can, scythe, and the fist's right-click (harvest)
    record Brush(Tile a, Tile b) ;  record Trowel(Tile from, Tile to) ;
    record Plant(Tile tile, String species, boolean bred) ;
    record Buy(Purchase what, Mode mode /*for raise and spare*/) ;   // SUMMON, RAISE, SPARE, TROWEL
    record HitPest(UUID pest) ;                     // the fist's attack, after the world side's damage filter
}
sealed interface PestReport { record At(double x, double z) ; record Eating(Tile plant) ; record StoppedEating() ; record Surfaced() ; }
record PestState(UUID id, String type, double x, double z, int health, boolean under, Optional<Tile> eating, int eatTicks) {}
enum EndKind { WON, FAILED }
```

**What the core asks of whatever drives it:** a clock (it is ticked, and keeps its own tick count; it never reads a wall or world clock: the tier's timer is the host's, and only `timerRanOut` tells the core), a random source (none: the seed in `BeginInput`, one SplitMix64 state kept in the checkpoint, so a resumed board draws as it would have), the acting players (`holders()`, and the player in each act), and the board (`place`, `spawnPest`, `removePest`; the world side reports pests back). **9b maps:** `tick` ← `LiveMechanic.tick`; `act` ← `LiveMechanic.act` (the player and the decoded `GardenAct`); `timerRanOut` ← `LiveMechanic.deadline`; `place` → `LiveContext.place` at the tile's position; `send` → `LiveContext.send`; `checkpoint` → `StepFormat` of `GardenState`; `win` → unlocks then `pass(1)`; `fail` → `failStint`; `holders()` ← `StepContext.holders()`; `begin` and `end` ← the begun and ended hooks Trellis asks for (S3). `Party.upTo(settings.party)`. Everything 9b needs from Stint is already in the contract's S1 to S12; nothing new.

**The checkpoint** (`GardenState`, a `Codec`): format 1, the board's size, tier, rounds asked, the four species, the RNG state, the tick, mana, charges (cap, raises, the due ticks of spent charges, spares), trowel uses, the seed hand, every tile (ground and top, with the plant's full kept state), pollinations, pests, the arrival accumulators, the defended-and-grown species, `over`. Round-trips through `JsonOps` and `NbtOps` in plain tests. **The view** (`GardenView`, a `Codec` and a `StreamCodec` of primitives): tier, rounds asked, best round grown, mana, per mode (available, cap, spares, the ticks until each pending charge), trowel uses, seed hand, whether a defence runs, `over`.

## 6. The generator

`BoardGenerator.generate(width, depth, tier, combinedDifficulty /*ignored*/, data, rng)` → `TileState[]`, pure. Order: every tile untilled soil; the edge marked; the interior shuffled once; then, in this order and each only if the tier's mechanics have it, exact counts `round(n × share)` taken from the shuffle: obstacles (skipping the interior's outer ring), large, medium and small rocks, grass (a `tall_grass_part` of it tall once `TALL_GRASS`), rings (`max(1, round(n / rings_per))`, on tiles left empty), then `tilled` of what is left empty, then the initial weeds (`min(weeds_max, round(n × weeds_per_100 / 100))`, only with a weed mix, by the mix's weights). **Blockers** (rocks and obstacles) are placed one at a time and skipped if the interior's open tiles would no longer all be reachable from the edge (a flood fill; at most 576 tiles). **Free room:** if the open interior tiles would fall below the four's `plot` summed, stop placing blockers; on an interior smaller than that sum, place none. Tier 1 therefore gives untilled dirt, its 10% tilled and its decorative obstacles; obstacles have no act that clears them (third round).

## 7. A tick, in order

1. `tick += 1`. Each mode's spent charges whose due tick has come return (each on its own timer).
2. **Weeds:** arrivals accrue `min(board tiles, weed_tiles_cap) / 100 / weed_interval` a second (× the defence multiplier while a defence runs); each whole one puts a weed of the mix on a random empty tile of the whole board, edge included. Then each weed whose own spread time has come puts a weed of its type on a random empty cardinal neighbour (edge or interior) and sets its next spread `fertility` later.
3. **Pests:** arrivals accrue `1 / pest_interval` a second (× the multiplier); each whole one spawns the mix's type in its `group` at one random edge tile, unless that would pass `pest_cap`; then every pest that reported `Eating(tile)` and still has a plant there advances its eating by one tick; at `eat_seconds × hardiness (halved while pollinating) / strength` seconds the plant is eaten.
4. **Plants**, in board order: not dry, the water (kept in ticks: `water` seconds is `20 × water`) drains `(pollinating ? 2 : 1) + Σ adjacent weeds' damage` a tick, and at 0 the plant turns dry; dry, its dry time grows and at `wilt` it dies (removed, the tile left tilled). Not dry and not pollinating and below stage 3: growth advances; each `growth` seconds is a stage.
5. **Pollinations:** each advances while neither parent is dry; at the parents' mean `fertility` both stop pollinating (they stay at stage 3) and the child's bred seed goes into the hand.
6. **Defences:** a defended plant reaching stage 3 stops being defended, its species joins the grown set, and if its round ≥ the tier's rounds the session is won (`win`, then `end(WON)`).
7. The view, if changed and 5 ticks since the last send.

A removed plant ends its pollination (both parents freed, no seed, the mana gone) and its defence (no loss). Pests report positions through `pestReport`; `nearestPlant` serves their goals. Two acts on one tile in one tick: the first applies, the second is refused (`trellis.refuse.busy`).

## 8. The acts

Each refusal spends nothing and names a reason key (`trellis.refuse.<why>`, every one in `en_us.json`). The edge: no till, no planting, no trowel onto it; scythe, fist and the rest act there as anywhere. Charges: a regular charge first, else a spare (used once, never refilled).

| Act | Applies when | Does |
|---|---|---|
| `Use(MATTOCK, t)` | untilled soil, nothing on it, not the edge; or a rock | tills; or the rock one size smaller, a small one cleared to soil (its ground as it was) |
| `Use(WATERING_CAN, t)` | a plant | dry: no longer dry, water full; not dry: water full, and an ordinary (not magical) plant below stage 3 and not pollinating gains `water_boost` seconds of growth |
| `Use(SCYTHE, t)` | grass, a weed, a plant | tall to short, short to none; weed health −1, at 0 gone; a plant removed, the tile tilled |
| `Use(FIST, t)` | a plant at stage 3, not dry, not pollinating, not defended | harvests its group: every such plant of its species joined by cardinal neighbours; `floor(mult(n) × Σ mana × (enchanted ? 2 : 1))` with `mult(n) = min(max, 1 + step × (n − 1))`; each back to stage 0, water untouched |
| `Brush(a, b)` | both interior plants, cardinally adjacent, stage 3, not dry, not pollinating, a child in the table, mana ≥ `brush_per_difficulty × child difficulty` | both pollinate; mana spent |
| `Plant(t, s, bred)` | interior, tilled, empty; that seed in hand | a stage-0 plant, water full, enchanted on a ring, magical by its species' `magical` (`BRED`: when `bred`); a bred seed starts its defence (`defended`) |
| `Trowel(a, b)` | the trowel bought (uses left); a plant at `a` not pollinating; `b` interior, tilled, empty | moves it with all it keeps (enchanted kept); a ring at `b` does not enchant it |
| `Buy(SUMMON)` | mana ≥ price | one seed of the four, weighted `1 / difficulty` |
| `Buy(RAISE, m)` | m is a charged mode; cap < `max_cap`; mana ≥ `raise × (raises + 1)` | cap + 1 |
| `Buy(SPARE, m)` | the tier has `SPARES`; m has none available; mana ≥ price | one spare |
| `Buy(TROWEL)` | the tier has `TROWEL`; mana ≥ price | `trowel_uses` more uses |
| `HitPest(id)` | the pest exists and is not under ground | health −1; at 0 removed |

Every act is refused once the session is `over`, and from a player not in `holders()`.

## 9. The starting data, and the third round worked in

The contract's tables become `suite/trellis/src/main/resources/data/trellis_test/trellis/...` (in the jar, read by the game only under the test switch; first planned under `src/test/resources`, moved there so the test host can play them on a server) (test data, namespace `trellis_test`, so nothing ships under `trellis:` that the pack must override; segment 11 writes the pack's). Three changes from the contract's tables, by the author's third round: **every species gets `magical` left at its default (`bred`)**, so a crossbreed is magical only where it was bred (G21); the **Swarmlet is a medium walking swarm from tier 7** (G25, the recommended (a): "a swarm is a pattern any grade may carry"), so tier 7's pest mix becomes Nibbler, Mothling, Swarmlet (2:1:1) and tier 10's adds Grubling; **tiers 5 to 8 keep their thin data** (G23: crossbreeds unique to every tier come "once we actually implement the plant species", segment 11), and the load check's "no path to the round" stays a warning so thin data loads. Expected load warnings on the starting data: none (Ashblossom 9 and Starglass 11 sit above their parents, as G19 allows).

## 10. Tests, and the control for each

**Plain tests** (`suite/trellis/src/test/java`):

| Test | Asserts |
|---|---|
| `ArchitectureTest` | no Stint name anywhere; no Minecraft, NeoForge or Heddle name in `core.rules`, `core.data` |
| `ReadersTest` | each load check of section 3; unknown keys refused; defaults filled; the starting data loads clean |
| `BeginTest` | four of one species, three, five refused; the tier from the highest seed; the round unreachable refused; interior 3 and 25 refused |
| `GeneratorTest` | each mechanic absent below its tier and present at it (rings at 2, trowel and spares are acts, tested in `ActsTest`); tier 1: dirt, tilled share, obstacles only; the edge empty untilled soil; shares within tolerance over 1,000 seeds; the combined difficulty changing nothing (same board for two sets of the same tier and seed); reachability on every board; a 4 x 4 interior with no blockers; the same seed the same board |
| `ActsTest` | every row of section 8 and every refusal spending nothing; the edge rules; two acts on one tile in one tick; a raise adding one charge only; two charges spent together both back after one `refill`; a spare refused at a mode above 0 and before tier 5; trowel before tier 4 refused; a crossbreed bred here watered while not dry gains no growth, the same species brought gains it (G21); the harvest's groups (an L, a line, two touching at a corner) and multiplier, enchanted shares, dry left out |
| `TickTest` | drain with 0 to 4 weeds; dry halts growth; wilting at `wilt` and saved a second before; pollination's doubled drain and halved hardiness, paused while a parent is dry, never sped by water; the child into the hand at its round; a parent removed ends it; a brought crossbreed starts no defence; a defence ending at stage 3; the win only at the tier's round, rounds through three; the unlocks; weed spread only to empty tiles, arrivals on the edge and interior, the 196-tile cap; pest arrivals capped; eating time |
| `CheckpointTest` | `GardenState` round-trips (JSON and NBT) mid-session, and a resumed session plays the next 2,000 ticks exactly as the original |
| `ScriptedTest` | `player2.js` ported (a prompt player; a sloppy one; one that never waters, ignores pests, never scythes), with a grid pest walker in the test sources, on the starting data, the third round and the touchable edge: a prompt player wins tiers 1, 5, 9 and 11 within 30 to 50% of the timer (median of 20 boards); never watering loses tier 1; ignoring pests loses tier 3; never scything loses tier 11 in most runs (G24 (a): no loss asserted earlier); nothing bought shortens a pollination |

**Controls:** `tools/trellis-mutants.js` (on `tools/stint-mutants.js`'s model: a copy of `suite/` per mutant, one line changed, Trellis's tests run, a failure expected in a named test class): about 16, one per rule above that a single line can break (the edge till, the spare refill, the magical boost, the harvest's diagonal, the wilt bound, the pollination pause, the defence start by a brought seed, the win round, the reachability, a tier mechanic's gate, the weed tile cap, the architecture rule, the checkpoint's RNG, two acts in a tick, the raise, the eating time). Plus `node tools/suite.js check` and `mutants` (the build's own), the schema tool's fixtures, and `server --bare`.

**The world side** is tested on the bare server (it loads, registers, reads the test data) and, as far as 9a goes, by the test host's commands on a headless server: `/trellis test stake`, `begin`, `act`, `tick <n>`, `end`, with a module of rows (section 12) if the slot allows; what only a client shows is listed for the author.

## 11. The world side (`trellis.core.world`)

- **Blocks:** `trellis:soil` (`tilled`, `ring`, `edge`, `held`), `trellis:rock` (`size` 1..3, `held`), `trellis:grass` (`tall`, `held`), `trellis:weed` (`health` 1..4, `held`; a block entity with the type), `trellis:plant` (`stage` 0..3, `dry`, `pollinating`, `enchanted`, `defended`, `held`; a block entity with the species), `trellis:obstacle` (`variant` 0..2, `held`). While `held`: no random ticks, no bone meal, a player's break cancelled. `held` false: rocks and obstacles break with a pickaxe or axe and drop themselves; plants grow by random ticks and drop nothing in 0.1.0 (produce is segment 11's data); weeds and pests are removed at the end anyway. Models: one placeholder each from vanilla textures (no new art; listed for the author).
- **The tool:** `trellis:gardening_tool`, its mode a data component (`trellis:mode`); sneak and scroll switch it (a server-bound payload from the client's scroll handler; 0.1.0 also `/trellis mode <mode>` under the test switch); a right-click on a block of a session's board is `Use(mode, tile)` (the server half of G8: the client's hold-for-menu is segment 10's); a left-click on a pest in fist mode is `HitPest`. Staking: two right-clicks with the tool on ground outside any board, remembered per player for 60 s; the outline through Heddle's scenes is segment 10's (0.1.0 tells the player the corners in chat).
- **The seed item:** `trellis:seed` with a `trellis:species` component (a string ID).
- **Pests:** `trellis:walking_pest`, `trellis:flying_pest`, `trellis:burrowing_pest`, each a `PathfinderMob` (not a `Monster`, no drops, no despawn, `isAlwaysTicking` false, `shouldBeSaved()` false so never saved with its chunk), with a goal to the nearest plant and an eating report, flee and swarm by the type's pattern, and the damage filter: only a `Player` attack with the gardening tool in fist mode by a holder of its plot, plus `/kill`'s and the void's damage types.
- **The test host** (`-Dtrellis.test=true`): `/trellis test begin <corner> <corner> <four species>` makes a `WorldHost` (a `GardenHost` placing blocks itself, one session per board in memory, no Stint), ticked each server tick while a holder is within 16 blocks; `act`, `tick <n>`, `end`, `view`.

## 12. What 0.1.0 leaves to later segments

Screens (begin, picker, radial), the hold-for-menu input, the HUD row, the staking outline, block-entity renderers by species (10); the pack's data (11); Stint's live mechanic, parties, checkpoints at Stint's moments, the deadline, unlocks in `PlayerData` (9b; the test host keeps unlocks in memory only).

## 13. Choices for the author (built on the recommendation meanwhile)

Sent to the plan session on 2026-12-12, after the analyst's check. **Both answered the same day:** F2 was already the author's, his G25 (a) whole; and on F1 he answered: "Can we not just have the stint itself apply a "doesn't respond to water acceleration" tag to each crossbreed plant's tile in the game?" So "magical" is a mark the session puts on each plant it bred, shown to watchers as the plant block's `magical` state, and no species carries a setting: the `magical` key is gone from the species file, and "unless specified" waits for a case (the contract's open questions). The two edges the plan session asked about: a seed bred in the session can only come from its own pollination, since a harvest gives mana and no seeds, so every bred plant is marked, a second seed of the same child included; and the mark follows the plant across a trowel move. The options as they were put:

- **F1. G21's "unless specified": which overrides a species may carry.** The author made crossbreeds magical "to prevent gaming the system"; a species marked never-magical would let a bred, defended plant be watered faster again (the exploit the first numbers check found: a Moonbell defence from 85 s to 42 s). (a) **Recommended, built:** two values, `bred` (the default) and `always`. (b) Three, `never` included, but a defended plant is never sped whatever its species says. (c) Three, as first sketched.
- **F2. Where the Swarmlet sits** (this page's reading of G25: "a swarm is a pattern any grade may carry"). (a) **Recommended, built:** a medium walking swarm from tier 7, in the pest mixes of tiers 7 to 11 (Nibbler, Mothling, Swarmlet 2:1:1; tiers 10 and 11 add the Grubling). (b) A tier-10 pest beside the burrowing ones.

## 14. The analyst's check (2026-12-12) and what it changed

Fifteen findings and one choice (F1 above); none moved a rule of the contract. As built:

1. **No `StreamCodec` in `core.rules`** (it is `net.minecraft`): the view is a plain record there; its wire codec is the world side's, written by hand (1.21.1's `StreamCodec.composite` stops at six fields).
2. **The checkpoint's codec** nests sub-records (DFU's `RecordCodecBuilder` takes at most 16 fields) and writes a UUID as two longs (`UUIDUtil.CODEC` is `net.minecraft.core`).
3. **Mana keeps its fractions,** as the contract and the numbers model do (two Glimmerbeans give 7.5); the view shows it rounded down. Section 8's `floor` is withdrawn.
4. **Eating is a share of a meal,** added each tick at `strength / (eat_seconds x hardiness (halved while pollinating))` a second, so a pollination ending mid-meal changes only the rate; `StoppedEating` starts the next meal from nothing.
5. **The brush refuses a defended plant** (it is not harvestable, as in the model).
6. **Which seed `Plant` takes:** the act names the species and `bred`; a bred seed is taken at its highest round, a brought one at its lowest (the model's rule).
7. **The Swarmlet is in tiers 8 and 9's mixes too** (F2), and the ratios the contract leaves open are written: tier 9's weeds as tier 8's (2:1), tier 11's as tier 10's (2:1:1), tiers 7 to 9's pests 2:1:1.
8. **The generator** tills `round(n x tilled)` of the whole interior's count, drawn from tiles still empty after grass and rings (a ring tile never starts tilled); each weed keeps its next-spread tick, in the checkpoint; weeds are processed in board order.
9. **The seam, for 9b** (no change in 0.1.0): Stint's live session must keep the checkpoint in memory by reference and encode it only at its own moments and on `checkpoint()` (S5 said narrowly), or a 700-tile board would be encoded 20 times a second; the deadline is set from the tier's timer at begin (S2); the four species reach the begun hook through Trellis's own pending begin per player, since `Stints.begin` carries none. In the report and the contract's open questions.
10. **Ending twice is harmless:** `end` and `timerRanOut` do nothing once over, and `host.fail` is called once. `resume` spawns no pests: the host makes them from `pests()` when the plot's chunks load.
11. **`Report.Gone`** for a pest removed outside the rules (`/kill`, the void), so it leaves the cap and never comes back.
12. **Client code** (the renderers and the sneak-and-scroll handler) sits in `trellis.client`, reached through a `@Mod(dist = Dist.CLIENT)` class, as Qualia's and Knack's.
13. **9a items added:** the staking rule with plain tests (dirt below, air or replaceable above, level ground, interior 4 to 24 a side); pest goals stopped while nobody holds the plot; held tiles not trampled; the layer above the board (layer 2) placed as air at begin; the test host keeps the tier's timer on the world's clock and can save and resume a session through its checkpoint (`/trellis test restart`), for the timer and no-doubled-pests rows; a plain test of charges never past the cap; the damage filter as a pure function over the attacker, the tool's mode, holding and the damage type's name. The staking outline through Heddle's scenes stays with segment 10's client work: in 0.1.0 the corners are told in chat (recorded in the contract's body).
14. **ScriptedTest** carries the third round and the touchable edge (the model's edge refusals removed), and its asserted shares are its own run's, compared with the check's in the report; it is tagged so the mutants can skip it.
15. **Smaller:** `win(Set<String>)` and summons on Trellis's own random source are this page's (proposed); a plant after the stint drops its species' seed when harvested by hand (the bred species' only seed source; produce waits for the pack's data); the tool's right-click is consumed on both sides (the suite's in-play rule 1), and a tile act fires on use in 0.1.0, release-or-hold being segment 10's client input.
