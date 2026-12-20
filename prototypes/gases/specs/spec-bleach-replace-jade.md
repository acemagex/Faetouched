# Spec: bleaching the world, replaceable clouds, tanks in Jade (B-034, the author's calls, 2026-11-20)

Three small changes, built together after the rig signs (spec-rig-signs.md) land.

## 1. R24 bleaching bleaches the world in a small radius
The author: "It should bleach the world in a small radius. It should be able to bleach porous materials, not glass or
metal."
- On every firing of R24 (glimmermist + chlorine), as well as its layers and white ash, every bleachable block within a
  radius of 2 of the reacting cell (a sphere: dx² + dy² + dz² <= 4, about 33 cells) is turned to its bleached form with
  `level.setBlock(pos, state, 3)`, dropping nothing itself (as K1 block results: vanilla may still pop off what was
  attached; accepted for slice 3 by the author).
- **Bleachable (porous) and their bleached forms**, by tag so other mods' dyed variants count; every ID and tag confirmed
  in `reference/dumps/` (the tag dump for members) before writing, IDs that can't be confirmed left out and reported:
  | Tag (or list) | Bleached form |
  |---|---|
  | `minecraft:wool` | `minecraft:white_wool` |
  | `minecraft:wool_carpets` | `minecraft:white_carpet` |
  | `minecraft:terracotta` (stained terracotta; plain terracotta is already bleached) | `minecraft:terracotta` |
  | concrete: a `c:` concretes tag if the dump has one, else the 16 vanilla IDs | `minecraft:white_concrete` |
  | concrete powder: a `c:` tag if the dump has one, else the 16 vanilla IDs | `minecraft:white_concrete_powder` |
  A block already in its bleached form is skipped (no write). Glazed terracotta, glass and panes, metals, candles and
  block entities (beds, banners, shulker boxes) are never in these lists; if a tag above holds a block entity block or
  anything glass-like in this pack's dump, exclude it and say so.
- A table field drives it, so the engine stays generic: in the reaction table, R24 gets `bleach: { radius: 2 }`; the
  bleach map (tag or ID -> result) lives in the startup script as `GAS_BLEACH`. The server script resolves tags once
  (as other block tags are resolved) and caches the result state per source state.
- Cost: one sphere scan per firing (about 33 reads), writes only for matches. R24 fires at 0.25 per check on a boundary.
- Sculk: R24 stays a vanish-shape rule (its vibration unchanged).

## 2. Gas clouds are replaceable
The author: "Gas clouds can be replaceable, that makes logical sense, including the consequential destructions."
- Each cloud block's builder calls `copyPropertiesFrom(...)` with `minecraft:structure_void` (pass a Block object,
  `Block.getBlock('minecraft:structure_void')`, not a string, unless the KubeJS jar shows the string form converts), so
  `BlockBehaviour$Properties.replaceable` is set; KubeJS applies the clouds' own settings after the copy. Check in the
  KubeJS jar that the builder's other settings (noCollision, the zero box, transparent(false), sound, hardness) still
  win over the copied ones, and list every property the copy brings that the builder doesn't override (push reaction
  DESTROY: pistons destroy gas, accepted; noLootTable; noTerrainParticles).
- Effects (the researcher's reading, 2026-11-20): Create's open pipe ends now output into a cell holding gas (the
  author's report: they wouldn't top up a 1-layer cell); sand and gravel fall through gas and destroy the cell they land
  in; sculk veins and nether portals may replace gas; foxes path through. Placement and fluids already replaced gas.
- The engine must cope with a cloud replaced by any of these: a queued cell that now holds another block is skipped as
  today; check the settle map and the pipe remainders don't keep stale entries that break anything.

## 3. Tanks visible in Jade
Jade asks for a block's fluid capability with a null side; KubeJS's attachment answers a null side only when its side
set is empty (`KubeEntityCapabilityProvider`, read 2026-11-20). The collector's and the vent's `fluidTank` calls change
`Direction.ALL_SET` to `Direction.EMPTY_SET` (a public static field of `DirectionWrapper`), which serves every side and
null. Pipes keep working.

## Tests
- Bleach: a firing beside each kind turns it to its bleached form; blocks at distance 3 and glass, glazed terracotta, a
  metal block, a candle, a bed stay; already-bleached blocks get no write; nothing drops; a firing that doesn't happen
  bleaches nothing; the cache.
- Replaceable: the stub's fake builder records `copyPropertiesFrom` with the structure void block on every cloud (the
  stub can't prove vanilla's flag; that's for the game).
- Tanks: the fake records `EMPTY_SET` on both tanks.
- Mutants: radius 3, no sphere test (a cube), glass bleachable, the already-bleached skip removed, bleach on a failed
  firing, the copy dropped from one cloud, ALL_SET restored on one tank.

## Docs
gases.md (R24's new effect, the bleach table, replaceable clouds and their consequences, Jade), the in-game checks
(dyed wool beside a chlorine and glimmermist boundary; a pipe topping up a gas cell; sand falling through gas; Jade
showing the collector's tank), a log line, now.md.
