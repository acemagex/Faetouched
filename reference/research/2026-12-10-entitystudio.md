# EntityStudio, read for custom mobs (2026-12-10)

The author's question (2026-12-10): is EntityStudio a good addition for authoring custom mobs with complex behaviour more easily? Read by a researcher from the web (CurseForge page, GitHub repository, docs); nothing installed, nothing run. Baseline: [Custom mobs with real mechanics](../../knowledge/proposals/custom-mobs.md) (EntityJS 1.5.2 with GeckoLib models).

**Verdict: not now.** It is an in-game, node-graph engine toolkit whose assets are binary files made in its editor, a two-week-old alpha with no KubeJS or GeckoLib link. Worth a second look once it has a stable release, and sooner only for something the EntityJS route cannot do at all (skinned-mesh bodies, a hierarchical AI with perception, an ability framework).

## What it is

- EntityStudio by KilaBash (Low-Drag-MC, the developer of LDLib2, Photon and Multiblocked2). CurseForge project 1837255: https://www.curseforge.com/minecraft/mc-mods/entitystudio . Source: https://github.com/Low-Drag-MC/EntityStudio (LGPL-3.0, created 2026-09-01, one contributor). Docs: https://low-drag-mc.github.io/LowDragMC-Doc/en/entitystudio/ (the `/en/` is needed). No Modrinth page found (four slugs gave 404).
- One release: `EntityStudio-1.21.1-21.0.0.3.alpha-neoforge`, updated 2026-12-06, 15 downloads when read. NeoForge 21.1.217 or newer, client and server.
- Requires LDLib2 2.2.49 and Photon 2.2.12 or newer (the versions the pack has since 2026-12-09), and bundles KilaGraph 21.1.0.18 and MineBox3D. The pack's own KilaGraph jar is 21.1.0.16 and disabled. KubeJS and GeckoLib are not dependencies.
- Photon 2 is CC BY-NC-SA 4.0 with extra terms; the CurseForge page says its non-commercial terms reach anyone who uses, distributes or builds on EntityStudio.

## How a mob is authored

- An editor opened in game with `/es editor`. A glTF/.glb model is imported; animation, movement, abilities, AI and scripts are editor assets and node graphs.
- A mob is a "prefab": a tree of objects with components, saved as `ldlib2/assets/es/prefabs/<name>.esprefab` (binary NBT: a version int and a root compound, `runtime/prefab/PrefabFile.java`). The other asset types (state tree, ability, effect, montage, anim graph) have their own codecs with undocumented formats.
- Every prefab runs on one of two fixed entity types (`StudioEntity`, `StudioLivingEntity`), not on a `Mob` subclass with a goal selector, so other mods' Java goals cannot be lent to it (inferred from the classes and the AI design).
- AI: an Unreal-style State Tree (states, tasks, conditions, utility scoring), an AI controller, senses, teams, targeting presets; custom nodes in Java (`@ScriptCallable`) or as graph nodes. Montages with notifies and an ability system (tasks, cooldowns, costs, cues) cover telegraphed attacks by design. Its own navigation system. Server-authoritative, with replicated components and variables.
- Spawning: `/es spawn <prefab>` and `/es spawn alive <prefab>`. Nothing documented on natural spawns, spawn eggs or loot tables. Bodies are saved only when `saved` is set.

## Against the EntityJS route

| | EntityStudio | EntityJS (installed) |
|---|---|---|
| Authoring | editor and node graphs, binary assets | text scripts, written by agents |
| Models | glTF skinned meshes, blend spaces, IK, cloth | GeckoLib from Blockbench (the pack's pipeline) |
| AI | State Tree, senses, utility scoring | goals, script goals with flags, a fixed Brain menu |
| Borrowing from installed mob mods | none (inferred) | goals, move controls, projectiles, whole-mob copies |
| KubeJS hooks | none found | native |
| Natural spawns, loot, taming, riding, a consumed right-click | undocumented | spawns, loot, taming and riding yes; no consumed right-click |
| Maturity | one alpha, two weeks old, one developer | 1.5.2, smoke test passed in game (B-046) |

## Not confirmed

The docs pages for State Trees, abilities, scripts and move graphs were not opened one by one (the index and four pages were); the formats of assets other than prefabs; whether natural spawning, loot, projectiles, riding, taming and right-click handling exist; whether its "Script" asset is text or a graph; whether Blockbench's glTF export imports cleanly; conflicts with the pack (it mixes into about 30 vanilla classes, Entity, LivingEntity, Mob, Player and chunk storage among them). The CurseForge file list was read only through a summarised page.
