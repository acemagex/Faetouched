---
title: KubeJS GUIs & Block Entities
summary: KubeJS 7 block builders, scripted block entities, openInventoryGUI vs openChestGUI, screen sweeps, and InventoryAttachment registration traps.
kind: reference
status: active
updated: 2026-12-20
relates_to:
  - knowledge/technical/scripting/kubejs-events-and-recipes.md
  - knowledge/gameplay/gases/index.md
---

# KubeJS GUIs & Block Entities

Verified from `kubejs-neoforge-2101.7.2-build.381.jar`, Minecraft 1.21.1 Mojang-named classes, and Create `6.0.10`, and exercised in game by Faetouched's gas vent and collector screens (2026-11-21).

## Block Builders & Scripted Machines

- `StartupEvents.registry('block', ...)` builders expose lifecycle callbacks: `randomTick`, `rightClick`, `entityInside`, `steppedOn`, `fallenOn`, `exploded`, `drops`, and block state definitions. Crop, falling-block, and seed builders are also available.
- `blockEntity(info => ...)` attaches a scripted block entity supporting `initialData`, `serverTicking()`, `tickFrequency(n)`, `attach(...)` (inventories and fluid tanks), `rightClickOpensInventory`, `rightClickFillsTank`, and `eventHandler`.
- Paired with `BlockEvents.blockEntityTick`, a scripted block entity acts as a lightweight in-world machine that stores items/fluids, inspects surroundings on a cadence, and mutates itself or nearby blocks.

## Inventory Screens (`openInventoryGUI` vs `openChestGUI`)

### Use `player.openInventoryGUI(inv, title, w, h)`
- Opens a `KubeJSMenu` with real slots backed directly by `inv` (any `InventoryKJS`, inventory attachment, or NeoForge item handler).
- **Does not touch the player's inventory.**
- Throws if `inv` has more slots than `w * h`.
- The client always renders vanilla's `generic_54` chest background at `176 px` wide with `h` rows regardless of `w` (a `1 x 1` screen draws a full row of outlines with one active slot centered).
- **Zero-slot trap:** An inventory with `0` slots adds **no player inventory slots either**, breaking title-only screens. Always allocate at least one slot whose predicate rejects all items (`st => false`).

### Avoid `player.openChestGUI(...)` (`ChestMenuData`)
- Captures and empties the player's inventory while open, restoring it on tick, logout, and level save (`__restore_inventories`).
- Avoid it for frequently opened blocks: any crash or death while open relies on that restore path.

## Right-Click Consumption & Screen Lifecycle Traps

1. **Prevent client item-use bleed-through:** Opening a screen solely from `BlockEvents.rightClicked` does **not** stop the client from using the held item (buckets pour, ender pearls throw, blocks play placement sounds) because `BasicKubeBlock.useItemOn` returns `PASS_TO_DEFAULT_BLOCK_INTERACTION` unless the block builder registers a `rightClick` callback.
   - **Fix:** Register a `rightClick` callback in the block builder (even an empty stub). `BasicKubeBlock.useItemOn` then returns `SUCCESS` on both sides while executing the callback only on the server; sneaking still bypasses block use to place against it.
   - As an extra guard (or for blocks without a builder callback), cancel untargeted `ItemEvents.rightClicked(e => ...)` for that player during the same/next tick.
2. **Sweep orphaned screens on `ServerEvents.tick`:** Non-player breaks (Create drills, explosions, `/setblock`, contraptions) do not fire `BlockEvents.broken` and stop the block entity from ticking, leaving open screens dangling (seen with a Create drill on 2026-11-21).
   - Track which block position each player opened and sweep from `ServerEvents.tick`.
   - **Chunk-load safety:** Check player distance and that the chunk is finished **before** calling `level.getBlockState(pos)`, which loads or generates it on the server thread. `level.isLoaded(pos)` is not enough: it is true as soon as a chunk is asked for. Use `level.getChunkSource().getChunkNow(cx, cz)`, null until it is there ([lesson](../../lessons/scripts-in-game.md)).
   - **Close method name:** `Player.closeContainer()` is remapped to **`player.closeMenu()`** (`@RemapForJS` in `PlayerMixin`). Neither menu enforces `stillValid`, so scripts must close screens when players walk away or the block vanishes.
   - **Logout cleanup:** Remove each player's tracking entry on `PlayerEvents.loggedOut` so slot references do not retain block entities and levels.
   - **Fake players:** `BlockEvents.rightClicked` fires for Create deployers (`DeployerFakePlayer`, whose UUID matches its owner's). Always check `player.isFake()` before indexing per-player state by UUID.
   - Inspecting an open menu: `player.getOpenInventory()` returns the active menu; a KubeJS menu exposes `guiData.inventory`.

## Inventory Attachments (`be.inventory`)

Signature: `be.inventory(id, sides, w, h[, predicate])`. Breaking the block automatically drops contents (`onRemove`).

- **Always pass a JS function predicate (`st => ...`), never an item ID string or `ItemPredicate.NONE`:**
  - `blockEntity(...)` runs its callback immediately during the **block registry event**, which executes **before** pack items register.
  - `ItemPredicate.wrap` turns a JS function (`st => false` or `st => String(st.id) == '<id>'`) into a lazy interface adapter that touches no registry at startup. (`null`, `'*'`, `'-'`, and `''` also skip registry lookup.)
  - Passing an item string or `ItemPredicate.NONE` triggers `ItemWrapper.getList()` immediately—before pack items exist—causing pack-item strings to throw (stripping all attachments and ticks from the block) and poisoning multiplayer clients' cached item list (`@mod`, regex, `.stacks`) with vanilla-only items until F3+T / `/kubejs reload`.
  - The predicate gates both hoppers/pipes and manual clicks in the GUI.
- **Side exposure & Jade visibility:** `sides` has no explicit `"none"` mode. Passing `Direction.EMPTY_SET` exposes the inventory on **every** side **plus** the `null` side (which Jade queries). Passing any non-empty `java.util.HashSet` of directions restricts exposure strictly to those faces and hides the inventory from Jade's `null`-side query (`KubeEntityCapabilityProvider`).
- **Reading & writing slots safely:** `InventoryAttachment$Wrapped` exposes colliding `getStackInSlot` / `setStackInSlot` / `insertItem` / `extractItem` signatures from both `ItemStackHandler` and `InventoryKJS` (`kjs$`). To avoid Rhino overload ambiguity, use `inv.stacks()` (`get` / `set`) and explicitly mark/save the block entity afterward, since `stacks()` writes do not fire change callbacks.

## Sources

- `kubejs-neoforge-2101.7.2-build.381.jar` (`ServerPlayerKJS`, `KubeJSGUI`, `KubeJSMenu`, `KubeJSScreen`, `InventoryAttachment`, `ItemPredicate`, `BasicKubeBlock`, `PlayerMixin`), Minecraft 1.21.1 `Level`/`ServerChunkCache`, Create `6.0.10` `DeployerFakePlayer`/`BlockHelper` (2026-11-21, 2026-11-25).
- Archived full v1 monolith: [archive/v1-snapshots/apis/kubejs-hooks.md](../../archive/v1-snapshots/apis/kubejs-hooks.md).
