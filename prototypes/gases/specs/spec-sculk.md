# Spec: sculk vibrations from gas reactions (B-034, the author's pick, 2026-11-20)

The author chose this from the reaction-effects menu: every reaction that fires emits a vanilla game event (a
vibration) at the reacting cell, so sculk sensors pick reactions up and players can build gas detectors and alarms.

## Behaviour
- After a reaction fires (gasApply returns 1, including block results, flashes, explosions and settle conversions),
  emit one game event at the reacting cell's centre.
- **Different reactions, different frequencies.** Each vanilla game event in `VibrationSystem`'s table has a vibration frequency (1 to 15; others have 0), which a
  comparator reads from a sculk sensor and a calibrated sensor filters on (a sensor's own redstone output follows
  distance; corrected after the build, 2026-11-20), so map each reaction shape to a distinct event, giving players a
  way to tell reactions apart:
  - gas turns into another gas: a quiet event (choose one, e.g. `minecraft:block_change` or `minecraft:fluid_place`)
  - both gases lose a layer / gas disappears: another
  - gas turns into a fluid condensate / a condensate settles into a fluid: `minecraft:fluid_place`
  - block results: `minecraft:block_change` (or `block_place`/`block_destroy` as fits)
  - flashes and explosions: `minecraft:explode`
  Choose the mapping from vanilla's `VibrationSystem` frequency table (read it in the mapped client jar) so the shapes
  land on different frequencies, and document the table (reaction shape -> event -> frequency) in gases.md.
- A table field on a rule, `vibration: '<game event id>'` or `false`, overrides the default for its shape.
- Cost: one call per firing; no polling.
- An explosion already emits vanilla's own `explode` event; don't double it for R2 (check what vanilla's explode emits).

## Engine checks (confirm in the jars before writing)
- The vanilla call (likely `level.gameEvent(Holder<GameEvent>, Vec3, GameEvent.Context)` or a `BlockPos` overload):
  confirm the overloads, that KubeJS's mixins don't hide or rename it (`javap -v` on `core/mixin/LevelMixin` and
  `ServerLevelMixin`; `jar.js class` prints no annotations), and which overload Rhino will pick with the arguments given
  (avoid numbers that could match two overloads; KubeJS wraps some types, which Rhino scores 0).
- How to get the `Holder<GameEvent>` from an ID in a script (a registry lookup cached once, as the effect Holders are).
- `GameEvent.Context.of(null)` or similar for "no source entity".

## Decisions (read in the jars, 2026-11-20)
- **Frequencies** (vanilla `VibrationSystem`'s table, from the srg client jar's bytecode): block_activate 10, block_change
  11, fluid_pickup 12, fluid_place 13, explode 15; `resonate_1` to `resonate_15` give exactly 1 to 15. All of these are
  in vanilla's `#minecraft:vibrations` tag, so plain and calibrated sensors (and wardens) hear them.
- **Default per shape** (a rule's shape is decided once at load):
  | Shape | Rule | Event | Frequency |
  |---|---|---|---|
  | block | a block result (`r.k1`) | `BLOCK_ACTIVATE` | 10 |
  | gas | the product is a gas (`resultGas >= 0`), the whole-cell flip included | `BLOCK_CHANGE` | 11 |
  | vanish | no product: the gas is used up | `FLUID_PICKUP` | 12 |
  | fluid | the product is a fluid (`resultFluid`), and every settle conversion | `FLUID_PLACE` | 13 |
  | explode | an `explode` effect | none extra: vanilla's `Explosion.explode` already emits `EXPLODE` (15) | 15 |
  A rule whose effect is `explode` counts as explode whatever its product.
- **The call** (changed after the build, 2026-11-20): `new GameEventDispatcher(level).post(holder, new Vec3(x + 0.5,
  y + 0.5, z + 0.5), GAS_VIBRATION_CONTEXT)`. `post` has one signature and the dispatcher one constructor (the
  ServerLevel). The first plan, `level.gameEvent(Holder, Vec3, Context)`, has a `(Holder, BlockPos, Context)` twin, and
  KubeJS wraps both `BlockPos` and `Vec3` (type wrappers in `BuiltinKubeJSPlugin`), which Rhino scores alike, so it
  could be ambiguous. NeoForge's `ServerLevel.gameEvent` only adds its cancellable `VanillaGameEvent` before the same
  `post`. KubeJS's mixins touch neither class (no hit in the KubeJS jar).
- **Context**: `new (Java.loadClass('net.minecraft.world.level.gameevent.GameEvent$Context'))(null, null)`, made once:
  the record's only constructor (Entity, BlockState). `Context.of(null)` would be ambiguous (of(Entity), of(BlockState)).
- **Holders**: static fields of `Java.loadClass('net.minecraft.world.level.gameevent.GameEvent')` (`BLOCK_CHANGE`,
  `RESONATE_7`, ...; each a `Holder$Reference`), read once at load. `Vec3`: `Java.loadClass('net.minecraft.world.phys.Vec3')`.
- **The override field**: `vibration: 'minecraft:<event>'` takes a vanilla game event (its path upper-cased names the
  field: `minecraft:resonate_7` -> `RESONATE_7`); `vibration: false` emits none. An unknown ID or another namespace warns
  once at load and keeps the shape's default. An explode rule with an override emits it in addition to vanilla's.
- **Where**: at each successful end of `gasApply` (both `return 1`s: the flip and the normal path) and `gasApplyBlock`,
  at the reacting cell; after a successful settle `setBlock` (in the settling block of the cell update) with `FLUID_PLACE`. Never on a 0 or -1
  return. Wrap the emit in try/catch with `gasWarnOnce` so a failing call never breaks a reaction (but note the Rhino
  lesson: an argument-conversion failure can escape a script catch, which is why the call shape above matters).

## Tests
- The stub records game events; each reaction shape emits its mapped event once per firing at the cell; a rule with
  `vibration: false` emits none; nothing is emitted when a reaction doesn't fire.
- A mutant per rule (no emission, wrong event for a shape, emitted twice).

## Docs
gases.md (the shape -> event -> frequency table, the override field), quest-gases.md if it lists effects, a log line.
