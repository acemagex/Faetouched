# Spec: the vent's drain and speed, nozzle intake by speed, and the nozzle's reach behind (B-034, 2026-11-21)

From the author's in-game testing on 2026-11-21. Four changes to the gas scripts
(`minecraft/kubejs/server_scripts/faetouched_gases.js`, and the vent's block in the startup script), built together.
Follows [spec-fans-pumps](spec-fans-pumps.md). Section 4 came from the author's request during the build ("I'd like the
vent to have variable expulsion rate ... two sides be valid shaft connection points, and the rotation speed influence the
expulsion"), with the idle rate their call.

## 1. The vent never drained its tank (a bug)

**Seen in game**: vents released gas forever and their tank never went down. `minecraft/logs/kubejs/server.log`:
`faetouched_gases.js#1799: Error in 'BlockEvents.blockEntityTick': Failed to read FluidStack from 125.0 ... Expected 'x' at
position 5`.

**Cause**: the vent's tank is KubeJS's `FluidTankAttachment$Wrapped`, which extends NeoForge's `FluidTank`. That class has
two `drain` overloads, `drain(FluidStack, FluidAction)` and `drain(int, FluidAction)` (read in
`neoforge-21.1.265-universal.jar`). KubeJS wraps `FluidStack` (a type wrapper reads one from a string), so Rhino bound
`tank.drain(125, EXECUTE)` to the `FluidStack` overload, and the wrapper failed to read a stack from "125.0". The call
threw after `gasAdd` had already placed the layer, so each action placed gas and drained nothing. It's the same trap as
`.claude/rules/kubejs.md`'s Rhino overload lessons (`relative(Direction, int)`, Curios `isEquipped`).

**Fix**: drain by a stack, one signature: `tank.drain(new GasFluidStack(fs.getFluid(), GAS_LAYER_MB), EXECUTE)`. The
`FluidStack(Fluid, int)` constructor is the one the collector already calls in game. `FluidStack.copyWithAmount(int)` (one
signature, and no KubeJS mixin hides it: `FluidStackMixin` is empty, and `FluidStackKJS.kjs$copy` only wraps it) would also
work. It was the only `.drain(` in either gas script.

## 2. Intake follows the speed

**What "pump" can mean here** (read in `create-1.21.1-6.0.10.jar`, 2026-11-21):

- **A Create mechanical pump at an open pipe end.** A pump's flow is Create's own speed-to-flow rule: `PumpBlockEntity`
  spreads `|getSpeed()|` as pressure over the endpoints it finds (`distributePressureTo`, pressure / endpoint count), and
  `FluidNetwork.tick` moves `transferSpeed = max(1, pressure / 2)` mB a tick. So 256 RPM moves 128 mB a tick to one
  endpoint. **But** `OpenEndedPipe$OpenEndFluidHandler.fill` cuts the stack to **1 mB** (`copyStackWithAmount(stack, 1)`)
  for any fluid that has an open-pipe effect handler and no world block, and gases are such fluids. So an open end
  releases 1 mB a tick (a layer every 6.25 s) whatever the pump's speed, and the script's `pipeFluidEffect` handler only
  ever sees that 1 mB. **Left as it is** (the author, 2026-11-21: "that makes sense now that you mention it"): an open
  end is a slow leak, and **the vent is the pipe-to-world outlet**. Fill a vent with pipes and it releases a layer every 10
  ticks, faster with a turning shaft (section 4).
- **The nozzle on a pulling fan** (the pack's world intake, the "pump" of spec-fans-pumps). Built here.

**Before**: a pulling nozzle drew `GAS_NOZZLE_INTAKE` = 2 layers a step at every speed, and only the step's pace followed
the RPM (12 ticks at the slowest, 2 at 256). That's 21 to 125 mB a tick.

**The curve**: each step a nozzle **earns** `max(125, |rpm| x 0.5 x pace(rpm))` mB (`gasNozzleEarn`; **0** when stopped),
adds the fraction it carried, and draws the **whole layers**, at most **8** (a full cell) (`gasNozzleIntake`). The fraction
carries to its next step. Whole layers it can't draw (no gas to hand, no outlet) are dropped, so a waiting nozzle banks
nothing. The 0.5 mB per RPM per tick is Create's pump rate (`|RPM| / 2`), so the nozzle moves gas as fast as a pump at the
same speed moves fluid, with a floor of one layer a step. The step's pace still comes from `gasFanPace`. Its rate is
`max(125 / pace, |RPM| / 2)` mB a tick, which **never falls as the speed rises**.

The first build rounded each step's layers on its own (`round(|rpm| x 0.5 x pace / 125)`). A reviewer found that the rate
then dipped at 65, 116, 141, 167 and 193 RPM: 37.5 mB a tick at 64 RPM but 27.8 at 65, where the pace drops a tick and the
layers drop from 3 to 2. Ceil and floor dip too. Carrying the fraction removes the dips.

| RPM | Pace (ticks) | mB earned a step | Layers a step (average) | mB a tick | Create pump (mB a tick) |
|---:|---:|---:|---:|---:|---:|
| 1 | 12 | 125 | 1 | 10.4 | 1 |
| 16 | 11 | 125 | 1 | 11.4 | 8 |
| 32 | 11 | 176 | 1.4 | 16 | 16 |
| 48 | 10 | 240 | 1.9 | 24 | 24 |
| 64 | 10 | 320 | 2.6 | 32 | 32 |
| 96 | 8 | 384 | 3.1 | 48 | 48 |
| 128 | 7 | 448 | 3.6 | 64 | 64 |
| 160 | 6 | 480 | 3.8 | 80 | 80 |
| 192 | 5 | 480 | 3.8 | 96 | 96 |
| 224 | 3 | 336 | 2.7 | 112 | 112 |
| 256 | 2 | 256 | 2.0 | 128 | 128 |

The floor of a layer a step keeps slow nozzles (1 to 22 RPM) at 10.4 to 11.4 mB a tick, half the old 21. The cap of 8 only
matters above 256 RPM, which this pack's motors don't reach (they give 1 to 4 layers a step). Constants:
`GAS_NOZZLE_MB_PER_RPM` 0.5 and `GAS_NOZZLE_INTAKE_MAX` 8. The carry lives on the fan's record (`f.credit`, in the tick copy;
a `/reload` resets it to 0, which costs at most a fraction of a layer).

**Budget**: a pulling step's worst case grows with the intake: 5 face reads plus 5 per output try, and at most intake + 5
tries (each refused try moves on to the next of at most 5 touching cells). At 8 that's 70 reads. `GAS_NOZZLE_FACE_READS`
goes from 10 to 38, so the worst case is 256 + 32 + 38 = 326 reads (was 298). Two working nozzles still can't share a
tick under the 512-read budget, as before.

A pushing nozzle draws nothing (no sprayer, as spec-fans-pumps left it). Its "output" is the gas it moves, already paced
by the RPM.

## 3. The nozzle reaches as far behind it as to its sides

**Before**: the region was a breadth-first search from the nozzle's five free faces through air and gas, to **path
distance** R (R = floor of the fan's `getMaxDistance()`, 3 to 20 blocks). The fan's own six faces stay out of the region
(they're the outlets, a reviewer's fix from 2026-11-20). Behind the nozzle sits the fan, ringed by those faces, so a cell
beside or behind the fan was reached only by a detour of about 4 extra steps. At R = 3 nothing below the fan's top was
reached at all. And since the search ran in path order, the 256-read cap in open air stopped it about 5 steps out, before
the detours behind came up.

**After**: a cell is **in reach** when its **Manhattan distance from the nozzle** is at most R, or when it lies in the fan's
own 3 x 3 x 3 cube. The cube term matters at R = 3, where the cells beside the fan's back touch only the fan's faces and
cells at distance 4. The search still walks only through air and gas from the nozzle's free faces (so a wall still
blocks, and gas is still moved along real paths). It still leaves out the fan's faces, and still reads at most 256 cells.
Two changes:

- **The bound**: the Manhattan distance from the nozzle, not the path length, so going round the fan costs nothing. In open
  air in front and to the sides it's the same region as before (there the path length is the Manhattan distance). Behind,
  it now reaches R. In a bent duct it reaches farther along the bend than before (R as the crow flies on the grid, not R
  along the duct).
- **The order**: cells are taken in order of that distance (a bucket per distance; a cell found from a farther one joins the
  current bucket). So under the read cap the region grows evenly, behind as well as in front. `d` stays the path length
  through the search: the pushing step still moves gas to a neighbour one farther along it, and a parent is still found
  before its children, so the pulling step still moves the nearest cells first.

Why Manhattan and not a sphere like Create's nozzle (which pushes and pulls entities in a Euclidean sphere of the same
range): the old search was a Manhattan diamond in open air, and the author asked only for the back to match the other
directions. A sphere would also widen the diagonals.

**A side effect to watch in game**: gas that a pulling nozzle puts out of the fan's open sides now lies inside the region
(the cells round the outlets were mostly out of reach before), so some of it is drawn back in when the open sides are the
only outlet. Collectors aren't affected, since their gas goes straight into the tank.

## 4. The vent's release follows a shaft's speed

**The author's request** (2026-11-21): a variable expulsion rate; two sides of the vent are shaft connection points and the
rotation speed sets the rate; dense gases out of the bottom and light ones out of the top (already the case: `gasAhead`).
**An unpowered vent keeps today's rate**, one layer an action (the author's call, the same day).

**How a KubeJS block takes a shaft** (read in the jars, 2026-11-21): KubeJS Create 2101.3.1-build.18 registers no kinetic
block builders (its builders are items only: sequenced assembly, sandpaper), and KubeJS 2101.7 can't make a Create
`KineticBlockEntity`, so the vent can't join a Create network as a real kinetic block. Instead **the vent reads its
neighbour**: for each of its two shaft faces, the block there counts when its block is a Create `IRotate` and
`hasShaftTowards(level, pos, state, face toward the vent)` is true (Create's own test for joining two kinetic blocks). Then
its block entity's `getSpeed()` (`KineticBlockEntity`, signed RPM) is read, and the vent takes the fastest |RPM| of the
two. Both calls have one signature (`IRotate.hasShaftTowards(LevelReader, BlockPos, BlockState, Direction)`,
`KineticBlockEntity.getSpeed()`), so Rhino has no overload to pick. The shaft turns as part of its own network and won't look
joined to the vent, and the vent adds no stress.

**The shaft faces**: the vent becomes a KubeJS **`'cardinal'`** block (`CardinalBlockBuilder`: a horizontal `facing`, set
toward the player who places it, as a furnace; its `WithEntity` variant keeps the block entity and tank). The shaft faces are
the **front and back**, the horizontal axis it faces. Its read is `e.block.getProperties().get('facing')` (KubeJS's
`LevelBlock.getProperties()`, a map of strings), mapped to `GAS_H_DIRS` by name, so no `Direction` is turned into text.
KubeJS generates the blockstate (four `y` rotations) and an orientable model. Its `front` and `top` textures are set to the
vent's own `faetouched:block/gas_vent` (`texture(String[], String)`, the only two-argument texture overload) until the
author draws a front. A vent placed before the change loads facing north.

**The sides**: a rising gas goes to the top cell and a sinking one to the bottom cell first, as before. The fallback,
when that cell is full, is now the first of the **two sides that aren't shaft faces** (it was any of the four), so gas
never comes out where a shaft goes.

**The rate**: the nozzle's rate for the vent's 10-tick action, never under a layer. Each action the vent earns
`max(125, 10 x gasNozzleEarn(rpm) / gasFanPace(rpm))` mB (`gasVentEarn`; 125 with no turning shaft), adds the fraction it
carried, and releases the whole layers, at most 40 (`gasVentLayers`). Each layer goes to the first cell with room (in the
order above) and drains 125 mB. An action stops early when the tank runs under 125 mB or no cell has room; then the whole
layers it couldn't release are dropped and only the fraction carries, as at the nozzle. The carry is kept per vent in the
tick copy (`gasVentCredit`, keyed by dimension and position; a `/reload` empties it).

| RPM | mB earned an action | Layers an action (average) | mB a tick | The nozzle's mB a tick |
|---:|---:|---:|---:|---:|
| 0 (no shaft) | 125 | 1 | 12.5 | 0 |
| 1 to 22 | 125 | 1 | 12.5 | 10.4 to 11.4 |
| 32 | 160 | 1.3 | 16 | 16 |
| 64 | 320 | 2.6 | 32 | 32 |
| 128 | 640 | 5.1 | 64 | 64 |
| 192 | 960 | 7.7 | 96 | 96 |
| 256 | 1280 | 10.2 | 128 | 128 |

The floor of one layer an action is the idle rate, so a slow shaft never slows a vent down. Above 256 RPM the nozzle's cap of
8 layers a 2-tick step gives at most 40 an action (not reachable with this pack's motors). A vent's action at 256 RPM reads
up to 5 cells per layer: about 55 reads every 10 ticks.

## Tests (stub, `prototypes/gases/tests/sim-test5.js`, checks named `pump:`)

- **Vent**: a fake tank whose `drain` throws on a number as the game did (Rhino's binding to the `FluidStack` overload) and
  drains by a stack. Five vent actions on 375 mB of steam: tank and world after each action
  `[250, 1], [125, 2], [0, 3], [0, 3], [0, 3]`, no errors.
- **Vent speed and sides**: a fake Create shaft (its block's `hasShaftTowards`, true on its axis, and `getSpeed()`).
  `gasVentEarn` gives 125 mB unpowered and at 1 and 16 RPM, 320 at 64, 640 at 128 and 1280 at 256, and never falls from 0
  to 256 RPM. `gasVentLayers` gives 51 layers in 10 actions at 128 RPM (5 or 6 each), 1 an action unpowered and 40 at 4096
  RPM. A vent facing east with a shaft on its x axis against its east face at 128 RPM releases 5 layers in its first action;
  spun the other way, or on the west face, the same; of two shafts the faster counts. A shaft on a side that isn't a shaft
  face, one on a shaft face with its axis across, or a vent with no facing: 1 layer. Steam comes out of the top and carbon
  dioxide out of the bottom. With the top blocked, a vent facing north puts steam on its east side, never on its shaft
  faces. At 256 RPM it fills the top cell (8) and puts 2 on the east side. With 250 mB it releases 2 and stops, and mass is
  kept with the tank. The startup script makes the vent `'cardinal'` with its front and top on the vent's texture. Each case
  empties the vent carry first (every case's vent sits at one position).
- **Reach**: a room full of 8-layer argent (no cell has room, so a step only searches and holds; the held cells are the
  region). At 1 RPM (R 3) and 16 RPM (R 4) the region is exactly the cells within Manhattan R plus the fan's cube that are
  joined to the nozzle through such cells (at R 3 the one under the fan's back face isn't), the fan's faces left out, with
  cells behind the fan included. At 256 RPM (R 20, the cap) every cell up to two short of the farthest held distance is
  held, and the farthest behind the fan is at most one short of the farthest overall.
- **Intake**: `gasNozzleEarn` gives 0, 125, 125, 320, 448, 256 and 320 mB a step at 0, 1, 16, 64, 128, 256 and -64 RPM; its
  rate never falls at any whole RPM from 1 to 256 (every speed, not samples: the first build's sampled check missed the
  dips) and is exactly |RPM| / 2 from 24 up. `gasNozzleIntake` carries the fraction (256 layers in 125 steps at 256 RPM, 2
  or 3 a step), gives 0 stopped and 8 a step at 4096 RPM, and never carries a whole layer. A pulling nozzle under a chamber
  full of steam draws at most its earned layers in a step (1, 3, 4 and 3 at 16, 64, 128 and 256 RPM) and about its rate over
  120 ticks (within 3 layers of 10.9, 30.7, 61.4 and 64, the tanks' room), keeping mass. Its expected numbers are written in
  the check, so a broken earn can't move its own target.
- The existing check "drawn in at 2 layers a step at most" (64 RPM) becomes 3, and `fans-nozzle-intake-8` now makes the
  nozzle earn 8 layers a step.
- The stub's air state gets a `getBlock()` (every real `BlockState` has one, and the vent reads its neighbours' blocks).
- **Mutants** (`mutants-pump.js`, wired into `control.js` and `control-par.js`, 27): the number drain; the vent ignoring
  its shafts, the fallback trying the shaft faces, every side a shaft face, no axis check, the signed speed, the first shaft
  instead of the fastest, an idle vent releasing nothing, no pace, no carry, no cap, one layer an action, releasing past the
  tank, and the vent not `'cardinal'` (startup script); the path bound; no cube; path order; a Euclidean reach; a fixed
  earn; no minimum; no cap; not zero when stopped; no pace; the signed speed; no carry; banking undrawn layers; the step
  ignoring the intake.

## In game (for the author)

- A vent fed by a pipe: its tank goes down by 125 mB per layer it releases and it stops when empty, and
  `minecraft/logs/kubejs/server.log` shows no "Failed to read FluidStack".
- Place a vent: its front faces you, and its front and top show the vent texture. A Create shaft (or a motor, gearbox or
  cogwheel whose shaft points in) against its front or back, turning: the vent releases faster with the speed (about 5
  layers every 10 ticks at 128 RPM, 10 at 256). The same shaft against a side does nothing, and an unpowered vent still
  releases a layer every 10 ticks. Steam comes out of the top and carbon dioxide out of the bottom; with that cell blocked,
  gas comes out of a side, never the front or back. A vent placed before the update faces north.
- A pulling nozzle drawing steam into a collector at 16, 64, 128 and 256 RPM (scroll the creative motor): the tank fills
  faster as the speed rises, about one layer every 11 ticks at 16 and one a tick at 256, and never slower at a higher speed.
- Gas beside and behind the fan (below the nozzle when it faces up) is drawn in, as far out as gas to the sides.

## Open questions for the author

- Art: a front texture for the vent (`minecraft/kubejs/assets/faetouched/textures/block/gas_vent_front.png`, 16 x 16),
  ideally showing where the shaft goes; until then the front uses `gas_vent.png`.
- Is a floor of one layer a step right for slow nozzles (10.4 to 11.4 mB a tick at 1 to 22 RPM, where Create's pump would
  move 1 to 11)?
