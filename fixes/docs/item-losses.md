---
title: "Fixes for Lost Items"
summary: "Mods that delete what players put into them, and the fixes: Biomes O' Plenty's chest boats, packages sent to a Bulk Fermenter, and Create's moving Deployers."
kind: reference
status: active
updated: 2026-12-24
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/biomesoplenty/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/biomesoplenty/**
  - fixes/src/main/java/net/faetouched/fixes/fix/dieselgenerators/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/dieselgenerators/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/create/DeployerHeldItemMixin.java
  - fixes/src/faultmod/java/net/faetouched/faults/*Loss*.java
depends_on:
  - fixes/docs/architecture.md
---

# Fixes for Lost Items

Faults that delete players' items without a crash or a line in the log. Items lost before a fix was installed do not come back.

## `bop_chest_boat_contents` (both sides)

- **Targets:** `biomesoplenty 21.1.0.14`.
- **Problem:** `ChestBoatBOP` replaces the game's two save methods and writes only its wood. A chest boat of Biomes O' Plenty is empty after its chunk unloads, the world closes or it goes through a portal ([#2025](https://github.com/Glitchfiend/BiomesOPlenty/issues/2025), open).
- **Fix:** at the end of both methods, the calls the game's own chest boat makes there (`addChestVehicleSaveData`, `readChestVehicleSaveData`). A loot table not opened yet is kept the same way.
- **Without the fix again:** the boat ignores the saved contents, and its next save deletes them.
- **Not mended:** the boats, with a chest or without, also forget that they are leashed.
- **Remove when:** `theBoatAloneForgetsItsContents` fails: the mod then saves the contents itself.

## `fermenter_packages` (both sides)

- **Targets:** `createdieselgenerators 1.21.1-1.3.16`, `create 6.0.10`.
- **Problem:** a Bulk Fermenter normally takes one stack of an item, and more only while a package is unpacked (`packagerMode`). `BulkFermenterUnpackingHandler` sets that on the block the packager faces, but the shared inventory asks the controller. Through any other block, the trial run into empty slots passes, the real one stores one stack of each item, and Create deletes the rest with the package ([#405](https://github.com/george8188625/Create-Diesel-Generators/issues/405), open).
- **Broken fermenters:** a contraption can take part of one away without telling the rest. The shared inventory keeps a slot for each missing block, and what a package puts there is deleted.
- **Fix:** the handler sets the flag on the controller, and refuses packages while a block of the fermenter is missing. A package that does not fit whole is refused and kept, as before.
- **Not mended:** funnels, hoppers and players can still put items into the slots of missing blocks. Placing or breaking a fermenter block there mends the fermenter.
- **Also changes:** a fermenter that already holds a full stack takes a package through all its blocks, as it does through its controller; before, the others refused it.
- **Remove when:** `theHandlerAloneSetsTheFlagOnTheBlockItFaces` fails: the mod then finds the controller itself.

## `deployer_held_item` (both sides)

- **Targets:** `create 6.0.10`.
- **Problem:** after a reload, a Deployer on a contraption gets its hand back the first time it moves or is clicked. The movement reads the item saved in it (`HeldItem`); the click does not. So the first click on a contraption that has not moved since its chunk loaded gives the player nothing, and writes what they hold over the saved item.
- **Fix:** the click reads the saved item too.
- **Remove when:** `theClickAloneNeverReadsTheSavedItem` fails: Create then reads it itself.

## Showing a loss

The fault mod ([development.md](development.md)) does in a real server what loses the items, and counts them: `-Dfaetouched.loss=chest_boat` on a bare server with Biomes O' Plenty, GlitchCore and TerraBlender, `fermenter` with Create and Create Diesel Generators, `deployer` with Create. Its `LOSS` lines end in `LOST` or `KEPT`; turn the fix off with `-Dfaetouched.fixes.<id>=false` for the control.

## Sources

- [Fixes.java](../src/main/java/net/faetouched/fixes/core/Fixes.java), [known bugs](../../reference/research/2026-12-24-known-bugs.md) (C3, C8, C9).
