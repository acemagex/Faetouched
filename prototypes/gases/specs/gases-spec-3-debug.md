# Spec 3: `/gas debug`, a test rig built from the tables (B-034)

The author's request (2026-11-18): a `/gas debug` command that spawns a structure of sealed chambers holding separated
gases, reaction setups and permeable setups, each started by breaking one block, for quick unit tests of everything. It
must be future-proof: a new gas or reaction gets its chambers without new rig code.

Builds on the committed gas system: `minecraft/kubejs/server_scripts/faetouched_gases.js` (all rig code goes here, in a
new section near the `/gas` command) and the startup tables (`global.faetouchedGases`, `global.faetouchedGasReactions`).
Project rules: CLAUDE.md, `knowledge/lessons.md`, `.claude/rules/kubejs.md` (hidden methods, ambiguous overloads,
server scripts load twice: no state in script variables that a later command needs; use `server.persistentData` or a
startup `global`). **Prefer no startup-script change** (that needs a game restart): the rig reads the existing tables.

## Commands
- `/gas debug [section]`: builds the rig starting 3 blocks in front of the caller along +X, floor at the caller's feet
  Y. `section` (optional): `solo`, `density`, `mixing`, `reactions`, `permeable` or `all` (default). It overwrites
  whatever is in its box: the chat reply says so and gives the box corners.
- `/gas debug clear`: removes the last rig built in this dimension (fills its box with air, kills its labels). The box is
  saved in `server.persistentData` (per dimension), so clear works after `/reload` and restarts.
- Both need permission level 2, like `/gas`.

## How chambers start: dormant gas and trigger blocks
Gas in the rig is written **dormant**: with `gasWrite` directly, not through `gasAdd`, so it isn't queued. It moves only
when woken. Two kinds of start:
- **Divider chambers** (movement, density, mixing, permeable): compartments separated by a divider of
  `minecraft:red_stained_glass` (confirm ID). Breaking one divider block fires `BlockEvents.broken`, which already wakes
  the 3x3x3 around it, and the opening lets the gases meet.
- **Contact chambers** (reactions): the gas already touches its partner, dormant. A **trigger block** of
  `minecraft:red_concrete` (confirm) sits on a corner edge of the shell, touching the gas cell only by a corner, so
  breaking it wakes the gas (the 3x3x3 wake reaches diagonally) without opening the chamber: the diagonal-rise rule needs
  a passable side cell, so no gas escapes through that corner. Note for the author (chat reply): random ticks also wake
  dormant gas (about 68 s on average), so for timing tests run `/gamerule randomTickSpeed 0`.
Shell: `minecraft:glass` walls and roof (so the gas is visible), `minecraft:smooth_stone` floor (confirm IDs). Chambers
stand 2 blocks apart. Labels: one `minecraft:text_display` entity above each chamber, summoned with
`level.runCommandSilent(...)` (KubeJS `kjs$runCommandSilent`; confirm), tagged `faetouched_gas_debug`, text like
"steam / hydrogen: density" (billboard center). Clear kills `@e[tag=faetouched_gas_debug]` inside the box.
Also print a chat legend: one line per chamber with its label and what to break.

## Sections, all generated from the tables
Let `GASES` be the parsed table (already in the server script) in table order.
1. **solo** (one per gas): interior 3x3, height 7: a 3-high compartment full of the gas (8 layers per cell) on the
   gas's behind side (bottom for rising, top for sinking), a 1-high divider layer, a 3-high empty compartment. Tests
   rising/sinking, spreading through a hole, settling, the down/up models.
2. **density** (one per unordered pair of different gases): same column; the **lighter** gas (lower density) in the
   lower compartment, the **heavier** in the upper, both full; divider between. Breaking a divider block shows the swap
   through the hole and the final layering (the lighter ends on top). Covers rising+rising, sinking+sinking and
   rising+sinking pairs alike (15 chambers for six gases).
3. **mixing** (one per pair whose mixing chance is above 0: same direction and |density difference| < GAS_MIX_RANGE,
   computed with the script's own constants so it follows any change): interior 7 long x 3 wide x 2 high, two 3-long
   compartments side by side, a vertical divider wall (3 wide x 2 high) between, both full.
4. **reactions** (one per rule in the reaction table): a contact chamber, interior a 1-high, 1-wide tunnel: the gas in
   one cell (full, 8 layers, dormant), its partner in the next cell, and for gas-gas rules the second gas full in that
   cell. The partner comes from the rule: if `with` names a block or fluid by **ID**, that; if by **tag**, the rule's new
   optional field `test` (e.g. `test: { block: 'minecraft:ice' }`, `{ block: 'minecraft:fire', floor:
   'minecraft:netherrack' }`, `{ block: 'minecraft:campfire' }` (lit by default), `{ fluid: 'minecraft:lava' }`). A
   rule with a tag and no `test` gets no chamber and a chat warning naming the rule. Fluids: place the source block
   (`Fluid.getType(id).defaultFluidState().createLegacyBlock()`, as R1's result already does). `floor` replaces the shell
   block under the partner. For a `with` list, use its first entry (or `test`).
   Test partners live in a `GAS_DEBUG_TEST_PARTNERS` map in the server script, keyed by rule id (R1 ice, R2 fire on
   netherrack, R3 a water source, and any other tag rule), so the rig works at once after `/reload` with no startup
   change. A rule's own `test` field, if the startup table ever gains one, overrides the map.
   Plus one **chain** chamber: a 3x1x3 pocket of full hydrogen with fire on netherrack at one corner, for R2's chain and
   the 2-per-tick cap. Put reaction chambers 6 blocks apart (R2 breaks blocks like TNT, up to strength 4).
5. **permeable**: columns like solo (interior 3x3): gas compartment 2 high, divider, then k layers of a permeable block,
   then a 2-high empty compartment, roof. Built from a config list at the top of the rig section:
   `GAS_DEBUG_PERMEABLE = [ ['minecraft:oak_leaves', {persistent:'true'}, [1,2,3]], ['minecraft:oak_fence', {}, [1]],
   ['minecraft:iron_bars', {}, [1]], ['minecraft:chain', {}, [1]], ['minecraft:glass_pane', {}, [1]] ]` (block, state
   properties, thicknesses), each for the first rising gas and the first sinking gas in the table (mirrored for sinking).
   Expect: 1 and 2 thick pass, 3 holds. Skip scaffolding (it can fall).
Block states with properties: use KubeJS's `LevelBlock.set(id, properties)` (confirm the signature in the jar) rather
than `setValue` from JS.

## Layout
Sections in rows along +X, one row per section, rows 3 blocks apart along +Z. Build everything in one command call
(a few thousand setBlock calls are fine), with setBlock flags 2 (no neighbour updates: keeps leaves, fences and
dividers from reacting while building), then write the gases last.

## Future-proofing (the point of the request)
- Solo, density, mixing and permeable chambers come from `GASES` and the constants: a new gas in the startup table gets
  its chambers on the next restart with no rig change.
- Reaction chambers come from the reaction table; a new rule needs a test partner only when `with` is a tag.
- All rig constants (sizes, blocks, the permeable list, the partner map) sit together at the top of the rig section with
  a comment saying how to extend them.

## Tests
- Extend the stub test (copy `scratchpad/main-gases/sim-test2.js` into `scratchpad/builder-gases3/`): build the rig in
  the fake level; check every chamber is sealed (no gas moves for 2000 ticks before anything is broken, random ticks
  off in the stub); breaking a divider in a density chamber ends with the lighter gas on top and mass conserved;
  breaking a reaction trigger fires its rule; the leaves-3 chamber holds; `clear` leaves only air and kills the labels;
  adding a seventh gas to the test's table adds its chambers (count check). Add a control.
- List the API calls only the game can confirm.

## Docs
- `knowledge/systems/gases.md`: a short "Testing in game" section on `/gas debug`, its sections, the randomTickSpeed
  note, and how to extend it. One log.md line. now.md: the gases item mentions `/gas debug`.
