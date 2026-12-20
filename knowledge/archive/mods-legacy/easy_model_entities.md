---
type: Mod
title: Easy Model Entities
description: Turns Blockbench models into entities and block entities from data and resource pack profiles, without Java code.
resource: https://modrinth.com/mod/ngLoLP1P
tags: [pack-tooling, decoration, mobs]
mods: { easy_model_entities: "2.7.0" }
integrates: [entityculling]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:06Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/easy_model_entities-neoforge-1.21.1-2.6.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml, file list and EasyModelEntityCullingCompat, read 2026-11-20
  - id: modrinth
    resource: https://modrinth.com/mod/easy-model-entities
    title: Modrinth project page and its NeoForge 1.21.1 versions, read 2026-11-20
  - id: wiki
    resource: https://github.com/MarkusBordihn/BOs-Easy-Model-Entities/wiki
    title: Easy Model Entities wiki, cloned at commit 445bb999 (2026-10-16), summarised in the custom NPCs research notes
  - id: changelog
    resource: https://modrinth.com/mod/easy-model-entities/changelog
    title: Modrinth changelog of version 2.6.0, read by the reviewer 2026-11-20
  - id: dump
    resource: ../../../reference/dumps/entity_type.txt
    title: Registry dumps (entity types, items, blocks), refreshed 2026-11-21
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Host entities and host blocks whose model, texture and animations come from a Blockbench `.bbmodel` file, set up by two profiles: a server profile in a data pack (what it is and how it behaves) and a render profile in a resource pack (model, texture, scale, animation).[^modrinth]
- Automatic idle, walk, wing and tail motion, plus keyframe clips by name (`idle`, `walk`, `swim`, `fly`, `attack`, `hurt`, `death`, `sit`; since 2.5.0 `swim`, `hurt`, `death` and `sit` play by themselves when they apply, where the project page still says `hurt` and `death` play only when a command or a mod drives them); rotation and position keyframes only, no Molang.[^changelog][^wiki][^modrinth]
- Block entities from models: shrines, statues, altars, mimics.[^modrinth]
- Commands to list, validate, debug, summon and place profiles (`/easy_model_entities validate_profiles` and others), and bundled demo models in its own examples namespace (a wisp lantern, a shrine, a scarecrow, a training dummy among them).[^modrinth][^jar]
- A companion Blockbench plugin, the Easy Model Entities Exporter, that writes both packs and checks the model first.[^modrinth]
- The bundled demo models are not MIT: a README beside them reserves all rights and forbids reuse outside an unmodified EME release, so the pack can't copy them as a base.[^jar]
- Registers 4 items, 4 blocks and 4 entity types (ground, aquatic, amphibious and static hosts, `easy_model_entities:ground_entity` and the like); with it, Easy NPC adds `easy_npc:easy_model_entities_npc` and its spawn egg.[^dump]
- Marked an early release: settings, file formats and the export output may still change.[^modrinth]

# Role in the pack

The body for NPCs whose shape no skin can give: Easy NPC's Easy Model NPC type renders EME profiles (the author's call, 2026-11-20). **Works in game** (the author, 2026-11-21): the profiles list and validate, the demo creatures and the shrine block render and move, and an Easy Model NPC takes a demo model as its body. How to build them: [custom NPCs](/playbooks/custom-npcs.md).

# Dependencies

- **Requires**: NeoForge and Minecraft only.[^jar]
- **Optional / integrates with**: [Easy NPC: Core](/mods/easy_npc.md) and [Easy NPC: Config UI](/mods/easy_npc_config_ui.md) declare EME as an optional dependency, `[2.6.0,3.0.0)`; Core adds the Easy Model NPC type when EME is loaded, and Config UI the model screen that lists EME's profiles.[^meta][^npcjars]

# Config

None: no config file in `minecraft/config/`, and the jar refers to no `ModConfigSpec`, so it probably has none at all.[^jar]

# Integration points

- [EntityCulling](/mods/entityculling.md): EME's renderers call EntityCulling's `addDynamicEntityWhitelist` and `addDynamicBlockEntityWhitelist` by reflection for EME's host entities and block entities, so EntityCulling never occlusion-culls them (its models can reach past the vanilla bounds; the 2.2.0 changelog calls it improved compatibility with extended model bounds).[^jar][^changelog]

# Test pack

`test`: it adds entity types and blocks.

# Open questions

- Does it load `.bbmodel` files and profiles from `kubejs/assets` and `kubejs/data`?

[^jar]: `node tools/jar.js` on `easy_model_entities-neoforge-1.21.1-2.6.0.jar`: `META-INF/neoforge.mods.toml` (requires only NeoForge `[21.1.0,)` and Minecraft `[1.21.1,1.22)`), the file list (demo models under `assets/easy_model_entities_examples/`), and `EasyModelEntityCullingCompat` loading `dev.tr7zw.entityculling.EntityCullingModBase` and calling its whitelist methods, called from `EasyModelHostEntityRenderer` and `EasyModelHostBlockEntityRenderer`; `assets/easy_model_entities_examples/easy_model_entities/models/README.md` for the demo models' terms; no `ModConfig` or `ModConfigSpec` reference.
[^modrinth]: Modrinth `/v2/project/easy-model-entities` body and `/version` for NeoForge 1.21.1: 2.6.0 published 2026-10-16, MIT, client and server required, no dependencies.
[^wiki]: Easy Model Entities wiki at commit 445bb999: Supported Blockbench Features, Profile Reference, User Guide.
[^changelog]: The changelog of Modrinth version 9X141cCZ (2.6.0), entries 2.5.0 (swim, hurt, death and sit clips play automatically) and 2.2.0 (EntityCulling compatibility).
[^dump]: `reference/dumps/entity_type.txt`, `item.txt` and `block.txt`, imported 2026-11-21 after the author's world load.
[^meta]: `reference/mod-meta.json`: `optional` lists `easy_model_entities` for both `easy_npc` and `easy_npc_config_ui`.
[^npcjars]: `META-INF/neoforge.mods.toml` of `easy_npc-neoforge-1.21.1-7.18.0.jar` and `easy_npc_config_ui-neoforge-1.21.1-7.18.0.jar`: both declare `easy_model_entities` optional, `[2.6.0,3.0.0)`, ordering AFTER (read by the reviewer, 2026-11-20).
