# Measuring how smoothly the pack runs

Scripts that start a scratch copy of the game with a small measuring mod, put it through named scenes, and turn what it recorded into tables. They read the author's game and never write into it. The results of 2026-12-23 are in [the report](../../reference/research/2026-12-23-performance-profile.md).

## Files

| File | What it does |
|---|---|
| `probe/` | The measuring mod (`perfprobe`): every frame and tick as a row of times, the stack of the render or server thread while it is late, heap, collections and processor use once a second. Follows the lines of `probe.txt`; without that file it only records. |
| `build-probe.js` | Compiles it, against the game classes Gradle leaves in the main checkout and Prism's libraries. |
| `run.js` | Copies the game, starts the clients one after another, keeps the results. Its options are at the top of the file. |
| `scenes/*.txt` | What a run does. `prepare.txt` makes the test world once; the others start from a fresh copy of it. |
| `scenes/make-commands.js` | Writes the Create base, the creatures and the gas hall as command files. |
| `analyze.js` | Tables of frames and ticks, sampled causes, times by name, the longest frames. |
| `JfrReport.java` | Shares of a flight recording by mod: processor, memory, world generation. |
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

Timed runs go in a turn of the whole computer, three of each, only one thing different between two sets:

```bash
node tools/headless-test.js whole --what "..." --minutes 28 --wait 240 -- node prototypes/performance/run.js \
  fly-a1 prototypes/performance/scenes/flight.txt --world base + fly-b1 prototypes/performance/scenes/flight.txt --world base --drop spark-
node prototypes/performance/analyze.js --md "fly-a*"
node prototypes/performance/analyze.js --causes "fly-a*" --phase flynew --thread server
```

## What the numbers mean

- **1% low** is the mean speed of the slowest hundredth of the frames, **0.1% low** of the slowest thousandth.
- **CPU ms** is a frame without the wait for the screen (`swap`) and for the frame limit (`limiter`). When the graphics card is the slower half, its work shows up in `swap`, so read it beside **GPU ms**.
- **GPU ms** comes from the card's own clock, read back seven frames later. Its parts are the sky and solid terrain, then creatures and block entities, then see-through blocks, particles and weather.
- The parts of a frame that belong to mods drawing inside another part (Flywheel in "entities", for example) count for the part they run in.
- **Chunk wait** is the time the server thread stood still for a chunk another thread was making; `--sums` says who asked.
- **Alloc MB/s** is how fast the heap grows between two collections.
- A run is only worth using when the processor was quiet before it and nothing else ran during it: `run.json` and `programs.csv` of the run say so.

## Limits

- The window is hidden, so nothing is shown on the screen. Whether that changes the numbers is tested by `scenes/window.txt`, which does show one.
- A recording (JFR) and `sampler on` cost time of their own: take shares from those runs, never frame times.
- JFR looks at no more than five Java threads at a time, so it undercounts when many work at once: compare only threads of the same kind.
