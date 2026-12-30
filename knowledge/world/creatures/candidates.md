---
title: Custom Creature Candidates
summary: Priority shortlist of folklore creatures by pack role, folklore models for the 7 plotline cast members, implementation cost tiers, and open creature questions.
kind: proposal
status: draft
updated: 2026-12-24
depends_on:
  - knowledge/world/folklore/index.md
  - knowledge/world/creatures/custom-mob-engineering.md
relates_to:
  - knowledge/decisions/0011-fae-and-fantasy-mobs.md
  - knowledge/gameplay/story/cast-and-plotline.md
  - knowledge/gameplay/story/merchant-and-delivery.md
---

# Custom Creature Candidates

> **Status: Draft design menu.** The author's own notes of 2026-12-14 ([word for word](../../../reference/research/2026-12-14-author-cast-and-places.md)) come first where they differ. In them the Seelie are the Overworld's nobility, who give contracts from act 3; the Unseelie are the Nether's, aggressive and not to be spoken with; tradespeople live in rare pairs of biome and structure from act 2. For the complete 298-entry folklore reference catalog, see [Folklore](../folklore/index.md). Every pick is custom work on [EntityJS + GeckoLib](custom-mob-engineering.md) (or Easy NPC for dialogue figures), with final models/textures/sounds owned by the author.

## First Shortlist by Pack Role

The highest-leverage picks are **spirits of the machines** (reacting to mills, water wheels, dams, and mines), directly dramatizing Faetouched's core premise of human engineering inside Faerie.

| Pack Role | Top Folklore Candidates | Design Fit |
|---|---|---|
| **The Merchant (Stage 2)** | Goblin merchants, Venediger Mandl, leprechaun, Wayland the Smith | Realm-crossing trader, binding wares, overnight smithing |
| **War Enemy (Stage 4)** | Fomorians under Balor; Unseelie host + Sluagh; Wild Hunt + Cŵn Annwn; Dullahan; vila (allies) | Ready-made hostile hosts (note: Wild Hunt overlaps Pale Huntsman — pick one role) |
| **Unseelie Nether** | Sluagh, redcaps *(in pack)*, baobhan sìth, lampads, barghest / Black Shuck, Nuckelavee | Nuckelavee cannot cross fresh water — ideal for a waterless Nether |
| **Veil's-Edge End** | Manannán mac Lir, fetches & changelings, Finfolk | Mist, doubles, and vanishing-isle motifs |
| **Machine Spirits** | Kilmoulis, nuggle, vodyanoy, Tiddy Mun, knockers, coblynau, Skarbnik, Permoník, Bergmönch, Klabautermann, tsukumogami | React to water wheels, dams, drainage, mines, contraptions, and old tools (event-driven, never per-block ticking!) |
| **Building-Rule Spirits** | Huldufólk, hamadryads, kodama | Give builders reasons to route around fairy stones and old trees |
| **Factory Helpers** | Brownie, fenodyree, Heinzelmännchen, minairons, iratxoak, bwbach | Small chores; minairons/iratxoak turn mischievous if idle; brownies leave if paid in clothes |
| **Builder-Track Figures** | Laurin, Mélusine, lamiak, janas | Gardens, castles, overnight bridges, looms — non-machine sights and contracts |
| **Ambient Life** | Ellyllon, Ghillie Dhu, moss people, asrai, selkies, merrows, arkan sonney, feeorin | Make curated biomes feel inhabited |
| **Planned From the Twilight Forest** | Redcap, kobold, troll, wraith, mist wolf | Nobody meets them yet: B-022 gives them spawns. No need to duplicate these roles |

## Folklore Models for the Plotline Cast

The draft cast has titles of its own, which are not decided, and draws traits, requests, and taboos from folklore:

| Cast Member | Folklore Models | Traits & Hooks to Borrow |
|---|---|---|
| **The Merchant** | Goblin merchants, Venediger Mandl, Wayland the Smith | Outsider peddler, binding trades, overnight tool improvement |
| **The Rootwarden** | Leshy, Brown Man of the Muirs, Green Man, hamadryads, Basajaun | Punishes careless felling; holds craft & agriculture secrets |
| **The Pale Huntsman** | Gwyn ap Nudd, Herne the Hunter, King Herla, Cŵn Annwn | Storm-sky Wild Hunt; time loss for anyone who joins |
| **The Glasswright** | Manannán mac Lir; Goibniu, Credne & Luchta | Veil mist; craft gods who forge a spear in three strokes |
| **The Ember Countess** | Lidérc, aitvaras, firebird, Queen Mab | Fiery familiars bringing costly riches; novelty-hungry court |
| **The Dowager Apothecary** | Cailleach Bheur; Dian Cécht & Miach; Lady of Llyn y Fan Fach; Morgan le Fay | Ancient winter hag; lineage of master physicians |
| **The Queen & The King** | Titania & Oberon, Finvarra, Queen of Elphame | Royal quarrel over a changeling; mortal-keeping court |

## Implementation Cost Tiers & Pack-System Hooks

| Creature Kind | Pipeline | Relative Cost |
|---|---|---|
| Talking NPC (Merchant, nobles, helpers) | Easy NPC preset + skin (`config/easy_npc/skin/`) | **S** + skin |
| Ambient / neutral creature | EntityJS + borrowed vanilla/mod goals | **M** + art |
| Hostile with signature mechanic (kappa bow, nuggle stall) | EntityJS + flagged script goals | **M–L** + art |
| Boss | EntityJS + Tendon IK + Instinct; Java mod only if needed | **L** + art |
| Spirit of place (watches wheel/mine/tree) | Event-driven KubeJS block/entity hooks (often entity-less) | **S–M** |
| Timed/conditional event (procession, night visit) | Scheduled KubeJS + existing/custom mobs | **M** |

**Pack-system hooks to explore:** Gas-reactive creatures (firedamp canary, bog-miasma grazer, zephyr swimmer); cold-iron aversion (bog iron tolerated, steel repels/angers fae); cinnabar/quicksilver feeders; metal-tier mimics.

## Questions for the Author

1. **Cold-iron reactions:** Which creatures flee, refuse housing near, or take insult from human-world iron/steel vs. tolerated bog iron?
2. **Machine-spirit severity:** Flavour only (a sound, a sight), a small cost (a wheel stalled until appeased), or a real hazard? A light touch is the default, since the vision is against grind.
3. **Next picks after Leshy:** Which archetypes excite you most, which to ban (e.g., player-item thieves), and should the Merchant model + one machine spirit (Kilmoulis or nuggle) come next?
4. **War enemy (Stage 4):** Fomorians, Unseelie host, or another faction?
5. **Audio pipeline:** Source plan for creature audio telegraphs (author-owned).
6. **Technical open check:** Cheapest event-driven way to detect Create water-wheel/mill state from KubeJS without per-tick polling.

## Sources

- Archived v1 snapshots: [fae-creatures.md](../../archive/pilot-v1-world/fae-creatures.md) (shortlist, cast models, costs, questions), [custom-mobs.md](../../archive/pilot-v1-world/custom-mobs.md) (pack-system ideas & questions).
