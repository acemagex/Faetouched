---
type: Mod
title: EntityJS
description: KubeJS addon that registers new entities from scripts, with AI goals, GeckoLib models and animation, and spawn control.
resource: https://modrinth.com/mod/OvPZ16yX
tags: [pack-tooling, library, management, mobs]
mods: { entityjs: "1.5.3" }
integrates: [kubejs]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:06Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/entityjs-1.5.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml, kubejs.plugins.txt, kubejs.classfilter.txt and the file list
  - id: src
    resource: https://github.com/liopyu/EntityJS/tree/5e49bbf
    title: EntityJS source at 1.5.2 (BaseLivingEntityBuilder, GlowingGeoLayerJS, KubeJSEntityRenderer), read 2026-12-16 in reference/source/EntityJS, and the installed jar's META-INF/accesstransformer.cfg
  - id: modrinth
    resource: https://modrinth.com/mod/entityjs
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: custom
    resource: ../proposals/custom-mobs.md
    title: Custom mobs with real mechanics (EntityJS read from source at 1.5.2, and the B-046 smoke test in game, 2026-11-23)
  - id: smoke
    resource: ../../prototypes/custom-mobs/smoke-test/README.md
    title: The EntityJS smoke test (B-046): what the two test mobs do and the in-game checklist
---

# What it adds

- A KubeJS plugin (`kubejs.plugins.txt` names `EntityJSPlugin`, plus a ProbeJS plugin) that lets startup scripts register new entity types: living mobs, animals, tamables, water creatures, projectiles and more, with callbacks for their behaviour.[^jar][^custom][^modrinth]
- Script-side AI: goals and goal selectors added from server scripts, any Java goal class handed in, and a public `CustomGoal` a script can build itself and give movement flags.[^custom]
- GeckoLib models, textures and animations from the default `kubejs` asset paths, with clips a server script can trigger; hitbox-only body parts; synced values between server and client.[^custom]
- Copies of existing mobs (`createCustom` on a mob's class), with single methods overridden from script.[^custom]
- Registers no items, blocks or entities of its own: everything comes from scripts.[^meta] It does ship example assets under `assets/kubejs/` (81 files in the 1.5.2 jar, counted 2026-11-26): 72 GeckoLib models, mostly named after vanilla mobs (`cow.geo.json`) plus `npc`, `sasuke`, `vehicle` and `wyrm`; animations only for `sasuke` and `wyrm`; and 7 textures (`sasuke`, `wyrm`, and arrow and projectile textures for items and entities). Also one biome modifier file (`data/entityjs/neoforge/biome_modifier/event_based.json`) of EntityJS's own modifier type, probably how script spawn rules reach biomes (not checked).[^jar]

# Role in the pack

The route for the pack's own mobs ([custom mobs](/world/creatures/custom-mob-engineering.md), still a draft proposal): EntityJS with goals, movement controls and projectiles borrowed from the installed mob mods, and no Java mod of our own (the author's preference, 2026-11-23). Added to the pack on the author's go-ahead (2026-11-26, B-073), after the B-046 smoke test passed in a separate test instance.[^custom]

The smoke test's two mobs moved into the pack with it as the working reference: `kubejs:smoke_flyer` (a flyer with Alex's Mobs' flight controller, a tail hitbox, a telegraph clip and script goals with flags) and `kubejs:raccoon_copy` (a copy of Alex's raccoon). Neither spawns naturally: `/summon` or the spawn egg only. Both register only when Alex's Mobs is loaded. Scripts: [`smoke_entities.js`](../../minecraft/kubejs/startup_scripts/smoke_entities.js) and [`smoke_goals.js`](../../minecraft/kubejs/server_scripts/smoke_goals.js); the flyer's model, animation and texture are placeholders.[^smoke]

The pack's first creature of its own is [the Leshy](/world/creatures/leshy-design.md) (`faetouched:leshy`, B-213, 2026-12-16).

**Traps read in the 1.5.2 source while building it** (2026-12-16): `newGlowingGeoLayer` with no `renderType` draws the layer's texture as a hard cutout, and that texture is the whole body's unless `textureResource` gives another; and there is no setting for a GeckoLib creature's shadow, but its renderer's `shadowRadius`, which EntityJS's access transformer makes public, can be set from `scaleModelForRender`. The layer builders' callbacks are never run on a dedicated server: EntityJS checks the side itself.[^src]

# Dependencies

- **Requires:** [KubeJS](/mods/kubejs.md) (2100.7.0-build.83 or newer), [GeckoLib](/mods/geckolib.md) (4.8.2 or newer).[^jar][^meta]

# Config

No config files.

# Integration points

- [KubeJS](/mods/kubejs.md): an addon of it. Its plugin adds the entity builder types, the `EntityJSEvents` events and the goal helpers; `kubejs.classfilter.txt` keeps two internal packages (`util.overrides`, `probe`) out of scripts.[^jar]
- Outside the pack: ProbeJS, through an optional plugin for script typings.[^jar]

# Test pack

`light`: KubeJS plugin (`kubejs.plugins.txt`), so pack scripts that use EntityJS still load in the light pack.

# Open questions

- A dedicated server boot and a second client (synced values seen by another player) weren't covered by the smoke test.[^custom]
- A pack mob in the `kubejs` namespace whose name matches one of the jar's example files (a vanilla mob name, `npc`, `sasuke`, `vehicle`, `wyrm`, or the `arrow` and `projectile` textures) would pick up that file from the default path unless the pack ships its own: name pack mobs so they don't collide, or check the jar's `assets/kubejs/` list first.[^jar]
- Script-registered entity IDs live in saves: renaming or removing a mob later leaves unknown entities in worlds that have one.[^custom]
- `reference/dumps/` doesn't hold the two smoke-mob IDs yet; they are in `extra-ids.txt` until the next import from a client world.

[^jar]: Installed jar `entityjs-1.5.2.jar`: META-INF/neoforge.mods.toml (dependencies and version ranges), kubejs.plugins.txt, kubejs.classfilter.txt, the file list (`assets/kubejs/`, `data/entityjs/neoforge/biome_modifier/event_based.json`), read 2026-11-26.
[^src]: `GlowingGeoLayerJS.render` (the cutout default) and `getTextureResource`; `BaseLivingEntityBuilder.newGlowingGeoLayer` (the `FMLLoader.getDist()` check) and `scaleModelForRender`; `EntityRenderer shadowRadius` in the access transformer.
[^modrinth]: Modrinth project summary for `entityjs`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, data namespaces, registry counts, config files), regenerated 2026-11-26.
[^custom]: [Custom mobs with real mechanics](/world/creatures/custom-mob-engineering.md): "EntityJS in detail", "Borrowing without a Java mod" and "A smoke test".
[^smoke]: `prototypes/custom-mobs/smoke-test/README.md`: the two mobs, their placeholders and the checklist.
