---
title: Mob Roster & Spawns
summary: Overview of the pack's 272 non-misc mob types from 15 namespaces, third-party curation boundaries, and deferred InControl spawn work (B-022).
kind: spec
status: active
updated: 2027-01-01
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

- **Direction (the author, 2026-12-29):** "we're building our own behaviour systems and authoring custom mobs alongside removing basically everything vanilla". Behaviour comes from [Instinct](../../../suite/instinct/docs/index.md), creatures from the pack itself. Nothing new may lean on a vanilla creature or on another mod's creature behaviour. Which vanilla creatures go, and when, is the author's call; none has gone yet.
- **Curated third-party sources ([ADR 0011](../../decisions/0011-fae-and-fantasy-mobs.md)):**
  - **Twilight Forest:** Keep fae-fitting mobs only (`redcap`, `redcap_sapper`, `kobold`, `skeleton_druid`, `wraith`, `hostile_wolf`, `mist_wolf`, `deer`, `raven`; secondary: `troll`, `tiny_bird`, `boar`, `dwarf_rabbit`, `quest_ram`). Bosses unused.
  - **Alex's Caves:** Added for mechanically engaging creatures (subject to B-022 overlap trimming).
  - **Not in the pack since 2026-12-17:** Mowzie's Mobs, Enderman Overhaul, Rotten Creatures, and Variants & Ventures are removed; Alex's Mobs and Critters and Companions are disabled in `reference/modlist.csv`. Nothing may depend on their mobs.
  - **Switched off by the author on 2026-12-29:** Zombie Awareness, Creeper Overhaul, Longwings and Keeper Wisps. Zombies no longer track by sound, scent and light, only plain creepers spawn, and Gravestone alone keeps a dead player's belongings.
- **Easy NPC (`43` entity types) & Easy Model Entities (`3`):** Placed NPCs/models, never wild spawns; filter out when auditing natural ecology.
- **No Born in Chaos and no Feywild:** tried or weighed, and rejected by the author ([ADR 0011](../../decisions/0011-fae-and-fantasy-mobs.md)).

## Pack Roster Snapshot (272 Non-Misc Entity Types)

Counted from the game's biome and entity export of 2026-12-22, so still with Creeper Overhaul and Longwings (off since 2026-12-29), after [ADR 0012](../../decisions/0012-disabling-biomes.md) biome disabling (before InControl runtime filters). By category: 180 monsters, 53 creatures, 13 Alex's Caves cave/deep-sea, 10 water ambient, 9 ambient, 4 water creatures, 2 underground water creatures, 1 axolotl.

| Mod | Total | Natural Spawns | Structure / Egg / Preset Only | Dimensions with Natural Spawns |
|---|---:|---:|---:|---|
| Minecraft | 79 | 52 | 27 | Overworld 44, Nether 9, Twilight 9, End 2 |
| The Twilight Forest | 59 | 11 | 48 | Twilight 11 (none in the Overworld) |
| Alex's Caves | 44 | 36 | 8 | Overworld 36 (cave zones) |
| Easy NPC | 43 | 0 | 43 | — (hand/script placed presets) |
| Creeper Overhaul | 16 | 16 | 0 | Overworld 16 |
| BetterEnd / BetterNether | 12 | 12 | 0 | End 6, Nether 6 |
| Faetouched (KubeJS) | 6 | 0 | 6 | — (the Leshy, the Cantrip minion, four test mobs) |
| Easy Model Entities | 3 | 0 | 3 | — (placed models) |
| Longwings | 2 | 2 | 0 | Overworld 2, Twilight 2 |
| Oh The Biomes We've Gone / YUNG's Cave Biomes | 4 | 4 | 0 | Overworld 4 |
| Regions Unexplored | 1 | 1 | 0 | Overworld 1 |
| Supplementaries / GraveStone | 3 | 0 | 3 | — |

**Newer than that count:** the pack's own hound, [Sheerie](sheerie.md) and [moon moth](../../gameplay/textiles-moon-silk.md). The last two come by themselves, put down near players by server scripts, so no biome's spawn list names them.

## Key Overlap & Curation Notes (Pending B-022)

- **Thinner wildlife:** Without the removed and disabled mods, Overworld wildlife is mostly vanilla and the biome mods' own few.
- **Twilight Forest migration:** No Twilight mob spawns in the Overworld yet. The 12 Twilight biomes there (`minecraft/kubejs/data/twilightforest/worldgen/biome/`) have empty spawn lists, so nothing spawns in them since Longwings is off. 48 of 59 Twilight mobs spawn only in Twilight structures/spawners; placing `redcap`, `kobold`, `wraith`, `skeleton_druid`, and wolves in Overworld/Nether/End requires InControl or NeoForge spawn modifiers, plus replacing Twilight-specific drops.
- **A first sketch of who goes where** (2026-10-29, not decided): redcaps in hills and old-growth forest at night; kobolds in caves at the depth of cobalt ore; wraiths in swamps and dark forest at night; skeleton druids in dark forest at night; mist and hostile wolves in taiga and foggy biomes; deer, ravens, tiny birds, boars and dwarf rabbits as wildlife of forest and plains.

## Visualizer 3D Extraction Note

`tools/mob-dump/` (a one-off client mod run via `/mobdump`, never shipped in the pack) captures non-GeckoLib Java-rendered mobs (472 of 478 `Mob` subclasses; GeckoLib mods are read directly from `.geo.json`/`.animation.json`). Visualizer-specific rendering notes (`isNoAi` piglin shake guard, `.mcmeta` frame UV slicing, `entity_translucent` depth sorting, 0.02 px hairline culling) belong in `visualizer/` documentation when the visualizer is reworked.

## Open Questions

- Exact B-022 keep/trim spawn tables and drop swaps across Twilight Forest and Alex's Caves.
- Whether the 5 non-rendering mobs in `/mobdump` (Twilight knight phantom, plateau boss, rising zombie, snow guardian; Alex's Caves underzealot) need active-state capture in a future visualizer rebuild.

## Sources

- Archived v1 snapshots: [mobs.md](../../archive/pilot-v1-world/mobs.md), [0011-fae-and-fantasy-mobs.md](../../archive/pilot-v1-world/0011-fae-and-fantasy-mobs.md).
- Visualizer pipeline: `tools/mob-dump/README.md`, `prototypes/mobs/spec-mob-dump.md`.
