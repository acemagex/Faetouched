# Gas engine traces (EFF-T)

What the pack's first gas engine (the two KubeJS scripts in `../engine/`) does, tick by tick, under fixed seeds. The planned Java engine
([Effluvia](../../../knowledge/gameplay/suite-roadmap/effluvia.md)) is judged against these: same start, same seed, same cells
after every tick.

```
node prototypes/gases/traces/record.js --check    # replays the scripts and compares with data/ (about 6 s)
node prototypes/gases/traces/record.js --write    # records again
node prototypes/gases/traces/control.js           # breaks the engine 88 ways and expects each to be noticed (about 70 s)
```

- `harness.js` loads the scripts in the stub world of `../tests/sim-test5.js` (its text up to the first test).
- `scenarios.js` holds the scenarios; `data/` the recordings, one file per subject and one per rule (`rule-01-...` to `rule-40-...`).
- `data/tables.json` is the script's own gas, reaction and bleach tables. `data/index.json` has the scripts' hashes and, per rule,
  how many traces it fires in.

**The scripts are those in `../engine/`,** which the game no longer loads. They stay as they are. `data/pack/` is the pack's data files as they
were when Effluvia took over; its tests read them with these traces.

## Format

A file is a list of traces. Coordinates are `x y z`; `#1 ` in front of a line means the second level of the trace.

| Field | Meaning |
|---|---|
| `seed` | start of the random numbers (below), set just before the first action |
| `reactions` | `false`: the reaction table is empty (all movement traces), so the engine core can be tested first |
| `levels` | `size` (x, y, z), `dimension`, `ultraWarm`, `day`, `thunder`, `raining`, `temperature` (0.8 if missing), `precipitation` (`rain` if missing), `blocks` (`x1 y1 z1 x2 y2 z2 state`, later lines win), `gas` (`x y z gas:layers`), `crops` (AgriCraft crops: `x y z stage`) |
| `palette` | for each block in the trace: its asked `tags`, `fluid` (`ownBlock`: the state is the fluid's own source block), `dimsLight` (0 to 15), `blocksMotion`, `bonemealable` |
| `actions` | `tick level action x y z ...`, done in order before that tick |
| `ticks` | the limit; a trace stops earlier once the last action is done and the queue is empty |
| `rules` | firings per rule |
| `record` | one entry per tick with something in it: `n` the tick, `updates` cells updated, `draws` random numbers used, `fired` rules in order at their reacting cell, `set` the cells that differ from the tick before (sorted by level, y, z, x), `events` vibrations, `explosions` (`x y z strength fire mode`), `particles` (`x y z type count`), `crops` stages |
| `end` | `ticks` run, cells still `queued`, all `draws`, `gas` layers by gas, all gas `cells`, changed `blocks`, what an `add` `refused`, millibuckets left in `pipes` |

Actions: `add gas layers` (`gasAdd`), `wake` (queue the cell now), `break` (wake, then remove), `place state` (set, then wake),
`set state` (no event), `random` (the random-tick inbox), `take n` (as the collector takes layers), `hold time` (held until that
game time), `pipe gas mB` (a pipe end), `explode strength fire mode`.

## Replaying one

1. Game time is 100 before the first tick. For tick `n`: do its actions (time is still `99 + n`), add 1 to the time, run the
   engine's tick. The engine's own tick counter starts at 0 and is raised first, so with two levels the second goes first on tick 1.
2. Random numbers are mulberry32 on 32-bit integers, divided by 2^32. For a Java `int s`, each draw is:
   `s += 0x6D2B79F5; int t = (s ^ s >>> 15) * (1 | s); t = t + (t ^ t >>> 7) * (61 | t) ^ t; return ((t ^ t >>> 14) & 0xFFFFFFFFL) / 4294967296.0;`
   Precedence is Java's: shifts, then `+`, then `^`. Seed 100 gives the integers 877718945, 1352146842, 2284573589.
3. The engine draws in five places: a rule's chance (none when it is 1), a shuffle (from the last item down, swap with
   `floor(random * (i + 1))`, so n items take n - 1 numbers), the drift roll, the choice between equally near ways out (one number
   even for a single way), and the collector's and fans' own rolls, which no trace uses.
4. The world outside `size` is blocked in x and z and out of the build height in y. A write of the state already there fails.
5. Light and weather: sky light at a cell is 15 less `dimsLight` of its own block and of every block above; `canSeeSky` is 15. The
   heightmap is the first Y above the highest block with `blocksMotion`. Rain falls on a cell when it is raining, it sees the sky,
   the heightmap is not above it and the biome rains. It is day when `day` is set and it is not thundering or ultrawarm. Raw light
   for crops is always 15.
6. An explosion lists the cells within `strength` of the centre cell (`dx² + dy² + dz² <= strength²`), x then y then z rising, leaving
   out air and `minecraft:stone`. The engine sees that list first (it takes out and primes explosive gas), then every cell still
   on it becomes air unless the mode is `none`.
7. A random tick on wheat adds one `age` up to 7; on an AgriCraft crop one stage up to 3, which is when each stops growing.

## Behaviour worth knowing before porting

- **No rule walks a hash map.** Hash order can only matter for several pipe ends (or several gases at one) in the same tick, for
  fans, and for finding players. The traces use one pipe end each, so exact comparison is safe.
- **A queued cell keeps its place.** A full settling cell is queued for the end of its 20 ticks, so breaking the floor under it does
  nothing until then: it settles where it is (`settle/drained`, `settle/refilled`).
- A gas pair's rule is rolled from both sides, once in each cell's update.
- A failed roll goes on to the next rule (`rule-order/argent-*`).

## What the traces do not reach

All 40 rules fire. For each partner in the table there is a trace, except that one block stands for each tag (three for ice and water).

**Rules whose result is only partly real here**, because the world is faked:

| Rules | Not covered |
|---|---|
| R2, R16, R36 | vanilla's blast shape, resistance, damage and fire; which cells a real blast primes |
| R35, R36 | the real light engine, heightmap, day cycle and weather |
| R34 | real biomes (a plain number stands in) |
| R8, R26, R28, R32, R39 | water and lava flowing before or after the change, neighbour updates, things popping off |
| R29, R30 | fire spreading or relighting by itself |
| R31 | the real random tick of any crop, light under 9, AgriCraft's own growth |
| R24 | which blocks the pack's tags really hold (twelve blocks stand in) |
| all | sculk sensors hearing the vibration (the event is recorded, not its effect), particles on screen |

**Engine paths no trace runs** (measured with V8 block coverage over the engine part of the server script):

- Every "a write failed, put it back" guard, and the warnings for a broken table: the stub never fails a write, and the shipped
  table is sound.
- Options no shipped rule uses: a fluid placed in the reacting cell, a rule with both a condition and a partner, a `vibration`
  override, particles on a block result, `at: 'partner'` without `whenFull: 'flip'`.
- Chunks that stop ticking while gas is queued, and the restart that empties the queue.

**Not recorded at all:** fans and nozzles, the vent, the collector and its rime intake (`snowy`), filters, sensors, the mask, the
lamp, tank screens, effects and damage on entities, the debug rig. `../tests/sim-test5.js` checks those; none is part of EFF-1 to
EFF-4. Rendering, Create, saving and real block updates need the game.
