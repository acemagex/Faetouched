---
title: Structure Authoring & Spec Rules
summary: File layout, Structure Dev world commands, spec.json connector and orientation rules, and piece-building guidelines for clean terrain seating.
kind: guide
status: active
updated: 2026-12-30
covers:
  - structures/**
  - minecraft/kubejs/server_scripts/structure_dev.js
  - minecraft/config/paxi/datapacks/faetouched_structure_dev/**
relates_to:
  - knowledge/guides/structure-dev/wiring-and-testing.md
  - knowledge/world/structures/tools-and-rules.md
---

# Structure Authoring & Spec Rules

## File Layout

| Path | Role |
|---|---|
| `structures/<name>/spec.json` | Hand-written structure definition: connectors, pieces (size, placeholder ops, jigsaws), exploded plan, variant rows, and wiring settings |
| `structures/<name>/manifest.json` | Tool-managed tracker marking each piece as `placeholder` or `author` (exported from a world) with its size |
| `minecraft/kubejs/data/faetouched/structure/<name>/<kind>/<variant>.nbt` | Active base pieces (placeholders until replaced by author exports) |
| `minecraft/kubejs/data/faetouched/structure/<name>/levels/<level>/<kind>/<variant>.nbt` | Generated per-level piece copies written by `wire` with resolved jigsaw pool IDs — never edit by hand |
| `minecraft/kubejs/data/faetouched/worldgen/template_pool/<name>/*.json`, `worldgen/structure/<name>.json` | Generated pools and structure JSON written by `wire` (no structure set until ready for natural generation) |
| `minecraft/config/paxi/datapacks/faetouched_structure_dev/` | Structure Dev world preset (`minecraft:normal` tag) and generated `function/dev/<name>/` helpers (`layout`, `fill`, `build`) |
| `minecraft/kubejs/server_scripts/structure_dev.js` | Registers `/structuredev save <name>` and `/structuredev list <name>` |

## In-Game Author Workflow

1. Create a Creative world with **World Type: Structure Dev** and cheats enabled (void overworld with a spawn stone platform).
2. Run `/function faetouched:dev/<name>/layout`: sets daytime, disables weather/mobs, loads the area, teleports near origin, and draws the exploded layout boxes (corner structure block with visible outline, floor glass plate, label sign, and chains across gaps showing connected doorways).
   - Joined pieces sit **3 blocks apart** (`spec.gap`) so outlines and signs have room; nested pieces (such as a house on a deck pad) are lifted clear of their parent box.
3. Run `/function faetouched:dev/<name>/fill` **once** at the start to paste placeholder pieces. Placeholders omit air so they overlay without clearing; once saved pieces exist, they contain air and replace box contents — never run `fill` over active work in progress. (The generated `build` function is also emitted alongside `layout` and `fill`.)
4. Build inside each box. Keep jigsaw blocks on their assigned boundary faces, or move one deliberately and note it (`export` reports every changed or moved jigsaw).
5. Save every box within 16 chunks to disk with `/structuredev save <name>`. **Never trigger structure blocks with redstone** — vanilla's redstone save handler passes `writeToDisk = false`, saving to memory only.
6. Record the save folder name under `minecraft/saves/` for `tools/structure-dev.js export`.
7. Judge assembled structures in a **separate normal Creative world** via `/place structure faetouched:<name>` inside an allowed biome. Inside the Structure Dev world itself, local `generated/faetouched/structures/` files override base pieces while `levels/` copies stay on the older pack export.

## Spec Rules (`structures/<name>/spec.json`)

- **Coordinates:** `+X` east, `+Y` up, `+Z` south inside each piece box.
- **Unrotated plan:** The exploded plan never rotates pieces — each child joins by a jigsaw facing opposite its parent's, matching the saved orientation. Minecraft rotates pieces freely during worldgen.
- **Walking doorways:** Place horizontal doorways in the walking surface with `final` set to the floor block (`planks`, `dirt_path`).
- **One box per piece:** A piece reused in multiple places appears once in `plan`; extra variants sit in `rows` south of the plan.
- **Levelled pools:** Pools may use `{level}` or a per-level map (`{"l1": ..., "l2": ...}`). Base NBT files hold `level` / `by_level` placeholders because pool IDs cannot contain braces; `wire` generates one file per level under `levels/<level>/`, matching jigsaws by coordinate and refusing any jigsaw absent from the spec.
- **Pools, projection & weight:** Each piece lists its `pools`, `projection` (`rigid` default, or `terrain_matching` for ground-following paths), and `weight` (`1–150`, default `1`).
- **Wiring block:** Configures `engine` (`yungsapi:yung_jigsaw`, depth up to `128`, or `minecraft:jigsaw`, depth up to `20`), `size`, `max_distance_from_center` (cap `116` when using vanilla `terrain_adaptation`), `biomes`, `start_height`, `project_start_to_heightmap`, `terrain_adaptation`, and `processors`. (Lithostitched's jigsaw engine is not yet wired.)
- **Placeholders:** Defined as ordered `["fill" | "walls" | "sphere", block, a, b]` ops with jigsaws overlaid. Support-dependent blocks (lanterns, torches, ladders, flowers) must sit on full blocks — not dirt paths, which drop lanterns on first save.

## Piece-Building Rules for Clean Terrain Seating

Apply [Structure Tools & Placement Rules](../../world/structures/tools-and-rules.md) to every built piece:

- **Ground pieces carry their ground:** Include a foundation skirt or roots below the floor (`beard_thin` fills only ~4–6 blocks) and place the floor at layer `1` (layer `0` and below fill; layer `1+` carves).
- **Elevated pieces stand on legs, not earth mounds:** Place a marker block where posts descend so pillar processors can extend struts downward, and disable terrain adaptation on elevated pieces. `wire` can't yet do either for single pieces: it writes one processor list and one terrain setting for the whole structure.
- **Use `structure_void` outside rooms:** Save real `air` only inside rooms and immediately above walkways; fill the rest of the box with `structure_void` so structures do not shear neighboring trees. Use `/fillstructurevoid <radius>` (Command Structures) before restoring interior air.
- **Flat, terrain-matching paths:** Place path doorways in the walking layer and use processor rules to convert water crossings into planks or bridge blocks.

## Sources

- Archived v1 snapshot: [structure-dev.md](../../archive/v1-snapshots/playbooks/structure-dev.md).
