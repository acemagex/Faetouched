---
title: InControl
summary: Gives control over mob spawns.
kind: reference
status: active
updated: 2026-12-30
covers:
  - minecraft/config/incontrol-server.toml
  - minecraft/config/incontrol/**
---

# InControl

**Mod ID:** `incontrol` `1.21-10.5.0` (`incontrol-1.21-10.5.0.jar`)

## What it adds

- Lets you control mob spawns.
- The config folder has rule files named spawn, spawner, loot, experience, phases, events and others, so it covers more than spawns.

## Role in the pack

None today: every rule file is empty. It is one of the two routes for moving Twilight mobs into the pack's own biomes and for trimming overlaps, which is still open ([roster](../../../world/creatures/roster-and-spawns.md#key-overlap--curation-notes-pending-b-022)).

## Stopping a mob from spawning

**Out of some biomes, or all:** NeoForge's own modifier takes it off the biomes' spawn lists. A new file in `minecraft/kubejs/data/faetouched/neoforge/biome_modifier/`, read when a world opens:

<!-- schema: none: a biome modifier, NeoForge's own format -->
```json
{ "type": "neoforge:remove_spawns", "biomes": "#minecraft:is_overworld", "entity_types": "minecraft:zombie_villager" }
```

**Only in one biome, or by height, light or time:** a rule in `minecraft/config/incontrol/spawn.json`, a list read from the top, where the first rule that fits decides:

<!-- schema: none: InControl's own format -->
```json
[
  { "mob": "minecraft:zombie_villager", "biome": "minecraft:swamp", "result": "default" },
  { "mob": "minecraft:zombie_villager", "result": "deny" }
]
```

- `default` leaves the game's own checks (light, room) in force; `allow` passes over them.
- Left out, `when` is `position`: the check of the place, for natural spawns and for spawner blocks. `onjoin`, `finalize` and `despawn` are the others.
- A rule limits what already spawns there. It adds a mob to no biome.
- **Let Me Despawn is a second hand in this:** mobs from spawner blocks and trial spawners may vanish even when something tells them to stay, and picking up an item no longer keeps a mob (its defaults, `letmedespawn.json5`). A creature that must stay needs a name, or a check in the game.
- **`/incontrol reload`** reads the files again without a restart. **`/incontrol debug`** switches a record on, and `/incontrol debug lastfail <mob>` then says why a spawn failed.
- The visualizer's spawn weights come from the biomes' lists, so they show a modifier but no rule.

## Dependencies

- **Optional / integrates with:** [KubeJS](kubejs.md).

## Config

- [incontrol-server.toml](../../../../minecraft/config/incontrol-server.toml): `cacheRetentionTicks` is at 10000 instead of 10, since every rule file is empty and the counting would serve nobody (the author, 2026-12-24). **Set it back to 10 before writing a rule that counts creatures**, or its counts may be off for minutes.
- [incontrol/](../../../../minecraft/config/incontrol/), JSON rule files such as spawn.json, loot.json and phases.json

## Integration points

- [KubeJS](kubejs.md): an optional dependency backed by compat code (`mcjty/incontrol/compat/KubeJSSupport` with boolean, integer, double and variable conditions), which the spawn, loot, experience, phase and event rules refer to.
- Also has compat for Enigma, Baubles, CustomNPCs, Game Stages, Lost Cities and Serene Seasons, which are not in the pack.
- The other direction: [Astages](astages.md) ships an InControl integration folder.

## Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: management, mobs, utility).

## Open questions

- What the KubeJS rule conditions are called and how a script sets them has not been read from the code.

## Sources

- The old page named `10.3.1` as its jar; `10.4.0` and `10.5.0` were not read through. Installed version: `reference/modlist.csv`.
- Tracked pack files: `minecraft/config/incontrol-server.toml`, `minecraft/config/incontrol/**`.
