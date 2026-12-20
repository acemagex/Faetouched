---
type: Pack System
title: Materials
description: The pack's materials and components: the cold-iron spine, a 184-entry catalogue, eight backbone chains, Ore Growth and Ore Excavation plans; the author's 2026-10-28 choices, and the first slice in the pack (B-017): 15 metals, 13 ores, quicksilver, a coal-less overworld and placeholder art.
tags: [materials, progression, recipes, worldgen]
status: draft
files: [../../minecraft/kubejs/startup_scripts/faetouched_metals.js, ../../minecraft/kubejs/server_scripts/faetouched_metals.js, ../../minecraft/kubejs/startup_scripts/faetouched_veins.js, ../../minecraft/kubejs/server_scripts/faetouched_veins.js, ../../minecraft/kubejs/data/faetouched, ../../minecraft/kubejs/assets/faetouched, ../../minecraft/kubejs/placeholders-faetouched.md, ../../tools/placeholder-art.mjs, ../../tools/placeholder-art.json]
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-13T07:31:42Z }
sources:
  - id: draft
    resource: ../../reference/research/2026-10-24-materials-draft.md
    title: Materials and components draft for B-014 (researcher, 2026-10-24): catalogue, chains, rework list, sources, IDs checked
  - id: oregrowth
    resource: https://modrinth.com/mod/ore-growth
    title: Ore Growth 1.2.0 for NeoForge 1.21 and 1.21.1, format read from its jar
  - id: fae
    resource: ../../reference/research/2026-10-28-fae-mobs-rowan.md
    title: "Researcher report for B-018 (2026-10-28): fae mob mods and rowan tree options for 1.21.1 NeoForge"
  - id: b017
    resource: ../../minecraft/kubejs/server_scripts/faetouched_metals.js
    title: B-017 scripts and data as committed (c132c64, a3f4164), checked by an analyst against the KubeJS 2101.7.2, KubeJS Create 2101.3.1 and Create 6.0.10 jars, and in game on 2026-10-28
  - id: b146
    resource: ../../reference/research/2026-12-12-vein-removers-read.md
    title: B-146 tin veins, what can remove a vein block, read from the jars and run headless in the test world (N1 to N3) on 2026-12-12
---

# Goal

Everything the player mines, grows, buys and builds, fitted to the story (see [the vision](/design/vision.md)): fae folklore first, then classical and adjacent myth, nothing science fiction. The full draft is in the research file;[^draft] this page holds what it proposes and what the author must decide (B-014).

# Decided so far

- Iron becomes **bog iron** with a reworked processing chain (the author, 2026-10-24).
- The author will add **Ore Growth** (2026-10-24); its `oregrowth:` namespace is confirmed from the downloaded jar only, until it is installed and dumped.

The author's answers to the open questions (2026-10-28):

- **The cold-iron spine is accepted** for now, and may change later.
- **No renaming yet.** Existing items keep their names and IDs (a precision mechanism is called that), and no new items are added to stand in for renamed ones. Localization changes come later.
- **Start barebones, add complexity bit by bit.** Every recipe starts simple and the author decides where to deepen it. Steel follows real life in the long run (the character knows how steel is made), but starts as a plain blast-furnace recipe.
- **Heat tiers by stage.** Create Heat JS (installed 2026-10-28, not used yet) will supply custom heat sources, so different heating tiers open at different stages. That answers "heat before the Nether".
- **Add every recommended metal now**, with simple recipes and placement, so each one exists to adjust later.
- **A coal-less overworld** is accepted.
- **Placeholder art at launch,** made by Claude: small, simple textures from an efficient scripted method (recoloured templates), not an image generator per texture. The author's own art replaces them over time.
- **Later, not now:** fairy gold that rots to leaves after a set time (kept as a note), and an assay mechanic.
- **Fae mobs and a rowan tree:** nothing installed provides them. The B-018 search (2026-10-28) found:[^fae]
  - **Fae mobs:** no brownies, selkies, kelpies or sprites for 1.21.1 NeoForge. The best candidate is **Feywild** (MIT, NeoForge 1.21.1, active): tameable seasonal pixies that drop Fey Dust, spawned by datapack-overridable biome modifiers, plus Titania, Mab and Oberon. It brings Patchouli, Quest Giver, quest lines and fey trees and ores with it. The rest are weaker: magic systems, Fabric only, off-tone, or no fae at all.
  - **Settled 2026-10-29:** Feywild is rejected (a standalone experience whose fae are NPCs). The pack's creatures come from Twilight Forest, three Mowzie's Mobs and Longwings instead; see [0011 Fae and fantasy mobs](/decisions/0011-fae-and-fantasy-mobs.md).
  - **Rowan:** no mod adds one. The cheapest route is a Dynamic Trees species (JSON, with a reused sapling until art exists) plus a KubeJS crop block for rowan berries.

**Ore carries qualia** (the author, 2026-12-01, for [the systems suite](/proposals/systems-suite-gameplan.md)): "Let's run with Cut and Richness; richness as a percentage, cut as levels". Richness is how much metal the ore holds and comes from the vein; Cut is how little waste rock came out with it and comes from the vein's stint (the session's descriptions). Also decided that day (the author): "Richness means "richer than ordinary"", so plain ore reads as ordinary and shows no Richness; "Rough, fair, and clean are good steps for Cut"; and "vein richness for now is just chance, random whole value from 0-100%". Nothing is built; the mechanism is in [Qualia, the contract on paper](/apis/suite-qualia.md).

# In the pack now (B-017, 2026-10-28)

The first slice: every recommended metal exists, barebones, to be deepened bit by bit.[^b017] It loaded cleanly in game (0 script errors, 105 recipes added, 0 failed), and the author saw everything in EMI (2026-10-28).

- **Metals** (`faetouched:<metal>_ingot` and `_nugget`): tin, lead, silver, nickel, cobalt, antimony, steel, bronze, bell bronze, electrum, pewter, type metal, and the rare sidhe-silver, argetlam and starfall iron (items only, no source yet). Storage blocks for the first twelve; sheets (Create's naming, `_sheet`) for tin, lead, silver, bronze and steel; a steel rod.
- **Ores** (stone and deepslate, with Fortune and Silk Touch loot tables): Tinstone (raw tin), Galena (raw galena: lead, plus silver from crushing), Kupfernickel (raw nickel), Kobold Ore (raw cobalt, crushed to `crushed_raw_cobalt`), Stibnite (antimony) and Cinnabar (quicksilver). **Bog Ore** is shovel-mined and drops vanilla raw iron; it is a worldgen test and may not stay.
- **Quicksilver** is a fluid with a bucket, as a test of fluids: mixing crushed quicksilver gives 250 mB. Its look is a tint, so it needs no art.
- **Recipes**, all `faetouched:metals/<metal>/...`:
  - smelting and blasting from the ore, raw and crushed forms; nuggets, ingots and blocks;
  - Create pressing (sheets), cutting (rods) and crushing. Galena gives lead plus 30% silver. Tin, nickel and quicksilver use Create's own crushing recipes, which switch on once `c:ores/<metal>` and `c:raw_materials/<metal>` have members;
  - alloys by unheated Create mixing: bronze 3 copper + 1 tin, bell bronze 3 bronze + 1 tin, electrum gold + silver, pewter 3 tin + 1 antimony, type metal 4 lead + 1 tin + 1 antimony, argetlam 2 silver + 1 sidhe-silver + 1 tin;
  - steel blasted from an iron ingot.
- **Worldgen** (`minecraft/kubejs/data/faetouched/`, NeoForge biome modifiers): vanilla coal and iron ore features are removed from `#minecraft:is_overworld`; the game's export shows none of 264 overworld biomes still has them. Per chunk: tin 10 (y 0 to 96), galena 6 (-32 to 64), stibnite 3 (-48 to 32), cobalt 4 (-64 to 0), nickel 2 deep plus 8 in `#c:is_mountain`, cinnabar 8 in `#c:is_badlands` (held only by five Terralith biomes since [0012](/decisions/0012-disabling-biomes.md)'s round 2: `white_mesa`, `snowy_badlands`, `savanna_badlands`, `red_oasis` and `painted_mountains`, about 2.75% of surface samples, `/biome share` 2026-11-20; readjusting is B-026), Bog Ore 24 in `#c:is_swamp` (y 50 to 70, in dirt, mud, clay and gravel, never touching air) and 12 in `#minecraft:is_river`.
- **Tin veins** (B-146, 2026-12-12; the first half, for Stint): `faetouched:tin_vein` and `faetouched:deepslate_tin_vein`, blocks that cannot be mined and drop one raw tin to a stint whatever the enchantments, placed beside the loose tin ore. Since B-166 (2026-12-13, on its branch until merged) they are placed by the pack's own ore mod, Lode, from `data/faetouched/lode/vein/tin.json` (in `#minecraft:stone_ore_replaceables`, 1 chunk in 6, y 8 to 80) and `deepslate_tin.json` (in `#minecraft:deepslate_ore_replaceables`, 1 in 8, y -48 to 0): each vein whole, 8 to 48 blocks (a triangle peaking at 28), sealed in rock, never touching another, in `#minecraft:is_overworld`, new chunks only ([Lode's data files](../../suite/lode/docs/data-formats.md)); until B-166 they were two vanilla ore features of size 20 (24 until B-150), whose survey is [the sketch](../../prototypes/stint/vein-generation.md); a spike (`faetouched:spike`) and the Cut and Richness quales. Since B-156 (2026-12-12) working a vein is a memory game: its score is written to the raw tin as `faetouched:vein_memory` (a working name), and Cut comes from how well tier 2's spikes are placed, so tier-1 raw tin carries no Cut. In chunks generated before Lode, a one-block stone vein cannot be finished (about 1 tin vein in 6 in a survey of fresh chunks, [the sketch](../../prototypes/stint/vein-generation.md)), and two old veins that joined past 64 are stuck for good; Lode's veins cannot be either. Loaded and tested headless, not yet seen in game.[^b146]
- **Placeholder art:** 62 textures from `tools/placeholder-art.mjs` (grayscale templates recoloured per metal, palettes in `tools/placeholder-art.json`), listed in `minecraft/kubejs/placeholders-faetouched.md`. To replace one, save final art over the file: the script never overwrites a file it didn't write. Ore blocks use two-layer models, vanilla stone, deepslate or mud under a transparent overlay.
- **Namespace:** KubeJS 7 registers `faetouched:` IDs as written; it adds `kubejs:` only when an ID has no namespace.

KubeJS 7 points learned here (KubeJS 2101.7.2, KubeJS Create 2101.3.1):

- `noDrops()` turns a block's loot table off entirely, and so does `noItem()` (B-146: follow it with `.drops(() => BlockDrops.EMPTY)` to keep the table). For custom drops, leave it off and put a loot table in `kubejs/data/<ns>/loot_table/blocks/`, which overrides KubeJS's generated one.
- In Create recipes a plain `'#tag'` string is read as a fluid tag: write `Ingredient.of('#tag')` or item IDs. Chance outputs are `CreateItem.of(item, chance)`; `withChance()` throws on 1.21.
- A basin runs the matching recipe with the most ingredients, so an alloy whose inputs are a subset of a bigger one's can't be made from a mixed basin. Hence bell bronze from bronze.
- A fluid needs its type, `e.create(id, 'thick')` or `'thin'`, then `.tint(...)`.
- KubeJS 7 has no worldgen events: worldgen is datapack JSON under `kubejs/data/`, and shows only in new chunks.
- File names under `kubejs/assets/` must be lowercase (in the [KubeJS lessons](../../.claude/rules/kubejs.md)).

# The proposed spine

Folklore says cold iron harms the fae. The draft builds on it: the realm's own iron is soft bog iron, which the fae tolerate; true iron and steel are human-world cold iron. That explains why the realm has no steel, why the merchant needs a human partner, why nobles want clockwork they can't make, why the war turns on weapons the fae can't forge, and why medicine includes iron sickness. Materials sort into realm-born (peat, bog iron, bronze, silver, crystals, herbs), human-born (steel, springs, rubber, coal, oil, salt, magnets, print, lenses) and mixed (orichalcum, clockwork, war goods).

Tool ladder, with survival tools kept easy: wood, flint and stone; bog iron (the vanilla iron tier renamed, 3 nodules for a pickaxe); gold; an optional bronze tier; steel from factories, never needed to survive; diamond; adamant (the vanilla netherite tier renamed).

# The backbone chains

Eight Factorio-style lines that feed each other across the stages: the Bloom Road (bog iron to steel to adamant), bronze and orichalcum and bell metal, peat to petrol (fuel and chemistry), the Scryer's Glass (glass, crystal, lenses), the Movement (clockwork; re-gates Create's precision mechanism), Dian Cecht's Well (herbs and medicine), flax to folio (cloth, rubber, print), and the Muster (war goods, which consumes all the others). They suggest 13 factory modules, nine of them in stage 3. The catalogue has 184 entries, about 70 reusing or renaming existing items and the rest new; the draft suggests trimming the optional trinkets and stretch metals first.

# Ore Growth and Ore Excavation

- **Ore Growth** 1.2.0 has NeoForge builds for 1.21 and 1.21.1. Recipe type `oregrowth:ore_growth`: a base block, up to 4 growth stages, spawn and growth chances, and drops per stage or from a loot table; datapacks can override its 137 built-in recipes. It needs two libraries by its author and is All Rights Reserved. It ships a JEI plugin, not an EMI one; EMI shows JEI plugins while JEI is installed: the game log of 2026-11-23 shows EMI loading JEI plugins through JEMI. Ore Growth's own category isn't installed, so it hasn't been looked at in EMI.[^oregrowth]
- The draft's split: Ore Growth is the renewable garden for stages 1 to 3 (bog iron, selenite, tin, silver, salt; adamant grows only in stage 4); Ore Excavation veins are the bulk supply for stages 3 and 4, 16 veins restricted by biome tags. Those tags need custom definitions once the biome mods are chosen ([worldgen](/systems/worldgen.md)).

# Rework it implies

Remove vanilla iron and coal worldgen; add 7 ore blocks; rename vanilla items through language files (cheap, keeps recipes and tags) or add new ones; re-gate Create's key items; unify tags. KubeJS covers items, tool tiers, tools and armour, and drop events; NPCs, fae mobs and possibly an EMI category for Ore Growth may need more. Art at full scope: about 125 item textures, 7 ore blocks, 22 tool and armour textures, up to 16 fluids; a 10-texture first slice is proposed. B-017 did the first part (above); the renames, the re-gating and most of the catalogue remain.

# Open questions

The draft lists 18, ordered by what they unlock.[^draft] The main ones were answered on 2026-10-28 (above). Still open:

- Steel's place in the story (merchant-only, a bought manual, or a noble's teaching); the first recipe is a plain blast-furnace one regardless.
- Build the rowan as a Dynamic Trees species with KubeJS berries? (Fae mobs are settled: [0011](/decisions/0011-fae-and-fantasy-mobs.md).)
- Bell bronze and pewter ratios: B-017 changed them from the draft's (2 copper + 1 tin; 9 tin + 1 antimony), so a mixed basin can't make the wrong alloy. Keep them, or feed the basin by hand?
- Coal and iron still reach the overworld through vanilla fossils (coal ore, 16 biomes), the deep noise ore veins (iron and copper, kept by the author's choice) and chest loot. Which to remove, and when? (Ore Excavation's default veins are removed, 2026-10-29.)
- Does Bog Ore stay, move to Ore Growth crystals, or give way to vanilla iron ore in bogs?
- The draft's remaining questions, section 8.[^draft]

[^draft]: Sections 2 (spine), 3 (catalogue), 4 (Ore Growth and Ore Excavation), 5 (chains), 6 (rework and art counts), 8 (open questions), 9 (sources, IDs checked against the dumps, unconfirmed points).
[^oregrowth]: Ore Growth 1.2.0 jar: recipe serializer and the shipped recipes; library dependencies and license from its Modrinth page.
[^b017]: The committed scripts and data (`c132c64`, `a3f4164`), the analyst's check against the installed jars (2026-10-28), and the game's logs and export after a world load (2026-10-28).
[^fae]: `reference/research/2026-10-28-fae-mobs-rowan.md`: Modrinth and GitHub pages and the installed jars, read 2026-10-28; Feywild's spawn config name, pixie hostility and Supplementaries 4.0.2 compatibility are unconfirmed.
