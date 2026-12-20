# Spec: gas drift (B-034, the author's request and calls, 2026-11-20)

The author: "as gas floats or sinks, it doesn't do so straight down, and instead spreads out a bit in the air as well".
Approved ("Yes, add drift"), with lighter gases drifting more than heavy ones.

## Behaviour
- When a gas cell is about to move straight ahead (step 4a of the cell update in the server script: up for a rising gas,
  down for a sinking one) into a cell that has room, it first rolls its drift chance. On a hit it tries the diagonal
  targets of step 4b (`gasDiagonalTargets`: edges first, then corners, each group shuffled, along open paths only) and
  moves there the same way 4b does (as many layers as fit, target written first). If no diagonal target takes gas, it
  moves straight as before. On a miss nothing changes.
- So a column of rising or sinking gas random-walks sideways as it travels: a cone, not a column. After n blocks of
  travel at chance p the plume's spread is about sqrt(n x p) blocks to each side.
- **Defaults** (the author's call): rising gases drift 1 in 3 (`0.33`), sinking gases 1 in 5 (`0.2`), the settling
  condensates included. A gas table entry may set `drift: <0..1>` to override (0 for none). A value outside 0..1 or not
  a number warns once at load and keeps the default.
- Drift applies only to the plain straight move into the cell directly ahead. It doesn't apply when the straight move
  crosses a permeable run (the run is crossed in a straight line, spec 5), to density swaps (step 3), to pressure
  moves, to spreading (4c) or flow (4d), or when straight ahead has no room (4b already handles that).
- Cost: one random number per straight move, and a diagonal scan only on a hit.

## Engine notes
- Place the roll inside step 4a, before the straight write, only when `b` is the adjacent cell (not reached through a
  permeable run) and `gasRoom(b.code, gi) > 0`. If the diagonal move succeeds, record `moved` and `filled` exactly as 4b
  does, and skip both the straight write and 4b.
- Read the drift chance from the loaded gas object (`g.drift`), set in the loader from the table with the defaults
  above (rising or sinking as the loader already knows it).
- `Math.random()` as elsewhere (the stub seeds it).
- Watch the rig and the sealed 1-wide density columns: drift there finds no open diagonal and changes nothing, but check
  every existing rig check still passes. Random-box checks that assume straight columns may need their expectations
  widened; never weaken a mass, leak or end-state check to make drift pass.

## Tests
- A rising gas released under open air, many runs: the share of moves that went diagonal is about 1/3 (bounded both
  ways, several seeds); a sinking gas about 1/5; a gas with `drift: 0` never drifts; one with `drift: 1` always drifts
  when a diagonal is open.
- The cone: a tall release spreads wider at the top than at the source, and its mass is conserved.
- No drift into a closed diagonal (a 1-wide shaft); no drift through the seam where a wall meets a roof; no drift on a
  permeable crossing, a density swap or a move into a cell without room.
- A bad `drift` value warns once and keeps the default.
- Mutants: no roll (never drifts), drift on every move, the defaults swapped (sinking drifts more), the override ignored,
  drift through a permeable run, drift skipping the open-path rule, the straight move not taken after a failed diagonal.

## Docs
gases.md (the drift rule, the defaults, the field, the tests), the table comment in the startup script, a log line.
