# Spec 4: fixes from the author's in-game test of `/gas debug` (B-034, 2026-11-18)

Builds on the committed gas system and rig (`minecraft/kubejs/server_scripts/faetouched_gases.js`, HEAD ee1fa7a or later;
specs 1-3 in this folder). Project rules: CLAUDE.md, `knowledge/lessons.md`, `.claude/rules/kubejs.md`.

## The author's report
1. Gas doesn't level out: in a solo chamber after breaking the divider, layers stay trapped in the lower compartment,
   a full cell sits in the hole unable to rise, and the upper compartment is mostly full with some cells on the far side
   only partly filled. (Screenshot: steam, 3x3 compartments.)
2. Mixing does nothing: the gases flow around each other and settle quickly.
3. Reaction chambers trigger without input: the components aren't separated.
4. Use `create:framed_glass` for chamber walls (connected texture, easier to see through). Confirmed in block.txt.
Permeability and gas exchange (density swaps) work well: don't change them.

## Causes (read in the code)
1. Local rules only. Spread needs a 2-layer difference, the slope search looks along straight lines only, and nothing moves
   gas *through* a full cell. Once the hole cell and the cells above it are full, the leftover layers below have no local
   move, while partly filled cells higher up still have room: the body is stuck short of its true equilibrium.
2. Steam (-1000) and glimmermist (-300) are within GAS_MIX_RANGE, but the vertical density swap still sorts them, so the
   2-high mixing chamber stratifies into one layer each, and horizontal swaps then have nothing to do. Mixing swaps also
   only happen in cells that would otherwise settle, at a low chance, and stop when the gas settles.
3. Contact chambers rely on dormant gas, but random ticks (about 68 s on average) wake it, and a woken gas touching its
   partner reacts at once. In play that looks immediate. One R2 blast can also wake neighbouring chambers.

## Fix 1: pressure (communicating vessels)
New step after the slope search, before mixing, only when nothing else moved: **pressure**. From p, search breadth-first
through face-connected cells that hold **air or the same gas** (not permeable blocks, not other gases), up to
`GAS_PRESSURE_REACH = 48` cells visited. Look for a target t with room (air, or the same gas with < 8 layers) that is
**strictly ahead of p** (rising: `t.y > p.y`; sinking: `t.y < p.y`). Pick the most-ahead t, ties broken by BFS order. Move
**one layer** from p to t (write t first, then p). Requeue p and t, and wake their neighbours.
- Terminates: every pressure move strictly increases sum(dir * y * layers), like a rise.
- Mass conserved.
- Cost cap: at most `GAS_PRESSURE_PER_TICK = 8` pressure searches per tick (shared counter on a startup-made global
  if one exists, else a script variable reset each tick by the tick handler: the tick handler and gasUpdate run in the same
  script copy). A cell that needs a search over the cap is requeued at now + 1.
- It doesn't replace rise/spread/slope: the local rules still give the gradual look; pressure only resolves what they
  can't. Note in the concept that pressure moves a layer along a path through air or gas in one step (it can look like
  a jump within a connected cloud).

## Fix 2: real mixing for mixable pairs
- Mixable pair: same direction and `|d(g) - d(h)| < GAS_MIX_RANGE` (as now). **Density swaps no longer apply to mixable
  pairs**: only to non-mixable pairs (opposite directions, or same direction with a difference at or over the range).
  Exchange between e.g. steam and hydrogen, or any rising/sinking pair, is unchanged (the author: it works well).
- Mixing swap (horizontal neighbours only, as now): swap p (gas g) with a horizontal neighbour n (gas h, mixable with g)
  **only if the swap strictly lowers the number of horizontally adjacent same-gas pairs among cells of g and h** within
  the two cells' neighbourhoods (count each cell's 4 horizontal neighbours before and after). Chance per update:
  `GAS_MIX_CHANCE * (1 - |dd| / GAS_MIX_RANGE)` as now. If a qualifying swap exists but the roll fails, requeue p at
  `max(g.interval, 10)` (so mixing continues until no qualifying swap is left). At most one swap per update; a swap
  requeues both cells.
- Mixing runs in any update where p didn't move (not only "would settle"), after pressure.
- Terminates: horizontal swaps don't change sum(density * y); each mixing swap strictly lowers the same-pair count, which
  is bounded below. Result: the boundary turns into a speckle (checkerboard-like) and then stops.

## Fix 3: reaction chambers separated by a divider
Drop the corner-trigger contact chambers. Every reaction chamber becomes a divider chamber:
- Interior 2 wide x 2 high x 1 deep (x, y). For a **rising** gas: G (gas, full, dormant) at (0,0), divider D
  (`minecraft:red_stained_glass`) at (0,1), partner P at (1,1), support at (1,0) (the partner's `floor` block, e.g.
  netherrack for fire, else the shell glass). For a **sinking** gas, mirrored: G at (0,1), D at (0,0), P at (1,0), and
  (1,1) filled with shell glass.
- Breaking D: G moves all its layers into D's cell (a rise or fall moves min(L, room) = 8) and then touches P sideways,
  with 8 layers (so R1's threshold is met). Nothing touches before: G and P meet only at an edge (diagonal), reactions read
  face neighbours only, and the diagonal-rise rule needs a passable side cell (D is glass).
- Gas-gas rules: P is the second gas, full and dormant.
- Window: the `minecraft:light` (level 0) window in the front wall in front of D, as in the other divider chambers.
- Chain chamber: interior 4 wide x 2 high x 3 deep: hydrogen pocket at y 0, x 1..3, z 0..2 (9 cells, full); D at
  (1,1,0); fire P at (0,1,0) on netherrack at (0,0,0); every other y-1 cell filled with shell glass; window in front of D.
  Breaking D: the hydrogen under D rises into D (8 layers), touches the fire, explodes at strength 4, and the blast primes
  the rest of the pocket (the chain).
- Remove the trigger block constant and its legend text; the legend says "break the red glass divider".
Keep the 6-block blast gaps and the explosion warnings.

## Fix 4: framed glass
`GAS_DEBUG_SHELL = 'create:framed_glass'` (confirmed in reference/dumps/block.txt). Check the corner-glass presence test
in `gasDebugPresent` compares against the shell's default state (it reads the constant, so it follows).
`create` is in reference/modlist.csv.

## Tests
- Stub: a solo chamber reproducing the screenshot (3x3 compartments, one hole): after breaking the divider, all gas ends
  in the upper compartment if it fits (no layers left below while the upper has room), mass conserved, settles.
- A ceiling with a hole off any straight line from the gas (the old slope-search blind spot): the gas gets out.
- Mixing: steam + glimmermist side by side in a 2-high chamber end speckled (count of same-gas horizontal pairs well
  below the starting count), mass conserved, settle; steam + hydrogen still stratify; rising + sinking still exchange.
- Reaction chambers: nothing happens for 2000 ticks with every cell woken (simulate random ticks), each fires after D
  breaks, R1 reaches 8 layers at the ice, the chain explodes in sequence at most 2 per tick.
- Pressure cap: never more than 8 searches per tick.
- Controls: a mutant per new rule (no pressure, pressure allowing equal height, mixing without the strict-decrease
  condition, density swap still applying to mixable pairs, contact reaction chamber).
- All existing checks keep passing (update the ones whose expectations the fixes change, and say which).

## Docs
gases.md: pressure, the mixing rule, the reaction chamber layout, framed glass; Open questions get the new in-game
checks. One log.md line. now.md is mine.

## Changes after the analyst's check (override the above; the analyst's model: analyst-gases4/model4.js, findings.md)
1. Fix 1 (pressure):
   - The BFS never visits a cell behind p (`dir * (y - p.y) < 0`): otherwise its visits are spent on the air under the gas.
   - Take the **nearest** strictly-ahead target in BFS order (smaller jumps, fewer updates).
   - Run it as a normal move step (`moved = 1`, `filled = [t]`) so the shared requeue/wake code applies.
   - Cap by **cells visited per tick: GAS_PRESSURE_VISITS_PER_TICK = 192** (not by searches); a search that would go over
     the cap is deferred to now + 1.
   - A successful search wakes the same-gas cells it visited.
   - Concept: thin gas more than about 6 grid cells from a way out can still stay (random ticks remain the backstop).
2. Fix 2 (mixing): **density swaps stay for all pairs** (the author: exchange works well; limiting them froze three density
   chambers in the model). Only the new mixing rule changes: pick at random among the qualifying horizontal neighbours
   (strict decrease of same-gas side-by-side pairs over all gases), roll that pair's chance, retry requeue at
   max(interval, 10) when a qualifying swap exists but the roll fails; a swap wakes both cells' neighbourhoods (rule E).
3. Fix 3 (reaction chambers):
   - Chain chamber: fill (0,0,1) and (0,0,2) with shell glass, so the woken pocket can't spread into them.
   - A sinking gas with a **fluid** partner (R3 chlorine + water): stack G, D and P in one column (G top, D middle, water
     source P at the bottom), since fluids never flow up into D. A rising gas with a fluid partner (none today) gets a
     plan warning.
   - Expect 9 ignitions in the chain test (1 plus 8 set off by it).
4. Wake rule E (replaces the current move wake-ups): the cell a move leaves, both cells of a swap, and a broken or placed
   block wake their 3x3x3 cube, the four side lines out to 4 cells on their own level and on the levels above and below,
   and the cells 2 and 3 above and below. Filled cells keep the 6-neighbour wake. Plus the pressure-search wake (1).
   The 64-updates-per-tick cap bounds the tick cost; more wake-ups only slow settling. Keep the wake code in one function.
5. Tests: the off-line roof-hole test in a room at least 2 high; a scan after the queue drains for any settled cell that
   still has a local legal move (expect none); density chamber expectations unchanged (they sort); mixing threshold set from
   several seeds (the model averages 37 same-gas pairs from 48 in the rig chamber); the solo-chamber screenshot case clears.
6. In-game checks for the concept: the solo chamber clears in about 4 s; R3 (does water reach the chlorine? with the column
   layout it should not flood D); 9 blasts at most 2 per tick; the settled mixing chamber; spark with every chamber broken.
