---
title: EntityJS
summary: "KubeJS addon that registers new entities from scripts, with AI goals, GeckoLib models and animation, and spawn control."
kind: reference
status: active
updated: 2026-12-20
---

# EntityJS

**Mod ID:** `entityjs` `1.5.3` (`entityjs-1.5.3.jar`)

## What it adds

- A KubeJS plugin (`kubejs.plugins.txt` names `EntityJSPlugin`, plus a ProbeJS plugin) that lets startup scripts register new entity types: living mobs, animals, tamables, water creatures, projectiles and more, with callbacks for their behaviour.
- Script-side AI: goals and goal selectors added from server scripts, any Java goal class handed in, and a public `CustomGoal` a script can build itself and give movement flags.
- GeckoLib models, textures and animations from the default `kubejs` asset paths, with clips a server script can trigger; hitbox-only body parts; synced values between server and client.
- Copies of existing mobs (`createCustom` on a mob's class), with single methods overridden from script.
- Registers no items, blocks or entities of its own: everything comes from scripts. It does ship example assets under `assets/kubejs/` (81 files in the 1.5.2 jar, counted 2026-11-26): 72 GeckoLib models, mostly named after vanilla mobs (`cow.geo.json`) plus `npc`, `sasuke`, `vehicle` and `wyrm`; animations only for `sasuke` and `wyrm`; and 7 textures (`sasuke`, `wyrm`, and arrow and projectile textures for items and entities). Also one biome modifier file (`data/entityjs/neoforge/biome_modifier/event_based.json`) of EntityJS's own modifier type, probably how script spawn rules reach biomes (not checked).

## Role in the pack

The scripting layer for Faetouched's custom mobs ([Custom Mob Engineering](../../../world/creatures/custom-mob-engineering.md)): custom mobs are built with **EntityJS + KubeJS scripts alongside relevant custom `suite/` mods** (such as [Tendon](../../suite-bridges/suite-tendon.md) for client-side procedural IK).

The smoke test's two reference mobs (`kubejs:smoke_flyer` and `kubejs:raccoon_copy`, summon/spawn-egg only) live in [`smoke_entities.js`](../../../../minecraft/kubejs/startup_scripts/smoke_entities.js) and [`smoke_goals.js`](../../../../minecraft/kubejs/server_scripts/smoke_goals.js). Both guard their registration on `alexsmobs`, so they are **currently dormant** while `AlexsMobsNeo` is disabled in `reference/modlist.csv`.

The pack's first creature of its own is [the Leshy](../../../world/creatures/leshy-design.md) (`faetouched:leshy`, B-213, 2026-12-16).

**Traps read in the 1.5.2 source while building it** (2026-12-16): `newGlowingGeoLayer` with no `renderType` draws the layer's texture as a hard cutout, and that texture is the whole body's unless `textureResource` gives another; and there is no setting for a GeckoLib creature's shadow, but its renderer's `shadowRadius`, which EntityJS's access transformer makes public, can be set from `scaleModelForRender`. The layer builders' callbacks are never run on a dedicated server: EntityJS checks the side itself.

## Dependencies

- **Requires:** [KubeJS](kubejs.md) (2100.7.0-build.83 or newer), [GeckoLib](geckolib.md) (4.8.2 or newer).

## Config

No config files.

## Integration points

- [KubeJS](kubejs.md): an addon of it. Its plugin adds the entity builder types, the `EntityJSEvents` events and the goal helpers; `kubejs.classfilter.txt` keeps two internal packages (`util.overrides`, `probe`) out of scripts.
- Outside the pack: ProbeJS, through an optional plugin for script typings.

## Test pack

`light`: KubeJS plugin (`kubejs.plugins.txt`), so pack scripts that use EntityJS still load in the light pack.

## Open questions

- A dedicated server boot and a second client (synced values seen by another player) weren't covered by the smoke test.
- A pack mob in the `kubejs` namespace whose name matches one of the jar's example files (a vanilla mob name, `npc`, `sasuke`, `vehicle`, `wyrm`, or the `arrow` and `projectile` textures) would pick up that file from the default path unless the pack ships its own: name pack mobs so they don't collide, or check the jar's `assets/kubejs/` list first.
- Script-registered entity IDs live in saves: renaming or removing a mob later leaves unknown entities in worlds that have one.
- `reference/dumps/` doesn't hold the two smoke-mob IDs yet; they are in `extra-ids.txt` until the next import from a client world.

## Sources

- Installed jar `entityjs-1.5.3.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
