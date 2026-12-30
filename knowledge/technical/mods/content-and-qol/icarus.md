---
title: Icarus
summary: Wings worn in the Curios back slot; what its speed setting does, why the flight limits are off, and how flight starts beside Wall-Jump.
kind: reference
status: active
updated: 2026-12-30
covers:
  - minecraft/config/icarus.jsonc
---

# Icarus

**Mod ID:** `icarus`. Wings worn in the Curios back slot, with [Icarus: Re-Winged](../../../archive/mods-legacy/icarusrewinged.md) on top; [Caelus](../../../archive/mods-legacy/caelus.md) makes them fly.

## What the Author Wants

Flight slow enough to balance against travel on the ground and to keep chunk generation in check. Icarus alone can't do it, so a speed limit of our own is planned for Faetouched Fixes ([issue 50](https://github.com/acemagex/Faetouched/issues/50), "Not important now").

## The Speed Setting

- **`wings_speed` is a push, not a speed.** Each tick that a flying player holds forward, the mod adds the firework rocket's push with this strength (2.75 times as much when looking almost straight up). A lower value lowers the speed that settles.
- **It does nothing to gliding or diving.** Those are the game's own elytra physics, and no Icarus setting caps them.
- **Change it with the game closed.** A changed value once did not stay for the author. The likely cause is the running game writing its own copy back; not proven.

## The Limits Are Off

Stamina, hunger, the height limit and slower flight in armour are all switched off in `icarus.jsonc`. That began as the author's experiment of 2026-12-18, made while trying to slow flight. They stay off until our own speed limit exists; then both are decided together (the author, 2026-12-30).

## How Flight Starts

Wings open on a jump in mid-air, the same press as [Wall-Jump](../../../archive/mods-legacy/walljump.md)'s double jump. With Do a Barrel Roll set to `TRIPLE_JUMP`, the first jump in the air is the double jump and the next one opens the wings (seen by the author, 2026-11-29). [Faetouched Fixes](../../../../fixes/docs/runtime-and-ui.md) makes the wings keep to that setting (`caelus_flight_gate`).

## Sources

- `IcarusClient` read in `4.8.1` (2026-12-18); installed version: `reference/modlist.csv`.
- Archived v1 note: [archive/mods-legacy/icarus.md](../../../archive/mods-legacy/icarus.md).
