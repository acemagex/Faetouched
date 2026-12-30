---
title: Icarus
summary: Wings worn in the Curios back slot; what its speed setting does, what holds their speed, its other limits, and how flight starts beside Wall-Jump.
kind: reference
status: active
updated: 2026-12-30
covers:
  - minecraft/config/icarus.jsonc
---

# Icarus

**Mod ID:** `icarus`. Wings worn in the Curios back slot, with [Icarus: Re-Winged](../../../archive/mods-legacy/icarusrewinged.md) on top; [Caelus](../../../archive/mods-legacy/caelus.md) makes them fly.

## What the Author Wants

Flight slow enough to balance against travel on the ground and to keep chunk generation in check. Icarus alone can't do it, so [Faetouched Fixes](../../../../fixes/docs/flight-speed.md) holds the speed of every glide: a slower pace for the whole flight, and the most ahead, down and up, in `config/faetouched_fixes-server.toml`.

## The Speed Setting

- **`wings_speed` is a push, not a speed.** Each tick that a flying player holds forward, the mod adds the firework rocket's push with this strength (2.75 times as much when looking almost straight up). A lower value lowers the speed that settles.
- **It does nothing to gliding or diving.** Those are the game's own elytra physics, and no Icarus setting caps them. To make wings faster or slower, change our pace, not this: a stronger push also climbs more steeply.
- **Change it with the game closed.** A changed value once did not stay for the author. The likely cause is the running game writing its own copy back; not proven.

## The Limits Are Off

Stamina, hunger, the height limit and slower flight in armour are all switched off in `icarus.jsonc`. That began as the author's experiment of 2026-12-18, made while trying to slow flight. They stay off until our own speed limit exists; then both are decided together (the author, 2026-12-30).

What each one really does (read in `4.8.1`), and [what is proposed](../../../../reference/research/2026-12-30-flight-speed/README.md#the-other-limits):

- **Stamina** goes while forward is held and comes back on the ground, 400 in all (`icarus:max_stamina`). Empty, the wings only glide, or drop their wearer if `drop_out_of_sky_when_tired` is on.
- **Hunger** counts only while stamina is off: with it on, flying costs no food and needs none.
- **The height limit** wears the wings out above it. It keeps nobody down, and with `wings_durability` 0, as here, it does nothing at all.
- **Armour** weakens the push, up to `max_slowed_multiplier` times at 30 armour points. Gliding and diving stay as they are.

## How Flight Starts

Wings open on a jump in mid-air, the same press as [Wall-Jump](../../../archive/mods-legacy/walljump.md)'s double jump. With Do a Barrel Roll set to `TRIPLE_JUMP`, the first jump in the air is the double jump and the next one opens the wings (seen by the author, 2026-11-29). [Faetouched Fixes](../../../../fixes/docs/runtime-and-ui.md) makes the wings keep to that setting (`caelus_flight_gate`).

## Sources

- `IcarusClient` read in `4.8.1` (2026-12-18); installed version: `reference/modlist.csv`.
- Archived v1 note: [archive/mods-legacy/icarus.md](../../../archive/mods-legacy/icarus.md).
