# Spec: dissipate at the world's top, and drift that splits layers (B-034, the author's requests, 2026-11-20)

The author: "We need to raise the gas despawning height to the edge of the top of the world. Additionally, the new
movement looks good, direction wise, but I was hoping that, by spreading, they would also split their layers, not just
move."

## 1. The ceiling at the world's top
- Every rising gas's `ceiling` (today `192` in the startup table) becomes the top cell of the world it is in:
  `level.getMaxBuildHeight() - 1` (LevelHeightAccessor's default method, one signature, untouched by KubeJS: no hit in
  the KubeJS jar; overworld 319, the End 255). A gas at or above it loses a layer per update, as today.
- In the table: `ceiling: 'top'` on the six rising gases (steam, hydrogen, glimmermist, zephyr, firedamp, scalding
  steam: whichever entries now say `ceiling: 192`). The loader keeps a number as a number and reads `'top'` as "the
  world's top"; anything else warns once and uses the top. `gasCeiling(g, level)` returns the top for `'top'`, cached
  per dimension as now.
- **The Nether keeps its override, Y=120** (`GAS_RISING_CEILINGS`), below the bedrock roof at 128: the world's top
  there (255) is above the roof and unreachable, so without it Nether gas would pool under the roof forever. Say so in
  the closing report; the author may want it changed.
- Sinking gases keep no floor limit (they fall out of the world).

## 2. Drift splits layers
- Today (spec-drift.md), a drift hit moves the whole moving amount diagonally. Now a hit on a cell of L layers splits
  it: `d = floor(L / 2)` layers (at least 1) go to the first diagonal target that takes gas (as many of `d` as fit), and
  the rest go straight ahead as the plain move would (as many as fit there). A 1-layer cell can't split and moves
  diagonally whole, as now. If no diagonal takes gas, all of it goes straight (as now). If the straight write fails
  after the diagonal one, the rest stays in the cell.
- `moved` is the sum of both, `filled` lists both targets, and the cell keeps `L - moved` layers exactly as other
  multi-target moves do (spread, 4c). Mass is conserved.
- So a plume thins as it rises: one cell of 8 becomes 4 + 4, then 2 + 2 ..., a cone of thinner gas rather than whole
  cells wandering.
- The drift chance and defaults don't change (rising 0.33, sinking 0.2), nor where drift applies (only the plain
  straight move into the adjacent cell with room).

## Tests
- Ceiling: a rising gas dissipates at the stub level's top (give the stub a `getMaxBuildHeight()`, and a level of a
  different height to show it's read, not fixed), not at 192; the Nether override still 120; `ceiling: 'top'` cached;
  a bad ceiling value warns once and uses the top. The stub's own test ceilings (for example `GASES[0].ceiling = 10` in
  some checks) keep working: a number still means that Y.
- Split: a cell of 8 on a drift hit leaves 4 diagonally and 4 straight (when both have room); 7 gives 3 and 4; 1 moves
  diagonally whole; a full diagonal target takes what fits and the rest goes straight; mass conserved; with drift 0
  nothing splits. Drift share and cone checks adjusted to measure splits (a hit is now a split for L >= 2), never
  weakening mass, leak or end-state checks.
- Mutants: the ceiling fixed at 192 again, `'top'` ignored (no ceiling), the Nether override dropped, the split
  dropped (whole moves), the halves swapped in size, the straight half dropped (mass lost), the split applied to
  1-layer cells, the cache missing a dimension.

## Docs
gases.md (the ceiling, drift's split, the in-game checks), the startup table comment, now.md's "dissipates at Y=192",
a log line.
