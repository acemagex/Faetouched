# Measuring how smoothly the pack runs

Scripts that start a scratch copy of the game with a small measuring mod, put it through named scenes, and turn what it recorded into tables. They read the author's game and never write into it. The results of 2026-12-23 are in [the report](../../reference/research/2026-12-23-performance-profile.md).

## Files

| File | What it does |
|---|---|
| `probe/` | Three small mods. `perfrecord` is the recorder: every frame and tick as a row of times, the stack of the render or server thread while it is late, heap, collections and processor use once a second. `perfdrive` follows the lines of `probe.txt` and is only for scripted runs. `perfliquid` writes to the log why a liquid waited for land, and the share of liquid ticks beyond simulation distance; only a run that names it with `--add` carries it. |
| `build-probe.js` | Compiles the three, against the game classes Gradle leaves in the main checkout and Prism's libraries. |
| `run.js` | Copies the game, starts the clients one after another, keeps the results. Its options are at the top of the file. |
| `scenes/*.txt` | What a run does. `prepare.txt` makes the test world once; the others start from a fresh copy of it. |
| `scenes/make-switch.js` | Writes the four `switch-*.txt` scenes, balanced. |
| `scenes/make-spark.js` | Writes `spark.txt`, `spark-mid.txt` and `spark-full.txt`: spark's background profiler on and off, on a quiet computer, beside 8 and 12 busy threads, and beside a full load. |
| `scenes/make-priorities.js` | Writes `priorities.txt` and `priorities-back.txt`: five states of the game's thread priorities, there and in the opposite order. |
| `scenes/make-cross.js` | Writes `cross.txt`: spark's profiler and Flywheel's low helpers, both, one or neither. |
| `scenes/make-commands.js` | Writes the Create base, the creatures and the gas hall as command files. |
| `analyze.js` | Tables of frames and ticks, hitches a minute with their causes, sampled stacks, times by name, the longest frames. |
| `conditions.js` | How the computer stood during each part of a run, whether that part counts, whether two runs may be compared, and whether a run may start now. |
| `starved.js` | Whether the late thread was running, blocked, or ready without a processor. |
| `threads.js` | Which kinds of thread took the processor, phase by phase. |
| `alternate.js` | Two states that take turns within one run (scenes with `repeat`), with the range of the difference. |
| `late.js` | Every late frame of a run on one line: its block, its length, and what the drawing thread did meanwhile. With `--ticks` the world's long ticks instead. |
| `pieces.js` | Every piece of a run by itself, with the share of its time inside late frames. For broken rounds, and for a game that stands still. |
| `pace.js` | How evenly the pictures come, round by round: the small steady stutter that late frames don't show. |
| `g1-stops.js` | What G1's stops consist of: how much new memory there was, how much was copied, and how long that took, by part of the flight. |
| `collectors.js` | Two ways of clearing Java's memory beside each other, over several runs each: late pictures, what a screen of 60, 120 and 144 Hz missed, stops, memory taken and left, by part of the flight. |
| `asked.js` | Which code made the world wait for land that wasn't finished, over any number of runs. |
| `snag.js` | Whether the hitch recorder Snag (`suite/snag`) found the hitches planted by `scenes/snag.txt`, named them right, and missed or invented none beside `perfrecord`. It also lays the stops of the whole game that Snag counted beside Java's own log. |
| `stutter.js` | Whether Snag's list of late pictures holds the ones `perfrecord` measured by the same rule, whether short planted hitches got their right cause, how much stays unknown, and what recording costs. Reads `scenes/snag-stutter.txt`. |
| `starts.js` | What a start's own log says: the pack's jars, every line of Faetouched Fixes that says skipped, failed or warn, who wrote Create's entries and which items are missing, whether a world opened and closed, crash reports. |
| `where.js` | The innermost lines of the late thread's stacks, by its state: at which line it is blocked. |
| `find.js` | Where a class, a method or a mod stands in the stacks of late frames and ticks, over all runs at once. |
| `stops.js` | Every kind of stop of the whole game by phase: how many a second, how long, their share of the time. From Java's own log. |
| `stopped.js` | How much of the late frames and ticks lies inside such stops. The recorder's stacks can't show that: it stands still too. |
| `safepoints.js` | Reads the stops from a run's log and lays them on the recorder's clock, for `stopped.js` and `snag.js`. |
| `costs.js` | The tables of Snag's `/snag costs` from several runs side by side, by place. |
| `programs.js` | Which other programs took processors in one phase of a run. |
| `others.js` | Names any other program that holds more than 2 GB or draws with more than 20% of the graphics card. No run starts beside one, and a run ends when one opens. |
| `neighbour.js` | `--beside <folder>` of both client runners: one other client may run, the one with that work folder ([two clients at once](../two-clients/README.md)). `node neighbour.js` tries its rule. |
| `beside.js` | How busy the computer is while somebody plays: a light count from outside, with nothing added to the game. |
| `pollers.js` | Makes the load of sessions waiting in the queue on purpose, for a pair with and without it. |
| `load.js` | Keeps a chosen number of threads busy beside a run, while the scene says so. |
| `ballast.js` | Holds memory, to see what the game does when Windows has little left. |
| `JfrReport.java` | Shares of a flight recording by mod: processor, memory, world generation. |
| `HeapHolders.java` | Who keeps an object in memory: every holder by name, from a heap dump. It cuts the first one it finds and looks again, so the list doesn't end with the nearest. It takes more memory than a game (8 GB and more): run it only inside a turn of the whole computer, the one that made the dump or its own. |
| `startup.js` | The start of the game and of a world, from a log. |
| `owner.js` | Whose code a line of a stack is. |

## Steps

Everything is run from the repository's root. `<work>` is a folder outside the game with about 5 GB free, given with `--work` or in `FAETOUCHED_PERF`.

```bash
node prototypes/performance/run.js copy                      # the game as it is now, into <work>
node prototypes/performance/build-probe.js
node prototypes/performance/scenes/make-commands.js
node prototypes/performance/run.js prepare prototypes/performance/scenes/prepare.txt --minutes 24 --quiet 0 --keep perf_base=base
grep PLACE <work>/runs/prepare/latest.log                    # where the forest is, for --set FOREST="x y z"
```

Timed runs go in a turn of the whole computer, three of each, only one thing different between two sets. They are `--visible`, with nobody at the PC, since [a hidden client draws up to twice as many frames](../../knowledge/guides/testing/hidden-clients.md#what-the-proof-showed); `conditions.js --pair` refuses to compare the two kinds:

```bash
node tools/headless-test.js whole --what "..." --minutes 28 --wait 240 -- node prototypes/performance/run.js \
  --visible fly-a1 prototypes/performance/scenes/flight.txt --world base + fly-b1 prototypes/performance/scenes/flight.txt --world base --drop spark-
node prototypes/performance/analyze.js --hitches "fly-a*"
node prototypes/performance/analyze.js --causes "fly-a*" --phase flynew --thread server
```

On a busy computer two separate runs differ by more than most causes do. What can be switched while the game runs is compared within one run instead: a scene with `repeat` puts the two states in the order A B B A, over and over, so both see the same load. The game still gets faster for minutes after its start: in one scene the frames of the very same state fell from 7.6 to 6.8 ms, and one creature drawn seemed dearer than seven. So the first round is thrown away, measured under a name of its own (`warm`). Where two rounds disagree, look at the parts of a frame that the change can't touch, such as the sky, and at `machine.csv` and `programs.csv` for those seconds: once another program had taken the whole processor for ten of them.

| Scene | What takes turns |
|---|---|
| `ranks.txt`, `ranks-fly.txt` | the priority of Flywheel's helper threads; the first also the server thread's |
| `steps.txt` | Flywheel's helper threads at four priorities (3, 5, 7, 10) |
| `levels.txt` | how much load it takes: 0, 2, 4 and 8 busy threads (`load.js`) |
| `load.txt` | the four priorities again, beside eight busy threads |
| `switch-fly.txt`, `switch-base.txt`, `switch-portal.txt`, `switch-shaders.txt` | `/flywheel_helpers` in every state: new land, the Create base, a portal in view, shaders |
| `ranks2.txt` | the priority of KubeJS's web server, then of C2ME's workers |
| `flywheel.txt` | Flywheel's backend on and off |
| `crowd.txt` | the load of sessions waiting in the queue, made by `pollers.js` |
| `cost.txt` | the recorder itself, all of it and almost none |
| `spark.txt` (written by `make-spark.js`) | spark's background profiler, which is on in this pack, and none |
| `snag.txt` | Snag on and off, after its planted hitches |
| `snag-stutter.txt` | short planted hitches and the small steady stutter at the author's settings, Snag on and off in turns over known land, then new land |
| `snag-first.txt` | a first full start with the exact jar somebody is about to get, and what it costs: Snag on and off in turns, with no second recorder |
| `menu.txt` | a start as far as the title screen, about a minute, for comparing what loading does with and without one mod; read with `starts.js` |
| `snag-busy.txt` | a full computer planted six times, with spark's profiler off, for Snag to name |
| `limits.txt` (written by `make-limits.js`) | the game's frame limit and vsync: both, each alone, neither |
| `allocations.txt` | nothing: Java's flight recorder counts who asks for memory over new land, known land and standing still. Then `JfrReport.java <file> alloc` |
| `collectors.txt` | nothing within the run: one path for runs with different collectors, the last part beside a full computer |
| `newland-liquid.txt` | nothing: one glide over new land on the seed given with `--set SEED=`, for `perfliquid` |
| `instinct-show.txt` | nothing timed: a picture of each layer of Instinct's debug view with shaders, and what looking on takes of the server |
| `sea-silk.txt` | nothing timed: a methane pocket under a built sea, its clam and strand, and the pocket cut open, with and without the shader pack |
| `instinct-show-water.txt` | nothing timed: the way of a creature that swims, over and under water, from above and through the glass wall of its pool |
| `torch.txt` (written by `make-torch.js`) | an empty hand and a torch while walking, plain and with the shader pack: what a moving light costs |
| `sheerie-lantern.txt` | nothing timed: a Sheerie's jar in the hand beside a torch, by night, and what must stay dark |
| `unseen-prepare.txt`, `unseen.txt` | the same views and pictures on the hidden desktop and, with `--visible`, on the one in use; the first makes the world `unseen` once |
| `unseen-front.txt` | nothing timed: the game in front on its hidden desktop, holding its mouse, until `tools/hidden-desktop.js close` ends it from outside |
| `closed-worlds.txt` | nothing timed: opens and closes one world five times and counts the servers and worlds still in memory (`KEPT` in the log); its last step can write a heap dump for `HeapHolders.java` |
| `far-prepare.txt` | makes the world `far` once: a lit portal on a platform in the air, a forest, and the start of the flight |
| `far-look.txt` | nothing timed: pictures of far land with and without shaders, the seam to the near land, a portal and the way back |
| `far-trees.txt` | nothing timed: trees of four mods from one spot each, made far, near, and seen far |
| `far-fly.txt` | a far-land mod in and out, in separate runs: a real glide over new land at 33 and 45 blocks a second, back over it, standing; `AHEAD` and `FAR` in its log say how far land reaches ahead |
| (written by `prototypes/wicket-island-castle/plain.js`) | nothing timed: Wicket's second castle as an ordinary world (`void`), a picture of each room (`ready`, `fov`), other nights over it (`sky`) |
| `far-fill.txt`, `far-settings.txt` | far land made while the player stands; then five settings of Distant Horizons in turn over it. Written by `make-far.js` |

```bash
node prototypes/performance/run.js alt-ranks1 prototypes/performance/scenes/ranks.txt --world base --minutes 14
node prototypes/performance/alternate.js alt-ranks1 --a fly-low --b fly-high
```

## What the numbers mean

- **1% low** is the mean speed of the slowest hundredth of the frames, **0.1% low** of the slowest thousandth.
- **CPU ms** is a frame without the wait for the screen (`swap`) and for the frame limit (`limiter`). When the graphics card is the slower half, its work shows up in `swap`, so read it beside **GPU ms**.
- **GPU ms** comes from the card's own clock, read back seven frames later. Its parts are the sky and solid terrain, then creatures and block entities, then see-through blocks, particles and weather.
- The parts of a frame that belong to mods drawing inside another part (Flywheel in "entities", for example) count for the part they run in.
- **Chunk wait** is the time the server thread stood still for a chunk another thread was making; `--sums` says who asked.
- **Alloc MB/s** is how fast the heap grows between two collections.
- A part of a run counts only within the limits of `conditions.js` (other programs, free memory, pages read back from disk), and two runs are compared only when it calls them alike.

## Recording ordinary play

`perfrecord.jar` alone in the `mods` folder records from the start of the game to its end, in a new folder under `local/perf/` in the game's folder. It stops by itself after three hours or 300 MB, opens no connection, and writes no name of a player, server or world and no position. Any of the analysis scripts takes that folder in place of a run's name. Take the jar out again afterwards.

The jar sees only the game. `node prototypes/performance/run.js watch <label> <hours>`, started beforehand, logs free memory and the other programs beside it and then copies the recording to `<work>/runs/<label>`.

Without the jar, `node prototypes/performance/beside.js <label> <hours>` waits for the game and writes one line every ten seconds until it closes: processors in use, the game's share, the largest others, free memory. It takes under 1% of one processor. `--read <label>` sums it up.

## Limits

- Threads that share the processors decide much of what is measured here, so a run beside a build or a server is worth nothing.
- Java's own figure for the whole machine's load (`all CPU %`) follows Windows' (`machine.csv`) within 4 points up to 90%, and says 100% from there on (7,786 seconds compared).
- The clients are silent (`--sound on` leaves the volume alone). The game skips its sounds then, which is a little less work, so `conditions.js` calls a silent run and one with sound not alike. The runs of 2026-12-23 up to 20:36 had sound.
- The client runs on [a desktop that nobody sees](../../knowledge/guides/testing/hidden-clients.md); `--visible` keeps it on the one in use. Its window is hidden there too, and whether that changes the numbers is tested by `scenes/window.txt`, which does show one.
- A recording (JFR) and `sampler on` cost time of their own: take shares from those runs, never frame times.
- A heap dump takes several GB and holds the player's name and chat. It stays on the computer, outside git, and goes to the Recycle Bin once read.
- JFR looks at no more than five Java threads at a time, so it undercounts when many work at once: compare only threads of the same kind.

## Comparing the Pack Before and After an Update

1. Before the update, keep `client/mods`, `pristine`, `mods.txt`, `neoforge-version.json` and `worlds/base` of the work folder somewhere else. `run.js copy` overwrites all but the world.
2. After it, make a second work folder with `run.js copy` and give it the same `worlds/base`.
3. Fly both in one turn, in the order old, new, new, old.

NeoForge's version comes from the instance's `mmc-pack.json` (`commandLine` in `run.js`). After an update start the instance once in Prism, which downloads it. The heap and Java's arguments come from the instance as it is on the day.
