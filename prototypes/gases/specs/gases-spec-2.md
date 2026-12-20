# Spec 2: dense gases, density, mixing, permeable blocks, reactions (B-034, second slice)

Builds on the committed first slice (read it first): `minecraft/kubejs/startup_scripts/faetouched_gases.js`,
`minecraft/kubejs/server_scripts/faetouched_gases.js`, `knowledge/systems/gases.md`, and spec 1 (`gases-spec.md` in this
folder, whose "Changes after the analyst's check" still hold). Project rules: the pack's CLAUDE.md, `knowledge/lessons.md`,
`.claude/rules/kubejs.md` (KubeJS hides `Level.getGameTime()`/`dimension()`; Rhino ambiguous overloads: never
`pos.relative(dir, n)`; server scripts load twice, so shared state lives on startup-made `global`).

## Author's decisions (2026-11-18)
- Dense gases pool forever; the only loss is falling out of the world (a failsafe).
- Three dense gases and two more useful light gases, each with a different density; density is also the flow rate.
- Mixing if possible. A set of reactions that test different situations.
- Asked: can gas pass through a list of blocks, or settle inside one like waterlogging? (Answer in "Permeable blocks".)

## Gas table (startup), six gases
`density` drives everything: sign = direction (negative rises, positive sinks), magnitude = speed (`interval` derived,
see below) and layering (swaps). The fluid's `FluidType` density is the same number.

| key | name | density | dir | interval | tint | light | entity effect (in the cloud) | notes |
|---|---|---|---|---|---|---|---|---|
| steam | Steam | -1000 | +1 | 2 | 0xE8EEF2 | 0 | none | existing |
| hydrogen | Hydrogen | -3000 | +1 | 1 | 0xF4F8FF | 0 | none | flammable (reaction R2) |
| glimmermist | Glimmermist | -300 | +1 | 4 | 0xC9A7FF | 0.5 (block light 7) | glowing 10 s | fae; slow, lingers |
| bog_miasma | Bog Miasma | +400 | -1 | 4 | 0x6B8F3A | 0 | nausea 8 s, poison I 4 s | fae; slow, creeps |
| carbon_dioxide | Carbon Dioxide | +1500 | -1 | 2 | 0xB8BCC0 | 0 | slowness I 6 s, weakness I 6 s | pools in pits |
| chlorine | Chlorine | +3000 | -1 | 1 | 0xD8E85A | 0 | poison II 4 s | heaviest; reactions R3, R4 |

Interval: `max(1, round(3000 / |density|))` clamped to 1..8 gives 1, 3, 10->8... so store `interval` explicitly as in
the table (it is the author-facing "flow rate") and keep the formula only as a comment.
Ceilings: rising gases dissipate at Y 192 (Nether 120) as now. Dense gases have no floor limit; **failsafe**: a dense gas
whose cell ahead (below) is outside the build height and is not blocked (the bottom row is air: void worlds, the End's
void) loses all its layers.
Entity effects: in the startup block builder's `entityInside`, apply each effect only to living entities that don't
already have it with >1 s left, so it doesn't fire every tick. Confirm the KubeJS 7 potion API in the jar.
All six get a fluid `faetouched:<key>` (noBlock, noBucket, `thin`, tint, density, temperature: steam 373, others 293),
a cloud block `faetouched:<key>_cloud`, a blockstate and membership in fluid tag `faetouched:gases`.

## Look for dense gases
Eight upright models `faetouched:block/gas_layer_down_1..8`: element from [0,0,0] to [16,2n,16], `tintindex 0`,
texture `faetouched:block/gas`, `particle` texture, cullface on down and sides, on up only in `_8`. Blockstates pick
`up` or `down` models by the gas's direction. Add the eight model IDs to `reference/dumps/extra-ids.txt`.

## Density: vertical swaps (stratification)
New step before rising, in `gasUpdate` for cell p (gas g): look at the cell ahead q. If q holds a **different gas h** and
g should pass h in g's direction (rising g: `density(g) < density(h)`; sinking g: `density(g) > density(h)`), **swap**
p and q (both states, layers included). Swap writes: write q first with g's state, then p with h's state; if the second
write fails, restore q (log a warning). Requeue both, plus neighbours, as for a move. Terminates: each swap strictly
lowers sum(density * y) over the swapped pair. Mass conserved (whole cells exchange). Also wake the swapped cells'
neighbours of other gases.

## Mixing (block-scale)
A cell holds one gas (a cell holding two would need a state per pair: not viable). Mixing is cell exchange:
- When a cell p is updated and did **not** move (would settle), and a horizontal neighbour n holds a **different gas**
  of the **same direction**, swap p and n with chance `GAS_MIX_CHANCE * (1 - |d(g) - d(h)| / GAS_MIX_RANGE)`
  (constants: chance 0.25, range 2000; no swap at or beyond the range).
- A mixing swap does **not** requeue either cell (so settled gas stays free); it happens only while gas is active.
  Result: two gases released together interleave into a patchwork that keeps moving as one cloud; very different
  densities don't mix and instead stratify through the vertical swaps.
- Gases of opposite directions never mix sideways (they block, as now).

## Permeable blocks (the author's question)
**Pass-through: viable and in this slice.** A block tag `faetouched:gas_permeable` (pack-defined) lists blocks gas moves
through: start with `#minecraft:leaves`, `#minecraft:fences`, `minecraft:iron_bars`, `minecraft:chain`,
`minecraft:scaffolding`, glass panes (confirm a tag such as `#c:glass_panes` in `reference/dumps/tag-names.txt`, else list
`minecraft:glass_pane`), each ID or tag confirmed in the dumps. `gasCell` returns `GAS_PERMEABLE` for them.
In the straight moves only (rise/sink, swaps excluded, and the sideways spread), a permeable target is skipped over:
look further in the same direction through up to `GAS_PERMEABLE_REACH = 2` permeable cells; if the first non-permeable
cell beyond has room, the gas moves there in one step. More than 2 thick, or nothing with room beyond: blocked. Diagonal
rise, slope search and the escape rule treat permeable cells as blocked (keeps them simple).
**Settling inside a block (like waterlogging): not in this slice.** KubeJS can't add a gas property to vanilla blocks, so
a gas "inside" a fence would have to live in script-side saved data (e.g. `server.persistentData`) with no block state
to render (particles at most), and every rule would need to read two stores. Recorded in the concept as an option with
that cost; no code.

## Reactions (table in startup, engine in server)
`global.faetouchedGasReactions`: a list of rules. Fields:
- `gas`: the reacting gas key. `with`: one of `{ gas: key }`, `{ block: id or '#tag' }`, `{ fluid: id or '#tag' }`
  (a fluid *source or flowing* block in a neighbouring cell; use its FluidState).
- `minLayers` (default 1), `chance` per check (default 1).
- `consume`: layers of the reacting gas used (number or 'all'); for gas-gas also `consumeOther`.
- `result` (optional): `{ gas: key, layers: n }` placed into the reacting cell (n <= consumed, mass may drop, never rise
  unless the rule says so), `{ block: id }` placed in the reacting cell when it empties, `{ fluid: id }` placed as a source
  in the reacting cell (requires `minLayers: 8`, `consume: 8`).
- `effect` (optional): `{ type: 'explode', powerPerLayer, maxPower, fire }`, `{ type: 'particles', particle, count }`,
  `{ type: 'sound', sound }`.
Engine: in `gasUpdate`, after the move steps, if the cell still holds gas, check the reacting gas's rules against its
6 neighbours (index rules by gas key at load). Apply the first that fires. A chance-based rule whose partner is present but
didn't fire requeues the cell at its interval (so contact keeps checking); once no partner is adjacent, the cell can
settle. Block/fluid placements wake the 3x3x3 around. Explosions go through KubeJS (`level.explode` /
`kjs$explode` with ExplosionProperties: confirm), and `LevelEvents.afterExplosion` already wakes gas around, so a hydrogen
cloud burns through as a chain.

Test reactions (each checks a different path):
| id | situation tested | rule |
|---|---|---|
| R1 condensation | gas + block, threshold, gas -> fluid | steam with 8 layers touching `#minecraft:ice` -> water source in the steam's cell (consume 8) |
| R2 ignition | gas + block, effect, chain | hydrogen touching `#minecraft:fire`, `minecraft:lava`, `#minecraft:campfires` (confirm tags) -> explode, power 0.5 per layer, max 4, fire true, consume all |
| R3 dissolving | gas + fluid, chance, consumption with no product | chlorine touching water (fluid `minecraft:water`) -> consume 1, chance 0.2, no result |
| R4 annihilation | gas + gas, both consumed, no product, particles | chlorine touching hydrogen -> consume 1 of each, chance 0.5, particles (a smoke particle; confirm its ID) |
| R5 souring | gas + gas, transform one, layers 1:1 | glimmermist touching bog_miasma -> the glimmermist cell becomes bog_miasma with the same layers, chance 0.1 |

All IDs (tags, particles, sounds, fluids) must be confirmed in `reference/dumps` or added to `extra-ids.txt` with a
source.

## Commands and tests
- `/gas <layers> [gas]` already exists; dense gases placed 3 blocks above the caller fall, which is fine.
- Extend the stub test (`builder-gases/sim-test.js` copy in `main-gases/sim-test-diag.js`, which also has diagonal tests)
  with: a dense gas pooling and conserving mass in a pit; the void failsafe; stratification (steam under CO2 in a sealed
  column ends above it, mass conserved, settles); mixing of steam + hydrogen? (opposite... both rising: they interleave,
  conserve mass, settle); a permeable roof of leaves (rises through 1-2 thick, blocked at 3); each reaction once.
  Include a control: a deliberately broken copy must fail.

## Files
Edit the two gas scripts; add 8 models + 5 blockstates; extend `gases.md` (draft) and the log; extra-ids lines;
the fluid tag gains the new fluids automatically (built from the table). Placeholder textures: none new (all clouds
share `gas`).

## Changes after the analyst's check (override anything above; analyst's model: analyst-gases2/sim2.js)
1. Update order: ceiling/failsafe -> reactions -> vertical swap -> straight/diagonal/spread/slope -> mixing. A reaction that
   fires ends the update: requeue p if gas remains; wake the neighbours of every changed cell (and the ring behind if a cell
   emptied). Retry requeue only when minLayers is met, a partner is present and the roll failed: delay max(interval, 10);
   no mixing in that update.
2. Moves also wake the filled cells' neighbours (not only the source's), so arriving gas meets settled partners at once.
3. Mixing: at most one swap per update, and it requeues both cells (the no-requeue version left stale inversions).
   Mixable pairs at range 2000: steam-glimmermist, bog_miasma-carbon_dioxide, carbon_dioxide-chlorine. Tests: steam +
   glimmermist mixing; hydrogen under steam stratifying.
4. Gas-gas rules are indexed under both gases. `with` may be a list. Rule fields: R5 `consume: 'all', result: { gas,
   layers: 'same' }`; R3 `{ fluid: '#minecraft:water' }`; R2 partners `#minecraft:fire`, lit `#minecraft:campfires`
   (state `lit=true`), `{ fluid: '#minecraft:lava' }`.
5. R2: consume first, then `level.explode(cx, cy, cz, { strength, causesFire, mode })` at the cell centre, mode set
   explicitly; at most 2 ignitions per tick (defer the rest without consuming). Chain: `LevelEvents.afterExplosion`
   ignites hydrogen cells at the affected positions (each counts against the per-tick cap). Clouds get `resistance(0)`.
6. R1 is skipped in ultraWarm dimensions (no water in the Nether).
7. Cut from this slice: the `sound` effect and the `{ block }` result.
8. Failsafe: `g.dir < 0 && level.isOutsideBuildHeight(gasAhead(g, p))` -> remove the layers.
9. Every move is mirrored for sinking gases. The vent releases on the gas's ahead side first, then the sides.
10. Permeable: tag defined in `ServerEvents.tags('block')`: `#minecraft:leaves`, `#minecraft:fences`, `#c:chains`,
    `minecraft:iron_bars`, `minecraft:scaffolding` (glass panes: the author's call). Cache the permeable test per BlockState.
11. entityInside: skip the client and non-living entities; refresh an effect at <= 40 ticks left; amplifier I = 0,
    II = 1; cache the effect Holders.
12. extra-ids.txt lines: `faetouched:gas_permeable`, the eight down models, the particle(s) used (client jar
    `assets/minecraft/particles/*.json`), the five effects (`en_us.json` `effect.minecraft.*`).

## The author's answers (2026-11-18, override the above)
- R5 spreads through a connected glimmermist cloud (as specified: its product triggers it again).
- Glass panes leak: add `#c:glass_panes` (confirmed in tags.txt) to `faetouched:gas_permeable`.
- R2 explosions break blocks like TNT: `mode` that destroys blocks (confirm the ExplosionProperties mode name for block
  damage in the KubeJS jar), strength 0.5 per layer, max 4, causesFire true; the 2-ignitions-per-tick cap stays.
