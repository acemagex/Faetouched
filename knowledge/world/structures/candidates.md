---
title: Custom Structure Candidates
summary: Pack-specific story and system structures, fae counterparts for ADR 0016 disabled structures, 12-item priority shortlist, and open design questions.
kind: proposal
status: draft
updated: 2026-12-20
depends_on:
  - knowledge/decisions/0016-structure-keep-list.md
  - knowledge/world/folklore/index.md
relates_to:
  - knowledge/world/structures/tools-and-rules.md
  - knowledge/world/worldgen/fae-glades.md
  - knowledge/guides/structure-dev/index.md
---

# Custom Structure Candidates

> **Status: Draft design menu.** The author builds pieces in the Structure Dev world (`faetouched:fae_treehouse_village` is first in progress); agents wire pools, boxes, and specs. For the 220-entry folklore reference catalog, see [Folklore](../folklore/index.md).

## Pack-Specific Story & System Places

The author's own places of 2026-12-14 ([notes](../../../reference/research/2026-12-14-author-cast-and-places.md)) come first where they differ from this list.

Places called for directly by Faetouched's vision, plotline, materials, and gases (dressed in [Folklore](../folklore/index.md) motifs):

- **Arrival site:** Half-swallowed survey camp near spawn (tent, tripod, field notes) introducing the Veil and Stage 1.
- **Workshops of earlier mortals:** Ruins of prior humans taken by Faerie (Thomas the Rhymer / Robert Kirk motif) holding hint journals.
- **The Merchant's crossing:** Toll bridge, ford, or caravan halt at a thin place (Stage 2).
- **Five Noble Seats (Stage 3):** Rootwarden (great tree / nemeton), Pale Huntsman (winter lodge by Herne's Oak), Glasswright (glass fortress / Caer Wydyr), Ember Countess (Unseelie pleasure court in the Nether / Venusberg), Dowager Apothecary (physic lake garden / Llyn y Fan Fach).
- **The Rulers' Court & Market Hall:** Elfhame under a great hill (Stage 4, teind cycle) + Goblin Market / fairy fair hall for the Stage 3–4 economy.
- **War camp & sleeping host:** Stage 4 camps and the sleeping army under the hill; plus the **iron-sick hospice**.
- **Resource & gas landmarks:** Bog-iron beds & bloomery ruin; starfall crater (source for `starfall_iron`); sidhe-silver lode inside a sídh; quicksilver spring; wisp hollows (glimmermist); miasma mires (bog miasma); rime shrines (blue/packed ice on cold heights — rime never spawns as natural clouds); moonwater pools (fill at full moon).
- **Fae hamlets:** Treehouse village (in progress), toadstool hamlet, crannóg lake village, night-workshop town.

## Counterparts for ADR 0016 Disabled Structures

[ADR 0016](../../decisions/0016-structure-keep-list.md) disabled vanilla and mod structures outside the 40-structure keep list. Candidate fae replacements where gameplay or loot needs a new home:

| Disabled Structure | Fae Counterpart Candidates |
|---|---|
| Villages | Fae hamlets (treehouse village, toadstool hamlet, crannóg village, night-workshop town) |
| Pillager outpost | The redcap's tower |
| Mineshaft | Knockers' mine, kobold mine (cobalt, nickel, firedamp) |
| Stronghold (End access) | Passage tomb or sídh holding a player-earned Veil gate |
| Ocean monument | Finfolkaheem, Tír fo Thuinn |
| Ocean ruins & shipwrecks | Ys, Cantre'r Gwaelod (bell bronze), Lyonesse, merrow's house |
| Buried treasure | Leprechaun's crock, spriggan's cairn |
| Desert & jungle temples | Nymphaeum, houses of the janas, fairy chimneys |
| Swamp hut | Hag's cave, Jenny Greenteeth's pond, wisp marsh |
| Igloo | Rime shrine, Pale Huntsman's lodge |
| Woodland mansion | Hautdesert, Lusignan |
| Trial chambers | The caers of Annwn |
| Trail ruins | Workshops of earlier mortals, ringforts |
| Ruined portals | Collapsed Veil gate, broken fairy ring |
| Ancient city (Deep Dark removed) | Kitezh, St Martin's Land |
| Dungeons (`monster_room`) | Souterrain, Black Annis's Bower |
| Desert well | Fairy well, rag tree |
| Twilight hollow hills | The sídh, knowes |
| Nether fortress & bastion | Ember Countess's court, Venusberg |
| End city | Caer Wydyr, Peristan's palace at the world's rim |

## First Priority Shortlist (12 Candidates)

| # | Candidate | Form | Cost | Why First |
|---:|---|---|---|---|
| 1 | Fairy ring | feature | S | Signature ambient fae sight across meadows/woods |
| 2 | Ringfort + souterrain | structure | M | Commonest small fae structure; good Structure Dev warm-up |
| 3 | Sídh (hollow hill) | structure | L | Core fae dungeon, night door, sidhe-silver & noble seat prototype |
| 4 | Knockers' mine | structure | M | Replaces mineshafts; ties ore discovery and firedamp together |
| 5 | Wisp hollows & miasma mires | feature | S–M | Uses existing glimmermist & bog miasma gases immediately |
| 6 | Fairy wells & offering stones | feature | S | Single reusable offering mechanic (Rule 13) |
| 7 | Arrival site & mortal workshops | structure | M | Story opening and environmental teaching |
| 8 | Redcap's tower | structure | M | Replaces pillager outposts; showcases cold iron & Unseelie mobs |
| 9 | Drowned town with bells | structure | M | Populates oceans; ties to bell bronze |
| 10 | Lone thorns & fairy paths | feature/mechanic | S | Cheap environmental rule (Rule 10) giving Faerie teeth |
| 11 | Goblin Market | event structure | L | Face of the living economy (Easy NPC) |
| 12 | Finfolkaheem | structure | L | Replaces ocean monument |

*Cost:* **S** a feature or one piece, **M** a jigsaw of a few pieces, **L** a large jigsaw, characters, or a structure that changes.

*Performance note:* Static structures cost generation time only. Keep dynamic/shifting structures (rotating Create castles, moon-phase doors, vanishing mirages — see [Folklore Places Sec. 13](../folklore/places-courts-and-haunts.md)) few to avoid tick overhead.

## Questions for the Author

1. Balance of traditions for structures: Celtic core with global accents, or an even blend?
2. Should structures use real folklore place names (as settled for creatures on 2026-12-16) or original pack names?
3. Which of the [13 Rules of Faerie](../folklore/index.md#the-13-rules-of-faerie) should become active gameplay mechanics first?
4. Replace disabled ADR 0016 structures one-for-one, or only where a resource/progression gap exists?
5. Confirm first two picks (recommended: fairy ring + ringfort) and whether structures wait for the full custom biome/NPC plan.
6. Technical open check: cheapest way to trigger moon-phase/time-of-day doors or rotating structures without per-chunk tick overhead.

## Sources

- Archived v1 snapshot: [fae-places.md](../../archive/pilot-v1-world/fae-places.md) (Section 15, counterparts, shortlist, pillars, questions).
- Structure inventory & losses: `reference/research/2026-11-22-structures.md`.
