---
title: Mob Roster & Spawns
summary: Overview of the pack's 432 non-misc mob types across 20 mods, third-party curation boundaries, and deferred InControl spawn work (B-022).
kind: spec
status: active
updated: 2026-12-20
covers:
  - minecraft/config/incontrol/**
depends_on:
  - knowledge/decisions/0011-fae-and-fantasy-mobs.md
  - knowledge/decisions/0012-disabling-biomes.md
relates_to:
  - knowledge/world/worldgen/dimensions.md
  - knowledge/guides/custom-npcs/index.md
---

# Mob Roster & Spawns

> Per-mob stats, hitboxes, biome spawn weights, loot tables, and 3D previews are generated dynamically in the local Visualizer (`mobs.json` via `tools/mob-dump/`), never hand-maintained here.

## Invariants

- **Curated third-party sources ([ADR 0011](../../decisions/0011-fae-and-fantasy-mobs.md)):**
  - **Twilight Forest:** Keep fae-fitting mobs only (`redcap`, `redcap_sapper`, `kobold`, `skeleton_druid`, `wraith`, `hostile_wolf`, `mist_wolf`, `deer`, `raven`; secondary: `troll`, `tiny_bird`, `boar`, `dwarf_rabbit`, `quest_ram`). Bosses unused.
  - **Mowzie's Mobs:** Keep **only** `lantern` (will-o'-the-wisp), `grottol`, and `foliaath`; disable all bosses and other mobs.
  - **Longwings:** Ambient butterflies and moths.
  - **Alex's Mobs, Alex's Caves & Zombie Awareness:** Added for mechanically engaging creatures and AI depth (subject to B-022 overlap trimming).
- **Easy NPC (`43` entity types) & Easy Model Entities (`3`):** Placed NPCs/models, never wild spawns; filter out when auditing natural ecology.
- **No Born in Chaos, Feywild, or MCreator mob packs:** Explicitly rejected for theme and scriptability ([ADR 0011](../../decisions/0011-fae-and-fantasy-mobs.md)).

## Pack Roster Snapshot (432 Non-Misc Entity Types)

Counted from the pack's biome/entity export after [ADR 0012](../../decisions/0012-disabling-biomes.md) biome disabling (before InControl runtime filters). By category: 247 monsters, 108 creatures, 26 ambient, 22 water ambient, 13 water creatures, 13 Alex's Caves cave/deep-sea, 2 underground water creatures, 1 axolotl.

| Mod | Total | Natural Spawns | Structure / Egg / Preset Only | Dimensions with Natural Spawns |
|---|---:|---:|---:|---|
| Alex's Mobs | 93 | 79 | 14 | Overworld 67, Nether 8, End 6, Twilight 6 |
| Minecraft | 79 | 52 | 27 | Overworld 44, Nether 9, Twilight 9, End 2 |
| The Twilight Forest | 59 | 11 | 48 | Twilight 11 (+ 12 Twilight biomes in Overworld) |
| Alex's Caves | 44 | 36 | 8 | Overworld 36 (cave zones) |
| Easy NPC | 43 | 0 | 43 | — (hand/script placed presets) |
| Enderman Overhaul | 23 | 17 | 6 | Overworld 11, Nether 4, End 2 |
| Mowzie's Mobs | 17 | 6 | 11 | Overworld 6, Nether 1, End 1, Twilight 1 |
| Creeper Overhaul | 16 | 16 | 0 | Overworld 16 |
| Critters and Companions | 16 | 16 | 0 | Overworld 16 |
| Rotten Creatures | 13 | 7 | 6 | Overworld 6, Nether 1 |
| BetterEnd / BetterNether | 12 | 12 | 0 | End 6, Nether 6 |
| Other (V&V, Longwings, BWG, YCB, RU, etc.) | 19 | 10 | 9 | Overworld / Twilight |

## Key Overlap & Curation Notes (Pending B-022)

- **Alex's Mobs vs. Vanilla overlap:** Both fill birds, fish, big cats, and bears across Overworld biomes — trim duplicates during B-022.
- **Creeper & Enderman variants:** Creeper Overhaul (16) and Enderman Overhaul (23) currently spawn alongside vanilla creepers and endermen.
- **Twilight Forest migration:** 48 of 59 Twilight mobs spawn only in Twilight structures/spawners; placing `redcap`, `kobold`, `wraith`, `skeleton_druid`, and wolves in Overworld/Nether/End requires InControl or NeoForge spawn modifiers, plus replacing Twilight-specific drops and hiding ~290 stranded items from EMI.
- **Mowzie's bosses:** Structure bosses are already prevented from spawning by [ADR 0016](../../decisions/0016-structure-keep-list.md) disabling their four structures; natural spawn disables for unwanted Mowzie's mobs remain in B-022.

## Visualizer 3D Extraction Note

`tools/mob-dump/` (a one-off client mod run via `/mobdump`, never shipped in the pack) captures non-GeckoLib Java-rendered mobs (472 of 478 `Mob` subclasses; GeckoLib mods are read directly from `.geo.json`/`.animation.json`). Visualizer-specific rendering notes (`isNoAi` piglin shake guard, `.mcmeta` frame UV slicing, `entity_translucent` depth sorting, 0.02 px hairline culling) belong in `visualizer/` documentation when the visualizer is reworked.

## Open Questions

- Exact B-022 keep/trim spawn tables and drop swaps across Twilight Forest, Mowzie's Mobs, Alex's Mobs, Creeper Overhaul, and Enderman Overhaul.
- Whether the 5 non-rendering mobs in `/mobdump` (Twilight knight phantom, plateau boss, rising zombie, snow guardian; Alex's Caves underzealot) need active-state capture in a future visualizer rebuild.

## Sources

- Archived v1 snapshots: [mobs.md](../../archive/pilot-v1-world/mobs.md), [0011-fae-and-fantasy-mobs.md](../../archive/pilot-v1-world/0011-fae-and-fantasy-mobs.md).
- Visualizer pipeline: `tools/mob-dump/README.md`, `prototypes/mobs/spec-mob-dump.md`.
