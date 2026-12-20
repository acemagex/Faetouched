# Fae mobs and a rowan tree (B-018, 2026-10-28)

Researcher report for [materials](../../knowledge/systems/materials.md), session c383fe48. Read-only; nothing was installed or run. Sources are Modrinth pages and the Modrinth API, GitHub, and the pack's installed jars.

## 1. Fae mobs

No 1.21.1 NeoForge mod adds brownies, selkies, sprites or kelpies. Searches for "brownie", "sidhe", "selkie", "banshee", "pixie mob" and "sprite mob" found nothing relevant.

**Best candidate: Feywild** (`feywild`; https://modrinth.com/mod/feywild, https://github.com/SaphieNyako/Feywild)
- NeoForge 1.21.1, build 1.21.1-5.6.4 (2026-10-25); repo active (pushed 2026-10-28; releases Aug, Sep, Oct 2026). Modrinth licence MIT (GitHub says NOASSERTION).
- Pixies of the four seasons: flying fey, tameable (a cookie tames, a Pixie Orb commands), drop Fey Dust, gather mob loot. Whether any are hostile is unconfirmed.
- Wild spawns come from NeoForge biome modifiers (`data/feywild/neoforge/biome_modifier/add_spring_pixie.json`; spring pixies in plains, sunflower plains, meadow), overridable by datapack; weights from `FeywildConfig` (file name unconfirmed).
- Other fey: Queen Titania, Queen Mab and Prince Oberon (fit the British tone); Bellsnickel, Bee Knight, Mandragora, Shroomling, Tree Ents, Ashen Lord (more D&D than folklore).
- Clutter: requires Patchouli and Quest Giver; a quest line per pixie, summoning scrolls, fey trees and ores; an optional Loremaster addon.
- The installed Supplementaries 4.0.2 already has `feywild_{spring,summer,autumn}_pixie` jar-catching properties; Feywild's page asks for Supplementaries 5.6.3+, so compatibility is unconfirmed.

**Weaker candidates**
- Fairy Tales (`fairy-tales`): NeoForge 1.21.1, All Rights Reserved, 2026-07-15. Fairies are bonded through scrolls and a Connection Table, not met in the wild; a magic-power system (heavy clutter).
- Dairatz (`dairatz`): flying flower and winter fairy companions, MIT; 1.21.1 is Fabric only (0.4-beta, 2025-09-20), NeoForge only for 1.21.11. Would need Connector.
- Faerie and the Fae (`faerie-and-the-fae`): MIT, NeoForge 1.21.1 0.0.1 (2026-09-04), Celtic sidhe theme, but a beta dimension with its creatures only planned.
- Domix's Creatures (`domixs-creatures`): has a Wisp; Fabric only (1.11.0, 2026-04-06), no NeoForge port planned. Connector unverified.
- Myths & Legends (`myths-and-legends`): NeoForge 1.21.1 1.1.0 (2026-10-27), All Rights Reserved; dark-fantasy creatures (Alp, Lampad, Imp, Gargoyle...), no fae folk.
- Mobs of Mythology (`mobs-of-mythology`): NeoForge 1.21.1 3.0.0, All Rights Reserved; kobolds, drakes, basilisks; no fae.
- Excluded: Kelpie (Forge 1.12.2 only), Mythical Critters (one mushroom creature), MonsterPlus (no wisp), Fertile Grounds (cute bean fairies, off-tone), Ice and Fire (old listing; CE 1.21.1 pixies unconfirmed), Naturalist and Untamed Wilds (animals), Ars Nouveau (magic-heavy).

Art styles were not assessed (text only).

## 2. Rowan

No rowan or mountain-ash tree exists for 1.21.1. Modrinth searches for "rowan", "mountain ash" and "sorbus" found nothing; the installed BOP, BWG, Regions Unexplored and Dynamic Trees addons have none (BWG's holly berries and blueberry bushes could serve as a berry-bush template). Croptopia and Pam's were not checked.

- **A. Dynamic Trees species JSON (recommended for the tree).** Confirmed in `dtru-1.1.2.jar`: species at `trees/<ns>/species/*.json`, leaves at `trees/<ns>/leaves_properties/*.json` (with a `color` tint and texture overrides), families at `trees/<ns>/families/`. A new rowan needs a sapling block; KubeJS 2101.7.2 has no sapling or leaves builder (its jar has `CropBlockBuilder` only), so the sapling would be a reused block until art exists. Species `type` values, the family schema and fruit (berry) JSON are unconfirmed; `FruitBlock` exists in the Dynamic Trees jar.
- **B. Vanilla datapack tree.** Worldgen only: a datapack can't add a new sapling (believed; `TreeGrower` is code in 1.21.1, not checked), and leaves can't be tinted per block without code or new art.
- **C. KubeJS berry bush.** `CropBlockBuilder` is in the 2101.7.2 jar and could make rowan berries as a crop (draft PL07); its builder API is unconfirmed.

Recommendation: A for the tree, C for the berries, with a reused sapling until the author's art exists. The berry bush is the cheapest first step.
