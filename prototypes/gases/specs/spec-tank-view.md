# Spec: right-click to view a gas vent's or collector's contents (B-034, the author's answers, 2026-11-21)

The author wants to right-click the gas vent and the gas collector and see what is inside: the gas tank (which gas, its
amount in mB and in layers) and the gas filter, if one is in. This spec designs it; nothing is built. Every API claim is
marked **[confirmed: what was read]** or **[unconfirmed]**. Jars read: `kubejs-neoforge-2101.7.2-build.377.jar` (KubeJS
2101.7.2, the installed version in `reference/modlist.csv`) with `node tools/jar.js class` and `grep`.

## As built (2026-11-21)

Built from this spec after the pump-speed commit (`cce1d67`). The builder's checks and the review settled the open points and
changed the things below; the spec below is kept as written, and [gases](../../../knowledge/systems/gases.md) describes what the game runs.

- **The vent gets the fallback, not the empty handler.** `KubeJSMenu`'s constructor adds no slots at all when the inventory
  has none, the player's slots included, so a 0 x 0 screen would show an empty player inventory **[confirmed:
  `KubeJSMenu.<init>`, the `getSlots() <= 0` branch]**. The vent has a `view` attachment, one slot with the predicate `st => false` (not `ItemPredicate.NONE`, which
  goes through KubeJS's Ingredient path and caches the item list while blocks register: the second review),
  on the bottom face only, opened at 1 x 1. The client always draws vanilla's chest background at 176 px with `h` rows
  (`KubeJSScreen` ignores the menu's width), so both screens show a row of slot outlines with one real slot in the middle.
- **`closeContainer` is `closeMenu`** in scripts (`@RemapForJS("closeMenu")` on `PlayerMixin.closeContainer`, read with
  `javap -v`). The script calls `closeMenu()`, falling back to `closeContainer()` with a warning.
- **The slot is read and written through `stacks()`.** `InventoryAttachment$Wrapped` has `getStackInSlot`, `setStackInSlot`,
  `insertItem` and `extractItem` twice for scripts (`ItemStackHandler`'s and `InventoryKJS`'s `kjs$` copies), and whether
  Rhino merges the pairs wasn't settled. `stacks()` exists only on that class, and the script saves the block entity after a
  write, since `stacks().set` fires no change event. The swap gives back the slot's own stack.
- **No viewer map.** Each block's tick, and its break, walk the server's players (`level.getServer()`) and close those whose
  open menu's `guiData.inventory` is that block's slot. That needs no state to keep or clean up.
- **The side set is a `HashSet`** filled with `add`, not `EnumSet.of`. **The filter slot's predicate is a function**
  (`st => String(st.id) == '<imprinted filter>'`), not the ID string this spec planned. `ItemPredicate.wrap` reads a string
  through the item registry at once, `blockEntity(...)` runs inside the block registry event, and blocks register before
  items, so the filter item doesn't exist yet and the startup script would throw (the reviewer found it, read in the jars;
  the first build had the string). `ItemStackHandler` and `java.util` pass the class filter, but the empty handler isn't
  needed now.
- **Item use is cancelled after a screen opens.** These blocks have no client-side right-click, so the client still sends an
  item use after the block click (a bucket would pour, a pearl fly). An untargeted `ItemEvents.rightClicked` cancels any
  item use by a player who opened a gas screen in the same tick or the one before.
- **After the author's in-game test (2026-11-21)**: the screens, hoppers and funnels work. A held block made the placement
  sound with nothing placed: the client predicted the placement, since a KubeJS block with no `rightClick` callback passes
  the click on the client. Both blocks now have an empty `.rightClick(e => {})`, which makes `BasicKubeBlock.useItemOn`
  answer `SUCCESS` on both sides **[confirmed in the jar]**. A Create drill breaking an open block left the screen open
  (no player break, and the block's tick stops with it). Now `gasViewOpen` records the slot, dimension and position, and a
  server-tick sweep every 5 ticks closes a screen whose block is gone or replaced. Its review added three guards: the sweep
  closes without reading the block when the player is in another dimension, more than 8 blocks away, or the chunk isn't
  loaded (a read would load it every pass); records are forgotten on logout; and fake players (deployers, which share their
  owner's UUID) get no screen.
- **Known gap:** rebuilding `/gas debug fans` over filtered collectors drops their filters as items (the old data key just
  vanished).
- Titles: under one layer reads `under a layer` (e.g. `20 mB (under a layer)`), and a fluid that isn't a known gas reads
  `unknown gas`.

## What the blocks hold today

- **Tank**: both blocks register `be.fluidTank('tank', Direction.EMPTY_SET, 4000, '#faetouched:gases')`, so a 4,000 mB
  tank (32 layers of 125 mB) that takes only gas fluids, served on every side and on the null side (Jade asks with
  null). Scripts read it as `be.attachments.get('tank')` (`getFluid()`, `drain(...)`). **[confirmed:
  `startup_scripts/faetouched_gases.js` lines 680-704; server script lines 1786, 1832, 2087; `GAS_LAYER_MB = 125` at
  line 44]**
- **Filter**: **only the collector** takes one, and it is **not an item in a slot**. It is a gas key in the block
  entity's data, `faetouched_gas_filter: '<key>'` (`GAS_FILTER_BE_KEY`), read by `gasFilterOf(be)`. Putting an imprinted
  filter in writes the key and shrinks the held stack; taking it out (sneak, empty main hand) removes the key and gives a
  new stack made by `gasFilterStack(key)`; breaking the collector pops one made the same way (`gasCollectorBroken`).
  **[confirmed: server script lines 2066-2073, 2311-2446, 1735-1741]** The vent ignores filters (spec-fans-pumps,
  "Filters only go in collectors"). The brief said fcf88e2 gave vents filters too; the code says no, so this spec treats
  the vent as tank-only (question 1).
- Right-clicks are already handled in one `BlockEvents.rightClicked` handler: the collector's filter clicks first, then
  blank-filter imprinting. `gasFilterTurn` lets a player act once a tick (both hands fire). **[confirmed: lines 2438-2445]**

## What KubeJS 2101.7 offers (read in the jar)

### A. KubeJS's chest GUI: `player.openChestGUI(title, rows, data => ...)`
- `ServerPlayerKJS.kjs$openChestGUI(Component, int, Consumer<ChestMenuData>)`, rows clamped to 1-6. A `ChestMenuData`
  has `slot(x, y, fn)`, `button(x, y, stack, name, fn)`, `anyClicked`, `inventoryClicked`, `closed`, `mouseItem` and
  `sync()`; each `ChestMenuSlot` has `setItem`, `setLeftClicked`, `setRightClicked`, `setShiftLeftClicked` and so on.
  Its slots are pictures plus click callbacks, not storage. **[confirmed: `ServerPlayerKJS`, `gui/chest/ChestMenuData`,
  `ChestMenuSlot`, `ChestMenuClickEvent`]**
- **It empties the player's own inventory while open.** Before opening (unless a chest GUI is already open) it calls
  `kjs$captureInventory(true)`: every stack of `Inventory.items` (the 36 main slots, not armour or off-hand) is set to
  empty, copied into a `SimpleContainer` that the GUI shows as the player rows, and kept in the server's
  `kjs$restoreInventories` map by UUID. **[confirmed: `ServerPlayerKJS.kjs$captureInventory`, bytecode offsets 0-143]**
  The items come back each server tick for any player whose open menu is no longer a `CustomChestMenu`, and on logout;
  the map is saved with the level as `__restore_inventories` and read back at server start; item pickup is blocked
  while it is open. **[confirmed: `KubeJSPlayerEventHandler` (server tick and `loggedOut` call
  `kjs$restoreCapturedInventory`), `KubeJSServerEventHandler.serverBeforeStart` / `serverLevelSaved`,
  `preventPickupDuringChestGUI`]**
- `CustomChestMenu.stillValid` always returns true (it never closes by distance or when the block goes).
  **[confirmed: bytecode `iconst_1; ireturn`]**
- Clicks on the player rows go to vanilla's `AbstractContainerMenu.clicked` on the captured copy; clicks on GUI slots go
  to the slot's handlers. **[confirmed: `CustomChestMenu.clicked`]**
- Showing a fluid: only as an item picture with a name and lore (no fluid gauge). The pack has no gas bucket items
  (`reference/dumps/item.txt` holds `faetouched:moonwater_bucket` but no gas buckets) **[confirmed]**, so the gas would
  be shown by an imprinted filter stack named for it, or a vanilla stand-in (`minecraft:glass_bottle`, confirmed in the
  dump).
- **Risk**: a player who dies with the GUI open drops nothing (their items list is empty) and gets everything back
  after respawning, from the tick restore. Gas clouds hurt players, so this is a real way to keep an inventory through
  death. **[unconfirmed in game; follows from the bytecode above]** A server crash between the capture and the next
  level save would lose those items. **[unconfirmed; follows from the save timing]**

### B. A real slot: an inventory attachment plus `player.openInventoryGUI(inv, title, w, h)`
- `be.inventory(id, sides, width, height, itemPredicate)` exists on the block entity builder, beside `fluidTank`.
  **[confirmed: `BlockEntityAttachmentHandler.inventory(String, Set<Direction>, int, int, ItemPredicate)`]** Its handler,
  `InventoryAttachment$Wrapped`, is a NeoForge `ItemStackHandler` that implements `InventoryKJS`; `isItemValid` tests
  the predicate, and one of its methods calls `KubeBlockEntity.save()` (most likely `onContentsChanged`: the builder
  checks). **[confirmed: `InventoryAttachment$Wrapped`]** It serializes with the block entity. **[confirmed:
  `InventoryAttachment.serialize` / `deserialize`]**
- When the block is removed, `InventoryAttachment.onRemove` drops the slot's contents with
  `Containers.dropContents(level, pos, stacks)`. **[confirmed: `InventoryAttachment.onRemove`]** Vanilla's
  `dropContents` splits each stack into item entities until it is empty, so the list ends empty. **[unconfirmed here:
  from memory of vanilla; the builder reads `Containers` in the vanilla jar]**
- **Sides**: an attachment with an empty side set is served on every side and the null side; any other set is served
  only on its sides. There is **no way to serve no side**. **[confirmed: `KubeJSModEventHandler$KubeEntityCapabilityProvider.getCapability`:
  `directions().isEmpty()` or `directions().contains(side)`]** So hoppers, Create funnels and chutes can reach the slot:
  insert (only what the predicate allows) and extract. **[unconfirmed in game]** A set that isn't empty is never served
  on the null side, so Jade, which asks with null, can't see such a slot. **[confirmed: same method]**
- Ready-made side sets: `Direction.ALL_SET` and `Direction.EMPTY_SET` only, both `EnumSet<Direction>`; single sides are
  `Direction.UP`, `Direction.DOWN` and so on. A top-and-bottom set has to be built, for example
  `Java.loadClass('java.util.EnumSet')` with `of(Direction.UP, Direction.DOWN)`. **[confirmed: the fields of
  `plugin/builtin/wrapper/DirectionWrapper`; whether Rhino picks `EnumSet.of(E, E)` over `of(E, E...)` without an
  ambiguity error is unconfirmed, so the builder checks it, or builds the set with `noneOf` plus `add`]**
- `ItemPredicate.NONE` and `ItemPredicate.ALL` exist. **[confirmed: `item/ItemPredicate`]**
- `ServerPlayerKJS.kjs$openInventoryGUI(InventoryKJS, Component, int, int)` checks that width x height holds the
  inventory, then opens KubeJS's own registered menu (`KubeJSMenu`, `KubeJSMenus.MENU`, screen `KubeJSScreen`) showing
  the inventory's real slots above the player's real inventory. **It does not capture the player's inventory.**
  **[confirmed: `ServerPlayerKJS` (it calls `kjs$openChestGUI(Consumer<KubeJSGUI>)`, not the chest one), `KubeJSMenu`,
  `KubeJSGUI` (fields `inventory`, `playerSlotsX/Y`)]** Its slots (`InventoryKJSSlot`) go through `isItemValid` and
  `extractItem`, so the predicate holds in the screen too; shift-click moves between the two inventories.
  **[confirmed: `InventoryKJSSlot.mayPlace` / `mayPickup`, `KubeJSMenu.quickMoveStack`]**
- `KubeJSMenu.stillValid` also always returns true. **[confirmed]**
- The screen's size follows the inventory: `KubeJSGUI.setInventory` sets the height to 114 + 18 per inventory row and
  puts the player's slots below. `KubeJSScreen` draws `containerRows` rows from the GUI data. **[confirmed:
  `KubeJSGUI.setInventory`, `KubeJSScreen` constructor and `renderBg`]** An inventory with **0 slots** should give a
  screen that is just the title over the player's inventory; `openInventoryGUI`'s size check passes at 0 x 0. Whether it
  draws cleanly at 0 rows is **[unconfirmed: look in game]**. Any NeoForge `IItemHandler` is an `InventoryKJS` (KubeJS's
  `IItemHandlerMixin`) **[confirmed: the mixin's presence; its methods weren't read]**, so a script can pass a
  throwaway `ItemStackHandler(0)` (`Java.loadClass('net.neoforged.neoforge.items.ItemStackHandler')`) that no hopper
  or pipe can reach, because it isn't attached to the block. **[unconfirmed: that KubeJS's class filter allows loading
  it; the script already loads `java.util` classes this way]**
- Showing a fluid: the menu has item slots only; the gas goes in the **title** text, fixed when the screen opens.
  **[confirmed that `KubeJSGUI` has no fluid field; that `KubeJSScreen` draws the title is unconfirmed]**
- Jade: Jade's item storage display would likely show the filter slot too. **[unconfirmed]**

### C. A readout: `player.setStatusMessage(Text)` (action bar) or `player.tell(Text)` (chat)
- `kjs$setStatusMessage(Component)` is on every player and the gas script already uses it. **[confirmed:
  `PlayerKJS`; server script line 2403]** No menu, no items moved, nothing to duplicate.

### Other mods
- Nothing found that gives a KubeJS block a fluid screen. Create's goggle tooltips need a Java interface on the block
  entity (`IHaveGoggleInformation`), which a KubeJS block can't implement. **[unconfirmed: no jar was searched for this;
  a researcher pass can confirm if wanted]** Jade already shows both tanks (spec-bleach-replace-jade, part 3).

## The options compared

| | A. Chest GUI | B. Real slot + KubeJS menu | C. Action-bar readout |
|---|---|---|---|
| Shows gas, mB, layers | yes, as an item's name and lore | yes, in the title | yes, as text |
| Shows the filter | as a picture | as the real item | as text |
| Change the filter in the screen | by click callbacks over `mouseItem` (hand-written swap logic) | yes, vanilla slot rules | no (the current hand clicks stay) |
| Duplication or loss | swap logic is ours to get right; the death and crash risks above | vanilla slot code; one gap, a player putting an item into a broken block's open screen (fixed below) | none |
| Two players at once | each sees a copy, which goes stale; both can try to take the one filter (we must re-check the data on every click) | both see the same handler, server-side | n/a |
| Hoppers and Create | unaffected (the filter stays data) | can insert and extract filters (no side can be closed) | unaffected |
| Changes to the filter storage | none | the data key becomes a slot: `gasFilterOf`, the click handler and the break drop change, and old collectors migrate | none |
| Cost | medium-high | medium | low |

## The author's answers (2026-11-21)

- "The vent shouldn't get a filter, but should get an inventory screen that just lets you see the internal 'fluid'
  (gas) inventory, like the collector will have."
- "Hoppers and funnels should be able to reach the filter slot from the top or bottom."
- "The screen should open with any item unless sneaking."
- "A title fixed at opening is fine."
- Option B for both blocks follows from these: a real filter slot on the collector, and the same screen on the vent
  with no slot.

## Design

**Both blocks** open KubeJS's inventory screen (`player.openInventoryGUI`), with the tank's reading in the title, fixed
when the screen opens. The **collector's** screen has one real slot, the filter, backed by an inventory attachment that
hoppers and funnels reach from the top and bottom only. The **vent's** screen has no slot: it is the title over the
player's inventory, from a throwaway empty handler that nothing else can reach. Neither screen touches the player's own
inventory (KubeJS's chest GUI, which empties it while open, is not used).

## Behaviour

All of it in the existing `BlockEvents.rightClicked` handler, once a tick per player (`gasFilterTurn`). Clicks act on
the main hand's event; an off-hand event in a tick where the player already acted this way is cancelled too, and
otherwise left alone.

### Right-click rules (collector and vent)

Checked in this order; the first that applies wins, and the click is cancelled (`e.cancel()`) whenever one of them acts.

| # | Player | Main hand | Collector | Vent |
|---|---|---|---|---|
| 1 | any | imprinted filter | puts it in, swapping out the old one (as today, through the slot) | rule 4 |
| 2 | sneaking | empty | takes the filter out (as today, through the slot); with none, nothing | nothing |
| 3 | sneaking | any item | nothing from the script: vanilla goes on (placing a block, using the item) | same |
| 4 | not sneaking | blank filter | tries to imprint (as today); if it took no layer, rule 5 | same |
| 5 | not sneaking | anything, or empty | opens the screen | opens the screen |

- Rule 5 means placing a block against either block (a Create pipe, a cogwheel) now needs sneaking, as with chests.
- On the vent, rule 1 falls through to rule 4's place in the order, and an imprinted filter isn't a blank one, so it
  ends at rule 5 (the screen opens; the filter stays in the hand).

### Gas collector
- **Storage**: `be.inventory('filter', <UP and DOWN>, 1, 1, '<imprinted filter>')` in the startup script, beside the
  tank. The side set is an `EnumSet` of `Direction.UP` and `Direction.DOWN` (see section B for how to build it). The
  predicate takes only `faetouched:gas_filter_imprinted` (confirmed in `reference/dumps/extra-ids.txt`); the ID string
  as the `ItemPredicate` goes through `ItemPredicate.wrap` **[confirmed that `wrap(Context, Object)` exists;
  that it accepts a plain ID string is unconfirmed: the builder checks]**. A filter whose key names no known gas can
  sit in the slot and filters nothing (as `gasFilterKeyOf` returning null does today).
- **Automation**: a hopper or funnel above inserts imprinted filters into the top face (nothing else gets in); one
  below pulls the filter out of the bottom face. Side faces have no item access. A filter put in by automation works the
  same as one put in by hand.
- **Jade**: the slot isn't served on the null side, so Jade won't show the filter (it still shows the tank). The screen
  shows it. **[follows from the provider's code, confirmed; not seen in game]**
- **`gasFilterOf(be)`** reads the slot: `gasFilterKeyOf(slot stack)`, else null. Its callers (the collector's draw, the
  rime intake, nozzle outlets) don't change.
- **Migration**: a collector whose data still has `faetouched_gas_filter` (placed before this change) gets the key moved
  into the slot as `gasFilterStack(key)` on its next tick or click, and the key removed. If the slot is somehow already
  full, the key's filter drops as an item at the block, so nothing is lost.
- **Screen**: `player.openInventoryGUI(filterHandler, title, 1, 1)`.
- **Breaking**: `InventoryAttachment.onRemove` drops the slot. `gasCollectorBroken`'s own `popItem` is **removed**, or
  the filter drops twice. A collector broken before migrating still has its key and no slot item, so
  `gasCollectorBroken` keeps dropping the key's filter in that one case, and only then.

### Gas vent
- **Storage**: unchanged (tank only, no filter).
- **Screen**: `player.openInventoryGUI(GAS_VIEW_EMPTY, title, 0, 0)`, where `GAS_VIEW_EMPTY` is one `ItemStackHandler(0)`
  made once by the server script. It has no slots, so nothing can go in or come out, and it isn't attached to the vent,
  so no hopper, funnel or Jade sees it. If the 0-row screen draws badly in game, or the class can't be loaded, the
  fallback is a vent attachment `be.inventory('view', <DOWN only>, 1, 1, ItemPredicate.NONE)`: one slot that refuses
  everything, opened at 1 x 1 (a hopper below would find it empty).

### Titles (both)
- `Gas Collector: Steam, 500 mB (4 layers)`; with a part layer `Steam, 520 mB (4 layers + 20 mB)`; one layer reads
  `1 layer`; an empty tank `Gas Collector: empty`. The vent reads the same with `Gas Vent`.
- Layers are `floor(amount / 125)`; the remainder shows only when it isn't 0 (pipes feed the vent amounts that aren't
  whole layers). The gas name is `gasDebugGasTitle(gi)`; a fluid that isn't a known gas (the tank takes only
  `#faetouched:gases`, so it shouldn't happen) shows its fluid ID.
- The title is the reading at the moment the screen opens (the author: fixed is fine).

### Closing screens the script opened
Both menus' `stillValid` is always true, so the script closes them itself:
- It keeps a map of viewers: block position (with dimension) to the UUIDs of players it opened a screen for.
- When a collector or vent is broken, each viewer whose open menu (`player.getOpenInventory()`, confirmed in
  `PlayerKJS`) is a `KubeJSMenu` with `guiData.inventory` equal to that block's handler (the collector's filter handler;
  for the vent, any `KubeJSMenu` opened for that position) is closed with `player.closeContainer()` **[unconfirmed name
  under KubeJS's mixins: the builder checks with `javap -v` on `PlayerMixin` / `ServerPlayerMixin`]**.
- On each block's own tick (every 10 ticks), viewers more than 8 blocks away or in another dimension are closed the same
  way, as vanilla containers are. A viewer whose open menu is no longer ours is dropped from the map; so is a player who
  logged out.
- The vent's screen holds nothing, so leaving one open is harmless; it is closed anyway so the map stays small.

## Tests (stub, in the style of the other specs)

The stub's fake collector block entity gets a fake `filter` handler (`getStackInSlot`, `insertItem`, `extractItem`,
`setStackInSlot`, `isItemValid` with the predicate, the side set it was registered with, a save counter); the fake
player records `openInventoryGUI(inv, title, w, h)`, `closeContainer()`, `give`, `setStatusMessage`, and has
`isShiftKeyDown()`, a position, a dimension and an open menu. The fake startup builder records each `inventory(...)`
call.

- **Rules table**: each row of the table above, for both blocks, gives exactly the result in its cell: the screen opens
  or doesn't, the slot and the hand change or don't, and the click is cancelled exactly when the script acted.
- **Any item opens**: not sneaking with stone, a Create wrench stand-in, and an empty hand opens the screen; sneaking
  with stone opens nothing and doesn't cancel.
- **Off-hand**: a main-hand open plus an off-hand event in one tick opens one screen; an off-hand event alone opens
  nothing.
- **Screens**: the collector opens with its own handler at 1 x 1; the vent opens with the shared empty handler at
  0 x 0; titles for 0, 125, 520 and 4,000 mB read `empty`, `1 layer`, `4 layers + 20 mB`, `32 layers`.
- **Sides**: the collector's filter attachment is registered with exactly UP and DOWN; the vent has no inventory
  attachment.
- **Insert and swap**: a steam filter into an empty slot: slot steam, hand one fewer. A CO2 filter with steam in: slot
  CO2, the player gets the steam filter back, filter count unchanged.
- **Remove**: sneak with an empty hand: slot empty, the player gets the filter; with an empty slot nothing happens.
- **Predicate**: `insertItem` (a hopper's path) refuses a blank filter and stone, and takes an imprinted one.
- **Filtering reads the slot**: a collector with a CO2 filter in the slot takes no steam from a cloud beside it; with
  the slot empty it does (the existing filter checks, now against the slot).
- **Migration**: the old data key with an empty slot ends with the filter in the slot and no key; with a filled slot,
  the key's filter drops at the block. The filter count is unchanged either way.
- **Break**: a migrated collector drops exactly one filter (onRemove's), not two; an unmigrated one drops one (the
  key's); viewers of a broken collector or vent are closed.
- **Distance**: a viewer 9 blocks away or in another dimension is closed on the next block tick; one at 7 isn't.
- **Mutants** (each must fail a check): the old `popItem` left in for migrated collectors (two filters drop); migration
  ignoring a filled slot (a filter vanishes); swap without giving back the old filter; swap giving back the new one; the
  predicate dropped (a blank filter goes in); the side set left as `EMPTY_SET` (side faces reachable); `gasFilterOf`
  still reading the data key; the screen opening while sneaking with an item; the screen not opening with an item in
  hand (empty-hand only); blank-filter imprinting skipped (screen first); the off-hand opening a second screen; no
  viewer close on break; the distance check off by one either way; layers rounded instead of floored.

## Testing in game

- Right-click each block with an empty hand, with a stone block and with a pipe: the screen opens, titled with the
  tank. Sneak-right-click with the pipe: it places.
- The vent's screen with 0 rows draws cleanly (else switch to the fallback above).
- Two players open one collector; one takes the filter, the other's screen shows it gone; no copy appears.
- Break a collector while a player has it open: the screen closes and one filter drops. Walk 9 blocks away from an
  open one: it closes.
- A hopper above a collector inserts an imprinted filter and refuses a blank one; a hopper below takes it out; a hopper
  pointing into a side does nothing. A Create funnel on top and on the bottom does the same.
- Jade shows the tank as now (and, as expected, not the filter).
- Pipes still connect to and fill both blocks.
- An old world: a collector filtered before the change keeps its filter, now in the slot.

## Docs to update

- `knowledge/systems/gases.md`: the collector bullet and "Gas filters" (the filter is a slot; hopper and funnel access
  from the top and bottom; the screen), the vent bullet (the screen), the right-click rules, Tests, Testing in game,
  `files`, `sources` (the KubeJS classes in section B).
- `knowledge/apis/kubejs-hooks.md`: `openInventoryGUI` (real slots, no capture, size from the inventory, 0 x 0 for a
  title-only screen), `openChestGUI` (it captures the player's inventory: restored each tick, on logout, saved with the
  level; the death case), inventory attachments (sides: no "none", a non-empty set skips the null side so Jade can't
  see it; `onRemove` drops), `stillValid` always true for both menus, the side-set constants.
- `knowledge/log.md` (a dated line) and `knowledge/now.md`.
- `prototypes/gases/specs/spec-fans-pumps.md` is history and stays as written; gases.md carries the change.

## Open points for the builder (not questions for the author)

- Confirm before writing: `EnumSet.of` under Rhino, `ItemPredicate.wrap` with an ID string, `closeContainer` under
  KubeJS's mixins, and loading `ItemStackHandler` past KubeJS's class filter. Each has a fallback above or a second
  form (`noneOf` plus `add`; `Ingredient`; the vanilla name found with `javap -v`; the vent's 1-slot attachment).
- The gas scripts were being edited by another session (vent drain fix, pump speed) when this spec was written: build
  after that lands, on the current text.

## Summary

Both blocks open KubeJS's inventory screen on right-click with any item unless sneaking (an imprinted filter still goes
straight into the collector, and a blank filter still imprints first), with the gas, mB and layers in the title. The
collector's filter moves from block data into a real one-slot inventory that only takes imprinted filters, reached by
hoppers and funnels from the top and bottom; old collectors migrate, and the break drop is fixed so it doesn't double.
The vent's screen has no slot. The script closes screens when the block breaks or the player leaves. No questions are
left for the author; four API details are left for the builder to confirm, each with a fallback.
