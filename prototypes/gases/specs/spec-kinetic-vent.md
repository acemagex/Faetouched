# Spec: a kinetic gas vent on Multiblocked2, written by a generator

Status: approved by the author with the recommended choices (2026-11-21: A keep the id, B torque 4, C Redstone Blocks,
D commit the generated file, E recycle `new.sm` later), then amended the same day from an analyst's spec check against
the installed sources (MBD2 21.1.3, LDLib2 2.2.46.a, KubeJS 2101.7.2, NeoForge 21.1.265, Jade 15.10.6, Create 6.0.10).
The amendments keep the approved design and today's behaviour; they fix what would have broken.

The author's request (2026-11-21): the vent should join the Create shaft network properly, with the placement behaviour
and interactions players expect, and with no machine ever made by hand in MBD2's editor ("Use the node generator route
for machines"). Its shaft faces copy the Create Gearshift's front and back faces. Sources: [MBD2 machine file
format](../../../knowledge/apis/mbd2-file-format.md) and [MBD2 kinetic machines](../../../knowledge/apis/mbd2-kinetic.md)
(b0de599, corrected by this work where the analyst found them wrong); nothing here has been run in game yet, so this
vent is also the first test of those concepts.

## 1. The generator (`tools/mbd2-gen.js`), built

`tools/mbd2-gen.js`, `tools/test-mbd2-gen.js` (58 tests) and `mbd2/README.md`. JSON specs in `mbd2/machines/<name>.json`
(`kind`, `name` = the file name, `definition`; floats `{ "f": n }`, bytes `true`/`false` or `{ "b": n }`) become
uncompressed NBT with the editor's envelope in `minecraft/ldlib2/assets/mbd2/<kind>/<name>.<suffix>`; every rule of the
format concept's "What a generator must validate" is a named error that stops the run before anything is written
(ids, namespaces including the pack's own from `.claude/knowledge.json`, enums, trait types, toggles, renderers and
model files, tags without `#` and confirmed, required and forbidden keys, kind rules). `--check` compares byte for byte;
`--decode` prints any machine file. Decoding the editor-saved `new.sm` and encoding it again gives the same 4083 bytes.
One change from the analyst's finding 2: validation rule "hasUI false unless the machine has a screen" allows `hasUI: true`
(the vent needs it, section 3).

## 2. The vent machine (`mbd2/machines/gas_vent.json`)

- `kind: create_machine`, `id: faetouched:gas_vent` (decision A).
- `kineticMachineSettings`: `isGenerator: false`, `torque: {f: 4}` (decision B: Create's mechanical pump, `mechanical_pump
  = 4.0` in `minecraft/config/create-server.toml`), `frontRotation: FRONT`, `hasBackRotation: true`, `maxRPM: 256`,
  `connectionType: SHAFT`.
- `blockProperties`: `rotationState: NON_Y_AXIS` (KubeJS's cardinal block and MBD2 both use `facing`, so placed vents keep
  theirs), `destroyTime: {f: 3}` and `explosionResistance: {f: 6}` (today's hardness 3, resistance 6), `blockSound` with
  vanilla's copper sounds (today's `SoundType.COPPER`; the sound ids confirmed in the vanilla jar before writing).
- `itemProperties`: the Redstone Blocks tab (decision C; MBD2's default, written explicitly).
- `machineSettings`: `hasUI: true` (section 3), `dropMachineItem: true`, traits in this order:
  1. `{type: "!create_rotation"}`;
  2. `{type: "fluid_tank", name: "gas", tankSize: 1, capacity: 4000, recipeHandlerIO: "NONE", capabilityIO: {internal:
     "BOTH", frontIO: "NONE", backIO: "NONE", leftIO: "BOTH", rightIO: "BOTH", topIO: "BOTH", bottomIO: "BOTH"},
     fluidFilterSettings: {_enable: true, isWhitelist: true, filterTags: ["faetouched:gases"]}}`. `internal` is what Jade
     and any null-side query get. No `fancyRendererSettings`: enabled, it draws the tank's fluid as a translucent cube
     over the vent (`FluidFancyRendererSettings`), and nothing needs client sync (Jade and the tank view read the server).
  3. `{type: "item_slot", name: "view", slotSize: 1, recipeHandlerIO: "NONE", guiIO: "NONE", capabilityIO: all seven
     NONE, itemFilterSettings: {_enable: true, isWhitelist: true}}`: the tank view's screen inventory (section 4). An
     enabled whitelist with empty lists refuses every item (`ItemFilterSettings.matches` returns `!isWhitelist`).
- `recipeLogicSettings: {_enable: false}`, `partSettings: {_enable: false}`; one state (`base`, `children: []`).
- **Look:** static `renderer` = `json_model faetouched:block/gas_vent_kinetic` (written: the vent texture on four faces;
  on north and south, the front and back, the Gearshift's shaft face: `create:block/funnel/andesite_funnel_frame` over an
  inset plate of `create:block/gearbox`, the plate seen through the frame's open middle, as Create builds it).
  `rotationRenderer` = `json_model create:block/shaft` (a full shaft along +Y, which MBD2 turns onto the shaft axis).
- **Name:** `"block.faetouched.gas_vent": "Gas Vent"` in `minecraft/kubejs/assets/faetouched/lang/en_us.json` (KubeJS's
  `displayName` goes with the builder).
- **Known changes no MBD2 setting can avoid:** the vent no longer needs a pickaxe to drop (MBD2 has no tool
  requirement; it stays in `#minecraft:mineable/pickaxe` through a tag script, so a pickaxe still mines it fast), and
  light and sky pass through it (`MBDMachineBlock.propagatesSkylightDown`, `noOcclusion`), which matters only to a gas
  cell directly under a vent in a sky or brightness condition.

## 3. Startup, events and the click

- **Startup script:** remove the vent's KubeJS registration (the `e.create(gasId('gas_vent'), 'cardinal')` chain and its
  comment) entirely: MBD2 registers the block, its item and its block entity type under the same id, and any overlap is
  a duplicate-registration error at startup. KubeJS kept the vent's blockstate, model, lang and self-drop loot table in
  memory only, so they go with it. MBD2 drops the machine item itself (`dropMachineItem`); a `faetouched:blocks/gas_vent`
  loot table must never be added (it would drop two).
- **Tags:** `ServerEvents.tags('block')` adds `faetouched:gas_vent` to `minecraft:mineable/pickaxe`, as KubeJS's
  `tagBlock` did.
- **The tick:** `MBDMachineEvents.onTick('faetouched:gas_vent', e => ...)` in the server script. `onTick` fires every
  server tick (server only); the handler acts when `Number(e.event.machine.getOffsetTimer()) % 10 == 0`
  (`getOffsetTimer` = game time plus a per-block-entity offset), keeping today's one action per 10 ticks. From the
  machine: `getLevel()`, `getPos()`, `getFrontFacing().orElse(null)` (the shaft faces are the front and its opposite),
  `getHolder().getSpeed()` (the vent's own network speed: the neighbour search `gasVentRpm`/`gasVentShaftFaces` goes
  away), `getTraitByName('gas')` (null-checked: a mistyped trait decodes silently to an empty one) and its `storages[0]`
  (an LDLib `FluidStorage`, a NeoForge `FluidTank`).
- **Robustness:** guard every MBD2 binding with `typeof MBDMachineEvents === 'undefined'` (a bare reference to a missing
  binding throws and stops the rest of the file), warn once and skip the vent; wrap each handler in try with
  `gasWarnOnce`.
- **Cancelling MBD2 events from KubeJS:** only `e.event.setCanceled(true)` works. MBD2 registers its handlers without a
  result, so `e.cancel()` throws an exit KubeJS logs as "Event returned result when it's not cancellable" and ignores,
  and a handler's return value is discarded. Never use `e.cancel()` or `return false` in an MBD2 handler.
- **The click (the client-side placement fix kept):** with `hasUI: false`, MBD2's block passes the click on the client,
  which then predicts the held item's use (the ghost block and sound fixed on 2026-11-21 with KubeJS's empty `rightClick`
  callback). So `hasUI: true`: on the client `openUI` answers SUCCESS, as the callback did. On the server, the pack's
  `BlockEvents.rightClicked` still runs first (NeoForge's RightClickBlock precedes block use) and opens the tank view
  and cancels as today; for the clicks it lets through (sneaking with both hands empty, a missing block entity, Create
  deployers), `MBDMachineEvents.onOpenUI('faetouched:gas_vent', e => { e.event.setCanceled(true) })` stops MBD2's
  default machine screen. Only server-side MBD2 events are used (`onTick`, `onOpenUI`): MBD2 posts other events to
  server scripts on the singleplayer client thread too, never on a client of a dedicated server.
- **The release rules don't change** (spec-pump-speed): `gasVentEarn(|RPM|)` and `gasVentLayers` with the carried
  fraction, one layer an action when stopped or unpowered (the author's call, 2026-11-21), the gas's side first (top for
  rising, bottom for sinking), then a side that isn't a shaft face, a 125 mB `FluidStack` drained per placed layer. The
  release step becomes one function taking (level, pos, facing, rpm, tank), which the handler calls and the stub tests
  drive directly.

## 4. The tank view and the rest of the server script

- Two accessors replace every `attachments` read for the vent: `gasTankOf(be)` returns the KubeJS `'tank'` attachment
  for the collector and the `gas` trait's `storages[0]` for the vent (`be.getMetaMachine().getTraitByName('gas')`), and
  `gasViewInv(be, collector)` returns the collector's `'filter'` attachment or the vent's `view` trait storage
  (`getTraitByName('view').storage`, an LDLib `ItemStackTransfer`, a NeoForge `ItemStackHandler`, which KubeJS's
  `openInventoryGUI` accepts and which is the same object for the life of the block entity, so the screen's identity
  checks keep working). Call sites: the tick's view sweep, the tank title in `gasViewOpen`, the orphan pass, the broken
  hook and `gasTankClick` (the analyst listed them; the builder lists what it changed).
- The recipe `faetouched:gases/gas_vent` keeps its ingredients and id; its output id is unchanged.
- No `/gas debug` chamber places a vent; nothing to change there.
- Jade reads the fluid capability with no side, which MBD2 answers through `capabilityIO.internal` (`BOTH`).
- A Create pipe at a shaft face (`NONE`) likely still draws a connection but moves nothing (Create connects to any
  non-null capability, and MBD2 returns an inert handler); accepted.

## 5. Git (decision D)

`.gitignore` re-includes only the generated folder, through the chain git needs under the denied `minecraft/*`:
`!/minecraft/ldlib2/`, `/minecraft/ldlib2/*`, `!/minecraft/ldlib2/assets/`, `/minecraft/ldlib2/assets/*`,
`!/minecraft/ldlib2/assets/mbd2/`, `/minecraft/ldlib2/assets/mbd2/*`, `!/minecraft/ldlib2/assets/mbd2/create_machine/`.
`machine/` (which holds the editor test `new.sm`), `editor_layouts/`, `assets/ldlib2` and `assets/photon` stay out;
checked with `git check-ignore -v`. CLAUDE.md's layout table gains `mbd2/` and the generated folder. Any server or client
pack export must include `minecraft/ldlib2/assets/mbd2/`: the machine's ids are registered from it on both sides.

## 6. Open, the author's call

- **The wrench:** a wrench click without sneaking opens the tank view, as today. Letting `create:wrench` through would let
  it turn the vent (with `hasUI: true` the click no longer opens MBD2's screen); sneaking with a wrench picks the vent up
  and its gas is lost, as with any Create block. Unchanged unless the author asks.
- **E:** recycle `minecraft/ldlib2/assets/mbd2/machine/new.sm` once no test world has `mbd2:new_machine` placed.

## Tests

- Generator: `node tools/test-mbd2-gen.js` (58) plus the vent spec through `node tools/mbd2-gen.js` and `--check`.
- Stub (`prototypes/gases/tests/sim-test5.js`): a fake MBD2 world: `MBDMachineEvents` with `onTick` and `onOpenUI`
  recording handlers per id; a fake machine with `getOffsetTimer`, `getLevel`, `getPos`, `getFrontFacing` (an Optional),
  `getHolder().getSpeed()`, `getTraitByName` (the `gas` trait's `storages[0]` a fake tank whose `drain` throws on a
  number, the `view` trait's `storage` a fake one-slot inventory refusing every item); a fake event whose `e.cancel()`
  records an error (it must never be called) and whose `e.event.setCanceled` records the cancel. Retarget at these fakes,
  with the same numbers, every check that used the KubeJS vent (the analyst's list: tank sides, the block-entity tick
  handlers, the `view:` cases, the slot sides, the rightClick callback, the vent tick through `beHandlers`, the cardinal
  block), and add: the handler acts on every 10th offset tick only; `onOpenUI` cancels with `setCanceled`; no `e.cancel()`
  anywhere; the warn-once skip without `MBDMachineEvents` leaves the rest of the script working; a missing `gas` trait
  warns once and doesn't throw; the startup script no longer registers `gas_vent`; the tag script adds it to
  `minecraft:mineable/pickaxe`. Retire the neighbour-shaft checks with their code.
- Mutants: re-point `mutants-pump.js` and `mutants-view.js` at the new code (replace the `view-no-client-click` mutant
  with ones for `hasUI: true` in the spec and the `onOpenUI` cancel), and add: the handler ignoring the offset timer;
  `e.cancel()` instead of `setCanceled`; the vent reading a neighbour's speed instead of its own; the view inventory
  accepting items. Every mutant caught.
- The full control and nine seeds, as before.

## In game (for the author)

1. Startup: no duplicate-registration error; the log has `Loading machines`; `/give @s faetouched:gas_vent` works; after
   `/emiacc reload --force` it is in EMI.
2. Place it: the front faces you (sneak to stop a neighbouring shaft turning it); the front and back show the Gearshift's
   faces; a shaft or a motor attaches there and the vent's shaft spins with the network; goggles show its stress (4 su per
   RPM).
3. Right-click holding a block: no ghost block and no sound; the 1x1 screen opens, refuses items (shift-click too), and its
   title shows the tank. A bucket click pours nothing. Sneaking with an empty hand opens no MBD2 "Machine UI"; sneaking
   with a block places it.
4. Pipe steam in from a side: the tank fills (Jade shows it); no gas cube is drawn on the vent.
5. Spin it at 0, 128 and 256 RPM: about 1, 5 and 10 layers every 10 ticks; steam out of the top, carbon dioxide out of the
   bottom, a side when that cell is blocked, never the front or back.
6. Breaking it drops exactly one vent, by hand too. A pipe at the front or back: does it draw a connection?
7. A test world with an old vent: it loads, keeps its facing, and its tank is empty.
8. `minecraft/logs/kubejs/server.log` has no gas warnings and no "not cancellable" errors.
