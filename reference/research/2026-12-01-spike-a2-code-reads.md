# Spike tier A2: code reads for four component-survival cases (2026-12-01)

Question: does a data component on an item stack (the stand-in is `minecraft:custom_data={spike:1}` on `minecraft:raw_iron`) survive four things nobody ran in game: Create packages, Create: Mobile Packages, Create: Better Belt and Terrastorage. A component is lost only where code builds a fresh stack from an item or ID plus a count, or merges stacks by item alone.

Method: bytecode only (`node tools/jar.js class`, which is `javap -c -p`, plus Prism's `java-runtime-delta` `javap.exe` on extracted nested jars). There is no Create source clone under `reference/source/` (it holds only MMR and LDLib2 material), so every read is of the installed jar, not of source. The game log of 2026-12-01 (`minecraft/logs/latest.log`) shows all four mods loading, so the jars read are the ones that run.

## Verdicts

1. Create packages (create 6.0.10): **keeps the component (read in code)**
2. Create: Mobile Packages (create_mobile_packages 0.7.8): **keeps the component (read in code)**
3. Create: Better Belt (create_better_belt 0.1.4): **keeps the component (read in code)**
4. Terrastorage (terrastorage 1.3.2, Fabric mod run through Sinytra Connector): **keeps the component (read in code)**, with the gaps listed in its section (the Fabric-to-NeoForge storage bridge for modded containers is unread).

A caveat that applies to all four: "keeps" is about the stack the mod handles. A request or filter that names plain raw iron does not pull marked raw iron (case 1), and a Create filter with "respect data" off treats them as the same item (side note under case 1). Those are matching behaviours, not losses.

## 1. Create packages (create-1.21.1-6.0.10.jar)

**How the contents are held.** The package item carries them in the data component `create:package_contents` (`AllDataComponents.PACKAGE_CONTENTS`), a vanilla `ItemContainerContents`. No NBT, no Item-plus-count list.
- `com.simibubi.create.content.logistics.box.PackageItem.containing(ItemStackHandler)` calls `ItemHelper.containerContentsFromHandler`, which calls `ItemContainerContents.fromItems(handler stacks)`.
- Vanilla `ItemContainerContents.fromItems` (read in `client-1.21.1-20240808.144430-srg.jar`) copies each stack with `ItemStack.copy()`, and its codec (`ItemContainerContents$Slot.CODEC`) and stream codec (`ItemStack.OPTIONAL_STREAM_CODEC`) carry the full stack with its component patch.
- `PackageItem.getContents` reads it back with `ItemHelper.fillItemStackHandler`, which does `setStackInSlot(i, stack)` with the stored stacks.
- `PackageItem.containing(List)` fills a 9-slot `ItemStackHandler` with `ItemHandlerHelper.insertItemStacked`. NeoForge 21.1.265's `insertItemStacked` (read in `neoforge-21.1.265-universal.jar`) merges only where `ItemStack.isSameItemSameComponents` is true, so marked and plain raw iron stay in separate slots.

**Packing** (`com.simibubi.create.content.logistics.packager.PackagerBlockEntity.attemptToSend(List<PackagingRequest>)`):
- It walks the target inventory's slots and calls `IItemHandler.extractItem(slot, n, simulate=true)`.
- With a request in hand (the list is non-null), it skips the extracted stack unless `ItemStack.isSameItemSameComponents(extracted, request.item())`. So a request for plain raw iron does not take marked raw iron.
- It then does `ItemHandlerHelper.insertItemStacked(packageHandler, extracted.copy(), false)`, extracts the amount that fitted for real (`extractItem(..., simulate=false)`), and builds the package with `PackageItem.containing(handler)`.
- With no request (the redstone "pack whatever is there" mode) it takes any stack, same copy-and-insert path, same merge rule.
- No `new ItemStack` appears in the method.

**What a packager can see and request.**
- `InventorySummary.add(ItemStack, int)` (`...packager.InventorySummary`) keeps `Map<Item, List<BigItemStack>>` and matches entries with `ItemStack.isSameItemSameComponents`. A marked and a plain stack are separate entries, each holding the real stack (copied with count 1 only if its count exceeds the max stack size).
- `InventorySummary.getCountOf(ItemStack)` and `getTotalOfMatching` use the same test; `BigItemStack.equals` does too; `BigItemStack`'s stream codec is `ItemStack.OPTIONAL_STREAM_CODEC`.
- `PackagerBlockEntity.getAvailableItems()` fills the summary from `IItemHandler.getStackInSlot`.
- `PackagerLinkBlockEntity.processRequest` takes `getCountOf(request stack)` and builds `PackagingRequest.create(stack, count, ...)` around the requested stack; `LogisticsManager.findPackagersForRequest` goes through `LogisticallyLinkedBehaviour.processRequest`. `LogisticallyLinkedBehaviour.deductFromAccurateSummary` uses `getCountOf` and `add(stack, n)` the same way.
- `RequestPromiseQueue` and `PackageRepackageHelper` also call `isSameItemSameComponents`.
- Verdict for the request question: a request for plain raw iron does not pull marked raw iron; Create treats them as two different items throughout the stock code.

**Unpacking.**
- Packager unpack: `PackagerBlockEntity.unwrapBox(ItemStack, boolean)` reads `PackageItem.getContents`, finds the handler through `UnpackingHandler.REGISTRY` (default `com.simibubi.create.impl.unpacking.DefaultUnpackingHandler`) and calls `unpack(...)`. The default handler does `insertItemStacked(handler, stack.copy(), simulate)`, then for stragglers `insertItem(slot, ...)` after an `isSameItemSameComponents` check, with `copyWithCount` and `shrink` on the existing stack. No fresh stack from item and count.
- Player unpack: `PackageItem.open(Level, Player, InteractionHand)` loops the contents, `copy()`s the stack, and hands it to `Player.getInventory().placeItemBackInInventory(copy)`. (A spawn-egg branch spawns the entity instead; that is a special case for eggs.)
- Repackaging (`PackageRepackageHelper`) uses `copyWithCount` on existing summary stacks and `PackageItem.containing`.

**Scan.** I disassembled all 103 classes of `content.logistics.box|packager|packagerLink|stockTicker|packagePort`, `BigItemStack`, `api.packager`, `impl.unpacking` and `foundation.item.ItemHelper` and searched for `ItemStack.<init>`. Only two hits: `PackageStyles` (builds the random empty package item) and `PackagePortScreen` (a client icon). Nothing builds a stack from an item plus a count on the packing, summary or unpacking path.

**Side note (not a loss, a matching rule).** `ItemHelper.sameItem` compares by item only and `ItemHelper.sameItemPredicate` wraps it. In the packager, stock and unpacking code neither is called. `FilterItem.testDirect(filter, stack, matchNBT)` uses `isSameItemSameComponents` when the filter respects data and `ItemHelper.sameItem` (item only) when it does not, so a Create filter set not to respect data will treat marked and plain raw iron as the same. I did not read where the pack's belts, funnels or tunnels set that flag.

**Not read:** Factory Gauge (`factoryBoard`) and Redstone Requester request building; the Stock Keeper screens; Create's chain conveyor, Frogport and Postbox transport of the package entity (`PackageEntity.setBox` is fed a `copy()` in `PackageItem.useOn`/`releaseUsing`; I did not read the entity's save code); `PackageOrderWithCrafts` crafting paths.

## 2. Create: Mobile Packages (create_mobile_packages-1.21.1-0.7.8.jar)

Modlist row: `"Create: Mobile Packages","create_mobile_packages","0.7.8"`. One mixin (`mixin.LogisticsNetworkMixin`, which only adds network-member and name fields to Create's `LogisticsNetwork`).

**How it carries a package: it moves the package stack itself, never rebuilds one.**
- `de.theidler.create_mobile_packages.blocks.bee_port.BeePortBlockEntity` holds packages in Create's `SmartInventory` (an `ItemStackHandler`). `processItems` -> `sendItem(ItemStack, slot)` -> `sendDrone(ItemStack, slot)` calls `robo.RoboManager.newRobo(level, itemStack, ...)`, then `SmartInventory.setStackInSlot(slot, EMPTY)`. The same stack object goes into the drone.
- `robo.VirtualRobo` keeps it in a field `itemStack`. It persists with `ItemStack.save(registryAccess, tag)` (`serializeNBT`) and reloads through `ItemStack.CODEC.parse` (`deserializeNBT`): the full stack with its component patch, so the package's `create:package_contents` survives a save and a chunk or world reload.
- Delivery (`entities.robo_entity.RoboBeeBehaviorController.handleDeliverPackage`): to a player, `BeePortBlockEntity.sendPackageToPlayer(player, stack)` calls vanilla `Inventory.add(stack)`; to another port, `BeePortBlockEntity.addItemStack(stack, simulate)` does `SmartInventory.insertItem`. Neither rebuilds the stack.
- Port-side moves: `tryPushingToAdjacentInventories` does `extractItem` then `ItemHandlerHelper.insertItemStacked`.
- The package is only addressed and sent, never opened: `PackageItem.getAddress` / `isPackage` are the only Create calls.

**The one place it makes packages.** The drone's "trash" feature (`items.portable_stock_ticker.trash_menu`, `robo.RoboTrashStore`, `RoboBeeBehaviorController.pickupPackageFromPlayer`) takes stacks a player placed in a menu and calls Create's `PackageItem.containing(List)` (the same call as case 1). `RoboTrashStore` persists with `ItemStack.CODEC`; `TrashMenu` uses `ItemStack.copy()`. Components kept. I read the call chain and the codecs, not every line of `TrashMenu`.

**Scan.** I disassembled all 136 classes under `de/theidler/`. `ItemStack.<init>` appears only in `BeePortBlockEntity.addBeeToRoboBeeInventory` (the robo-bee item), `BeePortBlock.getDrops` (the port block as a drop), and a JEI transfer handler (client recipe-transfer UI). None touches a package or its contents.

**A hidden dependency worth knowing.** Mobile Packages jar-in-jars `create_factory_abstractions-1.21.1-1.6.0.jar` (`META-INF/jarjar/`), and the game log shows it loading as mod `create_factory_abstractions` 1.6.0. Only Mobile Packages references it (searched all 298 jars). Its portable stock ticker (`items.portable_stock_ticker.StockCheckingItem.broadcastPackageRequest`) sends item orders through `GenericLogisticsManager`, so I read that path too (extracted jar in the scratch folder, `javap`):
- `generic.key.item.ItemKey` wraps a full `ItemStack`; `equals` is `ItemStack.isSameItemSameComponents`, `hashCode` is `ItemStack.hashItemAndComponents`. So the key distinguishes marked from plain.
- `ItemKeyProvider.wrap` and `GenericStack.wrap(ItemStack)` use `copyWithCount(1)`, keeping components. `ItemKeySerializer` writes with `ItemStack.OPTIONAL_STREAM_CODEC` / `ItemStack.save`. `GenericInventorySummary` (`$1`) is a thin view over Create's own `InventorySummary` (`getCountOf(key.stack())`, `add(key.stack(), amount)`).
- `ItemKeyProvider.wrapGeneric(Object)` does build a bare `new ItemStack(stack.getItemHolder())` and so would drop components, but nothing in the pack calls it (the only classes naming `wrapGeneric` are the interface and its implementations).
- Dispatch: `GenericPackageTarget$PackagerTarget.dispatch` -> `GenericPackagerBlockEntity.from(packager)`. CFA's flag `EXTENSIBILITY_AVAILABLE` is true only when `create_factory_logistics` is loaded (not installed), so `from` returns the fallback `GenericPackagerBlockEntity$1`, which turns each request into `new PackagingRequest(itemKey.stack(), count, ...)` and calls Create's own `PackagerBlockEntity.attemptToSend(List)`. That is the case 1 code path, unchanged. CFA's `BuiltInPackageBuilder` (builds packages with `copyWithCount` + `insertItemStacked` + `PackageItem.containing`) is only used by the generic packager route, which here does not run.
- The check that picks Create's own manager over CFA's, `CFLBridge.containsPackageResource`, only returns true for Create Fluid Logistics resources (mod not installed), so item orders take the CFA route above.

**Not read:** the portable stock ticker's screens and packets (`PortableStockTickerScreen`, `GenericStackListPacket`, `RequestStockUpdate`); `CFLBridge` beyond the two methods above; `DronePortTracker`; the drone entity rendering. The bee-port capability (`registerCapabilities`) which decides what a hopper or packager may insert: I saw it wraps `SmartInventory` and did not read its filter.

## 3. Create: Better Belt (create_better_belt-neoforge-1.21.1-0.1.4.jar)

Modlist row: `"Create: Better Belt","create_better_belt","0.1.4"`.

**It adds one block and mixes a few belt methods; it has no code that handles the transported stack.**
- New block: the inline belt (`content.inlinebelt.InlineBeltBlock extends BeltBlock`, `InlineBeltBlockEntity extends com.simibubi.create.content.kinetics.belt.BeltBlockEntity`). The block entity overrides only `initialize`, `setCasingType` and `propagateRotationTo`, so item handling is Create's own `BeltBlockEntity`/`BeltInventory`, already shown in game to keep the component.
- Item capability (`registry.CBBCapabilities`): returns Create's belt handler through `mixin.create.BeltBlockEntityAccessor.cbb$getItemHandler()` / `cbb$initializeItemHandler()`; no wrapper handler of its own.
- Mixins (`create_better_belt.mixins.json`, plus `create_better_belt.neoforge.mixins.json`): `ArmBeltTypeMixin`, `BeltBlockMixin` (wrench reverses the belt), `BeltBlockEntityMixin` (a `cbb$reversed` flag, saved and read in `write`/`read`, and copying it from the controller), `KineticBlockEntityMixin` (flips the speed sign for reversed belts), `BeltConnectorItemMixin`, and the client-only `BeltRendererMixin`, `BeltVisualMixin`, `BeltConnectorHandlerMixin`. None targets `BeltInventory` or `TransportedItemStack` and none calls `ItemStack` construction, copy or merge.
- `BeltReversal.toggleDirection` walks the belt chain and flips the flag on each segment; it does not touch the items on the belt.

**Scan.** I disassembled all 30 classes under `com/pedrorok` and searched for `ItemStack`, `IItemHandler`, `TransportedItemStack`, `insert`, `extract`, `copy`: the only hits are the wrench check (`ItemEntry.isIn(stack)`), the held-item check for the connector, the casing lookup (`BlockEntry.isIn(stack)`) and the two accessor calls above.

**Not read:** Create's own `BeltInventory` and `TransportedItemStack` (the pack's in-game belt test covers them); how a reversed belt re-orders items already on it (the flag only changes the speed sign, I read no item handling there).

## 4. Terrastorage (Terrastorage-1.3.2+1.21-1.21.1.jar)

Modlist row: `"Terrastorage","terrastorage","1.3.2","True","fabric","both"`. It is a Fabric mod; the log shows `Skipping jar ... is a Fabric mod` followed by Sinytra Connector loading a remapped copy (`Terrastorage-1.3.2+1.21-1.21.1_mapped_moj_1.21.1.jar`) and `Initializing Terrastorage [1.3.2]`. The jar uses intermediary names (`class_1799` is `ItemStack`, `method_7972` is `copy`, `method_31577` is `isSameItemSameComponents`, `method_7984` is `isSameItem`, `method_57353` is `getComponents`).

**Comparison: item and components.**
- `me.timvinci.terrastorage.item.StackIdentifier` is a record `(Item item, PatchedDataComponentMap components)` built from a stack (`getItem` and a copy of `getComponents`). Its `equals` compares items and then calls `InventoryUtils.areComponentMapsEqual`, which checks the entry count and then `Objects.equals` on every component value.
- `InventoryUtils.areItemsAndComponentsEqual(a, b)` is `ItemStack.isSameItem(a, b)` plus `areComponentsEqual`, which is `Objects.equals(getComponents(), getComponents())` and, only if exactly one side carries Terrastorage's own `terrastorage:favorite_item` component, equality with that one component removed. The favorite flag is Terrastorage's own registered component (`ItemFavoritingUtils.initializeComponentType`), not `custom_data`, so it cannot touch a quale component.
- `mixin.AbstractContainerMenuMixin` redirects vanilla's `isSameItemSameComponents` in `doClick` and `canItemQuickReplace` to `areItemsAndComponentsEqual`, so menu clicks also compare item plus components (favorite flag ignored).

**Sort and merge: moves or copies existing stacks, never builds from counts.**
- `InventoryUtils.combineAndSort(List<ItemStack>, SortType)` and `combineForStorageSort`: group by `StackIdentifier`; the first stack becomes the map value (`combineForStorageSort` stores `stack.copy()`), later ones are merged with `grow`/`shrink` on the existing objects. Result list is sorted with `getComparator`.
- `TerrastorageCore.sortStorageItems`: `StorageAccess.take(slot, count, player)` every stack, `combineForStorageSort`, then `StorageAccess.insert(slot, stack)` from a deque; `restoreStorageSnapshot` (with `copy()`d snapshots) undoes a failure. `sortPlayerItems` -> `combineAndSort` -> `distributeSortedStacks` does `Inventory.setItem(slot, stack)`.
- Storage implementations: `ContainerStorageAccess` (vanilla `Container`: `removeItem`, `setItem`, `ItemStack.split`, `isSameItemSameComponents`, `grow`, `shrink`); `SlotStorageAccess` (menu slots: `Slot.getItem`, `remove`, `safeInsert`), which `SortPayload` and `StorageActionPayload` use for an open container screen; `SlottedStorageAccess` (Fabric Transfer `SlottedStorage<ItemVariant>`), which `getNearbyStorages` uses for the nearby-chest quick stack and which turns stacks to and from `ItemVariant`.
- `ItemVariant` keeps the full component patch (read in `fabric-transfer-api-v1-5.4.4`, nested in `forgified-fabric-api-0.116.15+2.3.6+1.21.1.jar`): `ItemVariant.of(ItemStack)` is `of(item, stack.getComponentsPatch())`, `ItemVariantImpl.equals` compares the patch, and `ItemVariant.toStack(int)` is `new ItemStack(getRegistryEntry(), count, getComponents())`. So the round trip stack -> variant -> stack keeps components.

**Scan.** I disassembled all 86 classes under `me/timvinci/` and searched for `ItemStack.<init>`: zero hits. The mod never builds a stack from an item or ID plus a count.

**Gaps.**
- The bridge that makes a NeoForge `IItemHandler` (Create vaults, Sophisticated Storage, backpacks) look like a Fabric `SlottedStorage<ItemVariant>` (in Forgified Fabric API's transfer module or Connector) is unread; it is the one place a modded container could lose a component on the nearby-storage quick stack. If the author wants certainty for quick-stacking into modded storage, test that one case.
- Bodies of `TerrastorageCore.quickStack`, `quickStackToNearbyStorages`, `restock`, `lootAll`, `depositAll`, `InventoryUtils.transferStack`, `transferToExistingStack`, `insertIntoStorage` and `insertIntoExistingStorageStacks` were located by call and signature (they compare through `StackIdentifier`, use `copy`, `split`, `shrink`) but not read line by line.
- `AbstractContainerScreenMixin` and other client mixins: unread (client-side buttons).

## What I did not read, in one list

Create's `BeltInventory`; Factory Gauge and Redstone Requester; Stock Keeper screens and `PackageOrderWithCrafts`; Create's `PackageEntity` save code and the chain conveyor and Frogport transport; Mobile Packages' screens, packets, JEI/EMI and `BeePortBlockEntity` capability filter; the whole of `TrashMenu`; the Forgified Fabric API transfer bridge to `IItemHandler`; Terrastorage's quick stack, restock and loot bodies line by line. No class was run; nothing was tested in game.

## In-game tests that would settle the gaps

- Terrastorage, quick stack into a modded container: put marked raw iron in the inventory, stand near an Item Vault (or a Sophisticated chest) that already holds plain raw iron, use Terrastorage's quick stack (nearby), and check that the marked stack lands intact and does not merge into the plain one.
- Create, "respect data" filters: a filter set to ignore data on a funnel or tunnel will pass marked and plain raw iron alike; only needed if the quale design depends on a filter telling them apart.
- Create packages end to end (the one test that closes case 1 and 2 together): marked raw iron in a vault, packager pulls it, a Bee Port carries the package, a player opens it; check the stack still carries the component, and that a stock request for plain raw iron does not pull the marked stack.

## Problems hit

- No Create source clone exists under `reference/source/` (the brief said to check there first); all reads are bytecode (`javap -c`), with no decompiler, so intent is inferred from call sequences. Cause: the clones there are MMR and LDLib2 only.
- `Glob` on `reference/source` returned 100 of 9,604 MMR files: noise; I stopped using it.
- `node tools/jar.js grep` for `ItemHelper\.sameItem` returned nothing: a class file stores the class name and the method name in separate constants, so a dotted pattern never matches. Searching the bare method name (`sameItem`) worked. Quirk, not a failure.
- `node tools/jar.js list` of Terrastorage printed 342 entries (a bundled NightConfig copy): my filter was too loose. Wasted output only.
- `node tools/jar.js grep --all` also searches `.jar.disabled` files: its first hits for `ItemVariantImpl` were in the disabled `DistantHorizons-3.3.3-...jar.disabled`; I re-ran against the enabled `forgified-fabric-api-0.116.15+2.3.6+1.21.1.jar` before citing.
- `tools/jar.js` cannot open a nested jar for `class`: I extracted `create_factory_abstractions-1.21.1-1.6.0.jar` (from Mobile Packages) and `fabric-transfer-api-v1-5.4.4+6244b11119.jar` (from Forgified Fabric API) with .NET `ZipFile` into `...\scratchpad\a2-reads\cfa` and `...\fta`, then ran Prism's `java-runtime-delta\bin\javap.exe` on them.
- First `javap` for `ItemHandlerHelper` against `neoforge-21.1.265-client.jar` said "class not found": the class is in `neoforge-21.1.265-universal.jar`.
- My own scripts: in the first two read helpers I took the end line from a later signature that sat earlier in the file, so the range ran backwards and printed instructions in reverse order; I caught it from the odd ordering and re-ran with explicit line ranges. A `$1` inside a double-quoted PowerShell label was swallowed as a variable (label text only).
- One multi-part PowerShell call (the `StackIdentifier`/`GenericInventorySummary$1`/`BuiltInPackageBuilder` read) ended with exit code 255 although every part printed; cause unknown (a pipe into `Select-String`/`select` after a native call, as the lessons file warns, is the likely cause). I re-read the parts I needed and found no missing output.
- All scratch files are under `C:\Users\Ace\AppData\Local\Temp\claude\7f23f85d820ce32e\f6861012-9097-4ad2-9ca7-a6ca012c5561\scratchpad\a2-reads\` (subfolders `cmp`, `cbb`, `ts`, `cfa`, `fta`). Nothing else was written. No pack file changed; nothing committed.
- Two small corrections to this note were needed after writing it (a class count of 38 that is 30, and a sloppy modlist-row quote). My first scripted fix failed its own guard (it used `String.Split(string)`, which in Windows PowerShell 5.1 splits on characters, so the occurrence count was 11,771); the second try used `[regex]::Matches` and applied. The note is the corrected one.

## Follow-up reads

Same method and rules as above (installed jars only, `javap -c`). Scratch files are in `...\scratchpad\a2-reads\` (`fta`, `ts`, new dumps of the Create stock classes beside the old ones).

### F1. The Terrastorage gap: the NeoForge `IItemHandler` to Fabric Transfer bridge

**Verdict: keeps (read in code). A second finding changes what is reachable: Terrastorage's nearby-storage quick stack probably skips a plain `IItemHandler` container (Create vault) altogether.**

Where the bridge is: the Forgified Fabric API transfer module (`fabric-transfer-api-v1-5.4.4+6244b11119.jar`, nested in `forgified-fabric-api-0.116.15+2.3.6+1.21.1.jar`), package `org.sinytra.fabric.transfer_api`, not Terrastorage and not Connector itself.
- `TransferApiNeoCompat.registerTransferApiItemNeoBridge()` registers a fallback on the Fabric lookup `ItemStorage.SIDED` that, behind a re-entrancy guard (`COMPUTING_CAPABILITY_LOCK`), calls `Level.getCapability(...)` (NeoForge's block item handler capability) and maps the result with an `Optional.map`. The only class that references `compat.NeoItemStorage` is `TransferApiNeoCompat`, so that map builds a `NeoItemStorage`. (I did not disassemble the lambda body itself, only that referrer relationship.)
- `org.sinytra.fabric.transfer_api.compat.NeoItemStorage implements Storage<ItemVariant>` wraps the handler:
  - `insert(ItemVariant v, long n, tx)`: `ItemHandlerHelper.insertItem(handler, v.toStack(n), simulate)`, committed on transaction close by the same call with simulate false. `ItemVariant.toStack(int)` is `new ItemStack(registryEntry, count, v.getComponents())` (read earlier), so the stack handed to the handler carries the full component patch. It is neither the existing stack nor a bare item, but a rebuilt stack from variant plus count with the components.
  - `extract(v, n, tx)`: walks slots, matches `ItemStack.isSameItemSameComponents(getStackInSlot(i), v.toStack())`, then `handler.extractItem(slot, n, simulate)`.
  - `NeoItemView.getResource()` is `ItemVariant.of(handler.getStackInSlot(slot))` (stack's `getComponentsPatch`), and its `extract` also matches with `isSameItemSameComponents`.
- The reverse bridge (Fabric storage seen as `IItemHandler`: `ItemStorageItemHandler`, `SlottedItemStorageItemHandler`) uses `ItemVariant.of(stack)` and `toStack(count)` the same way (one `copyWithCount` for the leftover). Not used for the vault case.
- What the handler then does with the incoming stack is the container's own code (Create vault: tested in game, keeps).
- The vanilla-container route Terrastorage will actually hit for chests and barrels is Fabric's own `InventoryStorageImpl`/`InventorySlotWrapper` (`SingleStackStorage` over `Container.getItem`/`setItem`); its `onFinalCommit` re-applies the stack's component patch and component map when it sets the slot. Components kept.

**The second finding.** In `me.timvinci.terrastorage.inventory.InventoryUtils.getNearbyStorages(ServerPlayer)` (the quick-stack-to-nearby scan), each block entity in range goes through `ItemStorage.SIDED.find(...)` and is used only if the result is `instanceof SlottedStorage` and has at least 27 slots (bytecode offsets 102 to 148); then, for a `BaseContainerBlockEntity`, only if `canOpen(player)` is true. `NeoItemStorage` implements `Storage<ItemVariant>` only, not `SlottedStorage`. So a container that exposes only a NeoForge item handler (a Create item vault) is skipped by the nearby scan; what qualifies is vanilla `Container` block entities (chests, barrels, shulker boxes) through Fabric's `InventoryStorage`, and any block entity that is a Fabric-style slotted storage. I did not read whether some modded storage block (Sophisticated Storage) is a `Container` or otherwise yields a slotted storage; that is the one unread case. Quick stacking from the open container screen (button in a menu) uses `SlotStorageAccess` over menu slots and does not go through this bridge at all.

So: nothing on the path reads a component off a stack or rebuilds one without it. Whether the nearby quick stack reaches a given modded container is "probably not for plain item-handler blocks, unsure for the modded ones" and is a reach question, not a component-loss one. Test if wanted: stand next to a vault and a Sophisticated chest holding plain raw iron, quick stack marked raw iron, see which one (if any) receives it.

### F2a. Stock keeper list: eleven entries or one?

**Known: eleven separate entries, not regrouped by item anywhere on the way to the screen (for stacks whose components really differ).**
1. `InventorySummary.add(ItemStack, int)` keeps `Map<Item, List<BigItemStack>>` and appends a new `BigItemStack` to the item's list unless an existing one is `isSameItemSameComponents` (read earlier). Plain raw iron plus ten differently marked stacks give eleven `BigItemStack`s in one list under the key `minecraft:raw_iron`. Stacks with identical marks merge into one entry (as they must).
2. The network summary: `LogisticsManager.createSummaryOfNetwork(UUID)` creates an `InventorySummary`, calls `LogisticallyLinkedBehaviour.getSummary(...)` for each link (-> `PackagerLinkBlockEntity.fetchSummaryFromPackager` -> `PackagerBlockEntity.getAvailableItems()`, which adds each slot's stack with `InventorySummary.add(ItemStack)`) and merges each into the network summary with `InventorySummary.add(InventorySummary)`. That method iterates the map and, per list, calls `InventorySummary.add(BigItemStack)` (bootstrap method #7 is the method reference `InventorySummary::add(BigItemStack)`), which is `add(stack, count)` again, so the variant test applies at every merge level. `getSummaryOfNetwork` is a cache over that.
3. The list sent: `LogisticalStockRequestPacket` -> `StockCheckingBlockEntity.getRecentSummary()` -> `InventorySummary.divideAndSendTo(ServerPlayer, BlockPos)`, which takes `getStacksByCount()` and cuts it into `LogisticalStockResponsePacket(lastPacket, pos, List<BigItemStack>)` chunks. `getStacksByCount()` flattens the map with `List.addAll` of each item's list (`lambda$getStacksByCount$9`) and sorts with `BigItemStack.comparator()`; it does not group, merge or drop entries. The packet codec carries each `BigItemStack` with `ItemStack.OPTIONAL_STREAM_CODEC`, so components travel.
4. The client: `LogisticalStockResponsePacket.handle` -> `StockTickerBlockEntity.receiveStockPacket(List<BigItemStack>, boolean)` collects the chunks, rebuilds `lastClientsideStockSnapshotAsSummary` with `InventorySummary.add(BigItemStack)` (variant-aware again) and splits the list into category lists by testing each entry's stack with `FilterItemStack.test(level, stack)` per category (an entry is moved to the first matching category, leftovers stay in the uncategorised list). `StockKeeperRequestScreen.displayedItems` is that `List<List<BigItemStack>>`; `refreshSearchResults` only filters entries by mod ID, tag, hover name or item path and adds the same objects; `getOrderForItem` and `sendIt` match ordered entries with `isSameItemSameComponents`.
5. Not read: the screen's drawing code. All eleven entries would show the same icon and, unless the marks change the hover name, the same name, so they are indistinguishable on screen apart from tooltips (a UI fact I did not test).

Caveat: category filters (`FilterItemStack.test` in step 4) use `FilterItem.testDirect`, so a category built from a Create filter that does not respect data would pull all eleven into one category list; they would still be eleven entries.

### F2b. Factory gauge set to plain raw iron: what does it count?

**Known: only the plain stacks; the comparison is item plus components (`ItemStack.isSameItemSameComponents`).**
- `com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour extends FilteringBehaviour`. `tickStorageMonitor` -> `getLevelInStorage()` is `getRelevantSummary().getCountOf(getFilter())`. `getRelevantSummary()` is `LogisticsManager.getSummaryOfNetwork(network, true)` (accurate summary), or for a restocker panel the attached packager's `getAvailableItems()`.
- `InventorySummary.getCountOf(ItemStack)` looks up the item's list and sums only entries where `ItemStack.isSameItemSameComponents(entry.stack, filter)` (read earlier). A gauge filtered to plain raw iron therefore counts plain raw iron only; marked stacks are other entries and are not counted, and a gauge filtered to a marked stack counts only stacks with that same mark.
- What it requests when under target (`tickRequests`, `tryRestock`): `new BigItemStack(getFilter(), amount)` (and `LogisticsManager.getStockOf`, `RequestPromiseQueue.getTotalPromisedAndRemoveExpired(filter, ...)`, all comparing with the same method), sent through `LogisticsManager.findPackagersForRequest` / `broadcastPackageRequest`, i.e. the case 1 path. So it pulls only stacks equal to the filter stack, components included, and promises are tracked per variant too.
- What the filter stack is: `FilteringBehaviour.getFilter()` returns `filter.item()` of the stored `FilterItemStack`; `FilterItemStack.of(stack)` keeps the stack as given (it removes only `enchantments` and `attribute_modifiers` from the stack of a filter item, in `trimFilterComponents`), and `FactoryPanelBehaviour.setFilter(ItemStack)` stores `stack.copy()`. So a marked stack set as the filter keeps its mark, and a plain item set from JEI/registry is plain.
- **Filter item in place of a plain item:** the counting path never calls `FilterItemStack.test`. None of `ListFilterItemStack`, `AttributeFilterItemStack` or `PackageFilterItemStack` overrides `item()`, so with a Create filter item as the gauge's filter, `getFilter()` is the filter item's own stack and `getCountOf` counts stock entries that are literally that filter item (same item, same components). It would not act as a pattern for raw iron. I did not read `FactoryPanelSetItemMenu` or the screen to see whether the UI even accepts a filter item in the slot (the menu class shows no filter-item check by name, which proves nothing); treat "the gauge accepts a filter item" as unread.
- Not read: the gauge's recipe-crafting side (`activeCraftingArrangement`, `PackageOrderWithCrafts`), and the redstone requester.

### New problems in the follow-up

- One more `| select -First N` pipe after a native `javap` call ended with exit 255 even though the output looked complete (the `ItemStorage` read and the `NeoItemStorage` grep call). Same family as the earlier exit 255; the lessons file already warns about it. Re-run without the pipe was not needed, since the parts I cite printed.
- The command check `ps-var-colon` blocked one PowerShell command because I wrote `"== $c: ..."` in double quotes; I rebuilt the string by concatenation. No data lost.
- My `MM`/`M` helper that slices a method by signature failed to find `public static FilterItemStack of(ItemStack)` and `public ItemStack item()` because javap prints fully qualified names in some places and short ones in others (`ItemStack` versus `net.minecraft.world.item.ItemStack`); I retried with the right strings and the reads above are from those.
- `NeoItemStorage` is referenced only by `TransferApiNeoCompat`, but I read the `Optional.map` that builds it only as a call site, not its lambda body (the lambda is an `invokedynamic` target, which I did not resolve with `javap -v`).
