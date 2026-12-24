# The test world (B-090)

A world type, **Faetouched Test**, whose worlds run the pack's automatic tests on a command and write the results to a file. The author approved the plan on 2026-12-01 (a Paxi world preset plus a KubeJS runner; results in a file only, with a link in chat; A4 and A7 may pass automatically).

## The two rules

The author's rules for every test (2026-12-01, after the second run; recorded in `knowledge/archive/proposals/systems-suite-spike.md`, "How the checks are run from here"):

1. **A check is a test.** Its setup is placed by script with its items loaded, and its result is read by script. The author is asked only for what a person alone can judge (a feel, a look, whether something is tolerable), and then with the data in front of them. No test hands the author a setup to build, and no chest of items stands in for a test. The runner enforces this: a test with no `run(t)`, or with a `kit`, is refused as an `error`.
2. **Only what is unsure is tested.** A case known from reading the code is written down as known, not run.
3. **Fewest steps, least time** (the author, 2026-12-01, after watching a run: "If something can be tested in fewer steps successfully, it should be tested in as few steps as necessary"). A test uses the smallest setup and the fewest items and steps that still answer its question, waits by checking for the answer rather than for a fixed time, and ends as soon as the answer is known.
4. **Finished modules are switched off** (the author, 2026-12-01: "If it includes the already tested stuff, that is unnecessary. Each module should be toggle off if it no longer needs testing"). Tests are grouped in modules, and a plain run holds only the modules that are on (see "Modules" below).

## Making a test world

1. **Create New World**, **More** (World tab), **World Type: Faetouched Test**. Creative and cheats on are easiest, but the tests don't need them.
2. Create it. The overworld is empty (void, as the author asked after the first run, 2026-12-01), with vanilla's small stone platform at spawn, so it's made in seconds. Worlds made before that change keep their superflat ground; the tests work in both.

## Running the tests

Nothing runs on load (the author's call, 2026-12-01: "Don't start fully automatic any more on world join"). On joining, chat names the two commands; click one to put it in the chat box.

- **`/testworld start`** runs every test that is switched on at once, each on its own plot; chat gives the time, set by the slowest. Tier A took about half a minute, set by A7 (about four and a half minutes before rule 3). When A7 runs, keep near spawn: its two wheat patches are 1,032 blocks east and west of spawn, and a player near either spoils it (it then says "inconclusive").
- **`/testworld watch start`** runs them one after another and takes you to each test's setup a few seconds before it starts, so you can watch (the author's request, 2026-12-01): about a minute and a half for tier A, including the 3 s before each (it was about ten minutes before rule 3; chat gives the current figure, from each test's `expect`, rounded to whole minutes). A test that must have nobody near it (`watch: false`, A7) keeps you at spawn instead, and chat says why.
- Both run only the modules that are switched on (tier B, as of 2026-12-01). Either takes test ids to run exactly those, whatever their module says (`/testworld start A6`, `/testworld watch start A2,B1`), or a module's letter to run all of its tests, on or off (`/testworld start A`).

## A garden to play

**`/testworld garden`** lays a field of 12 by 12 grass blocks in the test dimension, far from the test plots, takes you to its edge in survival (a plot is staked in no other mode), fills your inventory up to one gardening tool and four seeds of each first kind, and says the steps in chat, from staking the plot to winning the garden. Given again it clears the field, ending a garden that still plays there, and starts over. Whether the garden plays well is for the player to say; test `G1` asks only that it can be staked, begun and won. The field, the seeds and the steps are in `minecraft/kubejs/server_scripts/test_world/garden.js`; the plants are placeholders.

## Modules

`minecraft/kubejs/server_scripts/test_world/modules.js` holds one line per module: its switch, and why and since when. A test belongs to the module named by the letters at the start of its id (A2 is in module A, B1 in module B), so switching a module never touches a test's own file, and a new tier is its test files plus one line here. A test whose letters have no line counts as on, so a new test is never left out unnoticed. Give every test an id of letters then a number (A2, B1): a name of letters alone would read as a whole module when typed after `/testworld start`. Which modules are on is in `modules.js` itself (not copied here, so it can't go stale); on 2026-12-01 tier A was switched off as finished and tier B on.

A plain run names the switched-off modules once (in the start message and in the results file's `off`), never their tests one by one; the join message and the time estimates count only what will run. This switch is separate from tier B's gate file (`minecraft/local/spike.json`): the gate says whether tier B's startup registrations exist at all, the switch whether its tests are wanted in a run.

Pausing the game (Esc) pauses the tests too.

## What chat says

Added after the first run (the author, 2026-12-01: chat should say what is happening, for the least friction):

- On joining with no run on: the two commands, and the last run's results link and any judgment waiting, if there was a run.
- When a run starts: how many tests, about how long, and that nothing needs doing. In a watched run, before each test: "Next: <id>", and where you have been taken.
- As each test ends: its id, title and status, and how many are done.
- At the end: the counts and the results link, then one line per test that ended asking for your judgment, with its question (the numbers are in the file). Nothing else is ever asked of you in chat.
- Joining while a run is on: how far along it is (and, in a watched run, you are taken to the test that is on).

The details stay in the file.

## Reading the results

At the end, **[Open the results]** opens the file (single player only), **[Copy the path]** copies where it is. The file is

```
minecraft/local/test-world/<world name>/latest.json
```

and every finished run is also kept as `runs/<time>.json` beside it. These files are git-ignored. For each test the file gives:

| Field | What it is |
|---|---|
| `status` | `pass`, `fail`, `inconclusive` (the run can't tell: say why in `note`, run it again), `needs your judgment` (the script measured everything; only a person can say whether it is acceptable: the question is in `note`, the numbers in `data`), `skipped` (with why, e.g. a gate off, or a row known from the code), or `error` (the script broke, a test broke rule 1, or a test or row used a status not in this list: the session's to fix) |
| `note` | The verdict in a sentence, or the question for your judgment |
| `rows` | The check's parts, each with its own status, e.g. A2's "hopper, chutes and item vault (real movement)" |
| `data` | What the script measured or, for a case known from the code, what the code says and where it was read, e.g. A5's stock entries and gauge count |
| `log` | What the script saw (counts, ages, samples) |
| `plot` | Where it was built, for a look: `/testworld goto <id>` |

Each result is also a `[testworld]` line in `minecraft/logs/latest.log`, so a session can read a run without the author.

**After a headless run** (`node tools/headless-test.js run --test-world ...`), read the run's own `console.log` in `~/faetouched-headless/runs/<time>/` for the `[testworld]` lines. The rows file sits in the scratch server's `local/test-world/world/runs/` only until the next run, which makes the server folder anew; a review brief that pointed there sent a reviewer to a folder that was gone (B-101, 2026-12-02). The tool also tests only what is committed in the pack folder ("pinned to HEAD"): commit a new test's files before its run.

**Commands** (operator): `/testworld start [ids or module]` and `/testworld watch start [ids or module]` (above; after editing a test, `/reload` first), `/testworld status` shows the last results link again, `/testworld goto <id>` takes you to a test's setup, and `/testworld showcase` builds and teleports you to **The Veilwright's Court** ([showcase.md](showcase.md)), an interactive, manual 8-station showcase of Heddle and Qualia working together (verified automatically by module `S`, tests `S1`–`S8`). In a normal world they answer "Not a test world." Vanilla's own `/test` (GameTest) is registered only in a development environment, and NeoForge's only with GameTest switched on, so the name is free here.

## The tier A checks (module A, switched off again after B-119's rerun)

Since B-119 (2026-12-05) A2 to A6 carry a real Qualia value where the rows below say "marked": the test quale `faetouched:a_purity` (`minecraft/kubejs/data/faetouched/qualia/quale/a_purity.json`), set and read back through the `Qualia` script object, and each says `skipped` without Qualia (A6 skips only its qualia rows). The State column is the first run's, with the stand-in mark; the rerun's results are in the spike plan, "Tier A's rerun against real qualia (B-119)". The author judged A5 on 2026-12-05 ("Yes the stock keeper and guage is tolerable at this time."), and module A is off again.

| Check | What the world does | State (2026-12-01) |
|---|---|---|
| A1 break speed | Not run: its single-player half cannot fail in a way that tells anything; the dedicated-server half goes to tier C | Out of the run |
| A2 the mark survives moving | Real movement of one marked and one plain raw iron through a hopper, two Create chutes and an item vault into a chest (they must come out apart); one marked piece in and out of a depot, a Supplementaries sack and a Sophisticated backpack through their item handlers (rule 3; it was 8 of each) | Passes. Belt, funnel and chute passed in the author's play; compacting and Polymorph dropped (they craft: A3); a package, Mobile Packages, Better Belt and Terrastorage's sort and merge are known from the code to keep the mark (`reference/research/2026-12-01-spike-a2-code-reads.md`), so not tested |
| A3 plain result | One furnace smelting one marked raw iron (rule 3; it was a plain control beside four marked pieces); the crafting grid and Create's crushing by recipe lookup | Closed as a pass (with the author's own run of the real machines) |
| A4 two marks, one slot | The checklist's chest, hopper and fuelled furnace with one raw iron of each mark (rule 3; it was 8 and 8): the second waits, and both must end as one plain stack of 2 ingots, nothing lost | Closed as a pass |
| A5 stock keeper | Since B-119 it builds the stock network again (an item vault with 1 plain stack and 10 at `a_purity` 10 to 100, a packager, stock link and stock ticker with a blaze burner as its keeper, and a factory gauge set to plain raw iron), checks by script that the stock list holds 11 entries and the gauge counts the plain 64, and ends asking for the author's judgment of the keeper's screen and the gauge. Before B-119 it built nothing: both numbers were known from Create's code (rule 2) and the author had judged them ("Yes, those are tolerable for now", 2026-12-01) | First run: closed, known and judged, the script-built network of `eb3da9c` dropped unrun. B-119: the scripted checks hold headless, and the author judged it tolerable on 2026-12-05 |
| A6, B-119's rows | Three more rows beside the potion ones, with plain water at `a_purity` 30 and 80: a fluid tank, a basin, and a pipe and pump | Pass headless: the tank and the pipe refuse the second value, the basin keeps both |
| A6 two potions | Fluid tank and basin filled through their handlers with 100 mB of each potion; then swiftness pumped through a pipe into an empty tank (the control, checked every 5 ticks), and night vision toward it through the same pipe, failing the moment any arrives and passing after 2 s or the control's own time, whichever is longer | Expected from the code: the second refused, nothing lost |
| A7 held chunk | Two wheat patches far from spawn, a creative motor turning an andesite chunk loader at one, day held, crop speed 1000, steam released at Y 316 in the loader's chunk; it samples every second whether each chunk is loaded and whether a player is near, and ends once the loader's patch has grown and the steam is gone (at least 10 samples; a one-minute ceiling) | Closed as a pass (on the slower version; the shortened one first ran on 2026-12-05, headless, and was inconclusive: the spike plan, "Tier A's rerun against real qualia (B-119)") |

**The first run** (the author's world "New World", 2026-12-01): A4 passed; A2's hopper, chutes and vault, depot and sack rows, A3's furnace and both lookups, and A6's tank and basin all passed. Two script faults, both fixed since:
- A7 said "the chunk loader never became active" with the loader turning at 64 RPM: the script read the loader's `isLoaderActive` field, which only follows a train station the loader is attached to. It now reads the loader's list of chunks it holds (`getForcedChunks`).
- A2's backpack row "took nothing in": a backpack that has never been opened has no contents id, and Sophisticated gives such a backpack an empty handler. The script now gives it one, as opening it does.

**The second run** (12:37, a fresh void world): A4 and A7 passed (the wheat by the loader grew to a mean age of 6.0, the control stayed at 0; the steam was gone; the loader held its chunk in all 180 samples), and the backpack row passed. The author then set the two rules above.

**How far an automatic result reaches.** A4 and A7 are the checklist's own experiments with the script's hands, so their pass counts (the author's call). The handler rows in A2 and the tank and basin in A6 put things in through the block's own item or fluid handler instead of a hopper or a hand: a mod that loses the mark only on another path would not show there. The A3 lookups test whether a recipe accepts the marked input, not the machine.

## Adding, changing or removing a test

A test is one file in `minecraft/kubejs/server_scripts/test_world/tests/`. Add a file to add a test, edit it to change it (then `/reload` and `/testworld start <id>`), recycle it with `tools/recycle.ps1` to remove it. Its id's letters put it in a module (add a line to `modules.js` for a new one). The smallest test:

```js
var TEST_WORLD_TESTS = typeof TEST_WORLD_TESTS == 'undefined' ? {} : TEST_WORLD_TESTS

TEST_WORLD_TESTS['B9'] = {
  id: 'B9',
  title: 'What the check asks',
  from: 'where it comes from',
  run: function (t) {
    t.setblock(t.x + 2, t.y, t.z + 2, 'minecraft:furnace[facing=north]')
    t.after(40, function () { t.pass('what was seen') })
  }
}
```

The first line lets the files load in any order. Fields:

| Field | Meaning |
|---|---|
| `id`, `title`, `from` | Shown in the results; tests run and report in `id` order |
| `run(t)` | Required (rule 1): places the setup, loads its items, reads the result. A test without it is refused |
| `where` | `'overworld'` for a test that needs the real overworld (coordinates are then the test's own; the overworld is void, so it builds its own floor); otherwise it gets a 16 by 16 plot of its own in the void `faetouched:testlab` dimension, cleared before each run, with a stone floor under `t.y` |
| `expect` | Roughly how many seconds it takes, for chat's time estimates: a plain run's is the longest test's, a watched run's the sum of them all plus the pause before each, and a watched run's "Next:" line for a test kept at spawn uses its own |
| `timeout` | Ticks before it fails as timed out (default 5 minutes) |
| `requires` | Gates, e.g. `['spike-b']`: while a gate is closed the test is `skipped` (no gate is wired yet: see below) |
| `visit` | For an overworld test: the exact spot `/testworld goto` and a watched run put you on; the test builds a floor under it (the world is void). A lab test's spot is its plot's floor, at the south edge facing the rig |
| `watch` | `false` for a test that must have nobody near it while it runs (A7): a watched run keeps players at spawn during it |
| `cleanup(t)` | Puts back what the test changed outside its plot (game rules, force-loads). Runs once however the test ends: pass, fail, timeout, a throw, or cut off by a new run |

The context `t`: `t.x`, `t.y`, `t.z` (the plot's corner, `t.y` the first air block); `t.setblock(x, y, z, state)` and `t.cmd(command)` (run in the test's dimension, as the server); `t.state`, `t.blockId`, `t.be`; `t.stack(id, count, mark)`, `t.markOf(stack)`, `t.describe(stack)`, `t.sameStack(a, b)` (stacks with each other?); `t.putSlot` (setup: straight into a container slot), `t.contents`, `t.itemHandler`, `t.fluidHandler`, `t.fill`, `t.fluids`; `t.after(ticks, fn)`, `t.poll(ticks, fn)` (until `fn` returns true); `t.log(text)`, `t.row(name, status, note)`, `t.data(object)` (numbers for the results file's `data`); and to end, `t.pass`, `t.fail`, `t.inconclusive`, `t.judgment(question, data)` (only for what a person alone can judge, rule 1: the question goes to chat at the end, the data to the file) or `t.fromRows(note)` (the worst row decides; `skipped` rows don't count). A throw anywhere in a test ends that test as `error` and nothing else. A test with a `cleanup` should also register the same commands as a restore list in `TEST_WORLD_RESTORES`, under a `persistentData` flag it sets while it runs (see A7): that covers the one way a cleanup can't run, the world closed or scripts reloaded mid-run, and the runner applies it at the next load or as soon as it notices the cut-off run.

**A chunk that must be saved and loaded again** (C1, B-092): `getChunkNow(cx, cz)` going null does not mean the chunk was saved and let go. A dropped chunk waits in the chunk map's `pendingUnloads` until its unload task runs (only while the tick has time to spare), and asking for it before then hands back the same chunk, unsaved; the task saves it, then marks its block entities removed. So wait for an old block entity's `isRemoved()` (with a ceiling), then load the chunk again (C1 shows how). The dedicated server had run the task within 2 ticks; the author's single-player run had not, and C1's first version read the same object back (2026-12-01; read in NeoForge 21.1.265's `ChunkMap`).

**Entities a test makes off its plot** (H8, B-101): put them beside the world spawn (`level.getSharedSpawnPos()`), whose chunks stay loaded. An entity added in an unloaded chunk exists but an area search (`getEntitiesOfClass`, a selector with a position) does not see it; H8's first run placed entities at x 60 to 110 and found no calf. In H8's runs a UUID selector still found such an entity, but do not count on it: the game's UUID lookup reads the same tracked entities as an area search, and H10's entities, added to a chunk forceloaded that tick, were not found by UUID (below). To move one to another dimension, call `entity.changeDimension(...)` and use the entity it hands back: a `tp` into an unloaded chunk leaves it where no selector finds it. Two Rhino traps from the same runs: a `function` declared inside a `try` block is not defined outside the block (write `var f = function ...`), and `server.getLevel(Level.NETHER)` is ambiguous (KubeJS adds a `getLevel(ResourceLocation)`): pass `ResourceLocation.parse('minecraft:the_nether')`.

**Three traps from H10's first headless runs** (B-102): `/forceload query <x> <z>` on a chunk that is not forced **throws** ("not marked for force loading") rather than answering 0, so a test reading it through Brigadier wraps it in its own `try` (H10's first run ended in one setup error before any row). And a test must not post a NeoForge event to `NeoForge.EVENT_BUS` to imitate the game (a hand-made `TagsUpdatedEvent`, say): every mod's listener runs, and one of them threw before the mod under test was reached. Give the mod a debug command that runs its own step instead (Qualia's `/qualia effects reload`). A test that forceloads uses a fixed chunk, so its restore list can name it (A7, H10), and **waits until the chunk ticks entities** before adding any (`t.poll` on `level.isPositionEntityTicking(pos)`): a chunk forceloaded this tick loads over the next ones, and an entity added before then is not tracked until the chunk loads (no lookup by UUID, so `/attribute <uuid>` finds nothing; no area search; no tick), though NeoForge's `EntityJoinLevelEvent` has already fired at the add (`PersistentEntitySectionManager.addEntity`; H10's first fixed-chunk run: every entity row failed).

**A mob that must stay in Peaceful** (H11, B-102): the test world is Peaceful, and "not a `Monster`" does not settle it. Read the mob's class and its parents with `node tools/jar.js class`: look for `Difficulty.PEACEFUL` anywhere (Mowzie's Mobs' bluff, when that mod was in the pack, called `discard()` from its own `tick()` in Peaceful, past vanilla's despawn check) and for a `shouldDespawnInPeaceful` override answering true (the elokosa). `NoAI`, `PersistenceRequired` and `Invulnerable` stop neither. H11's deer, silk moth and sand snapper have none of these.

**A look file naming another mod's entity** is refused whole when that mod is missing (an unregistered entity type), so give each optional mod's mobs a look file of their own, apart from the vanilla mobs' (H11's vigour files, after its review).

**Two things that place nothing and say nothing** (B-146). A `setblock` run through `runCommandSilent` with a wrong block property is refused and the error is hidden: take property names from the mod's blockstate JSON, not from its Java field names (Create's deployer is `axis_along_first`), and check the block afterwards (N3's `set` does). An ore feature run with `/place feature` places nothing above the chunk's ocean floor height map, which a full chunk keeps from its first reading: build the rock for a second measure no higher than the first (N2).

**Run the stub tests after changing the runner or A7's verdicts:**

```
node prototypes/test-world/stub/stub.js
node prototypes/test-world/stub/mutants.js
node prototypes/test-world/stub/a7judge.js
```

`stub.js` checks the runner's flow with faked game objects (scheduling, timeouts, errors, rows, cleanups and restore lists, the report and link, a run cut off by `/reload` or by a new run, two script copies, nothing on load, plain and watched runs (one at a time in order, players taken to each, `watch: false` kept at spawn, a mid-run joiner moved), rule 1's refusals, a judgment with its data, the chat lines, nothing in a normal world). `a7judge.js` checks A7's verdicts against each reading in the checklist. `mutants.js` is its control: each mutant breaks one behaviour and must be caught. They fake the game, so they don't prove KubeJS API names: `node tools/kubejs-lint.js` does part of that, the game the rest.

## Later tiers

- **Tier B** (B-089): each automatic check becomes a test file with `requires: ['spike-b']`. When tier B is built, `twGateOpen` in `runner.js` learns to read its gate file; until then such tests say "skipped: gate off". Tier B's startup content (the Multiblocked2 test machine, test fluids) loads before any world exists, so it stays behind the gate file itself; the test world only drives it.
- **Tier C**: decided when it is briefed (NeoForge's own GameTest needs `-Dneoforge.enableGameTest=true` for the whole instance, confirmed in `GameTestHooks`; or the test mod's checks register here).
- A second world type with the pack's real terrain, carrying the same `faetouched:testlab` marker, is a small addition if a test needs real worldgen.

## How it works

- `minecraft/config/paxi/datapacks/faetouched_test_world/`: the world preset, added to the World Type list by the `minecraft:normal` tag, as Structure Dev's is. Its `dimensions` map adds `faetouched:testlab` inline. A world's dimensions are fixed in its `level.dat` when it is made, so only worlds made from this preset have that dimension, and that is the only test-world marker.
- `minecraft/kubejs/server_scripts/test_world/runner.js`: every handler returns at once unless the server has `faetouched:testlab`. KubeJS loads server scripts twice when a world is made and splits handlers between the copies, so only the tick handler runs tests; `/testworld start` and `/testworld watch start` leave a request in `server.persistentData`, which the tick handler picks up, and the last report is kept there too. The running copy writes a heartbeat each tick; if it stops (a `/reload` mid-run), the next copy closes the run and marks the unfinished tests `cut off`.
- `minecraft/kubejs/assets/faetouched/lang/en_us.json`: the World Type name.

## What the game has confirmed, and what not yet

**Confirmed by the first run (2026-12-01):** the preset is listed and makes a world with the `faetouched:testlab` dimension; the runner runs, writes the file and logs; `level.getCapability(...)` and the item stack calls work from a script; the creative motor turns at 64 from its `ScrollValue`; the item vault, chutes, depot, basin and fluid tank work when placed by script; the Supplementaries sack has a script-visible handler; the basin's handler with no side reaches both input tanks.

**Confirmed by the second run (12:37):** the void preset; the chunk loader, placed by script and turned at 64 RPM, holds its chunk; `/gas 16` from the server places steam; all of A7; the backpack handler once the backpack has a contents id; no chat message failed.

**Confirmed by the watched run (2026-12-01, 14:20, `/testworld watch start`, before rule 3):** the `/test` command name; the watched run taking the player to each test; A6's pipe row (the first potion reached the empty tank in about 50 ticks, the second was refused, nothing lost); A7 again (the loader's patch at a mean age of 6.8, the control at 0); and, by the author, the **[Open the results]** click in single player. Tier A is finished in the spike plan.

**Not yet confirmed:**

1. A5's two numbers are read in code, not run, and the stock list screen's drawing code is unread (the author has judged them tolerable).
2. The rule 3 timings (crop speed 1000 applies to the whole world for up to a minute, so expect faster change near spawn and perhaps a short lag while A7 runs): the shortened waits (5 ticks for a depot, a basin and tanks to set themselves up; the plots' chunks checked instead of a fixed 2 s), A7 at crop speed 1000 with its steam at Y 316, and A6's 2 s for the second potion. A setup wait that is too short ends as `error` (a block that takes nothing in), and A7's checks end as `inconclusive`. A6's window is the one that could pass falsely if the second potion were simply slower than the first: it is never shorter than the time the first potion took over the same pipe.
3. The gas system is moving out of KubeJS into its own mod (the author's call, 2026-11-30); A7's steam row reads the block `faetouched:steam_cloud` and runs `/gas`, and needs updating if either changes.

## For the knowledge base (the delegating session's)

- A playbook or a section of `knowledge/guides/testing/headless-server.md`: how to make a test world, read the results and add a test (this README's first sections).
- `knowledge/archive/proposals/systems-suite-spike.md`: which tier A checks the world runs and how far (the table above), and that A4 and A7 pass automatically by the author's call.
- `knowledge/guides/structure-dev/index.md` already shows the preset pattern; the test world is a second user of it.
