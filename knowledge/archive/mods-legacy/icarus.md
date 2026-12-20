---
type: Mod
title: Icarus
description: Adds colourful and unique wings, worn in the Curios back slot.
resource: https://modrinth.com/mod/Dw7M6XKW
tags: [exploration, adventure, equipment, transportation]
mods: { icarus: "4.8.1" }
integrates: [curios]
testpack: test
status: stable
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-19T00:38:35Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/Icarus-NeoForge-4.8.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/icarus
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/icarus.jsonc]
---

# What it adds

- A set of colourful and unique wings, worn in a Curios back slot here (the Trinkets cape slot is Fabric-only).[^modrinth][^meta]
- About 83 items are registered.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Caelus API](/archive/mods-legacy/caelus.md), [Common Network](/mods/commonnetworking.md), [Curios API](/mods/curios.md), [Resourceful Config](/archive/mods-legacy/resourcefulconfig.md), [Sparkweave Engine](/archive/mods-legacy/sparkweave.md).[^meta]
- **Required by:** [Icarus: Re-Winged](/archive/mods-legacy/icarusrewinged.md)[^meta]

# Config

- [minecraft/config/icarus.jsonc](../../minecraft/config/icarus.jsonc): mod settings. As committed (unchanged since the first commit), its flight limits are `use_stamina_for_flight` true with `stamina_amount` 1.0 and `stamina_regen` 2.0, `required_food_amount` 6.001, `exhaustion_amount` 0.03, `max_height_enabled` true with `max_height_above_world` 64, and `armor_slows` true with `max_slowed_multiplier` 3.0. Read from the file; their effect in game isn't confirmed. The author switched all of those off in his own copy on 2026-12-18 (uncommitted), while trying to slow flight.
- **`wings_speed` (default 0.0125) is a push, not a speed** (read from the 4.8.1 jar's `IcarusClient`, 2026-12-18). On the player's own computer, each tick a winged player is fall-flying with forward held, the mod adds `look * s + (look * 1.5 - v) * s` to the velocity `v`, the firework rocket's formula with `s` as its strength; `s` is the setting, times 2.75 when looking within 15 degrees of straight up, and divided by an armour term when `armor_slows` is on. The setting has no minimum or maximum. Lowering it lowers the speed a player settles at holding forward (estimates from the formula, unmeasured: about 28 blocks a second at 0.0125, 17 at 0.005, 12 at 0.003, 5 at 0.001). It does nothing to gliding or diving, which are the game's own elytra physics: no Icarus setting caps them. A cap of the pack's own is B-235.
- **A changed value did not save for the author on 2026-12-18** ("the icarus flight speed setting doesn't seem to want to stick"): after his sitting the file held seven other changed settings and `wings_speed` still at 0.0125. Cause not proven; the likely one is the file edited by hand while the game ran, which writes its own copy back when its config screen saves. Change it with the game closed.

# Integration points

- [Curios API](/mods/curios.md): hard-requires Curios and tags its wings into the `curios:back` item tag (`data/curios/tags/item/back.json`), so they are worn in the Curios back slot.[^meta][^jar]
- Also has compat for Figura, which is not in the pack.[^jar]
- Neither Icarus nor [Caelus](/archive/mods-legacy/caelus.md) has a setting for how flight starts: wings open like an elytra, on a jump in mid-air, the same press [Wall-Jump TXF](/archive/mods-legacy/walljump.md) uses for its double jump. [Do a Barrel Roll](/mods/do_a_barrel_roll.md)'s `activation_behaviour` (`TRIPLE_JUMP` needs two jumps off the ground) does **not** reach the wings: it gates `Player.tryToStartFallFlying()`, while Caelus starts flight itself (`ClientMixinHooks.checkFlight` calls `startFallFlying()` and sends its own packet), so the gate is skipped (read in both jars, 2026-11-28; the author saw no change in game with Triple Jump set). The pack's own [Faetouched Fixes](../../fixes/docs/index.md) fixes this (`caelus_flight_gate`, B-079): with Triple Jump, the first mid-air jump is Wall-Jump's double jump and the wings open on the next (works in game, the author, 2026-11-29).

# Test pack

`test`: adds 83 items, no recipe types.

# Open questions

- Whether the wings fly in game is untested.

[^jar]: Installed jar `Icarus-NeoForge-4.8.0.jar`: compat code, data and metadata (reread 2026-11-17).
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
