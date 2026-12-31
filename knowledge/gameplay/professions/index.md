---
title: Professions
summary: Current 10-profession incremental direction (+ Carpenter), Systems Suite engine framing, Textiles complexity baseline, and links to reusable patterns and archives.
kind: router
status: draft
updated: 2026-12-30
relates_to:
  - knowledge/gameplay/textiles.md
  - knowledge/gameplay/suite-roadmap/index.md
  - knowledge/gameplay/processing/index.md
---

# Professions

Direction for Faetouched's craft professions, reusable questline patterns, and craft specs. **No profession, level or trained skill exists in the game yet:** hand crafts do, and their quality lands on the item, not on the player.

| Doc | Kind | Status | Read when you need... |
|---|---|---|---|
| [Reusable Structural Patterns](reusable-patterns.md) | reference | draft | The settled rule on machines and handwork; structural patterns from the 2026-11-21 design (shared cores vs forks, signature processes & 7 modulators, rewards, graph checks) |
| [Pack Craft Designs](craft-designs.md) | proposal | draft | Pack-level craft gameplay designs at Textiles' complexity baseline: Metallurgy/Smithing (Iron Shadow, `B-238`), Equipment Care & Cloth Lining, Carpenter (`B-237`/`B-240`), and Alchemy Great Work |
| [Vein by Ear](vein-by-ear.md) | proposal | draft | Sounding a vein for its flaws and driving wedges evenly by their ring, in place of the memory flashes (issue 51) |
| [Smithing by Colour](smithing-by-colour.md) | proposal | draft | Bloomery, anvil, quench and tempering read by the metal's glow, with stations and first build (issue 53) |
| [The Bloomery](bloomery.md) | proposal | draft | The first act of smithing in full |
| [Bows by the Bend](bows-by-the-bend.md) | proposal | draft | Roughing out, tillering and stringing a bow whose making shows in the shot (issue 55) |
| [Felling by the Lean](felling-by-the-lean.md) | proposal | draft | Felling a Dynamic Trees tree by hand, from its lean to the wedges (issue 52) |
| [Grades in Use](grades-in-use.md) | proposal | draft | What a grade does once an item has it: a vein's Cut first |
| [Grades by Craft](grades-by-craft.md) | proposal | draft | What a grade does in use for the bow and arrow, blade, tool head and felled log; what the first machines may make |
| [Armour Making](armour-making.md) | proposal | draft | The author's plan; nine types |
| [Its Build](armour-making-build.md), [Slices](armour-making-slices.md), [Time and Looks](armour-making-worked-out.md) | proposal | draft | The plan to build it |
| [Golems That Repeat a Stint](golems.md) | proposal | draft | A player's recorded stint repeated at one station (issue 54) |
| [Teaching without text](../../../reference/research/2026-12-24-teaching-without-text.md) | research | | How games teach without words, for carving, blade and garden |

Research behind them, no decisions: [what makes hand crafting satisfying, and when it turns tedious](../../../reference/research/2026-12-24-hand-crafting.md), with one proposed change for each craft.

## Settled Direction

- **Incremental build (author call, 2026-11-21):** The 1,460-quest mega-plan of 2026-11-17..21 was set aside as too large to build wholesale. Professions are built incrementally quest by quest from curated reusable parts (the archived visualizer catalogue branch `#28` preserves 610 entry descriptions in `catalogue-descriptions.json` as reference for the upcoming visualizer rework).
- **No rule of the design set aside on 2026-11-21 carries over unless the author picks it again.** That covers the archived pages below and the patterns, except "Machines and Handwork".
- **Ten professions (author call, 2026-11-30):** Adds the **Carpenter** as a 10th profession alongside the 9 original craft roles (`Metallurgist`, `Smith`, `Artificer`, `Cultivator`, `Alchemist`, `Enchanter`, `Prospector`, `Tailor`, `Mason`), with three points open: where its work ends and the Cultivator's begins, whether it takes charcoal, and whether it has an NPC of its own. Both researchers recommend the fall of the tree as the border, with charcoal on the Carpenter's side (rejected roles from 2026-11-17: rancher, cook, power/logistics engineer, merchant, wayfinder, warden, envoy).
- **Professions are data, not Java jars (author call, 2026-11-30):** Professions are authored as pack datapacks, KubeJS scripts, and MBD2 specs over the [Systems Suite](../suite-roadmap/index.md) (`heddle`, `qualia`, `knack`, `stint`, `cantrip`, `lode`, `trellis`, `tendon`, `anneal`, `haftandhelm`, `instinct`, `effluvia`, `handandhearth`), spawning a Stint system mod only when custom Java mechanics are genuinely needed (e.g., Trellis and Woodcutting).
- **Complexity baseline (author call, 2026-11-30):** [Textiles](../textiles.md) sets the target mechanical depth for every craft branch, especially Alchemy, Metallurgy/Smithing, and Carpentry.

## Reunited 2026-11-21 Set-Aside Archive (`knowledge/archive/professions/`)

All four artifacts of the set-aside 9-profession mega-design live together in cold storage (`palette.js` and `v2/check2.js` `--write` modes retired 2026-12-20; read-only checks remain for `prototypes/professions/`):

- [profession-principles.md](../../archive/professions/profession-principles.md) — Original structure, rules, gas asks, and build plan.
- [profession-palette.md](../../archive/professions/profession-palette.md) — Stage 0 snapshot (45 cores, 141 materials; pre-MBD2/Suite/Mod-Revamp).
- [profession-questlines.md](../../archive/professions/profession-questlines.md) — Stage 1 snapshot (90 primary paths, 5 milestones, 20 signature processes).
- [profession-crossings.md](../../archive/professions/profession-crossings.md) — Stages 2–3 snapshot (144 pair chains + 84 trio chains).

## Open NPC & Questline Questions

- Can [FTB Quests](../../technical/mods/core-and-tooling/ftbquests.md) (`2101.1.41`) link one quest across two profession chapters? (Unchecked.)
- One shared Easy NPC per profession in multiplayer, or per-player NPC instances? (Tied to [Stage Gating](../progression/stage-gating.md).)
- Who are the craft masters in-story (fae artisans or other figures), where are they met, and do all ten appear in Tier 1?
