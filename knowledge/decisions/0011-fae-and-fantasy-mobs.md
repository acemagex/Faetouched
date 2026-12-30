---
title: "0011 Fae and Fantasy Mobs"
summary: Faerie's creatures become the pack's own; until then curated Twilight Forest and Alex's Caves mobs. Four more creature mods left on 2026-12-29.
kind: decision
status: active
updated: 2026-12-30
relates_to:
  - knowledge/world/creatures/roster-and-spawns.md
  - knowledge/world/worldgen/dimensions.md
---

# 0011 Fae and Fantasy Mobs

## Context

Faetouched is set in Faerie, yet no installed 1.21.1 NeoForge mod supplies true folklore fae (brownies, selkies, kelpies, banshees, dryads). The pack needed creatures that fit Faerie visually and add mechanical depth beyond basic stat sponges.

## Decision

Curate fae-fitting and mechanically engaging creatures from existing NeoForge 1.21.1 mods (author calls, 2026-10-29 and 2026-11-20), supplemented by custom pack creatures built on EntityJS + GeckoLib:

- **The Twilight Forest (mobs & 12 biomes only):** Close the Twilight dimension and leave bosses unused. Repurpose strong fae fits (`redcap`, `redcap_sapper`, `kobold`, `skeleton_druid`, `wraith`, `hostile_wolf`, `mist_wolf`, `deer`, `raven`) and secondary fauna (`troll`, `tiny_bird`, `boar`, `dwarf_rabbit`, `quest_ram`) in the overworld through spawn rules. Placing them in the Nether and the End is only a draft's idea and [still open](../world/worldgen/dimensions.md).
- **Longwings:** Ambient butterflies and moths.
- **Alex's Caves & Zombie Awareness (addendum 2026-11-20):** Added for mechanically interesting creature interactions and AI depth, to be trimmed for ecological overlap under B-022.
- **Mods that left (addendum 2026-12-17):** Mowzie's Mobs (kept until then for `lantern`, `grottol`, and `foliaath`), Enderman Overhaul, and Rotten Creatures are removed; Alex's Mobs and Critters and Companions are disabled. The will-o'-the-wisp and grottol roles are open again.
- **The pack's own creatures (addendum 2026-12-29):** the author switched off Zombie Awareness, Creeper Overhaul, Longwings and Keeper Wisps, since "we're building our own behaviour systems and authoring custom mobs alongside removing basically everything vanilla". The curated mods above are a stopgap, not the aim.

## Alternatives Rejected

- **Feywild** (plus Quest Giver): Standalone progression with non-thematic NPC-style fae rather than wild creatures.
- **Born in Chaos** (tried and removed 2026-11-20): Theme mismatch; compiled MCreator behaviours cannot be tuned cleanly from scripts.
- **Mythocraft** (its art), **Friends&Foes** (its mobs are Minecraft-specific), **Tomtenissar** and **Gnyfty Gnomes** (passed on).

Not taken up, but never judged either: Ice and Fire CE, Wisp & Willow, the Aether, Enchanted, Kobolds, Gnomes!

## Consequences

- The Twilight dimension is closed and its stranded items are hidden from EMI ([The Twilight Forest](../technical/mods/mobs-and-combat/twilightforest.md)).
- Deferred B-022 work: author InControl/biome spawn rules for kept Twilight mobs and replace Twilight-specific drops.
- Live roster details and spawn counts live in [Mob Roster & Spawns](../world/creatures/roster-and-spawns.md).

## Revisit If

- A well-maintained 1.21.1 NeoForge mod adds true folklore fae matching Minecraft's art style.
- Twilight Forest develops performance conflicts with Create, Sodium, C2ME, or shaders.

## Sources

- Archived v1 ADR: [0011-fae-and-fantasy-mobs.md](../archive/pilot-v1-world/0011-fae-and-fantasy-mobs.md); research reports in `reference/research/2026-10-28-fae-mobs-rowan.md` and `2026-10-29-*`.
