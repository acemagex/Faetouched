---
title: "Fixes for Lost Items"
summary: "Mods that delete what players put into them, and the fixes: Biomes O' Plenty's boats and packages sent to a Bulk Fermenter."
kind: reference
status: active
updated: 2026-12-24
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/biomesoplenty/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/biomesoplenty/**
  - fixes/src/main/java/net/faetouched/fixes/fix/dieselgenerators/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/dieselgenerators/**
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
- **Remove when:** `theBoatAloneForgetsItsContents` fails: the mod then saves the contents itself.

## `bop_boat_leash` (both sides)

- **Targets:** `biomesoplenty 21.1.0.14`.
- **Problem:** the save methods of `BoatBOP` and `ChestBoatBOP` also leave out the leash. A leashed boat is loose after its chunk unloads or the world closes, and the lead is gone.
- **Fix:** at the end of both methods of both boats, the calls the game's own boat makes there (`writeLeashData`, `readLeashData`). What happens to the lead from then on is the game's own code.
- **Remove when:** `theBoatAloneForgetsItsLeash` fails: the mod then saves the leash itself.

## `fermenter_packages` (both sides)

- **Targets:** `createdieselgenerators 1.21.1-1.3.16`, `create 6.0.10`.
- **Problem:** a Bulk Fermenter normally takes one stack of an item, and more only while a package is unpacked (`packagerMode`). `BulkFermenterUnpackingHandler` sets that on the block the packager faces, but the shared inventory asks the controller. Through any other block, the trial run into empty slots passes, the real one stores one stack of each item, and Create deletes the rest with the package ([#405](https://github.com/george8188625/Create-Diesel-Generators/issues/405), open).
- **Broken fermenters:** a contraption can take part of one away without telling the rest. The shared inventory keeps a slot for each missing block, and what a package puts there is deleted.
- **Fix:** the handler sets the flag on the controller, and refuses packages while a block of the fermenter is missing. A package that does not fit whole is refused and kept, as before.
- **Not mended:** funnels, hoppers and players can still put items into the slots of missing blocks. By the code, putting a fermenter block back into the gap mends it, and breaking one does so only while the controller still stands.
- **Also changes:** a fermenter that already holds a full stack takes a package through all its blocks, as it does through its controller; before, the others refused it.
- **Remove when:** `theHandlerAloneSetsTheFlagOnTheBlockItFaces` fails: the mod then finds the controller itself.

## Showing a loss

The fault mod ([development.md](development.md)) does in a real server what loses the items, and counts them: `-Dfaetouched.loss=chest_boat` or `boat_leash` on a bare server with Biomes O' Plenty, GlitchCore and TerraBlender, `fermenter` with Create and Create Diesel Generators. Its `LOSS` lines end in `LOST` or `KEPT`, or say `FAILED` (a package wrongly refused, or an error); the game's own boat in `boat_leash` must always be `KEPT`. Turn the fix off with `-Dfaetouched.fixes.<id>=false` for the control.

## Sources

- [Fixes.java](../src/main/java/net/faetouched/fixes/core/Fixes.java), [known bugs](../../reference/research/2026-12-24-known-bugs.md) (C3, C8).
