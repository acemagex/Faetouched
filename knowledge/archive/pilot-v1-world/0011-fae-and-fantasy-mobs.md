---
type: Decision
title: 0011 Fae and fantasy mobs
description: The pack's creatures come from Twilight Forest (fae-fit mobs only), Mowzie's Mobs (three mobs), Longwings and, since 2026-11-20, Alex's Mobs, Alex's Caves and Zombie Awareness.
tags: [mobs, content]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:23:09Z }
mods: { twilightforest: "4.8.3345", longwings: "0.9.5", incontrol: "1.21-10.4.0", alexscaves: "2.0.4", alexsmobs: "1.22.10", zombieawareness: "1.21.0-1.13.2" }
sources:
  - id: b018
    resource: ../../reference/research/2026-10-28-fae-mobs-rowan.md
    title: "Researcher report for B-018 (2026-10-28): fae mob mods for 1.21.1 NeoForge, Feywild the best candidate"
  - id: tf
    resource: ../../reference/research/2026-10-29-twilight-forest-mobs.md
    title: "Researcher report (2026-10-29): Twilight Forest for mobs only, from the TeamTwilight 1.21.1 branch"
  - id: survey
    resource: ../../reference/research/2026-10-29-fae-fantasy-mob-survey.md
    title: "Researcher report (2026-10-29): fae and general fantasy mob mods for 1.21.1 NeoForge, read from their jars"
---

# Context

The pack is set in the realm of the fae ([the vision](/design/vision.md)), and nothing installed provided fae creatures. True folklore mobs (brownies, selkies, kelpies, banshees, dryads) don't exist for 1.21.1 NeoForge.[^b018][^survey] Two searches looked at fae mods first, then at general fantasy creatures that wouldn't be out of place in the realm.

# Decision

The author's choices (2026-10-29), all three installed the same day:

- **[The Twilight Forest](/mods/twilightforest.md)**, for its mobs only. The dimension will be disabled (portal creation off, plus a never-granted unlock advancement) and the bosses go unused. The shortlist with a strong fae fit: `redcap`, `redcap_sapper`, `kobold`, `skeleton_druid`, `wraith`, `hostile_wolf`, `mist_wolf`, `deer`, `raven`; with some fit: `troll`, `tiny_bird`, `boar`, `dwarf_rabbit`, `quest_ram`. Their spawn checks are generic, so In Control can place them in the overworld; redcaps, kobolds and wraiths otherwise appear only in Twilight Forest structures.[^tf]
- **[Mowzie's Mobs](/archive/mods-legacy/mowziesmobs.md)**: only `lantern` (the closest thing to a will-o'-the-wisp), `grottol` and `foliaath`, which the author judged to fit Minecraft's art style, unlike the rest of the mod.
- **[Longwings](/mods/longwings.md)**: ambient butterflies and moths, for atmosphere.

Rejected:

- **Feywild**: a standalone experience whose fae are non-thematic NPCs rather than creatures (the author). Its library [Quest Giver](/archive/mods-legacy/quest_giver.md), installed without it, was removed the same day.
- **Mythocraft**: the art. **Friends&Foes**: its mobs are Minecraft-specific. **Tomtenissar** and **Gnyfty Gnomes**: passed on. The survey's other candidates (Ice and Fire CE, Wisp & Willow, the Aether, Enchanted, Kobolds, Gnomes!) were not taken up.[^survey]

# Addendum 2026-11-20

The author added [Alex's Mobs Neo](/archive/mods-legacy/alexsmobs.md), [Alex's Caves Neo](/mods/alexscaves.md), [Born in Chaos](/archive/mods-legacy/born_in_chaos_v1.md) and [Zombie Awareness](/mods/zombieawareness.md), for mobs that are more interesting and difficult to deal with, not only stronger. How far they are trimmed, and their spawns, join B-022 with the mobs above.

Born in Chaos was removed the same day by the author: it doesn't quite suit the theme, and as an MCreator mod it didn't inspire confidence that it adds value the pack can't build better itself (its behaviours are compiled code that scripts can't adjust).

# Consequences

Deferred by the author, in order (backlog B-022):

1. **In Control spawn rules** for the Twilight Forest mobs, after the biome generation work (B-010), since the rules name biomes. A first sketch to start from: redcaps in hills and old-growth forest at night (they haunt ruined Border keeps); kobolds in caves at the depths of Kobold Ore, the cobalt the pack already names after them; wraiths in swamps and dark forest at night; skeleton druids in dark forest at night; mist and hostile wolves in taiga and foggy biomes; deer, ravens, tiny birds, boars and dwarf rabbits as forest and plains wildlife.
2. **Disabling and configuring** Twilight Forest (the dimension) and Mowzie's Mobs (every other mob, the bosses and their structures).
3. **Drops and EMI**: swapping the drops that only make sense in Twilight Forest (torchberries, magic beans, raven feathers, raw venison, the magic map focus), and hiding its roughly 290 items and 525 recipes from EMI.

Until then, both mods run with their defaults apart from the Uncrafting Table (off, 2026-11-17) and the 12 Twilight biomes remade in the overworld (B-035): the portal still works, and Mowzie's spawns everything.

# Revisit if

- A 1.21.1 NeoForge mod adds true folklore fae (brownies, selkies, kelpies, banshees).
- Twilight Forest misbehaves with the pack's performance mods. None seen so far: it has run beside Create 6.0.10, Sodium and C2ME since 2026-10-29, its biomes generate in the overworld (the author, 2026-11-18), and the 2026-11-23 log holds only cosmetic Twilight Forest warnings. The Twilight dimension itself hasn't been visited under C2ME, and Iris shaders (off) and Distant Horizons (disabled) stay untested.[^tf]

[^b018]: `reference/research/2026-10-28-fae-mobs-rowan.md`, section 1.
[^tf]: `reference/research/2026-10-29-twilight-forest-mobs.md`, sections 2 to 5 and its Unconfirmed list.
[^survey]: `reference/research/2026-10-29-fae-fantasy-mob-survey.md`, sections A and B and the ranking.
