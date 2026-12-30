---
title: Faetouched Vision
summary: Pitch, four-stage fae-realm story, target vs publicizable audience, five pillars, settled pack constraints, and remaining open vision questions.
kind: spec
status: active
updated: 2026-12-30
relates_to:
  - knowledge/vision/builder-guidelines.md
  - knowledge/gameplay/index.md
  - knowledge/world/index.md
  - knowledge/decisions/0012-disabling-biomes.md
  - knowledge/decisions/0013-factories-use-mbd2.md
---

# Faetouched Vision

## Pitch

Faetouched rebalances Minecraft 1.21.1 NeoForge's modded systems into one interlaced, Factorio-inspired progression: factories grow in scale over time rather than one machine per process staying enough forever. Vanilla progression stays largely untouched except where the author has decided otherwise: the list is "Vanilla rework baseline" below.

- Nearly every built-in mod recipe will be replaced. Early gameplay introduces standalone machines (such as a lone millstone) doing relatable recipes before factory multiblocks take over.
- Growth is non-linear: factories expand through more modules, larger frames, and higher-tier fillers, interleaved so players choose between scale and tiering rather than following a linear tree.

## Story Premise

Settled by the author (2026-10-24): an engineer exploring a prospective property for research stumbles through a thin veil into the realm of the fae and is trapped there. They must learn to survive and work toward escape. Much of the human world is missing here, and much in the fae realm has no human counterpart — the in-story reason tools, ores, and progression are reworked around the realm.

### Four Stages

1. **Survival:** Learn local materials and build early standalone machinery to deduce the properties of the realm.
2. **The Merchant:** A fae merchant, fascinated by human engineering, offers a deal — purchasing products the player makes to trade with other fae, and ferrying human-world trinkets and components to sell back to the player. His requests introduce multi-step chains and the earliest factory blocks.
3. **The Nobility:** Fae nobles place grandiose bulk orders in exchange for rare materials the player cannot gather alone and knowledge of fae systems. Factory modules arrive here. The stage concludes when the player develops automated selling technology, opening the market.
4. **The War:** The rulers of the fae kingdom offer passage home and dissolution of every contract if the player supplies the machines, weapons, and medicine needed to win an impending war. The largest factory modules unlock and true scale matters. At the end, the player wins their freedom — and chooses to stay, because what they built here outweighs what they could do back home.

See [Story & Cast](../gameplay/story/index.md) and [Stage Gating](../gameplay/progression/stage-gating.md) for draft plot beats and gating designs.

## Audience & Publishing Bar

- **Target gameplay audience:** Designed primarily for the author, their friends (who enjoy deep technical automation), and their fiancé (newer to Minecraft, wanting to build leisurely without mandatory automation). The pack must serve both playstyles without punitive early-game grind.
- **Publicizable bar:** Although designed around that playgroup, Faetouched is developed to a **publicizable standard** — open-source contributor-ready repository, public Docs Portal, self-updating Packwiz tester pack ([ADR 0014](../decisions/0014-tester-pack-on-packwiz.md)), and standalone publishable custom NeoForge mods under `suite/`.

## Design Pillars

1. **Decorative & builder-friendly access (anti-GregTech):** The old concept of strict separate "builder" and "engineer" tracks is **deprecated** (author, 2026-11-10, confirmed 2026-12-30). Instead, decorative blocks, furniture, and non-technical building items are carved out case by case so they stay reachable by standard means (crafting, trading, finding) without mandatory automation, unless having a block without its automation makes no material sense. The explicit anti-goal is GregTech-style gating where basic survival tools and armor demand heavy grind and infrastructure. See [Decorative & Builder Guidelines](builder-guidelines.md).
2. **Factorio-scale production without Factorio-scale lag:** Large factory multiblocks where a few core/port blocks do real processing inside schematic-placed frames filled with tiered filler blocks. See [Factories](../gameplay/factories.md).
3. **One shared mechanical backbone:** Machines and factories share one power and logistics system learned once — [Create](../technical/mods/core-and-tooling/create.md) (with [Multiblocked2](../technical/mods/core-and-tooling/mbd2.md) kinetic factory frames).
4. **A living economy:** A rotating market ([Stock Demand](../gameplay/economy.md), currently parked) gives late-game production purpose beyond progression.
5. **Every recipe is discoverable:** One recipe viewer shows all pack content, factories included; mods that break viewer discoverability stay out. Currently [EMI](../technical/mods/core-and-tooling/emi.md).

## Settled Constraints & Architectural Baseline

- **Platform:** Minecraft `1.21.1` on NeoForge `21.1.268`.
- **Art & audio:** Author-owned final art and sound assets. Agents may edit model/blockstate JSON or scripted placeholders and must list required art paths.
- **Custom Java mods:** Pack content uses configs, KubeJS 7 scripts, datapacks, and MBD2 JSON specs, paired with the custom standalone **Systems Suite** (`suite/`; what is built and what is planned: [Suite Roadmap](../gameplay/suite-roadmap/index.md)). Compatibility patches stay minimal and pinned inside `fixes/` ([ADR 0017](../decisions/0017-faetouched-fixes.md)).
- **Worldgen & dimensions:** Settled in [ADR 0012](../decisions/0012-disabling-biomes.md) (`151` active Overworld biomes across Terralith, BOP, BWG, RU, and 12 rebuilt Twilight biomes via Lithostitched; `165` disabled). The Twilight Forest dimension is closed; BetterNether and BetterEnd crafting stations/rituals are to be disabled (not applied yet) while **all items, materials, crops, and mobs remain open** for pack chains ([Dimensions](../world/worldgen/dimensions.md)).
- **Vanilla rework baseline (settled so far):** Coal-less overworld; bog iron + 15-metal / 13-ore pack slice ([Metals & Ores](../gameplay/materials/metals-and-ores.md)); existing items keep vanilla names for now; steel starts as a plain blast-furnace step; vanilla enchanting will be replaced by [Knack](../technical/suite-bridges/suite-knack.md) & [Cantrip](../gameplay/magic.md); ore veins are unbreakable except via Lode/Stint mining stints ([Enchanting & Mining](../gameplay/enchanting-and-mining.md)); loose tin ore is deprecated.
- **Story & NPC tooling:** [FTB Quests](../technical/mods/core-and-tooling/ftbquests.md) (`2101.1.41`), [AStages](../technical/mods/core-and-tooling/astages.md) (`2.5.3`), and [Easy NPC](../technical/mods/core-and-tooling/easy_npc.md) (`7.22.2` + `easy_model_entities 2.7.0`) text presets are installed; custom creatures use EntityJS + scripts + suite mods ([Custom Mob Engineering](../world/creatures/custom-mob-engineering.md)).

## Open Vision Questions

- Target playtime and difficulty curve.
- Which remaining vanilla survival systems stay untouched once progression is fully outlined.
- Exact story roles for the Nether (candidate: hostile Unseelie lands) and End (candidate: thin-Veil edge).
- How the Merchant is summoned/dismissed and whether Nobles/Rulers also appear as physical Easy NPCs ([Merchant & Delivery](../gameplay/story/merchant-and-delivery.md)).
- Multiplayer progress scope (per-team vs world-wide vs per-player), AStages lock mode, and EMI visibility for unchosen contract paths ([Stage Gating](../gameplay/progression/stage-gating.md)).

## Sources

- Archived v1 vision interview & revisions: [vision.md](../archive/wave3-v1-systems/vision.md) (B-003, 2026-10-24 through 2026-12-01; updated 2026-12-20 per author conflict rulings).
