# Spec: gas moved by fans and nozzles, and the gas filter (B-034, the author's answers, 2026-11-20)

The author asked for fans and pumps on 2026-11-18 and again on 2026-11-20. This spec answers the five open questions
(asked 2026-11-20) and replaces "pumps" with Create's nozzle as the world intake. **Built 2026-11-20** (not run in game);
the builder's notes are at the end.

## The author's answers

| Question | Answer |
|---|---|
| Buoyancy | **A fan's current beats buoyancy inside the current**: any running fan moves gas along its current in any direction, so steam can be blown down a shaft and CO2 lifted out of a pit. Gas only rises or sinks on its own again once it leaves the current. |
| Pace | **Scales with RPM**: one block every 12 ticks at the slowest, down to one block every 2 ticks at 256 RPM (1.7 to 10 blocks a second; steam rises 3.3 a second). |
| Past the end | **Stops, normal rules**: at the end of the current (its reach, or the first solid block) gas goes back to rising, sinking, spreading and pressure as usual. No coast. |
| The intake | **Not pumps or hose pulleys.** The author first chose hose pulleys, then dropped them on learning that the pulley's tank is private and its handler refuses fluids with no world block (below). Hose pulleys don't touch gas. |
| Nozzles | **Yes, Create's own nozzle, and it is the intake**: "Nozzles are optimal and thematic." A nozzle on a pulling fan draws gas in, and the gas comes out of the fan's open sides. If one or more of those sides holds a gas collector, the gas goes to the collectors first, split among the ones that can take it. |
| Added | **Gas filters**: right-click a gas in the world with a gas filter to use up one layer and imprint the filter with that gas. Assign it to a gas collector so the collector takes only that gas. |

Why not pumps or hose pulleys (read in Create 6.0.10, 2026-11-20): a mechanical pump only moves fluid between pipes
and handlers. An open pipe end can pick up a fluid **source block**, but gas cells are KubeJS blocks with no fluid
state. `HosePulleyBlockEntity` keeps its 1500 mB `internalTank` private with no getter. Its capability is a
`HosePulleyFluidHandler`, whose `fill` returns 0 for a fluid with no block state (`FluidHelper.hasBlockState`). Its
`drain` refills from the world through `FluidDrainingBehaviour.getDrainableFluid`, which reads fluid states. So a script
can't put gas into it.

## What Create gives a script (read in the jar, 2026-11-20)

- `EncasedFanBlockEntity` (in `com.simibubi.create.content.kinetics.fan`) implements `IAirCurrentSource` and has a
  public field `airCurrent`, an `AirCurrent`. Public fields: `direction` (a `Direction`), `pushing` (boolean),
  `maxDistance` (float) and `bounds` (AABB). `rebuild()` sets `direction = getAirflowOriginSide()`, `pushing` when the
  flow direction equals that side, and `maxDistance = getFlowLimit(level, pos, getMaxDistance(), direction)`. The fan
  rebuilds it on its own tick, every `fanBlockCheckRate` ticks (30 in this pack's `create-server.toml`) and when the
  block in front changes.
- `IAirCurrentSource.getMaxDistance()` (a default method) is `lerp(min(|speed| / fanRotationArgmax, 1), 3,
  fanPushDistance or fanPullDistance)`. The pack config has `fanRotationArgmax = 256` and both distances 20, so the
  reach is **3 blocks at the slowest and 20 at 256 RPM or more**. `getSpeed()` is the signed RPM.
- `getFlowLimit` walks out from the fan and stops at the first block that isn't air, isn't in
  `#create:fan_transparent` and has a non-empty collision shape (partial shapes cut it short by their depth). **Gas
  clouds have no collision**, so the current runs through them. The current is **one block wide**: cells `fan + direction
  x i` for i = 1 to floor(maxDistance).
- `create:nozzle` (`NozzleBlockEntity`) sits on the fan's front face. Its private `range` comes from the fan's
  `getMaxDistance()` (`calcRange`), and it pushes or pulls entities in a sphere. Its block has collision, so a fan with a
  nozzle has no straight current of its own (getFlowLimit stops at the nozzle).
- IDs confirmed in `reference/dumps/`: `create:encased_fan`, `create:nozzle`, `create:creative_motor`, `create:shaft`,
  `minecraft:paper`, `minecraft:charcoal`; the block tag `create:fan_transparent`.

## Behaviour

### Fans (a straight current)
- **Which cells**: a running fan (speed not 0) with no nozzle owns the cells of its current, i = 1 to L where L =
  floor(`airCurrent.maxDistance`). The gas moves along `direction` when `pushing`, and toward the fan when pulling.
- **The step**: once every `pace` ticks the fan moves the gas in its current one cell downstream. `pace = round(12 - 10
  x min(|rpm| / 256, 1))` (12 ticks at 0+, 10 at 64, 7 at 128, 2 at 256). Cells are taken **downstream first**, so a
  column moves as one and no layer moves twice in a step. Each gas cell moves as many layers as fit into the next cell
  if that cell holds air or the same gas (the target is written first, as in the engine). Another gas downstream that
  couldn't move blocks it: **no density swaps inside a current**. No drift.
- **Held cells**: a gas cell inside a current (its downstream end excluded: cell L when pushing, cell 1 when pulling; see
  below) is **held**. Its own update does step 0 (primed),
  step 1 (ceiling, failsafe), settling and step 2 (reactions) as before, then stops without moving and isn't queued
  again. Buoyancy, drift, spread, flow and pressure don't move held gas. That is how a fan beats buoyancy.
- **The end**: the downstream end of the current is **not held**: cell L for a pushing current, cell 1 (against the
  fan) for a pulling one. Gas moved into it follows the normal rules from there: it rises, sinks, spreads or meets the
  wall. When a pushing current ends at its reach (no solid at L + 1), the step also moves the end cell's gas out to
  L + 1, as the normal rules would. A pulling current never moves gas out of cell 1 (the fan is solid). So a fan blowing steam down a shaft makes a plume that stalls at the current's end and spills sideways, and
  some gas rises back into the held cells, where the fan pushes it down again. That is expected, and the author's
  choice.
- **Wakes**: a gas cell that a step moves gas into, or that leaves the current, is queued normally. The cell a move
  empties wakes its six neighbours (not rule E: a current moves gas every few ticks, and rule E's wide wake would flood
  the queue). When a fan stops (speed 0), is removed, or its current changes shape (direction, `pushing` or L), every
  gas cell of its old current is queued once (as built: no rule E around each; see the builder's notes), so normal rules resume. Random ticks remain the
  backstop.
- **Overlaps**: a cell in two currents belongs to the fan registered first. A nozzle's region (below) and a straight
  current never overlap in practice; if they do, the first registered wins.

### Nozzles (the intake, and the disperser)
- **Which fans**: a fan whose front cell (`fan.pos.relative(airCurrent.direction)`, the block it faces) is
  `create:nozzle`. The nozzle steps at the fan's `pace` and range R = floor(`fan.getMaxDistance()`).
- **The region**: each step runs a breadth-first search from the nozzle's free faces (the five faces other than the
  fan's) through cells holding air or any gas, to path distance R, visiting at most `GAS_NOZZLE_VISITS` (256) cells.
  Permeable blocks count as solid here (as in the diagonal move). In open air the cap reaches about 5 to 6 blocks; in a
  duct it reaches R. Gas cells the search visits are held for this step (as above).
- **Pulling (the intake)**: gas cells move **nearest first**, each one step toward the nozzle, into its search parent
  cell if that holds air or the same gas with room (as many layers as fit, the target written first; no swaps). Gas in a
  cell touching the nozzle is **drawn in**, at most `GAS_NOZZLE_INTAKE` (2) layers a step in all, nearest and fullest
  first. Drawn gas goes out through the fan:
  1. **Collectors first**: the fan's faces other than the nozzle face that hold a `faetouched:gas_collector` able to take
     the gas (its filter allows it, its tank is empty or holds that gas, and has room for a layer). The layers are split
     among them one at a time, round robin from a rotating start, straight into their tanks.
  2. **Else the open sides**: those faces that hold air or the same gas with room, layer by layer round robin, written
     like `gasAdd` writes its target (one layer per face per pass, queued and woken).
  3. **Else nothing**: the nozzle draws only what it can place, so mass is kept, and a fan with no outlet is
     backpressure.
  The back face, where a shaft usually enters, counts only when it is open or a collector. A shaft there is solid.
- **Pushing (the disperser)**: gas cells move **farthest first**, each one step away from the nozzle: to a neighbour
  whose search distance is one more (or that lies past the search's reach), preferring the one straight out along the
  dominant axis of (cell - nozzle), ties random. Gas pushed past the region is released to the normal rules. A pushing
  nozzle doesn't take gas from the fan's sides (an open question for the author).
- **Release**: when the nozzle stops, is removed or changes direction, every gas cell held at its last step is queued
  once (rule E), as for a fan.

### Gas filters and the filtered collector
- **Items**: `faetouched:gas_filter` (a blank filter, stack 16) and `faetouched:gas_filter_imprinted` (stack 1, with the
  gas key in custom data, `faetouched_gas: '<key>'`, and a lore line naming the gas). Two items rather than one item
  with two looks, so recipes and EMI tell them apart. Placeholder textures by the script (see Art).
- **Imprinting**: right-clicking with a blank filter marches a ray from the player's eye along the look vector, cell by
  cell (a 3D DDA), up to the player's block interaction range. The ray passes air, gas and permeable blocks and stops at
  any other block. Cloud blocks have an empty outline, so vanilla's hit result looks through them. At the **first gas
  cell** it takes one layer (the cell written, then rule E around it, as the collector does), takes one blank filter from
  the stack, and gives one imprinted filter for that gas (into the inventory, else dropped at the player). With no gas
  on the ray, nothing happens. Handle both `ItemEvents.rightClicked` (use in the air) and `BlockEvents.rightClicked`
  (looking through a cloud at a block), once per tick per player. Which of them fires through a cloud is a builder check.
- **Clearing**: an imprinted filter crafted alone gives a blank filter (shapeless, `faetouched:gases/gas_filter_clear`).
- **Recipe** (placeholder until the gas chain is designed, like the vent's and collector's): shapeless,
  `minecraft:paper` + `minecraft:charcoal` -> 2 blank filters (`faetouched:gases/gas_filter`). Both IDs are confirmed in
  the dumps.
- **Assigning**: right-clicking a collector with an imprinted filter puts it in: the collector's block entity data
  gets `faetouched_gas_filter: '<key>'`, and one filter leaves the hand. A collector that already has a filter swaps it
  (the old filter goes back to the player). Sneak-right-clicking a collector with an empty hand takes its filter out.
  Breaking the collector drops its filter (`BlockEvents.broken`, reading the data before the block goes). An action-bar
  line confirms each change ("Collector filter: Steam" / "Collector filter removed").
- **What a filter does**: a filtered collector takes **only its gas**: from the cloud cells against it, from a nozzle
  (above) and from the rime intake (only when the filter is rime). A tank still holding another gas from before takes
  nothing until it is drained. With no filter a collector works as today.
- Filters only go in collectors. Vents and other blocks ignore them.

## Where it hooks into the engine

- **New state** (startup script, on `global`, cleared in `ServerEvents.loaded` with the other maps):
  `global.faetouchedGasFans`, per dimension a Java `HashMap` from fan position (`BlockPos.asLong`) to a record `{ pos,
  nextStep, rpm, dir, pushing, L, nozzle, cells (long[] of the last held cells) }`; and `global.faetouchedGasHeld`, per
  dimension a `HashMap` from cell (long) to the game time it is held until (`now + pace + 2`). Held entries expire on
  their own, so a stale one costs nothing.
- **Finding fans** (server script):
  - `BlockEvents.placed('create:encased_fan')` registers the fan at once, and `BlockEvents.placed('create:nozzle')`
    marks the fan behind it for a recheck.
  - **The player-area scan**: each player is scanned about once every `GAS_FAN_SCAN_TICKS` (100) ticks, and at most
    one player in any tick: the scans run in turn, one every max(1, floor(100 / players)) ticks. The script reads the
    block entities of the loaded chunks within `GAS_FAN_SCAN_CHUNKS` (6) of that player (`chunk.getBlockEntities()`,
    a map; only `level.hasChunk(x, z)` chunks, never loading one) and registers every fan it finds. This rebuilds the
    registry after a restart or `/reload`. Gas only moves in ticking chunks anyway.
  - A fan is recognised by its block entity type's registry ID `create:encased_fan` (or the class name via
    `Java.loadClass`). Builder: pick whichever works in Rhino, and fake both in the stub.
  - Each step re-reads the block entity. Not a fan any more, or its chunk not loaded: release its cells and drop it.
- **The airflow tick** (server tick, after the inbox move and before the 64 cell updates): for each dimension in turn,
  the fans whose `nextStep <= now` step, round robin from a rotating start, until this tick's airflow budget is spent.
  Each step reads `getSpeed()`, the `airCurrent` fields and the nozzle test, compares them with the record
  (changed: release the old cells first), then runs the fan step or the nozzle step and sets `nextStep = now + pace`.
- **The held check in `gasUpdate`**: after reactions (step 2) and before step 3, `if (gasHeldUntil(level, p) > now)`,
  end the update: no move, no requeue. Settling stays where it is (before step 0), so a full condensate cell held still
  against a blockage can still settle. Primed explosions, the ceiling and reactions still run in a current.
- **Idle fans**: a fan step that found no gas in its current or region sets `nextStep = now + GAS_FAN_IDLE_TICKS` (20)
  instead of `pace`. `gasWrite` (the single write path) looks the written cell up in a per-dimension `HashMap` of
  current cells to their fan (`global.faetouchedGasCurrentCells`, updated when a fan's straight current is registered or
  changes) and, on a hit, sets that fan's `nextStep` to `now + 1`. So gas entering an idle fan's current wakes it with
  one map lookup per write. Nozzle regions aren't indexed (a search shape, not a line): an idle nozzle rechecks every
  20 ticks.
- **Collector changes**: the collector tick reads its filter from block entity data once per action and skips cells
  (and intakes) of other gases. The nozzle's collector output reuses the collector's tank attachment (`attachments.get
  ('tank')`) with the same SIMULATE-then-EXECUTE fill.
- **Functions to add**: `gasFanRegister`, `gasFanStep`, `gasNozzleStep`, `gasNozzleOutput`, `gasHeldUntil`,
  `gasFanRelease`, `gasFanScan`, `gasFilterRay`, `gasFilterOf(be)`. Moves go through `gasWrite`. Wakes go through
  `gasEnqueue`, `gasWakeAround` and `gasWakeWide`.
- **Rhino cautions** (`.claude/rules/kubejs.md`): use `pos.relative(dir)` and `pos.offset(dx, dy, dz)`, never
  `relative(dir, n)`; read the game time with `level.getLevelData().getGameTime()`; `airCurrent.direction` is a Java
  `Direction`, so compare with `String(dir)` or `dir.get3DDataValue()`, not `==` to a script value. Before calling
  `getSpeed`, `getMaxDistance` or `getBlockEntities` from a script, check that KubeJS's mixins don't hide or rename them
  (`javap -v` on the relevant `core/mixin/*Mixin` classes; `LevelChunk` and `BlockEntity` mixins, if any).

## Cost per tick under the existing caps

| Part | Bound |
|---|---|
| Airflow budget | `GAS_AIRFLOW_READS_PER_TICK` **512** cell reads per tick, all fans and nozzles together. A step that could go over the budget (its own worst case added to what is spent) waits a tick, so under load fans slow down as gas updates do. |
| Fan step | at most L + 1 = 21 reads and 2 writes per gas cell moved (at most 21 cells). At 256 RPM, pace 2: about 11 reads a tick per fan with gas. |
| Nozzle step | at most 256 search visits, plus 5 output faces and their collectors' tank calls. At pace 2: 128 reads a tick per working nozzle, so the budget runs about 4 working nozzles at full speed at once (more step slower). |
| Idle fan or nozzle | one block entity read and the field reads every 20 ticks. |
| Write path | one `HashMap` lookup per `gasWrite` (the current-cell index). |
| Scan | the block entity maps of up to 169 loaded chunks per scan, at most one scan a tick, each player about once every 100 ticks. |
| The 64 cell updates and the 192 pressure visits | unchanged. Held cells end their update after reactions and leave the queue, so a current costs the cell queue less than free gas. |

For scale, the 64 cell updates can read about 65 cells each through a permeable run, and pressure reads up to 192
cells a tick. The airflow budget sits beside them, not inside them. Check with spark once built.

## Tests (stub, in the style of the other specs)

The stub needs a fake fan block entity: `getSpeed()`, `getMaxDistance()` (the lerp above, with the pack's config
numbers), `getAirflowOriginSide()`, an `airCurrent` with `direction`, `pushing` and `maxDistance` (cut by the stub's own
`getFlowLimit`: air, gas and empty collision pass), its type ID, and `getBlockEntities()` on the stub's chunks. Seed
every chance case from `SEED`, and run to an empty queue with a tick limit.

- **Pace**: a fan at 256, 128, 64 and 1 RPM steps every 2, 7, 10 and 12 ticks; a column of steam in a horizontal current
  advances one cell per step.
- **Buoyancy**: a pushing fan pointing down moves steam down its current to the end, and a pulling one lifts CO2 up; no
  held cell rises or sinks on its own while the fan runs (a scan each tick).
- **The end**: steam pushed down stops being held at cell L and then rises, spreads and settles by the normal rules; a
  current ending at its reach moves the end cell's gas to L + 1; one ending at a wall leaves it at L.
- **Release**: the fan set to speed 0 or removed queues its cells, and the steam rises as if no fan had been there. A
  direction or reach change releases the old cells.
- **Downstream first**: an 8-cell full column moves exactly one cell per step, with no cell gaining two moves.
- **No swaps**: CO2 sitting downstream of steam in a current blocks it; neither trades places while held. Density order
  is restored after release (the existing end-state scan).
- **Mass**: total layers are unchanged across every fan and nozzle case (nozzle cases count the collectors' tanks).
- **Nozzle pull**: steam within range moves toward the nozzle and is drawn in at 2 layers a step at most. With
  collectors on two sides, the layers split evenly (difference at most 1). With no collector, the layers come out of the
  open sides round robin. With no outlet, nothing is drawn.
- **Filter at the nozzle**: a collector filtered to CO2 on one side and an unfiltered one on another: steam goes only
  to the unfiltered one. Both filtered to CO2, steam drawn: the open sides get it. No open side either: nothing is drawn.
- **Nozzle push**: gas within range ends farther from the nozzle than it started, and none moves closer.
- **Nozzle cap**: a nozzle in open air visits at most 256 cells a step; the airflow budget holds across 8 nozzles (no
  tick over 512 reads).
- **Idle wake**: an idle fan's next step is set to the next tick when gas is written into its current.
- **Scan**: after the registry is cleared (as a `/reload` does), the player-area scan finds the fan again within 100
  ticks; a fan out of range of every player isn't registered.
- **Filters**: imprinting through two cloud cells takes one layer from the nearer one; imprinting through a solid block
  doesn't reach the gas behind it; a blank stack of 3 becomes 2 plus one imprinted; assigning swaps and returns the old
  filter; sneaking with an empty hand removes it; breaking drops it; a filtered collector ignores other gases in cloud
  draws and the rime intake (rime filter: blue ice still feeds it; steam filter: it doesn't).
- **Mutants** (each must fail a check): no held check (buoyancy wins); held cells requeued every step (the queue grows
  without bound in a check); upstream first (double moves); swaps allowed in a current; the end cell held (gas piles at
  a wall); no release on stop; pace not scaled by RPM; pushing and pulling swapped; the nozzle drawing what it can't
  place (mass changes); collectors not preferred over open sides; the split not rotating (one collector gets every odd
  layer); the filter ignored at the nozzle; the filter ignored by the collector's own draw; imprinting without taking a
  layer; the ray passing solid blocks; the idle wake missing; the airflow budget not enforced.

## Testing in game (rig)

Add a fan chamber to `/gas debug`: a `create:creative_motor` driving a `create:encased_fan` pointing down into a
glassed shaft of steam, a second one pulling CO2 up, and a nozzle chamber with two collectors (one filtered to steam
and one blank) and an open side. Signs as the rig-sign spec lays out. The creative motor's speed can be set by hand,
which tests the pace.

## Art (the author's, placeholders by script until then)

- `minecraft/kubejs/assets/faetouched/textures/item/gas_filter.png`: the blank filter (16 x 16).
- `minecraft/kubejs/assets/faetouched/textures/item/gas_filter_imprinted.png`: the imprinted filter (16 x 16). One
  texture for every gas for now; a tinted overlay per gas would need a client item colour script (an open question).
- Item models `models/item/gas_filter.json` and `gas_filter_imprinted.json` (Claude may write these). Add both
  placeholders to `placeholders-faetouched.md` and `tools/placeholder-art.json`.

## Docs to update

- `knowledge/systems/gases.md`: a new section "Fans, nozzles and filters" (behaviour, the held rule, the end, pace,
  release, the nozzle's intake order, filters); the collector bullet in "Getting gas in and out" (filters, nozzle
  feed); step 2a (the held check) in "The simulation"; Numbers rows (pace, reach, nozzle visits and intake, the airflow
  budget, idle and scan intervals); the Tests section; Testing in game; Open questions (below); the `description`
  (which `knowledge/systems/index.md` reuses); `files` and `sources` (Create jar: `AirCurrent`, `IAirCurrentSource`,
  `EncasedFanBlockEntity`, `NozzleBlockEntity`, `CKinetics`, `HosePulleyBlockEntity`, `HosePulleyFluidHandler`; the
  pack's `create-server.toml`).
- `knowledge/apis/kubejs-hooks.md`: the Create fan's public air current, as an API a script can read.
- `knowledge/log.md` (a dated line) and `knowledge/now.md`.
- `minecraft/kubejs/placeholders-faetouched.md` and `tools/placeholder-art.json` (the two filter textures).

## Open questions for the author (not blocking)

- Should a **pushing** nozzle take gas from a collector or vent beside the fan and blow it out (a sprayer)? Not built.
- Should a plain **pulling fan** with no nozzle also draw gas in at its face? Not built: only nozzles take gas in.
- Per-gas filter colours (a client script tinting the imprinted filter by its gas)?
- The rates `GAS_NOZZLE_INTAKE` 2 layers a step (125 mB a tick at 256 RPM) and the visit cap 256 are first guesses to
  tune in game.

## Builder's notes (2026-11-20)

- **The open questions, built to their defaults**: no sprayer (a pushing nozzle takes nothing from beside the fan); a plain
  pulling fan draws nothing in; one imprinted-filter texture for every gas; intake 2 and visits 256 as written.
- **The fans' records stay in the server script's tick copy** (`gasFanRecords`), not on `global`: a JS record put into a
  Java map from one script copy and read in the other is a Rhino conversion risk, and only the airflow tick and the scan
  (both in the tick copy) touch records. The startup-made maps carry what crosses copies, all Java values:
  `global.faetouchedGasFans` (per dimension a `HashSet<BlockPos>` of fans to look at now: placed, a nozzle placed, a block
  broken next to a fan, or gas written into an idle current), `faetouchedGasHeld` (`BlockPos` -> held until) and
  `faetouchedGasCurrentCells` (only **idle** fans' straight current cells -> the fan's `BlockPos`, so a hit means an idle
  fan to wake and an active fan's current costs one map miss). Keys are `BlockPos`, as the queue's are, not `asLong`.
- **A fan is recognised by its block state's ID** (`create:encased_fan`, `getId()` as the bleach code already calls it),
  in the scan through `be.getBlockState()`.
- **Nozzle visits count every cell read**, walls included (the budget's measure), so a 1 x 1 duct reaches R and open air
  about 5 blocks. A pushing nozzle may also read up to 32 cells just past its search (`GAS_NOZZLE_EDGE_READS`) to push gas
  out of the region; a step's worst case is 256 + 32 + 10 reads.
- **A held cell's update** still requeues a reaction retry, and a full settling cell held still counts toward settling
  (otherwise the "can still settle" of the held check couldn't happen).
- **Overlaps** ("first registered wins") aren't built: two currents over one cell both move its gas.
- **After the review** (2026-11-20): the fan's six faces stay out of a nozzle's region (gas put out of an open side inside it
  was overwritten from a stale count and lost); a release lets go of the cells of the last two steps (a hold outlasts the
  next step) and only queues the gas cells, without rule E around each (some 18,000 reads in one tick for a busy nozzle);
  rig fans are queued for the airflow tick as `/gas debug fans` builds them (`setBlock` fires no placed event).
- **The rig** is a section of its own, `/gas debug fans`, outside `all` (so the full rig's counts and signs are unchanged),
  and the build writes the west collector's filter into its block entity data. Item models are KubeJS's plain ones.
- Placing a fan wakes the gas around it by rule E, as any placed block does; the stub's cases account for it.
